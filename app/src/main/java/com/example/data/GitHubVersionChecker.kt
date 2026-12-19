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
    val apkReady: Boolean? = null
)

data class GitHubVersionInfo(
    val version: String,
    val versionName: String,
    val versionCode: Int,
    val releaseDate: String,
    val notes: String,
    val downloadPageUrl: String,
    val apkReady: Boolean
)

/**
 * Fetches latest published release metadata from GitHub Pages / GitHub main branch
 * without caching so the app always detects the newest version on startup.
 */
object GitHubVersionChecker {
    const val GITHUB_PAGES_BASE_URL = "https://kont-premysl-sliva.github.io/mini-Sklady-2027/"
    const val GITHUB_DOWNLOAD_PAGE_URL = "${GITHUB_PAGES_BASE_URL}aktualni-verze/download.html"
    private const val PAGES_VERSION_JSON_URL = "${GITHUB_PAGES_BASE_URL}aktualni-verze/version.json"
    private const val RAW_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/Kont-premysl-sliva/mini-Sklady-2027/main/aktualni-verze/version.json"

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
            "$PAGES_VERSION_JSON_URL?t=$ts",
            "$RAW_VERSION_JSON_URL?t=$ts"
        )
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
                        return@withContext Result.success(parsed)
                    } else {
                        lastError = IllegalStateException("Neplatný formát version.json")
                    }
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Nepodařilo se načíst verzi z GitHubu"))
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
            GitHubVersionInfo(
                version = version,
                versionName = versionName.ifBlank { version.removePrefix("v").removePrefix("V") },
                versionCode = versionCode,
                releaseDate = dto.releaseDate.orEmpty().trim(),
                notes = dto.notes.orEmpty().trim(),
                downloadPageUrl = GITHUB_DOWNLOAD_PAGE_URL,
                apkReady = dto.apkReady ?: false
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
