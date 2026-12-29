package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class GitHubReleaseAssetDto(
    val name: String? = null,
    val size: Long? = null,
    val browser_download_url: String? = null
)

data class GitHubReleaseDto(
    val tag_name: String? = null,
    val name: String? = null,
    val body: String? = null,
    val html_url: String? = null,
    val published_at: String? = null,
    val assets: List<GitHubReleaseAssetDto>? = null
)

data class GitHubVersionDto(
    val version: String? = null,
    val versionName: String? = null,
    val versionCode: Int? = null,
    val releaseDate: String? = null,
    val notes: String? = null,
    val apkReady: Boolean? = null,
    val apkFile: String? = null,
    val apkUrl: String? = null,
    val apkSizeBytes: Long? = null,
    val apkSha256: String? = null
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
    val apkSha256: String = "",
    val fallbackApkDownloadUrls: List<String> = emptyList(),
    val diagnosticSummary: String = "",
    val rateLimited: Boolean = false
) {
    val preferredUpdateUrl: String
        get() = if (apkReady && !apkDownloadUrl.isNullOrBlank()) apkDownloadUrl else downloadPageUrl

    fun allCandidateApkUrls(): List<String> =
        (listOfNotNull(apkDownloadUrl?.takeIf { it.isNotBlank() }) + fallbackApkDownloadUrls)
            .map { it.trim() }
            .filter { it.startsWith("https://", ignoreCase = true) }
            .distinct()
}

enum class UpdateNetworkType {
    WIFI,
    MOBILE,
    OFFLINE
}

enum class ApkInstallResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED
}

