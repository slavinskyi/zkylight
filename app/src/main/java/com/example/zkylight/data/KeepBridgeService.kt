package com.example.zkylight.data

import com.example.zkylight.model.KeepItem
import com.example.zkylight.model.KeepList
import com.example.zkylight.model.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class KeepHealthResult(
    val ok: Boolean,
    val keepConnected: Boolean,
    val email: String = "",
    val listCount: Int = 0,
    val message: String = ""
)

object KeepBridgeService {

    private fun cleanBaseUrl(url: String): String = url.trim().trimEnd('/')

    suspend fun checkHealth(hubUrl: String, hubApiKey: String): KeepHealthResult = withContext(Dispatchers.IO) {
        val base = cleanBaseUrl(hubUrl)
        if (base.isBlank()) {
            return@withContext KeepHealthResult(false, false, message = "Hub URL is empty")
        }
        val resp = request("GET", "$base/api/health", hubApiKey, null)
            ?: return@withContext KeepHealthResult(false, false, message = "Could not reach Keep bridge at $base")
        try {
            val json = JSONObject(resp)
            val connected = json.optBoolean("keep_connected", false)
            val email = json.optString("email", "")
            val count = json.optInt("list_count", 0)
            val err = json.optString("error", "")
            val msg = if (connected) {
                "Connected to Google Keep ($email • $count lists)"
            } else {
                "Hub reachable, Keep not connected: ${err.ifBlank { "check keepbridge/.env" }}"
            }
            KeepHealthResult(ok = true, keepConnected = connected, email = email, listCount = count, message = msg)
        } catch (e: Exception) {
            KeepHealthResult(false, false, message = "Invalid health response: ${e.message}")
        }
    }

    suspend fun fetchLists(hubUrl: String, hubApiKey: String, forceSync: Boolean = false): List<KeepList>? =
        withContext(Dispatchers.IO) {
            val base = cleanBaseUrl(hubUrl)
            if (base.isBlank()) return@withContext null
            val endpoint = if (forceSync) "$base/api/keep/sync" else "$base/api/keep/lists"
            val method = if (forceSync) "POST" else "GET"
            val resp = request(method, endpoint, hubApiKey, if (forceSync) "{}" else null) ?: return@withContext null
            runCatching {
                val arr = JSONObject(resp).optJSONArray("lists") ?: JSONArray()
                (0 until arr.length()).map { parseKeepList(arr.getJSONObject(it)) }
            }.getOrNull()
        }

    suspend fun createList(hubUrl: String, hubApiKey: String, title: String, colorHex: Long): KeepList? =
        withContext(Dispatchers.IO) {
            val base = cleanBaseUrl(hubUrl)
            if (base.isBlank()) return@withContext null
            val body = JSONObject().apply {
                put("title", title)
                put("colorHex", colorHex)
            }
            val resp = request("POST", "$base/api/keep/lists", hubApiKey, body.toString()) ?: return@withContext null
            runCatching { parseKeepList(JSONObject(resp)) }.getOrNull()
        }

    suspend fun updateListPin(hubUrl: String, hubApiKey: String, listId: String, pinned: Boolean): KeepList? =
        withContext(Dispatchers.IO) {
            val base = cleanBaseUrl(hubUrl)
            if (base.isBlank()) return@withContext null
            val body = JSONObject().apply { put("pinnedToDashboard", pinned) }
            val resp = request("PATCH", "$base/api/keep/lists/$listId", hubApiKey, body.toString()) ?: return@withContext null
            runCatching { parseKeepList(JSONObject(resp)) }.getOrNull()
        }

    suspend fun deleteList(hubUrl: String, hubApiKey: String, listId: String): Boolean =
        withContext(Dispatchers.IO) {
            val base = cleanBaseUrl(hubUrl)
            if (base.isBlank()) return@withContext false
            request("DELETE", "$base/api/keep/lists/$listId", hubApiKey, null) != null
        }

    suspend fun addItem(hubUrl: String, hubApiKey: String, listId: String, text: String): KeepList? =
        withContext(Dispatchers.IO) {
            val base = cleanBaseUrl(hubUrl)
            if (base.isBlank()) return@withContext null
            val body = JSONObject().apply { put("text", text) }
            val resp = request("POST", "$base/api/keep/lists/$listId/items", hubApiKey, body.toString()) ?: return@withContext null
            runCatching { parseKeepList(JSONObject(resp)) }.getOrNull()
        }

    suspend fun updateItemChecked(
        hubUrl: String,
        hubApiKey: String,
        listId: String,
        itemId: String,
        checked: Boolean
    ): KeepList? = withContext(Dispatchers.IO) {
        val base = cleanBaseUrl(hubUrl)
        if (base.isBlank()) return@withContext null
        val body = JSONObject().apply { put("checked", checked) }
        val resp = request("PATCH", "$base/api/keep/lists/$listId/items/$itemId", hubApiKey, body.toString())
            ?: return@withContext null
        runCatching { parseKeepList(JSONObject(resp)) }.getOrNull()
    }

    suspend fun deleteItem(hubUrl: String, hubApiKey: String, listId: String, itemId: String): KeepList? =
        withContext(Dispatchers.IO) {
            val base = cleanBaseUrl(hubUrl)
            if (base.isBlank()) return@withContext null
            val resp = request("DELETE", "$base/api/keep/lists/$listId/items/$itemId", hubApiKey, null)
                ?: return@withContext null
            runCatching { parseKeepList(JSONObject(resp)) }.getOrNull()
        }

    private fun parseKeepList(o: JSONObject): KeepList {
        val itemsArr = o.optJSONArray("items") ?: JSONArray()
        val items = (0 until itemsArr.length()).map { idx ->
            val io = itemsArr.getJSONObject(idx)
            KeepItem(
                id = io.getString("id"),
                text = io.optString("text", ""),
                checked = io.optBoolean("checked", false)
            )
        }
        return KeepList(
            id = o.getString("id"),
            title = o.optString("title", "Untitled List"),
            colorHex = o.optLong("colorHex", 0xFFFFF8E1L),
            pinnedToDashboard = o.optBoolean("pinnedToDashboard", false),
            items = items,
            syncStatus = SyncStatus.SYNCED
        )
    }

    private fun request(method: String, urlString: String, hubApiKey: String, jsonBody: String?): String? {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                // HttpURLConnection on Android supports PATCH cleanly on API 31+
                requestMethod = method
                connectTimeout = 7000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                if (hubApiKey.isNotBlank()) {
                    setRequestProperty("X-Hub-Key", hubApiKey.trim())
                }
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
            try {
                if (jsonBody != null) {
                    OutputStreamWriter(conn.outputStream).use { it.write(jsonBody) }
                }
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }
}
