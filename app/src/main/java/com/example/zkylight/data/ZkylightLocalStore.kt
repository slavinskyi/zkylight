package com.example.zkylight.data

import android.content.Context
import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.AppThemePreset
import com.example.zkylight.model.BrandLogoIcon
import com.example.zkylight.model.CalendarEvent
import com.example.zkylight.model.CalendarLinkType
import com.example.zkylight.model.CalendarViewMode
import com.example.zkylight.model.Chore
import com.example.zkylight.model.ChoreStatus
import com.example.zkylight.model.ExternalPhotoAlbumLink
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.FlipClockStyle
import com.example.zkylight.model.GoogleAccountConfig
import com.example.zkylight.model.GoogleCalendarInfo
import com.example.zkylight.model.KeepItem
import com.example.zkylight.model.KeepList
import com.example.zkylight.model.KidDrawing
import com.example.zkylight.model.LockUnlockMethod
import com.example.zkylight.model.MemberRole
import com.example.zkylight.model.NavDestination
import com.example.zkylight.model.RedemptionRecord
import com.example.zkylight.model.RewardType
import com.example.zkylight.model.ScreensaverMode
import com.example.zkylight.model.SlideshowFitMode
import com.example.zkylight.model.SlideshowWidgetStyle
import com.example.zkylight.model.SyncStatus
import com.example.zkylight.model.TelegramAlert
import com.example.zkylight.model.ZkylightState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

class ZkylightLocalStore(context: Context) {

    private val file = File(context.filesDir, "zkylight_v1_state.json")
    private val legacyPrototypeFile = File(context.filesDir, "zkylight_prototype_v1.json")
    val drawingsDir: File = File(context.filesDir, "drawings").apply { mkdirs() }

    private val protoEventIds = (1..12).map { "evt_$it" }.toSet()
    private val protoChoreIds = (1..8).map { "chore_$it" }.toSet()
    private val protoRedemptionIds = setOf("red_1", "red_2", "red_3")
    private val protoAlertIds = setOf("tg_1")
    private val protoKeepListIds = setOf("list_groceries", "list_weekend", "list_house")

    /** Retains kids drawings for 3 days (today + past 2 days) and deletes expired PNG files from disk. */
    fun pruneExpiredDrawings(drawings: List<KidDrawing>): List<KidDrawing> {
        val cutoff = LocalDate.now().minusDays(2)
        val kept = mutableListOf<KidDrawing>()
        drawings.forEach { d ->
            val f = File(d.filePath)
            val expired = d.createdDate.isBefore(cutoff)
            if (expired) {
                runCatching { if (f.exists()) f.delete() }
            } else if (f.exists()) {
                kept += d
            }
        }
        return kept.sortedByDescending { it.createdAtMillis }
    }

    fun loadOrSeed(): ZkylightState {
        val fallback = SampleDataFactory.createInitialState()
        val sourceFile = when {
            file.exists() -> file
            legacyPrototypeFile.exists() -> legacyPrototypeFile
            else -> return fallback
        }
        return try {
            val root = JSONObject(sourceFile.readText())
            val alreadyCleaned = root.optBoolean("prototypeCleanedV1", false)
            var members = root.optJSONArray("members")?.let(::parseMembers) ?: fallback.members
            var events = root.optJSONArray("events")?.let(::parseEvents) ?: fallback.events
            var chores = root.optJSONArray("chores")?.let(::parseChores) ?: fallback.chores
            var redemptions = root.optJSONArray("redemptions")?.let(::parseRedemptions) ?: fallback.redemptions
            var alerts = root.optJSONArray("telegramAlerts")?.let(::parseAlerts) ?: fallback.telegramAlerts
            var keepLists = root.optJSONArray("keepLists")?.let(::parseKeepLists) ?: fallback.keepLists
            val rawDrawings = root.optJSONArray("drawings")?.let(::parseDrawings) ?: emptyList()
            val activeDrawings = pruneExpiredDrawings(rawDrawings)
            val settings = root.optJSONObject("settings")?.let(::parseSettings) ?: fallback.settings

            if (!alreadyCleaned) {
                // One-time cleanup of prototype dummy entries while preserving user settings & accounts
                events = events.filterNot { it.id in protoEventIds }
                chores = chores.filterNot { it.id in protoChoreIds }
                redemptions = redemptions.filterNot { it.id in protoRedemptionIds }
                alerts = alerts.filterNot { it.id in protoAlertIds }
                keepLists = keepLists.filterNot { it.id in protoKeepListIds }
            }

            val loaded = fallback.copy(
                members = members,
                events = events,
                chores = chores,
                redemptions = redemptions,
                telegramAlerts = alerts,
                keepLists = keepLists,
                drawings = activeDrawings,
                settings = settings
            )
            if (!alreadyCleaned || activeDrawings.size != rawDrawings.size) {
                save(loaded)
            }
            loaded
        } catch (_: Exception) {
            fallback
        }
    }

