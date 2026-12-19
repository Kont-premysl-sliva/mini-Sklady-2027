package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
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
    val apkReady: Boolean
) {
    val preferredUpdateUrl: String
        get() = if (apkReady && !apkDownloadUrl.isNullOrBlank()) apkDownloadUrl else downloadPageUrl
}

/**
 * Centralized GitHub repository & GitHub Pages connection metadata and uncached
 * version checker so the Android app always discovers the newest GitHub release
 * automatically on startup and whenever returning to foreground.
 */
object GitHubVersionChecker {
    const val GITHUB_OWNER = "Kont-premysl-sliva"
    const val GITHUB_REPO = "mini-Sklady-2027"
    const val GITHUB_BRANCH = "main"
    const val GITHUB_REPO_SLUG = "$GITHUB_OWNER/$GITHUB_REPO"
    const val GITHUB_REPO_URL = "https://github.com/$GITHUB_REPO_SLUG"
    const val GITHUB_RELEASES_URL = "$GITHUB_REPO_URL/releases/latest"
    const val GITHUB_RELEASE_APK_URL = "$GITHUB_REPO_URL/releases/latest/download/Minisklady-aktualni.apk"
    const val GITHUB_PAGES_BASE_URL = "https://kont-premysl-sliva.github.io/$GITHUB_REPO/"
    const val GITHUB_DOWNLOAD_PAGE_URL = "${GITHUB_PAGES_BASE_URL}download.html"
    const val GITHUB_APK_URL = "${GITHUB_PAGES_BASE_URL}aktualni-verze/Minisklady-aktualni.apk"

    private const val PAGES_ROOT_VERSION_JSON_URL = "${GITHUB_PAGES_BASE_URL}version.json"
    private const val PAGES_SUBDIR_VERSION_JSON_URL = "${GITHUB_PAGES_BASE_URL}aktualni-verze/version.json"
    private const val RAW_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/$GITHUB_REPO_SLUG/$GITHUB_BRANCH/aktualni-verze/version.json"

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
    private val versionAdapter by lazy { moshi.adapter(GitHubVersionDto::class.java) }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLatestVersion(): Result<GitHubVersionInfo> = withContext(Dispatchers.IO) {
        val ts = System.currentTimeMillis()
        val urls = listOf(
            "$PAGES_ROOT_VERSION_JSON_URL?t=$ts",
            "$PAGES_SUBDIR_VERSION_JSON_URL?t=$ts",
            "$RAW_VERSION_JSON_URL?t=$ts"
        )
        var best: GitHubVersionInfo? = null
        var lastError: Throwable? = null
        for (url in urls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = IllegalStateException("HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        lastError = IllegalStateException("Prázdná odpověď z GitHubu")
                        return@use
                    }
                    val parsed = parseVersionJson(body)
                    if (parsed != null) {
                        best = pickBetterVersion(best, parsed)
                    } else {
                        lastError = IllegalStateException("Neplatný formát version.json")
                    }
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }
        val winner = best
        if (winner != null) {
            Result.success(winner)
        } else {
            Result.failure(lastError ?: IllegalStateException("Nepodařilo se načíst verzi z GitHubu"))
        }
    }

    internal fun pickBetterVersion(
        current: GitHubVersionInfo?,
        candidate: GitHubVersionInfo
    ): GitHubVersionInfo {
        if (current == null) return candidate
        if (isNewerVersion(candidate.versionCode, candidate.versionName, current.versionCode, current.versionName)) {
            return candidate
        }
        if (isNewerVersion(current.versionCode, current.versionName, candidate.versionCode, candidate.versionName)) {
            return current
        }
        return if (!current.apkReady && candidate.apkReady) candidate else current
    }

    fun parseVersionJson(jsonText: String): GitHubVersionInfo? {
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
                null
            }
            GitHubVersionInfo(
                version = version,
                versionName = versionName.ifBlank { version.removePrefix("v").removePrefix("V") },
                versionCode = versionCode,
                releaseDate = dto.releaseDate.orEmpty().trim(),
                notes = dto.notes.orEmpty().trim(),
                downloadPageUrl = GITHUB_DOWNLOAD_PAGE_URL,
                apkDownloadUrl = apkUrl,
                apkReady = apkReady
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