/**
 * Centralized GitHub repository, Releases API, & GitHub Pages version checker
 * with Wi-Fi connectivity detection, verified in-app APK downloading,
 * stale-APK protection, and Android package installation.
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
    const val GITHUB_RAW_APK_URL =
        "https://raw.githubusercontent.com/$GITHUB_REPO_SLUG/$GITHUB_BRANCH/aktualni-verze/Minisklady-aktualni.apk"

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

    private const val CACHE_APK_FILENAME = "Minisklady-update.apk"

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
    private val versionAdapter by lazy { moshi.adapter(GitHubVersionDto::class.java) }
    private val releaseAdapter by lazy { moshi.adapter(GitHubReleaseDto::class.java) }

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

    fun getNetworkType(context: Context): UpdateNetworkType {
        return try {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return UpdateNetworkType.OFFLINE
            val network = cm.activeNetwork ?: return UpdateNetworkType.OFFLINE
            val caps = cm.getNetworkCapabilities(network) ?: return UpdateNetworkType.OFFLINE
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            if (!hasInternet) return UpdateNetworkType.OFFLINE
            val isValidated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                    !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
            } else {
                true
            }
            if (!isValidated) return UpdateNetworkType.OFFLINE

            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> UpdateNetworkType.WIFI
                else -> UpdateNetworkType.MOBILE
            }
        } catch (_: Throwable) {
            UpdateNetworkType.OFFLINE
        }
    }

    fun isWifiConnected(context: Context): Boolean = getNetworkType(context) == UpdateNetworkType.WIFI

    fun registerWifiAvailableCallback(
        context: Context,
        onWifiConnected: () -> Unit
    ): ConnectivityManager.NetworkCallback? {
        return try {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    onWifiConnected()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    ) {
                        onWifiConnected()
                    }
                }
            }
            cm.registerNetworkCallback(request, callback)
            callback
        } catch (_: Throwable) {
            null
        }
    }

    fun unregisterNetworkCallback(
        context: Context,
        callback: ConnectivityManager.NetworkCallback?
    ) {
        if (callback == null) return
        try {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
            cm.unregisterNetworkCallback(callback)
        } catch (_: Throwable) {
        }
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
        val releaseApiUrls = mutableListOf(
            GITHUB_API_LATEST_RELEASE_URL to "GitHub Releases (latest)"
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

        // Legacy fallback tag only if no release APK was found yet and API wasn't rate-limited
        if (bestWithApk == null && !apiRateLimited) {
            try {
                val request = Request.Builder()
                    .url(GITHUB_API_AKTUALNI_RELEASE_URL)
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Minisklady-Android-Updater")
                    .header("Cache-Control", "no-cache")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        if (body.isNotBlank()) {
                            val parsed = parseGitHubReleaseJson(body, "GitHub Releases (aktualni-verze)")
                            if (parsed != null) {
                                best = pickBetterVersion(best, parsed)
                                if (parsed.apkReady && !parsed.apkDownloadUrl.isNullOrBlank()) {
                                    bestWithApk = pickBetterVersion(bestWithApk, parsed)
                                }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }

        // 3. Check raw main branch version.json to detect repo version even if Pages CDN hasn't refreshed yet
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
                val mergedFallbacks = (winner.fallbackApkDownloadUrls + matchingApk.fallbackApkDownloadUrls)
                    .distinct()
                    .filter { it != matchingApk.apkDownloadUrl }
                winner = winner.copy(
                    apkDownloadUrl = matchingApk.apkDownloadUrl,
                    apkReady = true,
                    apkVersionName = matchingApk.apkVersionName.ifBlank { matchingApk.versionName },
                    apkSizeBytes = if (matchingApk.apkSizeBytes > 0L) matchingApk.apkSizeBytes else winner.apkSizeBytes,
                    apkSha256 = matchingApk.apkSha256.ifBlank { winner.apkSha256 },
                    fallbackApkDownloadUrls = mergedFallbacks,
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

    fun getCachedApkIfValid(
        context: Context,
        expectedVersionCode: Int,
        expectedSha256: String = ""
    ): File? {
        val updatesDir = File(context.cacheDir, "updates")
        val cachedFile = File(updatesDir, CACHE_APK_FILENAME)
        if (!cachedFile.exists() || cachedFile.length() < 1024L) return null
        return if (verifyDownloadedApk(context, cachedFile, expectedVersionCode, expectedSha256)) {
            cachedFile
        } else {
            null
        }
    }

    suspend fun downloadApkToCache(
        context: Context,
        apkUrl: String,
        expectedVersionCode: Int = 0,
        expectedSha256: String = "",
        fallbackUrls: List<String> = emptyList(),
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        getCachedApkIfValid(context, expectedVersionCode, expectedSha256)?.let { existing ->
            onProgress(100)
            return@withContext Result.success(existing)
        }

        val candidateUrls = (listOf(apkUrl) + fallbackUrls)
            .map { it.trim() }
            .filter { it.startsWith("https://", ignoreCase = true) }
            .distinct()

        var lastFailure: Throwable? = null
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val tempFile = File(updatesDir, "$CACHE_APK_FILENAME.part")
        val finalFile = File(updatesDir, CACHE_APK_FILENAME)

        for (candidateUrl in candidateUrls) {
            try {
                if (tempFile.exists()) tempFile.delete()
                onProgress(0)

                val request = Request.Builder()
                    .url(candidateUrl)
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .header("User-Agent", "Minisklady-Android-Updater")
                    .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                    .build()

                var downloadError: Throwable? = null
                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        downloadError = IllegalStateException("Stažení APK selhalo (HTTP ${response.code})")
                        return@use
                    }
                    val body = response.body
                    if (body == null) {
                        downloadError = IllegalStateException("Prázdný soubor APK")
                        return@use
                    }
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
                                        downloadError = IllegalStateException(
                                            "Server nevrátil platný APK balíček (možná ještě probíhá build na GitHubu)."
                                        )
                                        return@use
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

                if (downloadError != null) {
                    lastFailure = downloadError
                    tempFile.delete()
                    continue
                }

                if (!verifyDownloadedApk(context, tempFile, expectedVersionCode, expectedSha256)) {
                    lastFailure = IllegalStateException(
                        "Stažený balíček APK neodpovídá očekávané verzi nebo kontrolnímu součtu (možná ještě dobíhá GitHub build)."
                    )
                    tempFile.delete()
                    continue
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(100)
                return@withContext Result.success(finalFile)
            } catch (e: Throwable) {
                lastFailure = e
                tempFile.delete()
            }
        }

        Result.failure(lastFailure ?: IllegalStateException("Stažení APK selhalo."))
    }

    internal fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        expectedVersionCode: Int = 0,
        expectedSha256: String = ""
    ): Boolean {
        if (!apkFile.exists() || apkFile.length() < 1024L) return false

        val cleanExpectedSha = expectedSha256.trim().lowercase()
        if (cleanExpectedSha.isNotBlank()) {
            val actualSha = computeSha256(apkFile).lowercase()
            if (actualSha != cleanExpectedSha) return false
        }

        return try {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            } ?: return false

            if (pkgInfo.packageName != context.packageName) return false

            val archiveVersionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
            if (archiveVersionCode <= BuildConfig.VERSION_CODE.toLong()) return false
            if (expectedVersionCode > 0 && archiveVersionCode < expectedVersionCode.toLong()) return false

            true
        } catch (_: Throwable) {
            false
        }
    }

    internal fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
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
                candidate.copy(
                    apkReady = true,
                    apkDownloadUrl = current.apkDownloadUrl,
                    apkVersionName = current.apkVersionName.ifBlank { candidate.versionName },
                    apkSizeBytes = if (candidate.apkSizeBytes > 0L) candidate.apkSizeBytes else current.apkSizeBytes,
                    apkSha256 = candidate.apkSha256.ifBlank { current.apkSha256 },
                    fallbackApkDownloadUrls = (candidate.fallbackApkDownloadUrls + current.fallbackApkDownloadUrls)
                        .distinct()
                        .filter { it != current.apkDownloadUrl }
                )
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
        val mergedSize = maxOf(current.apkSizeBytes, candidate.apkSizeBytes)
        val mergedSha = current.apkSha256.ifBlank { candidate.apkSha256 }
        val mergedApkVer = current.apkVersionName.ifBlank { candidate.apkVersionName }
        val mergedFallbacks = (current.fallbackApkDownloadUrls + candidate.fallbackApkDownloadUrls)
            .distinct()
            .filter { it != mergedApkUrl }
        return current.copy(
            versionCode = mergedCode,
            releaseDate = mergedDate,
            notes = mergedNotes,
            apkReady = mergedApkReady && !mergedApkUrl.isNullOrBlank(),
            apkDownloadUrl = mergedApkUrl,
            apkVersionName = mergedApkVer,
            apkSizeBytes = mergedSize,
            apkSha256 = mergedSha,
            fallbackApkDownloadUrls = mergedFallbacks
        )
    }

    fun parseGitHubReleaseJson(jsonText: String, sourceLabel: String = "GitHub Releases"): GitHubVersionInfo? {
        return try {
            val dto = releaseAdapter.fromJson(jsonText) ?: return null
            val tag = dto.tag_name.orEmpty().trim()
            val name = dto.name.orEmpty().trim()
            val body = dto.body.orEmpty().trim()
            val htmlUrl = dto.html_url.orEmpty().trim().ifBlank { GITHUB_RELEASES_URL }
            val publishedAt = dto.published_at.orEmpty().trim().take(10)

            // Extract semver (e.g. "2.51" from "v2.51" or "Minisklady v2.51 (build 52)")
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
            val allAssetApkUrls = mutableListOf<String>()
            val assets = dto.assets.orEmpty()
            for (asset in assets) {
                val assetName = asset.name.orEmpty().lowercase()
                val dlUrl = asset.browser_download_url.orEmpty().trim()
                if (assetName.endsWith(".apk") && dlUrl.startsWith("https://", ignoreCase = true)) {
                    allAssetApkUrls.add(dlUrl)
                    if (apkUrl == null || assetName.contains("aktualni")) {
                        apkUrl = dlUrl
                        apkSizeBytes = (asset.size ?: 0L).coerceAtLeast(0L)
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

            val fallbacks = (allAssetApkUrls + listOf(GITHUB_APK_URL, GITHUB_RAW_APK_URL))
                .distinct()
                .filter { it != apkUrl }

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
                apkSizeBytes = apkSizeBytes,
                fallbackApkDownloadUrls = fallbacks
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
            val cleanVersionName = versionName.ifBlank { version.removePrefix("v").removePrefix("V") }
            val isReady = apkReady && !apkUrl.isNullOrBlank()
            val fallbacks = if (isReady) {
                listOf(
                    GITHUB_RELEASE_APK_URL,
                    "${GITHUB_PAGES_BASE_URL}aktualni-verze/$apkFileName",
                    "https://raw.githubusercontent.com/$GITHUB_REPO_SLUG/$GITHUB_BRANCH/aktualni-verze/$apkFileName"
                ).distinct().filter { it != apkUrl }
            } else {
                emptyList()
            }
            GitHubVersionInfo(
                version = version,
                versionName = cleanVersionName,
                versionCode = versionCode,
                releaseDate = dto.releaseDate.orEmpty().trim(),
                notes = dto.notes.orEmpty().trim(),
                downloadPageUrl = GITHUB_RELEASES_URL,
                apkDownloadUrl = apkUrl,
                apkReady = isReady,
                sourceLabel = sourceLabel,
                apkVersionName = if (isReady) cleanVersionName else "",
                apkSizeBytes = (dto.apkSizeBytes ?: 0L).coerceAtLeast(0L),
                apkSha256 = dto.apkSha256.orEmpty().trim(),
                fallbackApkDownloadUrls = fallbacks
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
