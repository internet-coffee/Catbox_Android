package com.android.catboxclient.update

import android.util.Log
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data class Available(val version: String) : UpdateResult

    data object Failed : UpdateResult
}

/** 向 GitHub 查詢最新的正式版 Release，和目前安裝的版本比較。 */
object UpdateChecker {
    const val RELEASES_PAGE_URL =
        "https://github.com/internet-coffee/Catbox_Android/releases/latest"

    private const val TAG = "UpdateChecker"
    private const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/internet-coffee/Catbox_Android/releases/latest"
    private const val CONNECT_TIMEOUT_MILLIS = 10_000
    private const val READ_TIMEOUT_MILLIS = 10_000
    private const val USER_AGENT = "CatboxUploader/1.0 (Android)" // GitHub API 要求一定要有 User-Agent

    // 取開頭的數字版本，例如 "v1.0.6"、"1.0.6-beta" 都會得到 1.0.6
    private val versionPattern = Regex("""^[vV]?(\d+(?:\.\d+)*)""")

    /** 會進行網路連線，必須在背景執行緒呼叫。 */
    fun check(currentVersionName: String?): UpdateResult {
        val current = currentVersionName?.let(::parseVersion) ?: return UpdateResult.Failed
        val latestTag = fetchLatestTag() ?: return UpdateResult.Failed
        val latest = parseVersion(latestTag) ?: return UpdateResult.Failed

        return if (compareVersions(latest, current) > 0) {
            UpdateResult.Available(latestTag)
        } else {
            UpdateResult.UpToDate
        }
    }

    private fun fetchLatestTag(): String? {
        val connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = READ_TIMEOUT_MILLIS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "Unexpected response code: ${connection.responseCode}")
                return null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).optString("tag_name").takeIf { it.isNotEmpty() }
        } catch (e: IOException) {
            Log.w(TAG, "Failed to reach the release server", e)
            null
        } catch (e: JSONException) {
            Log.w(TAG, "Release response is not valid JSON", e)
            null
        } finally {
            connection.disconnect()
        }
    }

    /** "v1.0.6" → [1, 0, 6]；格式看不懂時回傳 null。 */
    internal fun parseVersion(raw: String): List<Int>? =
        versionPattern.find(raw.trim())
            ?.groupValues?.get(1)
            ?.split('.')
            ?.map { it.toIntOrNull() ?: return null }

    /** 逐段比較數字（1.0.10 比 1.0.9 新），缺少的段落視為 0（1.0 等於 1.0.0）。 */
    internal fun compareVersions(a: List<Int>, b: List<Int>): Int {
        for (index in 0 until maxOf(a.size, b.size)) {
            val difference = a.getOrElse(index) { 0 } - b.getOrElse(index) { 0 }
            if (difference != 0) return difference
        }
        return 0
    }
}