package com.example.zkylight.data

import com.example.zkylight.model.ImmichPersonInfo
import com.example.zkylight.model.PhotoAlbum
import com.example.zkylight.model.PhotoMemory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.OffsetDateTime
import kotlin.random.Random

data class ImmichSyncResult(
    val ok: Boolean,
    val albums: List<PhotoAlbum> = emptyList(),
    val people: List<ImmichPersonInfo> = emptyList(),
    val photos: List<PhotoMemory> = emptyList(),
    val resolvedAlbumId: String = "",
    val identifiedPeopleCount: Int = 0,
    val message: String = ""
)

object ImmichService {

    private fun cleanBaseUrl(url: String): String = url.trim().trimEnd('/')

    /**
     * Streams lightweight JSON metadata from local LAN Immich (no bulk file downloads).
     * Supports combining:
     * - Selected Album photos (`includeSelectedAlbum`)
     * - Random Entire-Library photos (`useRandomLibrary`, configurable count)
     * - "On This Day" memories (`GET /api/memories`)
     * - Filtering to specific named people (`selectedPeopleIds`) OR any identified face (`onlyIdentifiedFaces`)
     */
    suspend fun syncAlbumsAndMemories(
        immichUrl: String,
        apiKey: String,
        preferredAlbumId: String,
        selectedAlbumIds: List<String> = emptyList(),
        includeSelectedAlbum: Boolean = true,
        includeVideos: Boolean = true,
        useRandomLibrary: Boolean = false,
        randomCount: Int = 50,
        onlyIdentifiedFaces: Boolean = false,
        selectedPeopleIds: List<String> = emptyList()
    ): ImmichSyncResult = withContext(Dispatchers.IO) {
        val base = cleanBaseUrl(immichUrl)
        val key = apiKey.trim()
        if (base.isBlank() || key.isBlank()) {
            return@withContext ImmichSyncResult(
                ok = false,
                message = "Enter your Immich LAN URL and API key in Settings → System & Immich"
            )
        }

        // 1. Fetch albums list
        val albumsRaw = httpGet("$base/api/albums", key)
            ?: return@withContext ImmichSyncResult(
                ok = false,
                message = "Could not connect to Immich at $base (check LAN URL & API key)"
            )

        val albums = try {
            val arr = JSONArray(albumsRaw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PhotoAlbum(
                    id = o.getString("id"),
                    name = o.optString("albumName", "Untitled Album"),
                    photoCount = o.optInt("assetCount", 0),
                    source = "Immich Live"
                )
            }
        } catch (e: Exception) {
            return@withContext ImmichSyncResult(ok = false, message = "Failed to parse Immich albums: ${e.message}")
        }

        val targetAlbumId = when {
            albums.any { it.id == preferredAlbumId } -> preferredAlbumId
            albums.isNotEmpty() -> albums.first().id
            else -> ""
        }

        // 2. Always fetch named people from GET /api/people so the People Picker in Options is populated
        val (namedPeople, peopleHttpCode) = fetchNamedPeople(base, key)
        val namedPersonIds = namedPeople.map { it.id }.toSet()
        val selectedSet = selectedPeopleIds.filter { it.isNotBlank() }.toSet()
        val filterBySpecificPeople = selectedSet.isNotEmpty()
        val requireFaces = filterBySpecificPeople || onlyIdentifiedFaces
        val targetPeople: List<ImmichPersonInfo> = if (filterBySpecificPeople) {
            val matched = namedPeople.filter { it.id in selectedSet }
            if (matched.isNotEmpty()) matched else selectedSet.map { ImmichPersonInfo(id = it, name = "") }
        } else {
            namedPeople
        }

        val collectedPhotos = mutableListOf<PhotoMemory>()
        val seenRemoteUrls = mutableSetOf<String>()

        fun addUnique(items: List<PhotoMemory>): Int {
            var added = 0
            items.forEach { p ->
                val dedupKey = p.remoteUrl ?: p.id
                if (seenRemoteUrls.add(dedupKey)) {
                    collectedPhotos += p
                    added++
                }
            }
            return added
        }

        // 3. Fetch "On This Day" memories via /api/memories
        val today = LocalDate.now()
        val memoriesRaw = httpGet("$base/api/memories?for=$today", key)
            ?: httpGet("$base/api/memories", key)
        var memoryCount = 0
        if (memoriesRaw != null) {
            runCatching {
                val memArr = JSONArray(memoriesRaw)
                for (i in 0 until memArr.length()) {
                    val memObj = memArr.getJSONObject(i)
                    val memData = memObj.optJSONObject("data")
                    val yearFromData = memData?.optInt("year", 0) ?: 0
                    val assets = memObj.optJSONArray("assets") ?: continue
                    for (j in 0 until assets.length()) {
                        val asset = assets.getJSONObject(j)
                        val assetType = asset.optString("type", "IMAGE").uppercase()
                        if (!isAllowedAssetType(assetType, includeVideos)) continue
                        if (requireFaces) {
                            val assetPeople = asset.optJSONArray("people")
                            if (assetPeople != null) {
                                val passes = if (filterBySpecificPeople) {
                                    hasMatchingPersonId(assetPeople, selectedSet)
                                } else {
                                    hasNamedFace(assetPeople, namedPersonIds)
                                }
                                if (!passes) continue
                            }
                        }
                        val assetId = asset.getString("id")
                        val isVid = assetType == "VIDEO"
                        val takenDate = parseImmichDate(asset)
                        val yrsAgo = when {
                            yearFromData in 1900 until today.year -> today.year - yearFromData
                            takenDate.year < today.year -> today.year - takenDate.year
                            else -> 1
                        }
                        val (location, caption) = extractMetadata(asset)
                        val memPhoto = PhotoMemory(
                            id = "immich_mem_$assetId",
                            title = if (yrsAgo == 1) "1 Year Ago Today" else "$yrsAgo Years Ago Today",
                            caption = caption,
                            albumId = targetAlbumId,
                            dateTaken = takenDate,
                            yearsAgo = yrsAgo,
                            remoteUrl = "$base/api/assets/$assetId/thumbnail?size=preview",
                            paletteStartHex = 0xFF1E293B,
                            paletteEndHex = 0xFF0F172A,
                            accentEmoji = if (isVid) "🎬" else "📷",
                            location = location,
                            isPortrait = detectIsPortrait(asset),
                            isVideo = isVid,
                            videoStreamUrl = if (isVid) "$base/api/assets/$assetId/video/playback" else null,
                            durationLabel = if (isVid) formatImmichDuration(asset.optString("duration", "")) else ""
                        )
                        if (seenRemoteUrls.add(memPhoto.remoteUrl ?: memPhoto.id)) {
                            collectedPhotos += memPhoto
                            memoryCount++
                        }
                    }
                }
            }
        }

        // 4. Fetch Random Library photos AND/OR Selected Album photos (can be combined!)
        var randomAddedCount = 0
        var albumAddedCount = 0
        var lastFacesFallbackCode = 0
        val rng = Random(System.nanoTime())

        if (useRandomLibrary) {
            val safeCount = randomCount.coerceIn(10, 300)
            val randomList = if (requireFaces) {
                // Path A: Query by target personIds (either user-selected people or all named people)
                val byPeople = if (targetPeople.isNotEmpty()) {
                    fetchRandomForNamedPeople(base, key, targetPeople, safeCount, includeVideos, rng)
                } else {
                    emptyList()
                }
                // Path B: Automatic fallback using POST /api/search/random with withPeople=true
                if (byPeople.isNotEmpty()) {
                    byPeople
                } else {
                    val (fallbackList, code) = fetchRandomFilteredByNamedFaces(
                        base = base,
                        key = key,
                        desiredCount = safeCount,
                        namedPersonIds = namedPersonIds,
                        requiredPersonIds = if (filterBySpecificPeople) selectedSet else emptySet(),
                        includeVideos = includeVideos,
                        rng = rng
                    )
                    lastFacesFallbackCode = code
                    fallbackList
                }
            } else {
                fetchRandomUnfiltered(base, key, safeCount, includeVideos, rng)
            }
            randomAddedCount = addUnique(randomList)
        }

        val validAlbumIds = albums.map { it.id }.toSet()
        val chosenAlbumIds = selectedAlbumIds.filter { it in validAlbumIds }
            .ifEmpty { if (targetAlbumId.isNotBlank()) listOf(targetAlbumId) else emptyList() }

        val shouldFetchAlbum = (includeSelectedAlbum || !useRandomLibrary) && chosenAlbumIds.isNotEmpty()
        if (shouldFetchAlbum) {
            val perAlbumResults = coroutineScope {
                chosenAlbumIds.map { albumId ->
                    async(Dispatchers.IO) {
                        val albumName = albums.find { it.id == albumId }?.name ?: "Album"
                        if (requireFaces) {
                            val (byFilter, code) = fetchAlbumPhotosFilteredByNamedFaces(
                                base = base,
                                key = key,
                                albumId = albumId,
                                albumName = albumName,
                                namedPersonIds = namedPersonIds,
                                requiredPersonIds = if (filterBySpecificPeople) selectedSet else emptySet(),
                                includeVideos = includeVideos
                            )
                            val list = if (byFilter.isNotEmpty()) {
                                byFilter
                            } else if (targetPeople.isNotEmpty()) {
                                fetchAlbumPhotosForNamedPeople(base, key, albumId, albumName, targetPeople, includeVideos)
                            } else {
                                emptyList()
                            }
                            list to code
                        } else {
                            fetchAlbumPhotosStandard(base, key, albumId, albumName, includeVideos) to 200
                        }
                    }
                }.awaitAll()
            }
            perAlbumResults.forEach { (list, code) ->
                if (code != 200 && lastFacesFallbackCode == 0) lastFacesFallbackCode = code
                albumAddedCount += addUnique(list)
            }
        }

        val primaryTotal = randomAddedCount + albumAddedCount
        val faceSuffix = if (requireFaces) {
            when {
                primaryTotal == 0 && (peopleHttpCode == 403 || lastFacesFallbackCode == 403) ->
                    " • Enable 'person.read' permission on your Immich API key (HTTP 403)"
                primaryTotal == 0 && peopleHttpCode !in 200..299 && namedPeople.isEmpty() ->
                    " • Faces API HTTP $peopleHttpCode (check Immich API key permissions)"
                filterBySpecificPeople -> {
                    val pickedNames = targetPeople.mapNotNull { it.name.takeIf { n -> n.isNotBlank() } }.take(3).joinToString(", ")
                    if (pickedNames.isNotBlank()) " • People: $pickedNames" else " • ${selectedSet.size} selected people"
                }
                namedPeople.isNotEmpty() -> " • Faces only (${namedPeople.size} people)"
                else -> " • Faces only"
            }
        } else ""

        val sourceParts = buildList {
            if (albumAddedCount > 0) add("$albumAddedCount album")
            if (randomAddedCount > 0) add("$randomAddedCount random")
            if (isEmpty()) add("0 photos")
            add("$memoryCount memories")
        }.joinToString(", ")

        ImmichSyncResult(
            ok = true,
            albums = albums,
            people = namedPeople,
            photos = collectedPhotos,
            resolvedAlbumId = targetAlbumId,
            identifiedPeopleCount = namedPeople.size,
            message = "Immich synced: $sourceParts$faceSuffix"
        )
    }

