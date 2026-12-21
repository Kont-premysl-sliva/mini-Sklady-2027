package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class GitHubVersionDto(
    val version: String? = null,
    val versionName: String? = null,
    val versionCode: Int? = null,
    val releaseDate: String? = null,
    val notes: String? = null,
    val apkReady: Boolean? = null,
    val apkFile: String? = null,
    val apkUrl: String? = null
)

data class GitHubVersionInfo(
    val version: String,
    val versionName: String,
    val versionCode: Int,
    val releaseDate: String,
    val notes: String,
    val downloadPageUrl: String,
    val apkDownloadUrl: String?,
    val apkReady: Boolean,
    val sourceLabel: String = "",
    val apkVersionName: String = "",
    val apkSizeBytes: Long = 0L,
    val diagnosticSummary: String = "",
    val rateLimited: Boolean = false
) {
    val preferredUpdateUrl: String
        get() = if (apkReady && !apkDownloadUrl.isNullOrBlank()) apkDownloadUrl else downloadPageUrl
}

enum class ApkInstallResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED
}

/**
 * Centralized GitHub repository, Releases API, & GitHub Pages version checker
 * with real in-app APK downloading, stale-APK protection, and Android package installation.
 */
object GitHubVersionChecker {
    const val GITHUB_OWNER = "Kont-premysl-sliva"
    const val GITHUB_REPO = "mini-Sklady-2027"
    const val GITHUB_BRANCH = "main"
    const val GITHUB_REPO_SLUG = "$GITHUB_OWNER/$GITHUB_REPO"
    const val GITHUB_REPO_URL = "https://github.com/$GITHUB_REPO_SLUG"
    const val GITHUB_RELEASES_URL = "$GITHUB_REPO_URL/releases/latest"
    const val GITHUB_ACTIONS_URL = "$GITHUB_REPO_URL/actions"
    const val GITHUB_RELEASE_APK_URL = "$GITHUB_REPO_URL/releases/latest/download/Minisklady-aktualni.apk"
    const val GITHUB_PAGES_BASE_URL = "https://kont-premysl-sliva.github.io/$GITHUB_REPO/"
    const val GITHUB_DOWNLOAD_PAGE_URL = "${GITHUB_PAGES_BASE_URL}download.html"
    const val GITHUB_APK_URL = "${GITHUB_PAGES_BASE_URL}aktualni-verze/Minisklady-aktualni.apk"

    private const val GITHUB_API_LATEST_RELEASE_URL =
        "https://api.github.com/repos/$GITHUB_REPO_SLUG/releases/latest"
    private const val GITHUB_API_AKTUALNI_RELEASE_URL =
        "https://api.github.com/repos/$GITHUB_REPO_SLUG/releases/tags/aktualni-verze"
    private const val PAGES_ROOT_VERSION_JSON_URL = "${GITHUB_PAGES_BASE_URL}version.json"
    private const val PAGES_SUBDIR_VERSION_JSON_URL = "${GITHUB_PAGES_BASE_URL}aktualni-verze/version.json"
    private const val RAW_ROOT_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/$GITHUB_REPO_SLUG/$GITHUB_BRANCH/version.json"
    private const val RAW_SUBDIR_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/$GITHUB_REPO_SLUG/$GITHUB_BRANCH/aktualni-verze/version.json"

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
    private val versionAdapter by lazy { moshi.adapter(GitHubVersionDto::class.java) }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun versionsMatch(a: GitHubVersionInfo, b: GitHubVersionInfo): Boolean {
        if (a.versionCode > 0 && b.versionCode > 0 && a.versionCode == b.versionCode) return true
        val normA = a.versionName.trim().removePrefix("v").removePrefix("V")
        val normB = b.versionName.trim().removePrefix("v").removePrefix("V")
        return normA.isNotBlank() && normA == normB
    }