    fun save(state: ZkylightState) {
        try {
            val root = JSONObject().apply {
                put("prototypeCleanedV1", true)
                put("members", serializeMembers(state.members))
                put("events", serializeEvents(state.events))
                put("chores", serializeChores(state.chores))
                put("redemptions", serializeRedemptions(state.redemptions))
                put("telegramAlerts", serializeAlerts(state.telegramAlerts.take(80)))
                put("keepLists", serializeKeepLists(state.keepLists))
                put("drawings", serializeDrawings(state.drawings))
                put("settings", serializeSettings(state.settings))
            }
            file.writeText(root.toString())
        } catch (_: Exception) {
            // Keep app resilient on disk errors
        }
    }

    fun reset(): ZkylightState {
        if (file.exists()) file.delete()
        if (legacyPrototypeFile.exists()) legacyPrototypeFile.delete()
        val seeded = SampleDataFactory.createInitialState()
        save(seeded)
        return seeded
    }

    private fun serializeMembers(list: List<FamilyMember>) = JSONArray().apply {
        list.forEach { m ->
            put(JSONObject().apply {
                put("id", m.id)
                put("name", m.name)
                put("role", m.role.name)
                put("colorHex", m.colorHex)
                put("emoji", m.emoji)
                put("stars", m.stars)
                put("calendarEmail", m.calendarEmail)
                put("calendarLinkType", m.calendarLinkType.name)
                if (m.googleAccountId != null) put("googleAccountId", m.googleAccountId)
                if (m.googleCalendarId != null) put("googleCalendarId", m.googleCalendarId)
                put("icalUrl", m.icalUrl)
            })
        }
    }