    private fun fetchNamedPeople(base: String, key: String): Pair<List<ImmichPersonInfo>, Int> {
        val candidates = listOf(
            "$base/api/people?withHidden=false&size=500",
            "$base/api/people?withHidden=false",
            "$base/api/people"
        )
        var raw: String? = null
        var lastCode = 0
        for (url in candidates) {
            val (code, body) = httpGetWithCode(url, key)
            lastCode = code
            if (body != null) {
                raw = body
                break
            }
        }
        if (raw == null) return emptyList<ImmichPersonInfo>() to lastCode

        val list = runCatching {
            val arr = if (raw.trimStart().startsWith("[")) {
                JSONArray(raw)
            } else {
                JSONObject(raw).optJSONArray("people") ?: JSONArray()
            }
            (0 until arr.length()).mapNotNull { i ->
                val p = arr.getJSONObject(i)
                val name = p.optString("name", "").trim()
                val hidden = p.optBoolean("isHidden", false)
                if (name.isNotBlank() && !hidden) {
                    ImmichPersonInfo(id = p.getString("id"), name = name)
                } else {
                    null
                }
            }
        }.getOrDefault(emptyList())
        return list to lastCode
    }

    private fun isAllowedAssetType(assetType: String, includeVideos: Boolean): Boolean =
        assetType == "IMAGE" || (includeVideos && assetType == "VIDEO")