    suspend fun fetchLatestVersion(): Result<GitHubVersionInfo> = withContext(Dispatchers.IO) {
        val ts = System.currentTimeMillis()
        var best: GitHubVersionInfo? = null
        var bestWithApk: GitHubVersionInfo? = null
        var lastError: Throwable? = null
        var apiRateLimited = false

        // 1. Check GitHub Pages version.json FIRST (no API rate limits; populated by CI after APK build)
        val pagesJsonUrls = listOf(
            "$PAGES_ROOT_VERSION_JSON_URL?t=$ts" to "GitHub Pages version.json",
            "$PAGES_SUBDIR_VERSION_JSON_URL?t=$ts" to "GitHub Pages aktualni-verze"
        )
        for ((url, label) in pagesJsonUrls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .header("User-Agent", "Minisklady-Android-Updater")
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = IllegalStateException("HTTP ${response.code} ($label)")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val parsed = parseVersionJson(body, label)
                        if (parsed != null) {
                            best = pickBetterVersion(best, parsed)
                            if (parsed.apkReady && !parsed.apkDownloadUrl.isNullOrBlank()) {
                                bestWithApk = pickBetterVersion(bestWithApk, parsed)
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }

        // 2. Check GitHub Releases API (canonical source of built APK release assets)
        val releaseApiUrls = listOf(
            GITHUB_API_LATEST_RELEASE_URL to "GitHub Releases (latest)",
            GITHUB_API_AKTUALNI_RELEASE_URL to "GitHub Releases (aktualni-verze)"
        )
        for ((apiUrl, label) in releaseApiUrls) {
            try {
                val request = Request.Builder()
                    .url(apiUrl)
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Minisklady-Android-Updater")
                    .header("Cache-Control", "no-cache")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.code == 403 || response.code == 429) {
                        apiRateLimited = true
                        lastError = IllegalStateException("GitHub API limit (HTTP ${response.code})")
                        return@use
                    }
                    if (!response.isSuccessful) {
                        lastError = IllegalStateException("GitHub API HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val parsed = parseGitHubReleaseJson(body, label)
                        if (parsed != null) {
                            best = pickBetterVersion(best, parsed)
                            if (parsed.apkReady && !parsed.apkDownloadUrl.isNullOrBlank()) {
                                bestWithApk = pickBetterVersion(bestWithApk, parsed)
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }

        // 3. Check raw main branch version.json to detect repo version even if Actions hasn't built APK yet
        val rawJsonUrls = listOf(
            "$RAW_ROOT_VERSION_JSON_URL?t=$ts" to "GitHub main/version.json",
            "$RAW_SUBDIR_VERSION_JSON_URL?t=$ts" to "GitHub aktualni-verze/version.json"
        )
        for ((url, label) in rawJsonUrls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .header("User-Agent", "Minisklady-Android-Updater")
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = IllegalStateException("HTTP ${response.code} ($label)")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val parsed = parseVersionJson(body, label)
                        if (parsed != null) {
                            best = pickBetterVersion(best, parsed)
                            if (parsed.apkReady && !parsed.apkDownloadUrl.isNullOrBlank()) {
                                bestWithApk = pickBetterVersion(bestWithApk, parsed)
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }

        var winner = best
        // 4. Attach APK ONLY if its version matches winner (never silently install an older/stale APK!)
        if (winner != null) {
            val matchingApk = bestWithApk?.takeIf { versionsMatch(it, winner) }
            if (matchingApk != null) {
                winner = winner.copy(
                    apkDownloadUrl = matchingApk.apkDownloadUrl,
                    apkReady = true,
                    apkVersionName = matchingApk.apkVersionName.ifBlank { matchingApk.versionName },
                    apkSizeBytes = if (matchingApk.apkSizeBytes > 0L) matchingApk.apkSizeBytes else winner.apkSizeBytes,
                    rateLimited = apiRateLimited
                )
            } else if (!winner.apkReady || winner.apkDownloadUrl.isNullOrBlank()) {
                val staleHint = bestWithApk?.let { older ->
                    "Na GitHub Releases je zatím jen starší APK (${older.version}), ale v kódu je ${winner.version}. Zkontrolujte GitHub Actions build."
                } ?: if (apiRateLimited) {
                    "GitHub API dočasně dosáhlo limitu požadavků (HTTP 403/429). Zkuste za chvíli nebo otevřete GitHub Releases."
                } else {
                    "Pro verzi ${winner.version} ještě není sestaveno APK na GitHub Releases. Zkontrolujte GitHub Actions."
                }
                winner = winner.copy(
                    apkReady = false,
                    apkDownloadUrl = null,
                    apkVersionName = bestWithApk?.versionName.orEmpty(),
                    diagnosticSummary = staleHint,
                    rateLimited = apiRateLimited
                )
            }
        }

        if (winner != null) {
            Result.success(winner)
        } else {
            Result.failure(lastError ?: IllegalStateException("Nepodařilo se načíst verzi z GitHubu"))
        }
    }

    private fun probeDirectApkUrl(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "Minisklady-Android-Updater")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) url else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun downloadApkToCache(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val tempFile = File(updatesDir, "Minisklady-update.apk.part")
            val finalFile = File(updatesDir, "Minisklady-update.apk")
            if (tempFile.exists()) tempFile.delete()

            val request = Request.Builder()
                .url(apkUrl)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("User-Agent", "Minisklady-Android-Updater")
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Stažení APK selhalo (HTTP ${response.code})")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Prázdný soubor APK"))
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        var firstChunkChecked = false
                        while (input.read(buffer).also { read = it } != -1) {
                            if (!firstChunkChecked) {
                                firstChunkChecked = true
                                // APK is a ZIP archive and MUST start with 'P', 'K' (0x50, 0x4B)
                                if (read < 2 || buffer[0] != 0x50.toByte() || buffer[1] != 0x4B.toByte()) {
                                    return@withContext Result.failure(
                                        IllegalStateException("Server nevrátil platný APK balíček (možná ještě probíhá build na GitHubu).")
                                    )
                                }
                            }
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(100)
            Result.success(finalFile)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun installDownloadedApk(context: Context, apkFile: File): ApkInstallResult {
        if (!apkFile.exists() || apkFile.length() < 1024L) return ApkInstallResult.FAILED
        if (!canInstallPackages(context)) {
            return ApkInstallResult.NEEDS_PERMISSION
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ApkInstallResult.LAUNCHED
        } catch (_: Throwable) {
            ApkInstallResult.FAILED
        }
    }

    internal fun pickBetterVersion(
        current: GitHubVersionInfo?,
        candidate: GitHubVersionInfo
    ): GitHubVersionInfo {
        if (current == null) return candidate
        if (isNewerVersion(candidate.versionCode, candidate.versionName, current.versionCode, current.versionName)) {
            return if (!candidate.apkReady && current.apkReady && !current.apkDownloadUrl.isNullOrBlank() &&
                compareSemver(candidate.versionName, current.versionName) == 0
            ) {
                candidate.copy(apkReady = true, apkDownloadUrl = current.apkDownloadUrl)
            } else {
                candidate
            }
        }
        if (isNewerVersion(current.versionCode, current.versionName, candidate.versionCode, candidate.versionName)) {
            return current
        }
        // Same version: prefer the one with a ready APK download URL and richer metadata
        val mergedApkReady = current.apkReady || candidate.apkReady
        val mergedApkUrl = current.apkDownloadUrl?.takeIf { it.isNotBlank() }
            ?: candidate.apkDownloadUrl?.takeIf { it.isNotBlank() }
        val mergedCode = maxOf(current.versionCode, candidate.versionCode)
        val mergedNotes = if (current.notes.length >= candidate.notes.length) current.notes else candidate.notes
        val mergedDate = current.releaseDate.ifBlank { candidate.releaseDate }
        return current.copy(
            versionCode = mergedCode,
            releaseDate = mergedDate,
            notes = mergedNotes,
            apkReady = mergedApkReady && !mergedApkUrl.isNullOrBlank(),
            apkDownloadUrl = mergedApkUrl
        )
    }

    fun parseGitHubReleaseJson(jsonText: String, sourceLabel: String = "GitHub Releases"): GitHubVersionInfo? {
        return try {
            val obj = JSONObject(jsonText)
            val tag = obj.optString("tag_name", "").trim()
            val name = obj.optString("name", "").trim()
            val body = obj.optString("body", "").trim()
            val htmlUrl = obj.optString("html_url", "").trim().ifBlank { GITHUB_RELEASES_URL }
            val publishedAt = obj.optString("published_at", "").trim().take(10)

            // Extract semver (e.g. "2.37" from "v2.37" or "Minisklady v2.37 (build 38)")
            val semverRegex = Regex("""v?(\d+\.\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
            val versionName = semverRegex.find(name)?.groupValues?.getOrNull(1)
                ?: semverRegex.find(tag)?.groupValues?.getOrNull(1)
                ?: semverRegex.find(body)?.groupValues?.getOrNull(1)
                ?: ""

            val buildRegex = Regex("""(?:build|versionCode)\s*[:=#]?\s*(\d+)""", RegexOption.IGNORE_CASE)
            val versionCode = buildRegex.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: buildRegex.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: 0

            var apkUrl: String? = null
            var apkSizeBytes = 0L
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "").lowercase()
                    val dlUrl = asset.optString("browser_download_url", "").trim()
                    if (assetName.endsWith(".apk") && dlUrl.startsWith("https://", ignoreCase = true)) {
                        apkUrl = dlUrl
                        apkSizeBytes = asset.optLong("size", 0L)
                        if (assetName.contains("aktualni")) break
                    }
                }
            }

            if (versionName.isBlank() && versionCode <= 0 && apkUrl.isNullOrBlank()) return null

            val cleanVer = if (versionName.isNotBlank()) "v$versionName" else tag.ifBlank { "aktualni" }
            val firstLineNotes = body.lineSequence()
                .map { it.trim().removePrefix("-").removePrefix("*").trim() }
                .firstOrNull { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("http") }
                .orEmpty()
                .take(240)

            GitHubVersionInfo(
                version = cleanVer,
                versionName = versionName,
                versionCode = versionCode,
                releaseDate = publishedAt,
                notes = firstLineNotes,
                downloadPageUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                apkReady = !apkUrl.isNullOrBlank(),
                sourceLabel = sourceLabel,
                apkVersionName = if (!apkUrl.isNullOrBlank()) versionName else "",
                apkSizeBytes = apkSizeBytes
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun parseVersionJson(jsonText: String, sourceLabel: String = "version.json"): GitHubVersionInfo? {
        return try {
            val dto = versionAdapter.fromJson(jsonText) ?: return null
            val versionName = dto.versionName.orEmpty().trim()
            val versionRaw = dto.version.orEmpty().trim()
            val version = versionRaw.ifBlank {
                if (versionName.isNotBlank()) "v$versionName" else ""
            }
            val versionCode = dto.versionCode ?: 0
            if (version.isBlank() && versionCode <= 0) return null
            val apkReady = dto.apkReady ?: false
            val apkFileName = dto.apkFile.orEmpty().trim().ifBlank { "Minisklady-aktualni.apk" }
            val explicitApkUrl = dto.apkUrl.orEmpty().trim()
                .takeIf { it.startsWith("https://", ignoreCase = true) }
            val apkUrl = if (apkReady) {
                explicitApkUrl ?: "${GITHUB_PAGES_BASE_URL}aktualni-verze/$apkFileName"
            } else {
                explicitApkUrl
            }
            GitHubVersionInfo(
                version = version,
                versionName = versionName.ifBlank { version.removePrefix("v").removePrefix("V") },
                versionCode = versionCode,
                releaseDate = dto.releaseDate.orEmpty().trim(),
                notes = dto.notes.orEmpty().trim(),
                downloadPageUrl = GITHUB_RELEASES_URL,
                apkDownloadUrl = apkUrl,
                apkReady = apkReady && !apkUrl.isNullOrBlank(),
                sourceLabel = sourceLabel
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun isNewerVersion(
        remoteCode: Int,
        remoteVersionName: String,
        localCode: Int,
        localVersionName: String
    ): Boolean {
        if (remoteCode > 0 && localCode > 0 && remoteCode != localCode) {
            return remoteCode > localCode
        }
        return compareSemver(remoteVersionName, localVersionName) > 0
    }

    fun compareSemver(a: String, b: String): Int {
        val partsA = a.trim().removePrefix("v").removePrefix("V")
            .split(".")
            .map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val partsB = b.trim().removePrefix("v").removePrefix("V")
            .split(".")
            .map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
