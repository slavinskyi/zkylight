package com.example.zkylight.data

import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.MediaSource
import com.example.zkylight.model.MediaUpdateItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

data class MediaUpdatesResult(
    val embyItems: List<MediaUpdateItem>,
    val bookOrbitItems: List<MediaUpdateItem>,
    val summary: String
)

object MediaUpdatesService {

    private val shortDateFmt = DateTimeFormatter.ofPattern("MMM d")

    suspend fun fetchAllLatest(settings: AppSettings): MediaUpdatesResult = coroutineScope {
        val embyDeferred = async(Dispatchers.IO) {
            fetchLatestEmby(settings.embyUrl, settings.embyApiKey, limit = 12)
        }
        val bookDeferred = async(Dispatchers.IO) {
            fetchLatestBookOrbit(settings.bookOrbitUrl, settings.bookOrbitApiKey, limit = 12)
        }
        val (embyItems, embyNote) = embyDeferred.await()
        val (bookItems, bookNote) = bookDeferred.await()
        MediaUpdatesResult(
            embyItems = embyItems,
            bookOrbitItems = bookItems,
            summary = "Emby: $embyNote • BookOrbit: $bookNote"
        )
    }

    /**
     * Fetches recently added Movies & Series from Emby LAN server.
     */
    private fun fetchLatestEmby(embyUrl: String, apiKey: String, limit: Int): Pair<List<MediaUpdateItem>, String> {
        val base = embyUrl.trim().trimEnd('/')
        val key = apiKey.trim()
        if (base.isBlank() || key.isBlank()) return emptyList<MediaUpdateItem>() to "Not configured"

        val headers = mapOf("X-Emby-Token" to key)

        // Attempt 1: Official Emby /Users/{userId}/Items/Latest endpoint
        for (prefix in listOf("/emby", "")) {
            val usersRaw = httpGet("$base$prefix/Users?api_key=$key", headers) ?: continue
            val userId = runCatching {
                val arr = JSONArray(usersRaw)
                if (arr.length() > 0) arr.getJSONObject(0).optString("Id") else ""
            }.getOrDefault("")

            if (userId.isNotBlank()) {
                val latestUrl = "$base$prefix/Users/$userId/Items/Latest" +
                    "?IncludeItemTypes=Movie,Series&Limit=$limit&Fields=ProductionYear,DateCreated,Overview&api_key=$key"
                val latestRaw = httpGet(latestUrl, headers)
                if (latestRaw != null) {
                    val parsed = parseEmbyItems(latestRaw, base, prefix, key)
                    if (parsed.isNotEmpty()) {
                        return parsed to "${parsed.size} latest"
                    }
                }
            }
        }

        // Attempt 2: Direct /Items query sorted by DateCreated
        val query = "SortBy=DateCreated&SortOrder=Descending&IncludeItemTypes=Movie,Series" +
            "&Recursive=true&Limit=$limit&Fields=ProductionYear,DateCreated,Overview&api_key=$key"
        for (prefix in listOf("/emby", "")) {
            val raw = httpGet("$base$prefix/Items?$query", headers) ?: continue
            val parsed = parseEmbyItems(raw, base, prefix, key)
            return parsed to "${parsed.size} latest"
        }

        return emptyList<MediaUpdateItem>() to "Unreachable ($base)"
    }