    private suspend fun fetchRandomForNamedPeople(
        base: String,
        key: String,
        namedPeople: List<ImmichPersonInfo>,
        totalCount: Int,
        includeVideos: Boolean,
        rng: Random
    ): List<PhotoMemory> = coroutineScope {
        val selectedPeople = namedPeople.shuffled(rng).take(20)
        val perPerson = ((totalCount + selectedPeople.size - 1) / selectedPeople.size).coerceIn(3, 30)

        val chunks = selectedPeople.map { person ->
            async(Dispatchers.IO) {
                val body = JSONObject().apply {
                    put("size", perPerson)
                    if (!includeVideos) put("type", "IMAGE")
                    put("withExif", true)
                    put("personIds", JSONArray().apply { put(person.id) })
                }.toString()
                val raw = httpPost("$base/api/search/random", key, body) ?: return@async emptyList()
                parseAssetArray(raw, base, albumId = "random_library", fallbackTitle = person.name, personTag = person.name, includeVideos = includeVideos)
            }
        }.awaitAll()

        val mergedById = linkedMapOf<String, PhotoMemory>()
        chunks.flatten().forEach { photo ->
            val existing = mergedById[photo.id]
            if (existing == null) {
                mergedById[photo.id] = photo
            } else if (!existing.title.contains(photo.title, ignoreCase = true)) {
                mergedById[photo.id] = existing.copy(title = "${existing.title}, ${photo.title}")
            }
        }
        mergedById.values.toList().shuffled(rng).take(totalCount)
    }