    private fun parseMembers(arr: JSONArray): List<FamilyMember> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        FamilyMember(
            id = o.getString("id"),
            name = o.getString("name"),
            role = runCatching { MemberRole.valueOf(o.getString("role")) }.getOrDefault(MemberRole.KID),
            colorHex = o.getLong("colorHex"),
            emoji = o.optString("emoji", "👤"),
            stars = o.optInt("stars", 0),
            calendarEmail = o.optString("calendarEmail", ""),
            calendarLinkType = runCatching {
                CalendarLinkType.valueOf(o.optString("calendarLinkType", CalendarLinkType.LOCAL_ONLY.name))
            }.getOrDefault(CalendarLinkType.LOCAL_ONLY),
            googleAccountId = o.optNullableString("googleAccountId"),
            googleCalendarId = o.optNullableString("googleCalendarId"),
            icalUrl = o.optString("icalUrl", "")
        )
    }

    private fun serializeEvents(list: List<CalendarEvent>) = JSONArray().apply {
        list.forEach { e ->
            put(JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("memberId", e.memberId)
                put("date", e.date.toString())
                put("startHour", e.startHour)
                put("startMinute", e.startMinute)
                put("endHour", e.endHour)
                put("endMinute", e.endMinute)
                put("isAllDay", e.isAllDay)
                put("location", e.location)
                put("notes", e.notes)
                put("syncStatus", e.syncStatus.name)
                if (e.externalId != null) put("externalId", e.externalId)
                if (e.googleAccountId != null) put("googleAccountId", e.googleAccountId)
                if (e.googleCalendarId != null) put("googleCalendarId", e.googleCalendarId)
                put("isReadOnly", e.isReadOnly)
            })
        }
    }

    private fun parseEvents(arr: JSONArray): List<CalendarEvent> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        CalendarEvent(
            id = o.getString("id"),
            title = o.getString("title"),
            memberId = o.getString("memberId"),
            date = LocalDate.parse(o.getString("date")),
            startHour = o.getInt("startHour"),
            startMinute = o.optInt("startMinute", 0),
            endHour = o.getInt("endHour"),
            endMinute = o.optInt("endMinute", 0),
            isAllDay = o.optBoolean("isAllDay", false),
            location = o.optString("location", ""),
            notes = o.optString("notes", ""),
            syncStatus = runCatching {
                SyncStatus.valueOf(o.optString("syncStatus", SyncStatus.LOCAL_ONLY.name))
            }.getOrDefault(SyncStatus.LOCAL_ONLY),
            externalId = o.optNullableString("externalId"),
            googleAccountId = o.optNullableString("googleAccountId"),
            googleCalendarId = o.optNullableString("googleCalendarId"),
            isReadOnly = o.optBoolean("isReadOnly", false)
        )
    }

    private fun serializeChores(list: List<Chore>) = JSONArray().apply {
        list.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("description", c.description)
                put("stars", c.stars)
                put("category", c.category)
                put("status", c.status.name)
                if (c.claimedById != null) put("claimedById", c.claimedById)
                if (c.completedAtMillis != null) put("completedAtMillis", c.completedAtMillis)
                put("repeatable", c.repeatable)
            })
        }
    }

    private fun parseChores(arr: JSONArray): List<Chore> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        Chore(
            id = o.getString("id"),
            title = o.getString("title"),
            description = o.optString("description", ""),
            stars = o.optInt("stars", 50),
            category = o.optString("category", "Household"),
            status = runCatching { ChoreStatus.valueOf(o.optString("status", ChoreStatus.AVAILABLE.name)) }
                .getOrDefault(ChoreStatus.AVAILABLE),
            claimedById = o.optNullableString("claimedById"),
            completedAtMillis = if (o.has("completedAtMillis") && !o.isNull("completedAtMillis")) o.getLong("completedAtMillis") else null,
            repeatable = o.optBoolean("repeatable", true)
        )
    }

    private fun serializeRedemptions(list: List<RedemptionRecord>) = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("kidId", r.kidId)
                put("kidName", r.kidName)
                put("starsSpent", r.starsSpent)
                put("rewardType", r.rewardType.name)
                put("rewardSummary", r.rewardSummary)
                put("timestampMillis", r.timestampMillis)
            })
        }
    }

    private fun parseRedemptions(arr: JSONArray): List<RedemptionRecord> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        RedemptionRecord(
            id = o.getString("id"),
            kidId = o.getString("kidId"),
            kidName = o.getString("kidName"),
            starsSpent = o.getInt("starsSpent"),
            rewardType = runCatching { RewardType.valueOf(o.getString("rewardType")) }.getOrDefault(RewardType.TABLET_TIME),
            rewardSummary = o.getString("rewardSummary"),
            timestampMillis = o.getLong("timestampMillis")
        )
    }

    private fun serializeAlerts(list: List<TelegramAlert>) = JSONArray().apply {
        list.forEach { a ->
            put(JSONObject().apply {
                put("id", a.id)
                put("message", a.message)
                put("timestampMillis", a.timestampMillis)
                put("deliveryStatus", a.deliveryStatus)
            })
        }
    }

    private fun parseAlerts(arr: JSONArray): List<TelegramAlert> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        TelegramAlert(
            id = o.getString("id"),
            message = o.getString("message"),
            timestampMillis = o.getLong("timestampMillis"),
            deliveryStatus = o.optString("deliveryStatus", "Not configured")
        )
    }

    private fun serializeKeepLists(list: List<KeepList>) = JSONArray().apply {
        list.forEach { l ->
            put(JSONObject().apply {
                put("id", l.id)
                put("title", l.title)
                put("colorHex", l.colorHex)
                put("pinnedToDashboard", l.pinnedToDashboard)
                put("syncStatus", l.syncStatus.name)
                put("items", JSONArray().apply {
                    l.items.forEach { item ->
                        put(JSONObject().apply {
                            put("id", item.id)
                            put("text", item.text)
                            put("checked", item.checked)
                        })
                    }
                })
            })
        }
    }

    private fun parseKeepLists(arr: JSONArray): List<KeepList> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val itemsArr = o.optJSONArray("items") ?: JSONArray()
        val items = (0 until itemsArr.length()).map { j ->
            val io = itemsArr.getJSONObject(j)
            KeepItem(
                id = io.getString("id"),
                text = io.getString("text"),
                checked = io.optBoolean("checked", false)
            )
        }
        KeepList(
            id = o.getString("id"),
            title = o.getString("title"),
            colorHex = o.optLong("colorHex", 0xFFFFF8E1),
            pinnedToDashboard = o.optBoolean("pinnedToDashboard", false),
            items = items,
            syncStatus = runCatching { SyncStatus.valueOf(o.optString("syncStatus", SyncStatus.LOCAL_ONLY.name)) }
                .getOrDefault(SyncStatus.LOCAL_ONLY)
        )
    }

    private fun serializeGoogleAccounts(list: List<GoogleAccountConfig>) = JSONArray().apply {
        list.forEach { acc ->
            put(JSONObject().apply {
                put("id", acc.id)
                put("email", acc.email)
                put("accessToken", acc.accessToken)
                put("refreshToken", acc.refreshToken)
                put("tokenExpiresAtMillis", acc.tokenExpiresAtMillis)
                put("calendars", JSONArray().apply {
                    acc.calendars.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("summary", c.summary)
                            put("primary", c.primary)
                            put("timeZone", c.timeZone)
                        })
                    }
                })
            })
        }
    }

    private fun parseGoogleAccounts(arr: JSONArray): List<GoogleAccountConfig> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val calArr = o.optJSONArray("calendars") ?: JSONArray()
        val cals = (0 until calArr.length()).map { j ->
            val co = calArr.getJSONObject(j)
            GoogleCalendarInfo(
                id = co.getString("id"),
                summary = co.optString("summary", co.getString("id")),
                primary = co.optBoolean("primary", false),
                timeZone = co.optString("timeZone", "")
            )
        }
        GoogleAccountConfig(
            id = o.getString("id"),
            email = o.getString("email"),
            accessToken = o.optString("accessToken", ""),
            refreshToken = o.optString("refreshToken", ""),
            tokenExpiresAtMillis = o.optLong("tokenExpiresAtMillis", 0L),
            calendars = cals
        )
    }

    private fun serializeDrawings(list: List<KidDrawing>) = JSONArray().apply {
        list.forEach { d ->
            put(JSONObject().apply {
                put("id", d.id)
                put("filePath", d.filePath)
                put("artistName", d.artistName)
                put("title", d.title)
                put("createdDate", d.createdDate.toString())
                put("createdAtMillis", d.createdAtMillis)
            })
        }
    }

    private fun parseDrawings(arr: JSONArray): List<KidDrawing> = (0 until arr.length()).mapNotNull { i ->
        runCatching {
            val o = arr.getJSONObject(i)
            KidDrawing(
                id = o.getString("id"),
                filePath = o.getString("filePath"),
                artistName = o.optString("artistName", ""),
                title = o.optString("title", ""),
                createdDate = LocalDate.parse(o.optString("createdDate", LocalDate.now().toString())),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
            )
        }.getOrNull()
    }

    private fun serializeSettings(s: AppSettings) = JSONObject().apply {
        put("parentPin", s.parentPin)
        put("googleClientId", s.googleClientId)
        put("googleClientSecret", s.googleClientSecret)
        put("googleAccounts", serializeGoogleAccounts(s.googleAccounts))
        put("calendarSyncIntervalMinutes", s.calendarSyncIntervalMinutes)
        put("lastCalendarSyncMillis", s.lastCalendarSyncMillis)
        put("calendarUseGoogleLocalTime", s.calendarUseGoogleLocalTime)
        put("calendarHourOffset", s.calendarHourOffset)
        put("showOrthodoxOldCalendar", s.showOrthodoxOldCalendar)
        put("telegramBotToken", s.telegramBotToken)
        put("telegramChatId", s.telegramChatId)
        put("telegramNotifyOnGrab", s.telegramNotifyOnGrab)
        put("telegramNotifyOnComplete", s.telegramNotifyOnComplete)
        put("telegramNotifyOnRedeem", s.telegramNotifyOnRedeem)
        put("telegramAllowInboundCommands", s.telegramAllowInboundCommands)
        put("telegramLastUpdateId", s.telegramLastUpdateId)
        put("telegramWebhookUrl", s.telegramWebhookUrl)
        put("enableImmichPhotos", s.enableImmichPhotos)
        put("immichUrl", s.immichUrl)
        put("immichApiKey", s.immichApiKey)
        put("enableGooglePhotos", s.enableGooglePhotos)
        put("googlePhotoAlbums", serializeExternalAlbums(s.googlePhotoAlbums))
        put("enableAmazonPhotos", s.enableAmazonPhotos)
        put("amazonPhotoAlbums", serializeExternalAlbums(s.amazonPhotoAlbums))
        put("selectedAlbumId", s.selectedAlbumId)
        put("selectedAlbumIds", JSONArray().apply { s.selectedAlbumIds.forEach { put(it) } })
        put("includeSelectedAlbum", s.includeSelectedAlbum)
        put("includeOnThisDay", s.includeOnThisDay)
        put("includeImmichVideos", s.includeImmichVideos)
        put("muteSlideshowVideos", s.muteSlideshowVideos)
        put("useRandomLibraryPhotos", s.useRandomLibraryPhotos)
        put("randomPhotoCount", s.randomPhotoCount)
        put("onlyIdentifiedFaces", s.onlyIdentifiedFaces)
        put("selectedPeopleIds", JSONArray().apply { s.selectedPeopleIds.forEach { put(it) } })
        put("lastRandomShuffleDate", s.lastRandomShuffleDate)
        put("slideshowWidgetStyle", s.slideshowWidgetStyle.name)
        put("slideshowFitMode", s.slideshowFitMode.name)
        put("screensaverMode", s.screensaverMode.name)
        put("flipClockStyle", s.flipClockStyle.name)
        put("flipClock24Hour", s.flipClock24Hour)
        put("flipClockShowSeconds", s.flipClockShowSeconds)
        put("calendarViewMode", s.calendarViewMode.name)
        put("lockedDestination", s.lockedDestination?.name ?: "")
        put("lockUnlockMethod", s.lockUnlockMethod.name)
        put("brandLogoIcon", s.brandLogoIcon.name)
        put("showListsModule", s.showListsModule)
        put("showDrawingModule", s.showDrawingModule)
        put("showWeatherModule", s.showWeatherModule)
        put("showSkiCamsModule", s.showSkiCamsModule)
        put("skiCamsRefreshMinutes", s.skiCamsRefreshMinutes)
        put("hubServerUrl", s.hubServerUrl)
        put("hubApiKey", s.hubApiKey)
        put("serverDashboardUrl", s.serverDashboardUrl)
        put("embyUrl", s.embyUrl)
        put("embyApiKey", s.embyApiKey)
        put("bookOrbitUrl", s.bookOrbitUrl)
        put("bookOrbitApiKey", s.bookOrbitApiKey)
        put("n8nUrl", s.n8nUrl)
        put("screensaverTimeoutMinutes", s.screensaverTimeoutMinutes)
        put("activeStartHour", s.activeStartHour)
        put("activeEndHour", s.activeEndHour)
        put("weatherCity", s.weatherCity)
        put("weatherLat", s.weatherLat)
        put("weatherLon", s.weatherLon)
        put("useFahrenheit", s.useFahrenheit)
        put("starsPer30Min", s.starsPer30Min)
        put("starsPer3Cad", s.starsPer3Cad)
        put("themePreset", s.themePreset.name)
    }

    private fun parseSettings(o: JSONObject): AppSettings {
        val def = AppSettings()
        return AppSettings(
            parentPin = o.optString("parentPin", def.parentPin),
            googleClientId = o.optString("googleClientId", def.googleClientId),
            googleClientSecret = o.optString("googleClientSecret", def.googleClientSecret),
            googleAccounts = o.optJSONArray("googleAccounts")?.let(::parseGoogleAccounts) ?: emptyList(),
            calendarSyncIntervalMinutes = o.optInt("calendarSyncIntervalMinutes", def.calendarSyncIntervalMinutes),
            lastCalendarSyncMillis = o.optLong("lastCalendarSyncMillis", def.lastCalendarSyncMillis),
            calendarUseGoogleLocalTime = o.optBoolean("calendarUseGoogleLocalTime", def.calendarUseGoogleLocalTime),
            calendarHourOffset = o.optInt("calendarHourOffset", def.calendarHourOffset),
            showOrthodoxOldCalendar = o.optBoolean("showOrthodoxOldCalendar", def.showOrthodoxOldCalendar),
            telegramBotToken = o.optString("telegramBotToken", def.telegramBotToken),
            telegramChatId = o.optString("telegramChatId", def.telegramChatId),
            telegramNotifyOnGrab = o.optBoolean("telegramNotifyOnGrab", def.telegramNotifyOnGrab),
            telegramNotifyOnComplete = o.optBoolean("telegramNotifyOnComplete", def.telegramNotifyOnComplete),
            telegramNotifyOnRedeem = o.optBoolean("telegramNotifyOnRedeem", def.telegramNotifyOnRedeem),
            telegramAllowInboundCommands = o.optBoolean("telegramAllowInboundCommands", def.telegramAllowInboundCommands),
            telegramLastUpdateId = o.optLong("telegramLastUpdateId", def.telegramLastUpdateId),
            telegramWebhookUrl = o.optString("telegramWebhookUrl", def.telegramWebhookUrl),
            enableImmichPhotos = o.optBoolean("enableImmichPhotos", def.enableImmichPhotos),
            immichUrl = o.optString("immichUrl", def.immichUrl),
            immichApiKey = o.optString("immichApiKey", def.immichApiKey),
            enableGooglePhotos = o.optBoolean("enableGooglePhotos", def.enableGooglePhotos),
            googlePhotoAlbums = o.optJSONArray("googlePhotoAlbums")?.let(::parseExternalAlbums) ?: emptyList(),
            enableAmazonPhotos = o.optBoolean("enableAmazonPhotos", def.enableAmazonPhotos),
            amazonPhotoAlbums = o.optJSONArray("amazonPhotoAlbums")?.let(::parseExternalAlbums) ?: emptyList(),
            selectedAlbumId = o.optString("selectedAlbumId", def.selectedAlbumId),
            selectedAlbumIds = o.optJSONArray("selectedAlbumIds")?.let { arr ->
                (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
            } ?: o.optString("selectedAlbumId", "").takeIf { it.isNotBlank() && it != "album_family_favs" }?.let { listOf(it) } ?: emptyList(),
            includeSelectedAlbum = o.optBoolean("includeSelectedAlbum", !o.optBoolean("useRandomLibraryPhotos", def.useRandomLibraryPhotos)),
            includeOnThisDay = o.optBoolean("includeOnThisDay", def.includeOnThisDay),
            includeImmichVideos = o.optBoolean("includeImmichVideos", def.includeImmichVideos),
            muteSlideshowVideos = o.optBoolean("muteSlideshowVideos", def.muteSlideshowVideos),
            useRandomLibraryPhotos = o.optBoolean("useRandomLibraryPhotos", def.useRandomLibraryPhotos),
            randomPhotoCount = o.optInt("randomPhotoCount", def.randomPhotoCount).coerceIn(10, 300),
            onlyIdentifiedFaces = o.optBoolean("onlyIdentifiedFaces", def.onlyIdentifiedFaces),
            selectedPeopleIds = o.optJSONArray("selectedPeopleIds")?.let { arr ->
                (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
            } ?: emptyList(),
            lastRandomShuffleDate = o.optString("lastRandomShuffleDate", def.lastRandomShuffleDate),
            slideshowWidgetStyle = runCatching {
                SlideshowWidgetStyle.valueOf(o.optString("slideshowWidgetStyle", def.slideshowWidgetStyle.name))
            }.getOrDefault(def.slideshowWidgetStyle),
            slideshowFitMode = runCatching {
                SlideshowFitMode.valueOf(o.optString("slideshowFitMode", def.slideshowFitMode.name))
            }.getOrDefault(def.slideshowFitMode),
            screensaverMode = runCatching {
                ScreensaverMode.valueOf(o.optString("screensaverMode", def.screensaverMode.name))
            }.getOrDefault(def.screensaverMode),
            flipClockStyle = runCatching {
                FlipClockStyle.valueOf(o.optString("flipClockStyle", def.flipClockStyle.name))
            }.getOrDefault(def.flipClockStyle),
            flipClock24Hour = o.optBoolean("flipClock24Hour", def.flipClock24Hour),
            flipClockShowSeconds = o.optBoolean("flipClockShowSeconds", def.flipClockShowSeconds),
            calendarViewMode = runCatching {
                CalendarViewMode.valueOf(o.optString("calendarViewMode", def.calendarViewMode.name))
            }.getOrDefault(def.calendarViewMode),
            lockedDestination = o.optString("lockedDestination", "").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { NavDestination.valueOf(raw) }.getOrNull()
            },
            lockUnlockMethod = runCatching {
                LockUnlockMethod.valueOf(o.optString("lockUnlockMethod", def.lockUnlockMethod.name))
            }.getOrDefault(def.lockUnlockMethod),
            brandLogoIcon = runCatching {
                BrandLogoIcon.valueOf(o.optString("brandLogoIcon", def.brandLogoIcon.name))
            }.getOrDefault(def.brandLogoIcon),
            showListsModule = o.optBoolean("showListsModule", def.showListsModule),
            showDrawingModule = o.optBoolean("showDrawingModule", def.showDrawingModule),
            showWeatherModule = o.optBoolean("showWeatherModule", def.showWeatherModule),
            showSkiCamsModule = o.optBoolean("showSkiCamsModule", def.showSkiCamsModule),
            skiCamsRefreshMinutes = o.optInt("skiCamsRefreshMinutes", def.skiCamsRefreshMinutes).coerceIn(5, 10),
            hubServerUrl = o.optString("hubServerUrl", def.hubServerUrl),
            hubApiKey = o.optString("hubApiKey", def.hubApiKey),
            serverDashboardUrl = o.optString("serverDashboardUrl", def.serverDashboardUrl),
            embyUrl = o.optString("embyUrl", def.embyUrl),
            embyApiKey = o.optString("embyApiKey", def.embyApiKey),
            bookOrbitUrl = o.optString("bookOrbitUrl", def.bookOrbitUrl),
            bookOrbitApiKey = o.optString("bookOrbitApiKey", def.bookOrbitApiKey),
            n8nUrl = o.optString("n8nUrl", def.n8nUrl),
            screensaverTimeoutMinutes = o.optInt("screensaverTimeoutMinutes", def.screensaverTimeoutMinutes),
            activeStartHour = o.optInt("activeStartHour", def.activeStartHour),
            activeEndHour = o.optInt("activeEndHour", def.activeEndHour),
            weatherCity = o.optString("weatherCity", def.weatherCity),
            weatherLat = o.optDouble("weatherLat", def.weatherLat),
            weatherLon = o.optDouble("weatherLon", def.weatherLon),
            useFahrenheit = o.optBoolean("useFahrenheit", def.useFahrenheit),
            starsPer30Min = o.optInt("starsPer30Min", def.starsPer30Min),
            starsPer3Cad = o.optInt("starsPer3Cad", def.starsPer3Cad),
            themePreset = runCatching {
                AppThemePreset.valueOf(o.optString("themePreset", def.themePreset.name))
            }.getOrDefault(def.themePreset)
        )
    }

    private fun serializeExternalAlbums(list: List<ExternalPhotoAlbumLink>) = JSONArray().apply {
        list.forEach { a ->
            put(JSONObject().apply {
                put("id", a.id)
                put("name", a.name)
                put("url", a.url)
                put("enabled", a.enabled)
            })
        }
    }

    private fun parseExternalAlbums(arr: JSONArray): List<ExternalPhotoAlbumLink> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val url = o.optString("url", "").trim()
            if (url.isBlank()) return@mapNotNull null
            ExternalPhotoAlbumLink(
                id = o.optString("id", "").ifBlank { "ext_$i" },
                name = o.optString("name", ""),
                url = url,
                enabled = o.optBoolean("enabled", true)
            )
        }

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null
}