    private fun parseEmbyItems(raw: String, base: String, prefix: String, apiKey: String): List<MediaUpdateItem> {
        return runCatching {
            val trimmed = raw.trimStart()
            val itemsArr = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONObject(trimmed).optJSONArray("Items") ?: JSONArray()
            }
            val list = mutableListOf<MediaUpdateItem>()
            for (i in 0 until itemsArr.length()) {
                val o = itemsArr.getJSONObject(i)
                val id = o.optString("Id")
                val name = o.optString("Name", "Untitled")
                val type = o.optString("Type", "Movie")
                val year = o.optInt("ProductionYear", 0)
                val created = formatIsoDateShort(o.optString("DateCreated"))
                val hasPrimary = o.optJSONObject("ImageTags")?.has("Primary") == true
                val poster = if (id.isNotBlank() && hasPrimary) {
                    "$base$prefix/Items/$id/Images/Primary?maxWidth=360&quality=85&api_key=$apiKey"
                } else null

                list += MediaUpdateItem(
                    id = "emby_$id",
                    source = MediaSource.EMBY,
                    title = name,
                    subtitle = buildString {
                        if (year > 0) append(year)
                        if (created.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("Added $created")
                        }
                    },
                    badge = if (type.equals("Series", ignoreCase = true)) "TV Series" else "Movie",
                    posterUrl = poster,
                    addedDateLabel = created
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches recently added books from BookOrbit using its real NestJS endpoint:
     * POST /api/v1/books/query (with optional libraryId lookup from GET /api/v1/libraries).
     */
    private fun fetchLatestBookOrbit(bookOrbitUrl: String, apiKey: String, limit: Int): Pair<List<MediaUpdateItem>, String> {
        val base = bookOrbitUrl.trim().trimEnd('/')
        val key = apiKey.trim()
        if (base.isBlank() || key.isBlank()) return emptyList<MediaUpdateItem>() to "Not configured"

        val headers = mapOf(
            "Authorization" to "Bearer $key",
            "X-Api-Key" to key
        )

        // Optional: discover first libraryId if BookOrbit scopes queries per library
        val firstLibraryId = discoverFirstLibraryId(base, headers)

        val postBodies = buildList {
            // 1. Standard BookOrbit query sorted by dateAdded desc
            add(JSONObject().apply {
                if (firstLibraryId != null) put("libraryId", firstLibraryId)
                put("sort", JSONArray().apply {
                    put(JSONObject().apply {
                        put("field", "dateAdded")
                        put("direction", "desc")
                    })
                })
                put("page", 1)
                put("pageSize", limit)
            }.toString())

            // 2. Without libraryId (global query across all libraries)
            add(JSONObject().apply {
                put("sort", JSONArray().apply {
                    put(JSONObject().apply {
                        put("field", "dateAdded")
                        put("direction", "desc")
                    })
                })
                put("page", 1)
                put("pageSize", limit)
            }.toString())

            // 3. Minimal pagination payload (in case sort field name differs)
            add(JSONObject().apply {
                if (firstLibraryId != null) put("libraryId", firstLibraryId)
                put("page", 1)
                put("pageSize", limit)
            }.toString())

            // 4. Empty JSON object
            add("{}")
        }

        var raw: String? = null
        var lastCode = 0
        for (body in postBodies) {
            val (code, resp) = httpPostWithCode("$base/api/v1/books/query", headers, body)
            lastCode = code
            if (resp != null && (resp.trimStart().startsWith("[") || resp.trimStart().startsWith("{"))) {
                val arr = runCatching { extractBookArray(resp) }.getOrNull()
                if (arr != null && arr.length() > 0) {
                    raw = resp
                    break
                } else if (raw == null) {
                    raw = resp
                }
            }
        }

        // Fallback: GET endpoints if POST /api/v1/books/query wasn't used
        if (raw == null) {
            for (path in listOf("/api/v1/books?limit=$limit", "/api/v1/books", "/api/v1/library/books")) {
                val resp = httpGet("$base$path", headers)
                if (resp != null) {
                    raw = resp
                    break
                }
            }
        }

        if (raw == null) {
            val authMe = httpGet("$base/api/v1/auth/me", headers)
            return if (authMe != null) {
                emptyList<MediaUpdateItem>() to "Auth OK (/books/query HTTP $lastCode)"
            } else {
                emptyList<MediaUpdateItem>() to "Unreachable ($base)"
            }
        }

        return try {
            val arr = extractBookArray(raw)
            val list = mutableListOf<MediaUpdateItem>()
            for (i in 0 until arr.length().coerceAtMost(limit)) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("bookId")
                    .ifBlank { o.optString("id") }
                    .ifBlank { o.optString("uuid", i.toString()) }
                val meta = o.optJSONObject("metadata")
                val title = o.optString("title")
                    .ifBlank { meta?.optString("title").orEmpty() }
                    .ifBlank { o.optString("name", "Untitled Book") }
                val author = extractAuthor(o).ifBlank { meta?.let(::extractAuthor).orEmpty() }
                val added = formatIsoDateShort(
                    o.optString("dateAdded")
                        .ifBlank { o.optString("createdAt") }
                        .ifBlank { o.optString("created_at") }
                        .ifBlank { o.optString("addedAt") }
                        .ifBlank { o.optString("added_at") }
                        .ifBlank { o.optString("updatedAt") }
                )
                val coverRaw = o.optString("coverUrl")
                    .ifBlank { o.optString("cover_url") }
                    .ifBlank { o.optString("coverPath") }
                    .ifBlank { o.optString("cover") }
                    .ifBlank { o.optString("thumbnailUrl") }
                    .ifBlank { o.optString("thumbnail") }

                val coverUrl = when {
                    coverRaw.startsWith("http://") || coverRaw.startsWith("https://") -> coverRaw
                    coverRaw.startsWith("/") -> "$base$coverRaw"
                    coverRaw.isNotBlank() && coverRaw != "null" -> "$base/$coverRaw"
                    id.isNotBlank() -> "$base/api/v1/books/$id/cover"
                    else -> null
                }

                val formatBadge = o.optString("primaryFormat")
                    .ifBlank { o.optString("format") }
                    .ifBlank { o.optString("fileType") }
                    .ifBlank { o.optString("file_type") }
                    .ifBlank {
                        o.optJSONArray("formats")?.optString(0).orEmpty()
                    }
                    .ifBlank { "Book" }
                    .uppercase()

                list += MediaUpdateItem(
                    id = "book_$id",
                    source = MediaSource.BOOKORBIT,
                    title = title,
                    subtitle = buildString {
                        if (author.isNotBlank()) append(author)
                        if (added.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(added)
                        }
                    },
                    badge = formatBadge,
                    posterUrl = coverUrl,
                    addedDateLabel = added
                )
            }
            list to "${list.size} latest"
        } catch (_: Exception) {
            emptyList<MediaUpdateItem>() to "Parse error"
        }
    }

    private fun discoverFirstLibraryId(base: String, headers: Map<String, String>): Any? {
        val raw = httpGet("$base/api/v1/libraries", headers) ?: return null
        return runCatching {
            val arr = extractBookArray(raw)
            if (arr.length() > 0) {
                val first = arr.getJSONObject(0)
                first.opt("id") ?: first.opt("libraryId")
            } else null
        }.getOrNull()
    }

    private fun extractBookArray(raw: String): JSONArray {
        val trimmed = raw.trimStart()
        if (trimmed.startsWith("[")) return JSONArray(trimmed)
        val obj = JSONObject(trimmed)
        val keys = listOf("items", "books", "data", "results", "records", "content", "libraries", "rows")
        for (k in keys) {
            obj.optJSONArray(k)?.let { return it }
            obj.optJSONObject(k)?.let { nested ->
                for (nk in keys) {
                    nested.optJSONArray(nk)?.let { return it }
                }
            }
        }
        return JSONArray()
    }

    private fun extractAuthor(o: JSONObject): String {
        val direct = o.optString("author").takeIf { it.isNotBlank() && it != "null" }
            ?: o.optString("authorName").takeIf { it.isNotBlank() && it != "null" }
            ?: o.optString("author_name").takeIf { it.isNotBlank() && it != "null" }
        if (direct != null) return direct
        val authorsArr = o.optJSONArray("authors") ?: return ""
        return (0 until authorsArr.length()).mapNotNull { idx ->
            when (val elem = authorsArr.opt(idx)) {
                is String -> elem.takeIf { it.isNotBlank() }
                is JSONObject -> elem.optString("name").ifBlank { elem.optString("fullName") }.takeIf { it.isNotBlank() }
                else -> null
            }
        }.take(2).joinToString(", ")
    }

    private fun formatIsoDateShort(raw: String): String {
        if (raw.length < 10) return ""
        return runCatching {
            OffsetDateTime.parse(raw).toLocalDate().format(shortDateFmt)
        }.recoverCatching {
            LocalDate.parse(raw.substring(0, 10)).format(shortDateFmt)
        }.getOrDefault("")
    }

    private fun httpGet(urlString: String, headers: Map<String, String>): String? {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 8000
                setRequestProperty("Accept", "application/json")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun httpPostWithCode(urlString: String, headers: Map<String, String>, jsonBody: String): Pair<Int, String?> {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 5000
                readTimeout = 8000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                OutputStreamWriter(conn.outputStream).use { it.write(jsonBody) }
                val code = conn.responseCode
                if (code !in 200..299) return code to null
                code to conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            0 to null
        }
    }
}
