package com.android.catboxclient.history

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.core.util.readText
import androidx.core.util.writeText
import com.android.catboxclient.ServiceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

class HistoryRepository private constructor(context: Context) {

    private val file = AtomicFile(File(context.applicationContext.filesDir, FILE_NAME))
    private val mutex = Mutex()
    private val _entries = MutableStateFlow<List<HistoryEntry>?>(null)
    val entries: StateFlow<List<HistoryEntry>?> = _entries.asStateFlow()

    suspend fun ensureLoaded() = mutex.withLock { loadLocked() }

    suspend fun add(entry: HistoryEntry) = mutex.withLock {
        loadLocked()
        updateLocked { current -> (listOf(entry) + current).take(MAX_ENTRIES) }
    }

    suspend fun delete(id: String) = mutex.withLock {
        loadLocked()
        updateLocked { current -> current.filterNot { it.id == id } }
    }

    suspend fun clear() = mutex.withLock {
        loadLocked()
        updateLocked { emptyList() }
    }

    private suspend fun loadLocked() {
        if (_entries.value != null) return
        _entries.value = withContext(Dispatchers.IO) { readFile() }
    }

    private suspend fun updateLocked(transform: (List<HistoryEntry>) -> List<HistoryEntry>) {
        val updated = transform(_entries.value.orEmpty())
        _entries.value = updated
        withContext(Dispatchers.IO) { writeFile(updated) }
    }

    private fun readFile(): List<HistoryEntry> {
        if (!file.baseFile.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.toEntryOrNull() }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to read upload history", e)
            emptyList()
        } catch (e: JSONException) {
            Log.e(TAG, "Upload history file is corrupted", e)
            emptyList()
        }
    }

    private fun writeFile(entries: List<HistoryEntry>) {
        try {
            val array = JSONArray()
            entries.forEach { array.put(it.toJson()) }
            file.writeText(array.toString()) // AtomicFile：寫入失敗不會損毀原檔
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write upload history", e)
        }
    }

    private fun HistoryEntry.toJson(): JSONObject = JSONObject()
        .put(KEY_ID, id)
        .put(KEY_FILE_NAME, fileName)
        .put(KEY_URL, url)
        .put(KEY_SERVICE, service.name)
        .put(KEY_UPLOADED_AT, uploadedAt)

    private fun JSONObject.toEntryOrNull(): HistoryEntry? {
        val id = optString(KEY_ID)
        val url = optString(KEY_URL)
        val service = ServiceType.entries.firstOrNull { it.name == optString(KEY_SERVICE) }
        if (id.isEmpty() || url.isEmpty() || service == null) return null
        return HistoryEntry(
            id = id,
            fileName = optString(KEY_FILE_NAME),
            url = url,
            service = service,
            uploadedAt = optLong(KEY_UPLOADED_AT)
        )
    }

    companion object {
        private const val TAG = "HistoryRepository"
        private const val FILE_NAME = "upload_history.json"
        private const val MAX_ENTRIES = 500

        private const val KEY_ID = "id"
        private const val KEY_FILE_NAME = "fileName"
        private const val KEY_URL = "url"
        private const val KEY_SERVICE = "service"
        private const val KEY_UPLOADED_AT = "uploadedAt"

        @Volatile
        private var instance: HistoryRepository? = null

        fun getInstance(context: Context): HistoryRepository =
            instance ?: synchronized(this) {
                instance ?: HistoryRepository(context.applicationContext).also { instance = it }
            }
    }
}