    /**
     * Fallback that works even if GET /api/people failed:
     * requests random assets with `withPeople: true` & `withExif: true` and keeps only
     * items containing at least one identified (named) face.
     */
    private fun fetchRandomFilteredByNamedFaces(
        base: String,
        key: String,
        desiredCount: Int,
        namedPersonIds: Set<String>,
        requiredPersonIds: Set<String>,
        includeVideos: Boolean,
        rng: Random
    ): Pair<List<PhotoMemory>, Int> {
        val matched = linkedMapOf<String, PhotoMemory>()
        var lastCode = 0
        // Up to 3 batches of 250 random items to reliably gather desiredCount identified-face items
        for (attempt in 0 until 3) {
            if (matched.size >= desiredCount) break
            val body = JSONObject().apply {
                put("size", 250)
                if (!includeVideos) put("type", "IMAGE")
                put("withExif", true)
                put("withPeople", true)
            }.toString()
            val (code, raw) = httpPostWithCode("$base/api/search/random", key, body)
            lastCode = code
            if (raw == null) break
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: break
            for (i in 0 until arr.length()) {
                val asset = arr.optJSONObject(i) ?: continue
                val assetType = asset.optString("type", "IMAGE").uppercase()
                if (!isAllowedAssetType(assetType, includeVideos)) continue
                val peopleArr = asset.optJSONArray("people") ?: continue
                val passes = if (requiredPersonIds.isNotEmpty()) {
                    hasMatchingPersonId(peopleArr, requiredPersonIds)
                } else {
                    hasNamedFace(peopleArr, namedPersonIds)
                }
                if (!passes) continue
                val photo = assetToPhotoMemory(asset, base, "random_library", "", null)
                matched.putIfAbsent(photo.id, photo)
            }
        }
        return matched.values.toList().shuffled(rng).take(desiredCount) to lastCode
    }

