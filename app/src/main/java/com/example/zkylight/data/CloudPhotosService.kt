package com.example.zkylight.data

import com.example.zkylight.model.ExternalPhotoAlbumLink
import com.example.zkylight.model.PhotoAlbum
import com.example.zkylight.model.PhotoMemory
import com.example.zkylight.model.PhotoSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

data class CloudPhotoSyncResult(
    val ok: Boolean,
    val albums: List<PhotoAlbum> = emptyList(),
    val photos: List<PhotoMemory> = emptyList(),
    val message: String = ""
)

/**
 * Fetches photos from public/shared albums on Google Photos and Amazon Photos
 * without requiring Google Play Services or deprecated OAuth library scopes.
 */
object CloudPhotosService {

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 12; Tablet) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private const val MAX_PHOTOS_PER_ALBUM = 200

    private val GOOGLE_STRUCTURED_REGEX = Regex(
        """\"(https://lh3\.googleusercontent\.com/pw/[A-Za-z0-9_\-]+)\",\s*(\d{2,5}),\s*(\d{2,5})"""
    )
    private val GOOGLE_BROAD_REGEX = Regex(
        """https://lh3\.googleusercontent\.com/pw/[A-Za-z0-9_\-]+"""
    )
    private val EPOCH_MS_REGEX = Regex("""\b(1[0-9]{12})\b""")
    private val OG_TITLE_REGEX = Regex(
        """<meta\s+property=["']og:title["']\s+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val HTML_TITLE_REGEX = Regex("""<title>([^<]+)</title>""", RegexOption.IGNORE_CASE)

    suspend fun syncGoogleAlbums(
        albumLinks: List<ExternalPhotoAlbumLink>
    ): CloudPhotoSyncResult = withContext(Dispatchers.IO) {
        val activeLinks = albumLinks.filter { it.enabled && it.url.isNotBlank() }
        if (activeLinks.isEmpty()) {
            return@withContext CloudPhotoSyncResult(
                ok = false,
                message = "Add at least one Google Photos shared album link in Settings → Photo Sources"
            )
        }

        val albums = mutableListOf<PhotoAlbum>()
        val photos = mutableListOf<PhotoMemory>()
        val seenUrls = mutableSetOf<String>()
        val errors = mutableListOf<String>()

        activeLinks.forEach { link ->
            val res = fetchSingleGoogleAlbum(link)
            if (res.ok) {
                albums += res.albums
                res.photos.forEach { p ->
                    val key = p.remoteUrl ?: p.id
                    if (seenUrls.add(key)) photos += p
                }
            } else {
                errors += "${link.name.ifBlank { "Google Album" }}: ${res.message}"
            }
        }

        if (photos.isEmpty()) {
            CloudPhotoSyncResult(
                ok = false,
                albums = albums,
                message = errors.firstOrNull() ?: "No photos found in Google Photos shared album(s)"
            )
        } else {
            val summary = buildString {
                append("Google Photos: ${photos.size} photos across ${albums.size} album(s)")
                if (errors.isNotEmpty()) append(" (${errors.size} link issue)")
            }
            CloudPhotoSyncResult(
                ok = true,
                albums = albums,
                photos = photos,
                message = summary
            )
        }
    }

    suspend fun syncAmazonAlbums(
        albumLinks: List<ExternalPhotoAlbumLink>,
        includeVideos: Boolean = true
    ): CloudPhotoSyncResult = withContext(Dispatchers.IO) {
        val activeLinks = albumLinks.filter { it.enabled && it.url.isNotBlank() }
        if (activeLinks.isEmpty()) {
            return@withContext CloudPhotoSyncResult(
                ok = false,
                message = "Add at least one Amazon Photos shared album link in Settings → Photo Sources"
            )
        }

        val albums = mutableListOf<PhotoAlbum>()
        val photos = mutableListOf<PhotoMemory>()
        val seenUrls = mutableSetOf<String>()
        val errors = mutableListOf<String>()

        activeLinks.forEach { link ->
            val res = fetchSingleAmazonAlbum(link, includeVideos)
            if (res.ok) {
                albums += res.albums
                res.photos.forEach { p ->
                    val key = p.remoteUrl ?: p.id
                    if (seenUrls.add(key)) photos += p
                }
            } else {
                errors += "${link.name.ifBlank { "Amazon Album" }}: ${res.message}"
            }
        }

        if (photos.isEmpty()) {
            CloudPhotoSyncResult(
                ok = false,
                albums = albums,
                message = errors.firstOrNull() ?: "No photos found in Amazon Photos shared album(s)"
            )
        } else {
            val summary = buildString {
                append("Amazon Photos: ${photos.size} photos across ${albums.size} album(s)")
                if (errors.isNotEmpty()) append(" (${errors.size} link issue)")
            }
            CloudPhotoSyncResult(
                ok = true,
                albums = albums,
                photos = photos,
                message = summary
            )
        }
    }

    suspend fun testSingleAlbumLink(
        source: PhotoSourceType,
        name: String,
        url: String
    ): CloudPhotoSyncResult = withContext(Dispatchers.IO) {
        val link = ExternalPhotoAlbumLink(
            id = "test_${System.currentTimeMillis()}",
            name = name.trim(),
            url = url.trim(),
            enabled = true
        )
        when (source) {
            PhotoSourceType.GOOGLE_PHOTOS -> fetchSingleGoogleAlbum(link)
            PhotoSourceType.AMAZON_PHOTOS -> fetchSingleAmazonAlbum(link, includeVideos = true)
            PhotoSourceType.IMMICH -> CloudPhotoSyncResult(ok = false, message = "Use Test & Sync Immich")
        }
    }

    // -------------------------------------------------------------------------
    // Google Photos Shared Album Parser (photos.app.goo.gl / photos.google.com/share)
    // -------------------------------------------------------------------------

    private fun fetchSingleGoogleAlbum(link: ExternalPhotoAlbumLink): CloudPhotoSyncResult {
        val normalizedUrl = normalizeUrl(link.url)
        if (!normalizedUrl.contains("photos.app.goo.gl", ignoreCase = true) &&
            !normalizedUrl.contains("photos.google.com/share", ignoreCase = true)
        ) {
            return CloudPhotoSyncResult(
                ok = false,
                message = "Paste a Google Photos shared album link (https://photos.app.goo.gl/... or photos.google.com/share/...)"
            )
        }

        val html = httpGetFollowingRedirects(normalizedUrl)
            ?: return CloudPhotoSyncResult(
                ok = false,
                message = "Could not load Google Photos link — make sure 'Link sharing' is turned ON for the album"
            )

        val detectedTitle = extractGoogleAlbumTitle(html)
        val albumTitle = link.name.trim().ifBlank { detectedTitle.ifBlank { "Google Photos Album" } }
        val albumId = "gphotos_${link.id}"
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()

        val collected = mutableListOf<PhotoMemory>()
        val seenBaseUrls = mutableSetOf<String>()

        // Primary extraction: structured AF_initDataCallback entries with exact dimensions & timestamp
        val structuredMatches = GOOGLE_STRUCTURED_REGEX.findAll(html).toList()
        for ((index, match) in structuredMatches.withIndex()) {
            if (collected.size >= MAX_PHOTOS_PER_ALBUM) break
            val baseUrl = match.groupValues[1]
            val width = match.groupValues[2].toIntOrNull() ?: 0
            val height = match.groupValues[3].toIntOrNull() ?: 0
            // Ignore tiny profile avatars / UI icons
            if (width < 200 || height < 200) continue
            if (!seenBaseUrls.add(baseUrl)) continue

            // Look slightly ahead for the photo's epoch-ms timestamp in the AF_initDataCallback tuple
            val tailStart = match.range.last + 1
            val tailEnd = (tailStart + 180).coerceAtMost(html.length)
            val snippet = html.substring(tailStart, tailEnd)
            val epochMs = EPOCH_MS_REGEX.find(snippet)?.groupValues?.getOrNull(1)?.toLongOrNull()
            val dateTaken = if (epochMs != null && epochMs in 946684800000L..2524608000000L) {
                runCatching { Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate() }.getOrDefault(today)
            } else {
                today
            }
            val yearsAgo = computeYearsAgo(dateTaken, today)
            val sizedUrl = "$baseUrl=w1600-h1200"

            collected += PhotoMemory(
                id = "gp_${link.id}_$index",
                title = albumTitle,
                caption = if (yearsAgo != null) "$yearsAgo years ago • Google Photos" else "Google Photos • $albumTitle",
                albumId = albumId,
                dateTaken = dateTaken,
                yearsAgo = yearsAgo,
                remoteUrl = sizedUrl,
                paletteStartHex = 0xFF1A73E8,
                paletteEndHex = 0xFF34A853,
                accentEmoji = "📸",
                location = albumTitle,
                isPortrait = height > width,
                isVideo = false,
                source = PhotoSourceType.GOOGLE_PHOTOS
            )
        }

        // Fallback extraction if Google changed minor tuple syntax
        if (collected.isEmpty()) {
            val broadUrls = GOOGLE_BROAD_REGEX.findAll(html)
                .map { it.value }
                .distinct()
                .take(MAX_PHOTOS_PER_ALBUM)
                .toList()
            broadUrls.forEachIndexed { idx, baseUrl ->
                collected += PhotoMemory(
                    id = "gp_${link.id}_fb_$idx",
                    title = albumTitle,
                    caption = "Google Photos • $albumTitle",
                    albumId = albumId,
                    dateTaken = today,
                    yearsAgo = null,
                    remoteUrl = "$baseUrl=w1600-h1200",
                    paletteStartHex = 0xFF1A73E8,
                    paletteEndHex = 0xFF34A853,
                    accentEmoji = "📸",
                    location = albumTitle,
                    isPortrait = null,
                    isVideo = false,
                    source = PhotoSourceType.GOOGLE_PHOTOS
                )
            }
        }

        if (collected.isEmpty()) {
            return CloudPhotoSyncResult(
                ok = false,
                message = "No readable photos found. Verify the album is public ('Anyone with link') and has at least 1 photo."
            )
        }

        return CloudPhotoSyncResult(
            ok = true,
            albums = listOf(
                PhotoAlbum(
                    id = albumId,
                    name = albumTitle,
                    photoCount = collected.size,
                    source = "Google Photos",
                    sourceType = PhotoSourceType.GOOGLE_PHOTOS
                )
            ),
            photos = collected,
            message = "Connected to '$albumTitle' (${collected.size} photos)"
        )
    }

    private fun extractGoogleAlbumTitle(html: String): String {
        val raw = OG_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: HTML_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: return ""
        return decodeHtmlEntities(raw)
            .replace(Regex("""\s*[-·–|]\s*Google Photos\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    // -------------------------------------------------------------------------
    // Amazon Photos Shared Album Parser (amazon.ca / amazon.com / drive/v1/shares)
    // -------------------------------------------------------------------------

    private fun fetchSingleAmazonAlbum(
        link: ExternalPhotoAlbumLink,
        includeVideos: Boolean
    ): CloudPhotoSyncResult {
        val parsed = parseAmazonShareUrl(link.url)
            ?: return CloudPhotoSyncResult(
                ok = false,
                message = "Paste an Amazon Photos share link (e.g. https://www.amazon.ca/photos/share/...)"
            )

        val (host, shareId) = parsed
        val encodedShareId = URLEncoder.encode(shareId, "UTF-8")

        // Step 1: Resolve share metadata -> root nodeInfo
        val shareUrl = "https://$host/drive/v1/shares/$encodedShareId?resourceVersion=V2&ContentType=JSON&asset=ALL"
        val shareRaw = httpGetJson(shareUrl)
            ?: return CloudPhotoSyncResult(
                ok = false,
                message = "Could not load Amazon Photos share from $host (check link sharing permissions)"
            )

        val shareJson = runCatching { JSONObject(shareRaw) }.getOrNull()
            ?: return CloudPhotoSyncResult(ok = false, message = "Unexpected response from Amazon Photos")

        val nodeInfo = shareJson.optJSONObject("nodeInfo")
        val rootNodeId = nodeInfo?.optString("id")?.takeIf { it.isNotBlank() }
            ?: nodeInfo?.optString("nodeId")?.takeIf { it.isNotBlank() }
            ?: shareJson.optString("id").takeIf { it.isNotBlank() }
            ?: return CloudPhotoSyncResult(ok = false, message = "Could not find album node in Amazon Photos share")

        val detectedTitle = shareJson.optString("name", "")
            .ifBlank { nodeInfo?.optString("name", "").orEmpty() }
            .trim()
        val albumTitle = link.name.trim().ifBlank { detectedTitle.ifBlank { "Amazon Photos Album" } }
        val albumId = "aphotos_${link.id}"

        // Step 2: Fetch children of the root shared node
        val firstBatch = fetchAmazonNodeChildren(host, rootNodeId, encodedShareId, maxItems = MAX_PHOTOS_PER_ALBUM)

        // If the root is a SHARED_COLLECTION wrapping a single album/folder node, drill down 1 level
        val mediaNodes = mutableListOf<JSONObject>()
        val containerNodes = mutableListOf<JSONObject>()
        firstBatch.forEach { node ->
            val kind = node.optString("kind", "").uppercase()
            if (kind == "FILE") {
                mediaNodes += node
            } else if (kind in setOf("FOLDER", "VISUAL_COLLECTION", "SHARED_COLLECTION", "COLLECTION")) {
                containerNodes += node
            }
        }

        if (mediaNodes.isEmpty() && containerNodes.isNotEmpty()) {
            for (container in containerNodes.take(3)) {
                val cid = container.optString("id")
                if (cid.isBlank()) continue
                val remaining = (MAX_PHOTOS_PER_ALBUM - mediaNodes.size).coerceAtLeast(0)
                if (remaining == 0) break
                val nested = fetchAmazonNodeChildren(host, cid, encodedShareId, maxItems = remaining)
                nested.filter { it.optString("kind", "").equals("FILE", ignoreCase = true) }
                    .forEach { mediaNodes += it }
            }
        }

        // Single-photo share fallback: nodeInfo itself is a FILE
        if (mediaNodes.isEmpty() && nodeInfo != null && nodeInfo.optString("kind").equals("FILE", ignoreCase = true)) {
            mediaNodes += nodeInfo
        }

        val today = LocalDate.now()
        val collected = mutableListOf<PhotoMemory>()
        val seenIds = mutableSetOf<String>()

        mediaNodes.forEachIndexed { idx, node ->
            if (collected.size >= MAX_PHOTOS_PER_ALBUM) return@forEachIndexed
            val nodeId = node.optString("id").ifBlank { "item_$idx" }
            if (!seenIds.add(nodeId)) return@forEachIndexed

            val props = node.optJSONObject("contentProperties")
            val contentType = props?.optString("contentType", "").orEmpty().lowercase()
            val ext = props?.optString("extension", "").orEmpty().lowercase()
            val isVideo = contentType.startsWith("video/") || ext in setOf("mp4", "mov", "m4v", "webm")
            val isImage = contentType.startsWith("image/") ||
                ext in setOf("jpg", "jpeg", "png", "webp", "heic", "gif") ||
                nodeHasLabel(node, "PHOTO")

            if (!isImage && !(isVideo && includeVideos)) return@forEachIndexed

            val tempLink = node.optString("tempLink", "").trim()
            val fallbackRedirect =
                "https://$host/drive/v1/nodes/$nodeId/contentRedirection?querySuffix=%3FviewBox%3D1600&shareId=$encodedShareId"

            val imageUrl = if (isVideo) {
                // For videos, request a poster/thumbnail image via viewBox if possible, else tempLink
                fallbackRedirect
            } else {
                tempLink.ifBlank { fallbackRedirect }
            }
            val videoUrl = if (isVideo) tempLink.ifBlank { null } else null
            if (isVideo && videoUrl == null) return@forEachIndexed

            val imgMeta = props?.optJSONObject("image") ?: props?.optJSONObject("imageProperties")
            val width = imgMeta?.optInt("width", 0) ?: 0
            val height = imgMeta?.optInt("height", 0) ?: 0
            val isPortrait: Boolean? = if (width > 0 && height > 0) height > width else null

            val dateStr = props?.optString("contentDate", "").orEmpty()
                .ifBlank { imgMeta?.optString("dateTimeOriginal", "").orEmpty() }
                .ifBlank { node.optString("createdDate", "") }
            val dateTaken = parseFlexibleDate(dateStr) ?: today
            val yearsAgo = computeYearsAgo(dateTaken, today)

            collected += PhotoMemory(
                id = "amz_${link.id}_$nodeId",
                title = albumTitle,
                caption = if (yearsAgo != null) "$yearsAgo years ago • Amazon Photos" else "Amazon Photos • $albumTitle",
                albumId = albumId,
                dateTaken = dateTaken,
                yearsAgo = yearsAgo,
                remoteUrl = imageUrl,
                paletteStartHex = 0xFFFF9900,
                paletteEndHex = 0xFF232F3E,
                accentEmoji = "📦",
                location = albumTitle,
                isPortrait = isPortrait,
                isVideo = isVideo,
                videoStreamUrl = videoUrl,
                source = PhotoSourceType.AMAZON_PHOTOS
            )
        }

        if (collected.isEmpty()) {
            return CloudPhotoSyncResult(
                ok = false,
                message = "Share resolved, but no accessible photos were returned. Check that the Amazon album is shared publicly."
            )
        }

        return CloudPhotoSyncResult(
            ok = true,
            albums = listOf(
                PhotoAlbum(
                    id = albumId,
                    name = albumTitle,
                    photoCount = collected.size,
                    source = "Amazon Photos",
                    sourceType = PhotoSourceType.AMAZON_PHOTOS
                )
            ),
            photos = collected,
            message = "Connected to '$albumTitle' (${collected.size} items)"
        )
    }

    private fun fetchAmazonNodeChildren(
        host: String,
        nodeId: String,
        encodedShareId: String,
        maxItems: Int
    ): List<JSONObject> {
        val all = mutableListOf<JSONObject>()
        var nextToken: String? = null
        var pages = 0

        while (all.size < maxItems && pages < 4) {
            pages++
            val limit = (maxItems - all.size).coerceAtMost(200)
            val url = buildString {
                append("https://$host/drive/v1/nodes/$nodeId/children")
                append("?resourceVersion=V2&ContentType=JSON&limit=$limit&asset=ALL&tempLink=true")
                append("&shareId=$encodedShareId")
                if (!nextToken.isNullOrBlank()) {
                    append("&startToken=")
                    append(URLEncoder.encode(nextToken, "UTF-8"))
                }
            }
            val raw = httpGetJson(url) ?: break
            val json = runCatching { JSONObject(raw) }.getOrNull() ?: break
            val data = json.optJSONArray("data") ?: JSONArray()
            for (i in 0 until data.length()) {
                data.optJSONObject(i)?.let { all += it }
            }
            nextToken = json.optString("nextToken", "").takeIf { it.isNotBlank() }
            if (nextToken == null || data.length() == 0) break
        }
        return all
    }

    private fun parseAmazonShareUrl(rawUrl: String): Pair<String, String>? {
        val clean = normalizeUrl(rawUrl)
        val uri = runCatching { URI(clean) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.takeIf { it.contains("amazon.") } ?: return null
        val pathSegments = (uri.path ?: "").split('/').filter { it.isNotBlank() }
        val shareIdx = pathSegments.indexOfLast { it.equals("share", ignoreCase = true) }
        val shareId = if (shareIdx >= 0 && shareIdx + 1 < pathSegments.size) {
            pathSegments[shareIdx + 1]
        } else {
            return null
        }
        if (shareId.length < 6) return null
        val normalizedHost = if (host.startsWith("www.")) host else "www.$host"
        return normalizedHost to shareId
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun computeYearsAgo(dateTaken: LocalDate, today: LocalDate): Int? {
        return if (dateTaken.monthValue == today.monthValue &&
            dateTaken.dayOfMonth == today.dayOfMonth &&
            dateTaken.year < today.year
        ) {
            today.year - dateTaken.year
        } else {
            null
        }
    }

    private fun parseFlexibleDate(raw: String): LocalDate? {
        if (raw.isBlank()) return null
        runCatching { return OffsetDateTime.parse(raw).toLocalDate() }
        runCatching { return Instant.parse(raw).atZone(ZoneId.systemDefault()).toLocalDate() }
        // Handle EXIF format "2024:06:06 11:50:00"
        val normalized = raw.trim().take(10).replace(':', '-')
        return runCatching { LocalDate.parse(normalized) }.getOrNull()
    }

    private fun nodeHasLabel(node: JSONObject, target: String): Boolean {
        val labels = node.optJSONArray("labels") ?: return false
        for (i in 0 until labels.length()) {
            if (labels.optString(i).equals(target, ignoreCase = true)) return true
        }
        return false
    }

    private fun decodeHtmlEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private fun httpGetFollowingRedirects(initialUrl: String): String? {
        var currentUrl = initialUrl
        repeat(6) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                    setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*")
                    setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location") ?: return null
                    currentUrl = URL(URL(currentUrl), location).toString()
                } else if (code in 200..299) {
                    return conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    return null
                }
            } catch (_: Exception) {
                return null
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    private fun httpGetJson(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