    private fun fetchRandomUnfiltered(
        base: String,
        key: String,
        safeCount: Int,
        includeVideos: Boolean,
        rng: Random
    ): List<PhotoMemory> {
        val bodyWithPeople = JSONObject().apply {
            put("size", safeCount)
            if (!includeVideos) put("type", "IMAGE")
            put("withExif", true)
            put("withPeople", true)
        }.toString()
        val bodyExifOnly = JSONObject().apply {
            put("size", safeCount)
            if (!includeVideos) put("type", "IMAGE")
            put("withExif", true)
        }.toString()
        val raw = httpPost("$base/api/search/random", key, bodyWithPeople)
            ?: httpPost("$base/api/search/random", key, bodyExifOnly)
            ?: httpGet("$base/api/assets/random?count=$safeCount", key)
            ?: return emptyList()
        return parseAssetArray(raw, base, albumId = "random_library", fallbackTitle = "", includeVideos = includeVideos).shuffled(rng)
    }

    private suspend fun fetchAlbumPhotosForNamedPeople(
        base: String,
        key: String,
        albumId: String,
        albumName: String,
        namedPeople: List<ImmichPersonInfo>,
        includeVideos: Boolean
    ): List<PhotoMemory> = coroutineScope {
        val peopleToQuery = namedPeople.take(25)
        val chunks = peopleToQuery.map { person ->
            async(Dispatchers.IO) {
                val body = JSONObject().apply {
                    put("albumIds", JSONArray().apply { put(albumId) })
                    put("personIds", JSONArray().apply { put(person.id) })
                    if (!includeVideos) put("type", "IMAGE")
                    put("withExif", true)
                    put("size", 80)
                }.toString()
                val raw = httpPost("$base/api/search/metadata", key, body) ?: return@async emptyList()
                val items = extractMetadataSearchItems(raw)
                parseJsonAssets(items, base, albumId = albumId, fallbackTitle = "$albumName • ${person.name}", personTag = person.name, includeVideos = includeVideos)
            }
        }.awaitAll()

        val merged = linkedMapOf<String, PhotoMemory>()
        chunks.flatten().forEach { photo ->
            if (!merged.containsKey(photo.id)) merged[photo.id] = photo
        }
        merged.values.toList()
    }

    private fun fetchAlbumPhotosFilteredByNamedFaces(
        base: String,
        key: String,
        albumId: String,
        albumName: String,
        namedPersonIds: Set<String>,
        requiredPersonIds: Set<String>,
        includeVideos: Boolean
    ): Pair<List<PhotoMemory>, Int> {
        val body = JSONObject().apply {
            put("albumIds", JSONArray().apply { put(albumId) })
            if (!includeVideos) put("type", "IMAGE")
            put("withExif", true)
            put("withPeople", true)
            put("size", 250)
        }.toString()
        val (code, raw) = httpPostWithCode("$base/api/search/metadata", key, body)
        if (raw == null) return emptyList<PhotoMemory>() to code
        val items = extractMetadataSearchItems(raw)
        val out = mutableListOf<PhotoMemory>()
        for (i in 0 until items.length()) {
            val asset = items.optJSONObject(i) ?: continue
            val assetType = asset.optString("type", "IMAGE").uppercase()
            if (!isAllowedAssetType(assetType, includeVideos)) continue
            val peopleArr = asset.optJSONArray("people") ?: continue
            val passes = if (requiredPersonIds.isNotEmpty()) {
                hasMatchingPersonId(peopleArr, requiredPersonIds)
            } else {
                hasNamedFace(peopleArr, namedPersonIds)
            }
            if (!passes) continue
            out += assetToPhotoMemory(asset, base, albumId, albumName, null)
        }
        return out to code
    }

    private fun fetchAlbumPhotosStandard(
        base: String,
        key: String,
        albumId: String,
        albumName: String,
        includeVideos: Boolean
    ): List<PhotoMemory> {
        val albumDetailRaw = httpGet("$base/api/albums/$albumId", key) ?: return emptyList()
        return runCatching {
            val assets = JSONObject(albumDetailRaw).optJSONArray("assets") ?: JSONArray()
            val list = mutableListOf<PhotoMemory>()
            for (i in 0 until assets.length().coerceAtMost(150)) {
                val asset = assets.getJSONObject(i)
                val assetType = asset.optString("type", "IMAGE").uppercase()
                if (!isAllowedAssetType(assetType, includeVideos)) continue
                list += assetToPhotoMemory(asset, base, albumId, albumName, null)
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun extractMetadataSearchItems(raw: String): JSONArray {
        return runCatching {
            val root = JSONObject(raw)
            root.optJSONObject("assets")?.optJSONArray("items")
                ?: root.optJSONArray("items")
                ?: JSONArray()
        }.getOrDefault(JSONArray())
    }

    private fun parseAssetArray(
        raw: String,
        base: String,
        albumId: String,
        fallbackTitle: String,
        personTag: String? = null,
        includeVideos: Boolean = true
    ): List<PhotoMemory> = runCatching {
        parseJsonAssets(JSONArray(raw), base, albumId, fallbackTitle, personTag, includeVideos)
    }.getOrDefault(emptyList())

    private fun parseJsonAssets(
        assets: JSONArray,
        base: String,
        albumId: String,
        fallbackTitle: String,
        personTag: String?,
        includeVideos: Boolean = true
    ): List<PhotoMemory> {
        val out = mutableListOf<PhotoMemory>()
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val assetType = asset.optString("type", "IMAGE").uppercase()
            if (!isAllowedAssetType(assetType, includeVideos)) continue
            out += assetToPhotoMemory(asset, base, albumId, fallbackTitle, personTag)
        }
        return out
    }

    private fun assetToPhotoMemory(
        asset: JSONObject,
        base: String,
        albumId: String,
        fallbackTitle: String,
        personTag: String?
    ): PhotoMemory {
        val assetId = asset.getString("id")
        val isVid = asset.optString("type", "IMAGE").uppercase() == "VIDEO"
        val takenDate = parseImmichDate(asset)
        val (location, caption) = extractMetadata(asset)
        val peopleNames = extractPeopleNames(asset)
        val resolvedTitle = when {
            peopleNames.isNotBlank() -> peopleNames
            !personTag.isNullOrBlank() -> personTag
            location.isNotBlank() -> location
            else -> fallbackTitle
        }
        return PhotoMemory(
            id = "immich_${albumId}_$assetId",
            title = resolvedTitle,
            caption = caption,
            albumId = albumId,
            dateTaken = takenDate,
            yearsAgo = null,
            remoteUrl = "$base/api/assets/$assetId/thumbnail?size=preview",
            paletteStartHex = 0xFF1E293B,
            paletteEndHex = 0xFF0F172A,
            accentEmoji = if (isVid) "🎬" else "📷",
            location = location,
            isPortrait = detectIsPortrait(asset),
            isVideo = isVid,
            videoStreamUrl = if (isVid) "$base/api/assets/$assetId/video/playback" else null,
            durationLabel = if (isVid) formatImmichDuration(asset.optString("duration", "")) else ""
        )
    }

    private fun formatImmichDuration(raw: String): String {
        val clean = raw.trim().substringBefore('.')
        if (clean.isBlank() || clean == "0:00:00" || clean == "null") return ""
        val parts = clean.split(":")
        return when (parts.size) {
            3 -> {
                val h = parts[0].toIntOrNull() ?: 0
                val m = parts[1].toIntOrNull() ?: 0
                val s = parts[2].toIntOrNull() ?: 0
                if (h > 0) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
                else "$m:${s.toString().padStart(2, '0')}"
            }
            2 -> clean
            else -> ""
        }
    }

    private fun detectIsPortrait(asset: JSONObject): Boolean? {
        val exif = asset.optJSONObject("exifInfo")
        val rawW = exif?.optInt("exifImageWidth", 0)?.takeIf { it > 0 }
            ?: asset.optInt("width", 0).takeIf { it > 0 }
            ?: return null
        val rawH = exif?.optInt("exifImageHeight", 0)?.takeIf { it > 0 }
            ?: asset.optInt("height", 0).takeIf { it > 0 }
            ?: return null
        val orientation = exif?.optString("orientation", "").orEmpty().trim()
        val swapped = orientation == "5" || orientation == "6" || orientation == "7" || orientation == "8" ||
            orientation.contains("90", ignoreCase = true) || orientation.contains("270", ignoreCase = true)
        val effW = if (swapped) rawH else rawW
        val effH = if (swapped) rawW else rawH
        return effH > effW
    }

    private fun hasMatchingPersonId(peopleArr: JSONArray, requiredIds: Set<String>): Boolean {
        for (i in 0 until peopleArr.length()) {
            val p = peopleArr.optJSONObject(i) ?: continue
            if (p.optString("id", "") in requiredIds) return true
        }
        return false
    }

    private fun hasNamedFace(peopleArr: JSONArray, namedIds: Set<String>): Boolean {
        for (i in 0 until peopleArr.length()) {
            val p = peopleArr.optJSONObject(i) ?: continue
            val id = p.optString("id", "")
            val name = p.optString("name", "").trim()
            if (name.isNotBlank() || (namedIds.isNotEmpty() && id in namedIds)) return true
        }
        return false
    }

    private fun extractPeopleNames(asset: JSONObject): String {
        val arr = asset.optJSONArray("people") ?: return ""
        return (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.optString("name")?.trim()?.takeIf { it.isNotBlank() }
        }.distinct().take(4).joinToString(", ")
    }

    private fun extractMetadata(asset: JSONObject): Pair<String, String> {
        val exif = asset.optJSONObject("exifInfo") ?: return "" to ""
        val location = listOfNotNull(
            exif.optString("city").takeIf { it.isNotBlank() && it != "null" },
            exif.optString("state").takeIf { it.isNotBlank() && it != "null" },
            exif.optString("country").takeIf { it.isNotBlank() && it != "null" }
        ).distinct().joinToString(", ")

        val description = exif.optString("description").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
        val camera = listOfNotNull(
            exif.optString("make").takeIf { it.isNotBlank() && it != "null" },
            exif.optString("model").takeIf { it.isNotBlank() && it != "null" }
        ).joinToString(" ").trim()

        val caption = when {
            description.isNotBlank() -> description
            camera.isNotBlank() -> camera
            else -> ""
        }
        return location to caption
    }

    private fun parseImmichDate(asset: JSONObject): LocalDate {
        val exifDate = asset.optJSONObject("exifInfo")?.optString("dateTimeOriginal").orEmpty()
        val raw = exifDate
            .ifBlank { asset.optString("localDateTime") }
            .ifBlank { asset.optString("fileCreatedAt") }
            .ifBlank { asset.optString("createdAt") }
        if (raw.length >= 10) {
            runCatching { return OffsetDateTime.parse(raw).toLocalDate() }
            runCatching { return LocalDate.parse(raw.substring(0, 10)) }
        }
        return LocalDate.now()
    }

    private fun httpGet(urlString: String, apiKey: String): String? =
        httpGetWithCode(urlString, apiKey).second

    private fun httpGetWithCode(urlString: String, apiKey: String): Pair<Int, String?> {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-api-key", apiKey)
            }
            try {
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

    private fun httpPost(urlString: String, apiKey: String, jsonBody: String): String? =
        httpPostWithCode(urlString, apiKey, jsonBody).second

    private fun httpPostWithCode(urlString: String, apiKey: String, jsonBody: String): Pair<Int, String?> {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 6000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-api-key", apiKey)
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
