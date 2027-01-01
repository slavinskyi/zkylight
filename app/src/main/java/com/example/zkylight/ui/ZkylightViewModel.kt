package com.example.zkylight.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.zkylight.data.CloudPhotosService
import com.example.zkylight.data.DetectedTelegramChat
import com.example.zkylight.data.GoogleAuthResult
import com.example.zkylight.data.GoogleCalendarService
import com.example.zkylight.data.ImmichService
import com.example.zkylight.data.KeepBridgeService
import com.example.zkylight.data.MediaUpdatesService
import com.example.zkylight.data.OrthodoxCalendarService
import com.example.zkylight.data.ServerHealthMonitor
import com.example.zkylight.data.SkiResortsService
import com.example.zkylight.data.TelegramInboundCommand
import com.example.zkylight.data.TelegramService
import com.example.zkylight.data.TokenRefreshResult
import com.example.zkylight.data.WeatherClient
import com.example.zkylight.data.ZkylightLocalStore
import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.BrandLogoIcon
import com.example.zkylight.model.CalendarEvent
import com.example.zkylight.model.CalendarLinkType
import com.example.zkylight.model.CalendarViewMode
import com.example.zkylight.model.Chore
import com.example.zkylight.model.ChoreStatus
import com.example.zkylight.model.ExternalPhotoAlbumLink
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.KeepItem
import com.example.zkylight.model.KeepList
import com.example.zkylight.model.KidDrawing
import com.example.zkylight.model.MemberRole
import com.example.zkylight.model.NavDestination
import com.example.zkylight.model.PhotoAlbum
import com.example.zkylight.model.PhotoMemory
import com.example.zkylight.model.PhotoSourceType
import com.example.zkylight.model.RedemptionRecord
import com.example.zkylight.model.RewardType
import com.example.zkylight.model.SlideshowFitMode
import com.example.zkylight.model.SlideshowWidgetStyle
import com.example.zkylight.model.SyncStatus
import com.example.zkylight.model.TelegramAlert
import com.example.zkylight.model.ZkylightState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

class ZkylightViewModel(application: Application) : AndroidViewModel(application) {

    private val store = ZkylightLocalStore(application.applicationContext)

    private val _state = MutableStateFlow(store.loadOrSeed())
    val state: StateFlow<ZkylightState> = _state.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private var pendingSaveJob: Job? = null
    private var lastNotifiedCalendarAuthWarning: String? = null

    init {
        refreshWeather()
        startAutoCalendarSyncLoop()
        startKeepAndImmichSyncLoops()
        startServiceHealthLoop()
        startWeatherRefreshLoop()
        startTelegramCommandPollingLoop()
        startMediaUpdatesLoop()
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(message: String) {
        _bannerMessage.value = message
    }

    private fun mutateAndSave(transform: (ZkylightState) -> ZkylightState) {
        var snapshot: ZkylightState? = null
        _state.update { current ->
            val updated = transform(current)
            snapshot = updated
            updated
        }
        val toSave = snapshot ?: return
        // Offload JSON serialization & flash I/O off the Main Thread (debounced slightly)
        pendingSaveJob?.cancel()
        pendingSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(120L)
            store.save(toSave)
        }
    }

    private fun startAutoCalendarSyncLoop() {
        viewModelScope.launch {
            // Sync Orthodox Old Calendar feasts on launch if enabled
            if (_state.value.settings.showOrthodoxOldCalendar) {
                syncOrthodoxOldCalendar(silent = true)
            }
            // Sync immediately on launch if any profile has Google Calendar or iCal configured
            if (hasAnyLinkedCalendar(_state.value.members)) {
                syncAllCalendars(silent = true)
            }
            while (true) {
                val intervalMins = _state.value.settings.calendarSyncIntervalMinutes.coerceAtLeast(2)
                delay(intervalMins * 60_000L)
                if (hasAnyLinkedCalendar(_state.value.members)) {
                    syncAllCalendars(silent = true)
                }
            }
        }
    }

    private fun resolveOrthodoxOwnerMemberId(members: List<FamilyMember>): String =
        members.firstOrNull { it.role == MemberRole.FAMILY }?.id
            ?: members.firstOrNull()?.id
            ?: "family"

    fun syncOrthodoxOldCalendar(silent: Boolean = false) {
        val enabled = _state.value.settings.showOrthodoxOldCalendar
        if (!enabled) {
            mutateAndSave { s ->
                s.copy(
                    events = s.events.filterNot { it.id.startsWith(OrthodoxCalendarService.EVENT_ID_PREFIX) }
                )
            }
            if (!silent) showBanner("Orthodox Old Calendar feasts hidden")
            return
        }
        viewModelScope.launch {
            val ownerId = resolveOrthodoxOwnerMemberId(_state.value.members)
            val nowYear = LocalDate.now().year
            val res = OrthodoxCalendarService.fetchMajorFeasts(
                memberId = ownerId,
                years = listOf(nowYear, nowYear + 1)
            )
            mutateAndSave { s ->
                val withoutOld = s.events.filterNot { it.id.startsWith(OrthodoxCalendarService.EVENT_ID_PREFIX) }
                s.copy(events = (withoutOld + res.events).distinctBy { it.id })
            }
            if (!silent) {
                showBanner("Orthodox Old Calendar synced (${res.totalCount} feasts via orthocal.info)")
            }
        }
    }

    private fun hasAnyLinkedCalendar(members: List<FamilyMember>): Boolean = members.any { m ->
        (m.calendarLinkType == CalendarLinkType.GOOGLE_OAUTH && !m.googleAccountId.isNullOrBlank() && !m.googleCalendarId.isNullOrBlank()) ||
            (m.calendarLinkType == CalendarLinkType.ICAL_URL && m.icalUrl.isNotBlank())
    }

    private fun startTelegramCommandPollingLoop() {
        viewModelScope.launch {
            while (true) {
                val cfg = _state.value.settings
                if (cfg.telegramAllowInboundCommands && cfg.telegramBotToken.isNotBlank() && cfg.telegramChatId.isNotBlank()) {
                    val poll = TelegramService.pollInboundCommands(
                        botToken = cfg.telegramBotToken,
                        allowedChatId = cfg.telegramChatId,
                        lastUpdateId = cfg.telegramLastUpdateId
                    )
                    if (poll != null && poll.httpCode in 200..299 && poll.latestUpdateId > cfg.telegramLastUpdateId) {
                        mutateAndSave { s ->
                            s.copy(settings = s.settings.copy(telegramLastUpdateId = poll.latestUpdateId))
                        }
                        poll.commands.forEach { cmd -> handleTelegramCommand(cmd) }
                    }
                }
                delay(10_000L)
            }
        }
    }

    private fun handleTelegramCommand(cmd: TelegramInboundCommand) {
        val cfg = _state.value.settings
        val replyText = when (cmd) {
            is TelegramInboundCommand.AddChore -> {
                val addedTitles = parseCommaSeparatedChoreTitles(cmd.title)
                addChore(cmd.title, "Added via Telegram", cmd.stars, cmd.category)
                if (addedTitles.size > 1) {
                    buildString {
                        appendLine("✅ Added ${addedTitles.size} chores to Zkylight Chores for Grabs (+${cmd.stars} ⭐ • ${cmd.category}):")
                        addedTitles.forEach { appendLine("• $it") }
                    }.trim()
                } else {
                    val single = addedTitles.firstOrNull() ?: cmd.title.trim()
                    "✅ Added to Zkylight Chores for Grabs:\n• $single (+${cmd.stars} ⭐ • ${cmd.category})"
                }
            }
            TelegramInboundCommand.ListChores -> {
                val open = _state.value.chores.filter { it.status == ChoreStatus.AVAILABLE }
                val claimed = _state.value.chores.filter { it.status == ChoreStatus.CLAIMED }
                buildString {
                    appendLine("📋 Zkylight Chores:")
                    if (open.isEmpty() && claimed.isEmpty()) {
                        append("No active chores right now. Add one with: /addchore Empty dishwasher 100")
                    } else {
                        if (open.isNotEmpty()) {
                            appendLine("Open for grabs:")
                            open.forEach { appendLine("• ${it.title} (+${it.stars} ⭐)") }
                        }
                        if (claimed.isNotEmpty()) {
                            appendLine("In progress:")
                            val byId = _state.value.members.associateBy { it.id }
                            claimed.forEach {
                                val who = byId[it.claimedById]?.name ?: "Kid"
                                appendLine("• ${it.title} — $who")
                            }
                        }
                    }
                }.trim()
            }
            TelegramInboundCommand.ListStars -> {
                val kids = _state.value.members.filter { it.role == MemberRole.KID }
                buildString {
                    appendLine("⭐ Family Star Balances:")
                    kids.forEach { kid ->
                        val mins = cfg.starsToMinutes(kid.stars)
                        val usd = String.format(Locale.US, "$%.2f", cfg.starsToCad(kid.stars))
                        appendLine("• ${kid.emoji} ${kid.name}: ${kid.stars} ⭐ ($mins min / $usd USD)")
                    }
                }.trim()
            }
            TelegramInboundCommand.Help -> {
                "🤖 Zkylight Bot Commands:\n" +
                    "/addchore <Title> <Stars> — Add chore (or comma-separated: /addchore Dishes, Vacuum 100)\n" +
                    "/chore <Title> | <Stars> | <Category> — Add categorized chore\n" +
                    "/chores — List open & in-progress chores\n" +
                    "/stars — Check kids' star balances"
            }
        }
        viewModelScope.launch {
            TelegramService.sendBotMessage(cfg.telegramBotToken, cfg.telegramChatId, replyText)
        }
    }

    fun setCalendarViewMode(mode: CalendarViewMode) {
        if (_state.value.settings.calendarViewMode == mode) return
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(calendarViewMode = mode))
        }
    }

    private fun startMediaUpdatesLoop() {
        viewModelScope.launch {
            // Pull latest movies & books on startup, then every 3 hours
            syncMediaUpdates(silent = true)
            while (true) {
                delay(3 * 60 * 60_000L)
                syncMediaUpdates(silent = true)
            }
        }
    }

    fun syncMediaUpdates(silent: Boolean = false) {
        if (_state.value.isSyncingMedia) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncingMedia = true) }
            val result = MediaUpdatesService.fetchAllLatest(_state.value.settings)
            _state.update {
                it.copy(
                    embyLatest = result.embyItems,
                    bookOrbitLatest = result.bookOrbitItems,
                    isSyncingMedia = false,
                    mediaSyncStatusText = result.summary
                )
            }
            if (!silent) showBanner(result.summary)
        }
    }

    fun testAndSyncMedia(
        embyUrl: String,
        embyApiKey: String,
        bookOrbitUrl: String,
        bookOrbitApiKey: String,
        onResult: (String) -> Unit
    ) {
        mutateAndSave { s ->
            s.copy(
                settings = s.settings.copy(
                    embyUrl = embyUrl.trim(),
                    embyApiKey = embyApiKey.trim(),
                    bookOrbitUrl = bookOrbitUrl.trim(),
                    bookOrbitApiKey = bookOrbitApiKey.trim()
                )
            )
        }
        viewModelScope.launch {
            _state.update { it.copy(isSyncingMedia = true) }
            val result = MediaUpdatesService.fetchAllLatest(_state.value.settings)
            _state.update {
                it.copy(
                    embyLatest = result.embyItems,
                    bookOrbitLatest = result.bookOrbitItems,
                    isSyncingMedia = false,
                    mediaSyncStatusText = result.summary
                )
            }
            showBanner(result.summary)
            onResult(result.summary)
        }
    }

    private fun startServiceHealthLoop() {
        viewModelScope.launch {
            while (true) {
                refreshServiceStatuses()
                delay(60_000L)
            }
        }
    }

    fun refreshServiceStatuses() {
        if (_state.value.isCheckingServices) return
        viewModelScope.launch {
            _state.update { it.copy(isCheckingServices = true) }
            val statuses = ServerHealthMonitor.checkAllServices(_state.value.settings)
            _state.update { it.copy(serviceStatuses = statuses, isCheckingServices = false) }
        }
    }

    private fun startWeatherRefreshLoop() {
        viewModelScope.launch {
            while (true) {
                delay(30 * 60_000L)
                refreshWeather()
            }
        }
    }

    fun refreshWeather() {
        viewModelScope.launch {
            val s = _state.value.settings
            if (s.weatherCity.isBlank()) return@launch
            val live = WeatherClient.fetchWeather(
                cityName = s.weatherCity,
                lat = s.weatherLat,
                lon = s.weatherLon,
                includeFullForecast = s.showWeatherModule
            )
            if (live != null) {
                _state.update { it.copy(weather = live) }
            }
        }
    }

    fun setWeatherUnit(useFahrenheit: Boolean) {
        if (_state.value.settings.useFahrenheit == useFahrenheit) return
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(useFahrenheit = useFahrenheit))
        }
    }

    fun searchWeatherCities(query: String, onResult: (List<com.example.zkylight.model.WeatherCityMatch>) -> Unit) {
        viewModelScope.launch {
            val matches = WeatherClient.searchCities(query)
            onResult(matches)
        }
    }

    // --- Rockies Ski Resort Webcams & Snowfall ---

    fun refreshSkiResorts() {
        if (_state.value.isSyncingSkiCams) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncingSkiCams = true) }
            try {
                val base = _state.value.skiResorts.ifEmpty { SkiResortsService.DEFAULT_RESORTS }
                val updated = SkiResortsService.fetchAllResortConditions(base)
                _state.update {
                    it.copy(
                        skiResorts = updated,
                        isSyncingSkiCams = false,
                        skiCamsRefreshNonce = System.currentTimeMillis()
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isSyncingSkiCams = false,
                        skiCamsRefreshNonce = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    fun setSkiCamsRefreshMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 10)
        if (_state.value.settings.skiCamsRefreshMinutes == clamped) return
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(skiCamsRefreshMinutes = clamped))
        }
    }

    // --- Profile Management (Real Configuration) ---

    fun upsertMember(member: FamilyMember) {
        mutateAndSave { s ->
            val exists = s.members.any { it.id == member.id }
            val updated = if (exists) {
                s.members.map { if (it.id == member.id) member else it }
            } else {
                s.members + member
            }
            s.copy(members = updated)
        }
        showBanner("Saved profile '${member.name}'")
        if (member.calendarLinkType != CalendarLinkType.LOCAL_ONLY) {
            syncAllCalendars(silent = false)
        }
    }

    fun deleteMember(memberId: String) {
        val target = _state.value.members.find { it.id == memberId } ?: return
        mutateAndSave { s ->
            s.copy(
                members = s.members.filterNot { it.id == memberId },
                events = s.events.filterNot { it.memberId == memberId }
            )
        }
        showBanner("Removed profile '${target.name}'")
    }

    // --- Google Calendar OAuth & Live Sync ---

    fun connectGoogleAccountViaBrowser(
        clientId: String,
        clientSecret: String,
        onOpenBrowserUrl: (String) -> Unit,
        onComplete: (Boolean, String) -> Unit
    ) {
        // Persist client credentials immediately so they aren't lost
        mutateAndSave { s ->
            s.copy(
                settings = s.settings.copy(
                    googleClientId = clientId.trim(),
                    googleClientSecret = clientSecret.trim()
                )
            )
        }
        viewModelScope.launch {
            when (val result = GoogleCalendarService.signInWithLoopbackBrowser(clientId, clientSecret, onOpenBrowserUrl)) {
                is GoogleAuthResult.Success -> {
                    saveConnectedGoogleAccount(result.account)
                    onComplete(true, "Connected ${result.account.email} (${result.account.calendars.size} calendars)")
                }
                is GoogleAuthResult.Failure -> {
                    onComplete(false, result.error)
                }
            }
        }
    }

    fun connectGoogleAccountWithRefreshToken(
        clientId: String,
        clientSecret: String,
        refreshToken: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        mutateAndSave { s ->
            s.copy(
                settings = s.settings.copy(
                    googleClientId = clientId.trim(),
                    googleClientSecret = clientSecret.trim()
                )
            )
        }
        viewModelScope.launch {
            when (val result = GoogleCalendarService.connectWithRefreshToken(clientId, clientSecret, refreshToken)) {
                is GoogleAuthResult.Success -> {
                    saveConnectedGoogleAccount(result.account)
                    onComplete(true, "Connected ${result.account.email} (${result.account.calendars.size} calendars)")
                }
                is GoogleAuthResult.Failure -> {
                    onComplete(false, result.error)
                }
            }
        }
    }

    private fun saveConnectedGoogleAccount(account: com.example.zkylight.model.GoogleAccountConfig) {
        mutateAndSave { s ->
            val prior = s.settings.googleAccounts.find { it.email.equals(account.email, ignoreCase = true) }
            val mergedAccount = if (prior != null) account.copy(id = prior.id) else account
            val existing = s.settings.googleAccounts.filterNot { it.email.equals(account.email, ignoreCase = true) }
            s.copy(
                settings = s.settings.copy(
                    googleAccounts = existing + mergedAccount
                ),
                calendarAuthWarning = null
            )
        }
        lastNotifiedCalendarAuthWarning = null
        showBanner("Google Account ${account.email} connected!")
        syncAllCalendars(silent = true)
    }

    fun removeGoogleAccount(accountId: String) {
        mutateAndSave { s ->
            s.copy(
                settings = s.settings.copy(
                    googleAccounts = s.settings.googleAccounts.filterNot { it.id == accountId }
                ),
                members = s.members.map { m ->
                    if (m.googleAccountId == accountId) {
                        m.copy(
                            calendarLinkType = CalendarLinkType.LOCAL_ONLY,
                            googleAccountId = null,
                            googleCalendarId = null
                        )
                    } else m
                },
                calendarAuthWarning = null
            )
        }
        lastNotifiedCalendarAuthWarning = null
        showBanner("Google Account disconnected")
    }

    fun refreshAccountCalendars(accountId: String) {
        viewModelScope.launch {
            val s = _state.value.settings
            val acc = s.googleAccounts.find { it.id == accountId } ?: return@launch
            when (val res = GoogleCalendarService.ensureFreshAccountDetailed(acc, s.googleClientId, s.googleClientSecret)) {
                is TokenRefreshResult.ExpiredOrRevoked -> {
                    _state.update { it.copy(calendarAuthWarning = res.reason, calendarSyncStatusText = res.reason) }
                    showBanner("⚠️ ${res.reason}")
                }
                is TokenRefreshResult.NetworkError -> {
                    showBanner("Could not reach Google to refresh ${acc.email}: ${res.reason}")
                }
                is TokenRefreshResult.Fresh -> {
                    val cals = GoogleCalendarService.fetchCalendarList(res.account.accessToken)
                    val updated = res.account.copy(calendars = cals)
                    mutateAndSave { st ->
                        st.copy(
                            settings = st.settings.copy(
                                googleAccounts = st.settings.googleAccounts.map { if (it.id == accountId) updated else it }
                            ),
                            calendarAuthWarning = null
                        )
                    }
                    lastNotifiedCalendarAuthWarning = null
                    showBanner("Found ${cals.size} calendars for ${acc.email}")
                }
            }
        }
    }

    fun syncAllCalendars(silent: Boolean = false) {
        if (_state.value.isSyncingCalendar) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncingCalendar = true, calendarSyncStatusText = "Syncing calendars...") }

            val snapshot = _state.value
            val startDate = LocalDate.now().minusDays(30)
            val endDate = LocalDate.now().plusDays(90)

            val updatedAccounts = snapshot.settings.googleAccounts.associateBy { it.id }.toMutableMap()
            val syncedMemberIds = mutableSetOf<String>()
            val fetchedRemoteEvents = mutableListOf<CalendarEvent>()
            val authWarnings = mutableListOf<String>()
            var networkErrors = 0

            for (member in snapshot.members) {
                when (member.calendarLinkType) {
                    CalendarLinkType.GOOGLE_OAUTH -> {
                        val accId = member.googleAccountId
                        val calId = member.googleCalendarId
                        if (accId.isNullOrBlank() || calId.isNullOrBlank()) continue
                        val acc = updatedAccounts[accId] ?: continue
                        when (val refreshRes = GoogleCalendarService.ensureFreshAccountDetailed(
                            acc,
                            snapshot.settings.googleClientId,
                            snapshot.settings.googleClientSecret
                        )) {
                            is TokenRefreshResult.Fresh -> {
                                updatedAccounts[accId] = refreshRes.account
                                val fetchRes = GoogleCalendarService.fetchGoogleEventsDetailed(
                                    account = refreshRes.account,
                                    calendarId = calId,
                                    memberId = member.id,
                                    startDate = startDate,
                                    endDate = endDate,
                                    useGoogleLocalTime = snapshot.settings.calendarUseGoogleLocalTime,
                                    hourOffset = snapshot.settings.calendarHourOffset
                                )
                                if (fetchRes.authError != null) {
                                    if (fetchRes.authError !in authWarnings) authWarnings += fetchRes.authError
                                } else {
                                    fetchedRemoteEvents += fetchRes.events
                                    syncedMemberIds += member.id
                                }
                            }
                            is TokenRefreshResult.ExpiredOrRevoked -> {
                                if (refreshRes.reason !in authWarnings) authWarnings += refreshRes.reason
                            }
                            is TokenRefreshResult.NetworkError -> {
                                networkErrors++
                            }
                        }
                    }

                    CalendarLinkType.ICAL_URL -> {
                        if (member.icalUrl.isBlank()) continue
                        val evs = GoogleCalendarService.fetchIcalEvents(
                            icalUrl = member.icalUrl,
                            memberId = member.id,
                            startDate = startDate,
                            endDate = endDate,
                            useSourceLocalTime = snapshot.settings.calendarUseGoogleLocalTime,
                            hourOffset = snapshot.settings.calendarHourOffset
                        )
                        fetchedRemoteEvents += evs
                        syncedMemberIds += member.id
                    }

                    CalendarLinkType.LOCAL_ONLY -> Unit
                }
            }

            val orthodoxEvents = if (snapshot.settings.showOrthodoxOldCalendar) {
                val ownerId = resolveOrthodoxOwnerMemberId(snapshot.members)
                val nowYear = LocalDate.now().year
                OrthodoxCalendarService.fetchMajorFeasts(
                    memberId = ownerId,
                    years = listOf(nowYear, nowYear + 1)
                ).events
            } else {
                emptyList()
            }

            val primaryAuthWarning = authWarnings.firstOrNull()

            mutateAndSave { s ->
                // Keep events belonging to unlinked/failed members + any pending local events not yet pushed
                val retainedEvents = s.events.filter { ev ->
                    !ev.id.startsWith(OrthodoxCalendarService.EVENT_ID_PREFIX) &&
                        (ev.memberId !in syncedMemberIds || ev.syncStatus == SyncStatus.PENDING_SYNC)
                }
                val combined = (retainedEvents + fetchedRemoteEvents + orthodoxEvents).distinctBy { it.id }
                val orthodoxSuffix = if (orthodoxEvents.isNotEmpty()) " + ${orthodoxEvents.size} Orthodox feasts" else ""
                val statusText = when {
                    primaryAuthWarning != null -> "⚠️ $primaryAuthWarning"
                    syncedMemberIds.isEmpty() && networkErrors > 0 -> "Calendar sync offline (will retry automatically)"
                    syncedMemberIds.isEmpty() && orthodoxEvents.isEmpty() -> "No remote calendars linked yet"
                    syncedMemberIds.isEmpty() -> "Synced ${orthodoxEvents.size} Orthodox Old Calendar feasts"
                    networkErrors > 0 -> "Synced ${fetchedRemoteEvents.size} events$orthodoxSuffix ($networkErrors network warning)"
                    else -> "Synced ${fetchedRemoteEvents.size} events from ${syncedMemberIds.size} calendar(s)$orthodoxSuffix"
                }
                s.copy(
                    events = combined,
                    settings = s.settings.copy(
                        googleAccounts = s.settings.googleAccounts.map { updatedAccounts[it.id] ?: it },
                        lastCalendarSyncMillis = System.currentTimeMillis()
                    ),
                    isSyncingCalendar = false,
                    calendarSyncStatusText = statusText,
                    calendarAuthWarning = primaryAuthWarning
                )
            }

            if (primaryAuthWarning != null) {
                val isNewAlert = primaryAuthWarning != lastNotifiedCalendarAuthWarning
                if (isNewAlert || !silent) {
                    showBanner("⚠️ $primaryAuthWarning")
                }
                if (isNewAlert) {
                    lastNotifiedCalendarAuthWarning = primaryAuthWarning
                    val cfg = _state.value.settings
                    if (cfg.telegramBotToken.isNotBlank() && cfg.telegramChatId.isNotBlank()) {
                        TelegramService.sendBotMessage(
                            cfg.telegramBotToken,
                            cfg.telegramChatId,
                            "⚠️ Zkylight Calendar Alert: $primaryAuthWarning"
                        )
                    }
                }
            } else {
                if (syncedMemberIds.isNotEmpty()) {
                    lastNotifiedCalendarAuthWarning = null
                }
                if (!silent) {
                    showBanner(_state.value.calendarSyncStatusText)
                }
            }
        }
    }

    fun clearLocalSampleEvents() {
        mutateAndSave { s ->
            s.copy(events = s.events.filter { it.externalId != null })
        }
        showBanner("Cleared local sample events")
    }

    // --- Calendar Event CRUD (with Real 2-Way Google Calendar Push!) ---

    fun upsertEvent(event: CalendarEvent) {
        val current = _state.value
        val member = current.members.find { it.id == event.memberId }
        val isGoogleLinked = member != null &&
            member.calendarLinkType == CalendarLinkType.GOOGLE_OAUTH &&
            !member.googleAccountId.isNullOrBlank() &&
            !member.googleCalendarId.isNullOrBlank()

        val initialMarked = event.copy(
            syncStatus = if (isGoogleLinked) SyncStatus.PENDING_SYNC else SyncStatus.LOCAL_ONLY,
            googleAccountId = if (isGoogleLinked) member!!.googleAccountId else event.googleAccountId,
            googleCalendarId = if (isGoogleLinked) member!!.googleCalendarId else event.googleCalendarId
        )

        mutateAndSave { s ->
            val exists = s.events.any { it.id == initialMarked.id }
            val updatedEvents = if (exists) {
                s.events.map { if (it.id == initialMarked.id) initialMarked else it }
            } else {
                s.events + initialMarked
            }
            s.copy(events = updatedEvents)
        }

        if (!isGoogleLinked) {
            showBanner("Saved '${event.title}' locally")
            return
        }

        // Push directly to Google Calendar via REST API v3!
        viewModelScope.launch {
            val s = _state.value.settings
            val accId = member!!.googleAccountId!!
            val calId = member.googleCalendarId!!
            val acc = s.googleAccounts.find { it.id == accId } ?: return@launch
            val fresh = GoogleCalendarService.ensureFreshAccount(acc, s.googleClientId, s.googleClientSecret)
            if (fresh == null) {
                showBanner("Saved locally — Google token needs reconnect")
                return@launch
            }

            val calTz = fresh.calendars.find { it.id == calId }?.timeZone.orEmpty()
            val existingExtId = initialMarked.externalId
            if (existingExtId != null) {
                val ok = GoogleCalendarService.pushUpdateEvent(
                    accessToken = fresh.accessToken,
                    calendarId = calId,
                    externalId = existingExtId,
                    event = initialMarked,
                    calendarTimeZone = calTz,
                    useGoogleLocalTime = s.calendarUseGoogleLocalTime,
                    hourOffset = s.calendarHourOffset
                )
                if (ok) {
                    mutateAndSave { st ->
                        st.copy(
                            events = st.events.map {
                                if (it.id == initialMarked.id) it.copy(syncStatus = SyncStatus.SYNCED) else it
                            }
                        )
                    }
                    showBanner("Updated '${event.title}' on Google Calendar")
                } else {
                    showBanner("Saved locally — Google update failed")
                }
            } else {
                val createdExtId = GoogleCalendarService.pushCreateEvent(
                    accessToken = fresh.accessToken,
                    calendarId = calId,
                    event = initialMarked,
                    calendarTimeZone = calTz,
                    useGoogleLocalTime = s.calendarUseGoogleLocalTime,
                    hourOffset = s.calendarHourOffset
                )
                if (createdExtId != null) {
                    mutateAndSave { st ->
                        st.copy(
                            events = st.events.map {
                                if (it.id == initialMarked.id) {
                                    it.copy(
                                        externalId = createdExtId,
                                        syncStatus = SyncStatus.SYNCED,
                                        googleAccountId = accId,
                                        googleCalendarId = calId
                                    )
                                } else it
                            }
                        )
                    }
                    showBanner("Created '${event.title}' on Google Calendar!")
                } else {
                    showBanner("Saved locally — Google push failed")
                }
            }
        }
    }

    fun deleteEvent(eventId: String) {
        val target = _state.value.events.find { it.id == eventId }
        mutateAndSave { s ->
            s.copy(events = s.events.filterNot { it.id == eventId })
        }
        if (target?.externalId != null && !target.googleAccountId.isNullOrBlank() && !target.googleCalendarId.isNullOrBlank()) {
            viewModelScope.launch {
                val s = _state.value.settings
                val acc = s.googleAccounts.find { it.id == target.googleAccountId } ?: return@launch
                val fresh = GoogleCalendarService.ensureFreshAccount(acc, s.googleClientId, s.googleClientSecret) ?: return@launch
                val ok = GoogleCalendarService.pushDeleteEvent(fresh.accessToken, target.googleCalendarId, target.externalId)
                showBanner(if (ok) "Deleted from Google Calendar" else "Removed locally (Google delete failed)")
            }
        } else {
            showBanner("Event removed")
        }
    }

    // --- Telegram Bot Configuration Helpers ---

    fun detectTelegramChatId(botToken: String, onResult: (Result<DetectedTelegramChat>) -> Unit) {
        viewModelScope.launch {
            val res = TelegramService.detectLatestChatId(botToken)
            res.onSuccess { detected ->
                mutateAndSave { s ->
                    s.copy(
                        settings = s.settings.copy(
                            telegramBotToken = botToken.trim(),
                            telegramChatId = detected.chatId
                        )
                    )
                }
                showBanner("Detected Telegram chat: ${detected.displayName} (${detected.chatId})")
            }.onFailure { err ->
                showBanner(err.message ?: "Could not detect Chat ID")
            }
            onResult(res)
        }
    }

    fun sendTestTelegramMessage(botToken: String, chatId: String, onResult: (Boolean, String) -> Unit) {
        mutateAndSave { s ->
            s.copy(
                settings = s.settings.copy(
                    telegramBotToken = botToken.trim(),
                    telegramChatId = chatId.trim()
                )
            )
        }
        viewModelScope.launch {
            val (ok, msg) = TelegramService.sendBotMessage(
                botToken = botToken,
                chatId = chatId,
                text = "👋 Zkylight is connected! Family chore & reward notifications will appear here."
            )
            showBanner(msg)
            onResult(ok, msg)
        }
    }

    fun pollTelegramNow(botToken: String, chatId: String, onResult: (Boolean, String) -> Unit) {
        val cleanToken = botToken.trim()
        val cleanChat = chatId.trim()
        mutateAndSave { s ->
            s.copy(
                settings = s.settings.copy(
                    telegramBotToken = cleanToken,
                    telegramChatId = cleanChat,
                    telegramAllowInboundCommands = true
                )
            )
        }
        viewModelScope.launch {
            val currentOffset = _state.value.settings.telegramLastUpdateId
            val poll = TelegramService.pollInboundCommands(
                botToken = cleanToken,
                allowedChatId = cleanChat,
                lastUpdateId = currentOffset
            )
            if (poll == null) {
                val msg = "Enter both Bot Token and Chat ID first."
                showBanner(msg)
                onResult(false, msg)
                return@launch
            }
            if (poll.httpCode in 200..299 && poll.latestUpdateId > currentOffset) {
                mutateAndSave { s ->
                    s.copy(settings = s.settings.copy(telegramLastUpdateId = poll.latestUpdateId))
                }
                poll.commands.forEach { cmd -> handleTelegramCommand(cmd) }
            }
            val ok = poll.httpCode in 200..299
            showBanner(poll.statusMessage)
            onResult(ok, poll.statusMessage)
        }
    }

    fun clearTelegramWebhook(botToken: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val (ok, msg) = TelegramService.clearWebhook(botToken)
            showBanner(msg)
            onResult(ok, msg)
        }
    }

    private fun fireTelegramNotification(
        eventType: String,
        messageText: String,
        kidName: String,
        detail: String,
        stars: Int
    ) {
        val currentSettings = _state.value.settings
        val hasTarget = (currentSettings.telegramBotToken.isNotBlank() && currentSettings.telegramChatId.isNotBlank()) ||
            currentSettings.telegramWebhookUrl.isNotBlank()

        val pendingAlert = TelegramAlert(
            message = messageText,
            deliveryStatus = if (hasTarget) "Sending..." else "Local log only (Configure Telegram in Settings)"
        )
        mutateAndSave { s ->
            s.copy(telegramAlerts = listOf(pendingAlert) + s.telegramAlerts)
        }

        viewModelScope.launch {
            val status = TelegramService.dispatchAlert(
                settings = currentSettings,
                eventType = eventType,
                text = messageText,
                kidName = kidName,
                detail = detail,
                stars = stars
            )
            mutateAndSave { s ->
                s.copy(
                    telegramAlerts = s.telegramAlerts.map {
                        if (it.id == pendingAlert.id) it.copy(deliveryStatus = status) else it
                    }
                )
            }
        }
    }

    // --- Chores & Rewards Actions ---

    fun grabChore(choreId: String, kidId: String) {
        val current = _state.value
        val kid = current.members.find { it.id == kidId } ?: return
        val chore = current.chores.find { it.id == choreId } ?: return
        mutateAndSave { s ->
            s.copy(
                chores = s.chores.map {
                    if (it.id == choreId) {
                        it.copy(status = ChoreStatus.CLAIMED, claimedById = kidId)
                    } else it
                }
            )
        }
        val text = "🙋 ${kid.name} grabbed chore '${chore.title}' (+${chore.stars} ⭐)"
        showBanner(text)
        if (current.settings.telegramNotifyOnGrab) {
            fireTelegramNotification("chore_grabbed", text, kid.name, chore.title, chore.stars)
        }
    }

    fun releaseChore(choreId: String) {
        mutateAndSave { s ->
            s.copy(
                chores = s.chores.map {
                    if (it.id == choreId) {
                        it.copy(status = ChoreStatus.AVAILABLE, claimedById = null, completedAtMillis = null)
                    } else it
                }
            )
        }
        showBanner("Chore returned to Chores for Grabs")
    }

    fun completeChore(choreId: String, completingKidId: String? = null) {
        val current = _state.value
        val chore = current.chores.find { it.id == choreId } ?: return
        val kidId = completingKidId ?: chore.claimedById ?: return
        val kid = current.members.find { it.id == kidId } ?: return
        val newBalance = kid.stars + chore.stars

        mutateAndSave { s ->
            s.copy(
                chores = s.chores.map {
                    if (it.id == choreId) {
                        it.copy(
                            status = ChoreStatus.COMPLETED,
                            claimedById = kidId,
                            completedAtMillis = System.currentTimeMillis()
                        )
                    } else it
                },
                members = s.members.map {
                    if (it.id == kidId) it.copy(stars = newBalance) else it
                }
            )
        }

        val alertText = "✅ ${kid.name} completed '${chore.title}' (+${chore.stars} ⭐ • Total: $newBalance ⭐)"
        showBanner(alertText)
        if (current.settings.telegramNotifyOnComplete) {
            fireTelegramNotification("chore_completed", alertText, kid.name, chore.title, chore.stars)
        }
    }

    private fun parseCommaSeparatedChoreTitles(raw: String): List<String> =
        raw.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun addChore(title: String, description: String, stars: Int, category: String) {
        val titles = parseCommaSeparatedChoreTitles(title)
        if (titles.isEmpty()) return
        val cleanDesc = description.trim()
        val cleanStars = stars.coerceAtLeast(10)
        val cleanCategory = category.ifBlank { "Household" }
        val newChores = titles.map { itemTitle ->
            Chore(
                title = itemTitle,
                description = cleanDesc,
                stars = cleanStars,
                category = cleanCategory
            )
        }
        mutateAndSave { s ->
            s.copy(chores = newChores + s.chores)
        }
        if (newChores.size == 1) {
            showBanner("Added '${newChores.first().title}' (+$cleanStars ⭐)")
        } else {
            showBanner("Added ${newChores.size} chores (+$cleanStars ⭐ each)")
        }
    }

    fun deleteChore(choreId: String) {
        mutateAndSave { s -> s.copy(chores = s.chores.filterNot { it.id == choreId }) }
    }

    fun resetCompletedChores() {
        mutateAndSave { s ->
            s.copy(
                chores = s.chores.map {
                    if (it.status == ChoreStatus.COMPLETED && it.repeatable) {
                        it.copy(status = ChoreStatus.AVAILABLE, claimedById = null, completedAtMillis = null)
                    } else it
                }
            )
        }
        showBanner("Completed chores reset for grabs!")
    }

    fun adjustKidStars(kidId: String, delta: Int) {
        mutateAndSave { s ->
            s.copy(
                members = s.members.map {
                    if (it.id == kidId) it.copy(stars = (it.stars + delta).coerceAtLeast(0)) else it
                }
            )
        }
    }

    fun redeemStars(kidId: String, starsToSpend: Int, rewardType: RewardType) {
        val current = _state.value
        val kid = current.members.find { it.id == kidId } ?: return
        if (starsToSpend <= 0 || starsToSpend > kid.stars) {
            showBanner("Not enough stars for ${kid.name}")
            return
        }
        val summary = when (rewardType) {
            RewardType.TABLET_TIME -> "${current.settings.starsToMinutes(starsToSpend)} min Tablet Time"
            RewardType.CASH_CAD -> String.format(
                Locale.CANADA,
                "$%.2f USD Cash",
                current.settings.starsToCad(starsToSpend)
            )
        }
        val remaining = (kid.stars - starsToSpend).coerceAtLeast(0)
        val record = RedemptionRecord(
            kidId = kid.id,
            kidName = kid.name,
            starsSpent = starsToSpend,
            rewardType = rewardType,
            rewardSummary = summary
        )
        mutateAndSave { s ->
            s.copy(
                members = s.members.map {
                    if (it.id == kid.id) it.copy(stars = remaining) else it
                },
                redemptions = listOf(record) + s.redemptions
            )
        }
        val text = "🎁 ${kid.name} redeemed $starsToSpend ⭐ for $summary (Remaining: $remaining ⭐)"
        showBanner(text)
        if (current.settings.telegramNotifyOnRedeem) {
            fireTelegramNotification("reward_redeemed", text, kid.name, summary, starsToSpend)
        }
    }

    private fun startKeepAndImmichSyncLoops() {
        viewModelScope.launch {
            if (_state.value.settings.hubServerUrl.isNotBlank()) {
                syncKeepLists(forceSync = false, silent = true)
            }
            while (true) {
                delay(120_000L)
                if (_state.value.settings.hubServerUrl.isNotBlank()) {
                    syncKeepLists(forceSync = false, silent = true)
                }
            }
        }
        viewModelScope.launch {
            if (hasAnyConfiguredPhotoSource(_state.value.settings)) {
                syncImmichPhotos(silent = true)
            }
            while (true) {
                delay(30 * 60_000L)
                val cfg = _state.value.settings
                if (hasAnyConfiguredPhotoSource(cfg)) {
                    // Refresh cloud links (Amazon signed URLs + Google shared albums) and daily random Immich batches
                    val todayStr = LocalDate.now().toString()
                    val needsCloudRefresh = cfg.enableGooglePhotos || cfg.enableAmazonPhotos
                    val needsImmichRefresh = cfg.enableImmichPhotos &&
                        (!cfg.useRandomLibraryPhotos || cfg.lastRandomShuffleDate != todayStr)
                    if (needsCloudRefresh || needsImmichRefresh) {
                        syncImmichPhotos(silent = true)
                    }
                }
            }
        }
    }

    private fun hasAnyConfiguredPhotoSource(cfg: AppSettings): Boolean {
        val immichReady = cfg.enableImmichPhotos && cfg.immichUrl.isNotBlank() && cfg.immichApiKey.isNotBlank()
        val googleReady = cfg.enableGooglePhotos && cfg.googlePhotoAlbums.any { it.enabled && it.url.isNotBlank() }
        val amazonReady = cfg.enableAmazonPhotos && cfg.amazonPhotoAlbums.any { it.enabled && it.url.isNotBlank() }
        return immichReady || googleReady || amazonReady
    }

    fun testAndSyncKeepBridge(
        hubUrl: String,
        hubApiKey: String,
        onResult: (Boolean, String) -> Unit
    ) {
        mutateAndSave { s ->
            s.copy(
                settings = s.settings.copy(
                    hubServerUrl = hubUrl.trim(),
                    hubApiKey = hubApiKey.trim()
                )
            )
        }
        viewModelScope.launch {
            _state.update { it.copy(isSyncingKeep = true) }
            val health = KeepBridgeService.checkHealth(hubUrl, hubApiKey)
            if (health.ok && health.keepConnected) {
                val lists = KeepBridgeService.fetchLists(hubUrl, hubApiKey, forceSync = true)
                if (lists != null) {
                    mutateAndSave { s ->
                        s.copy(
                            keepLists = lists,
                            isSyncingKeep = false,
                            keepSyncStatusText = health.message
                        )
                    }
                } else {
                    _state.update { it.copy(isSyncingKeep = false, keepSyncStatusText = health.message) }
                }
                showBanner(health.message)
                onResult(true, health.message)
            } else {
                _state.update { it.copy(isSyncingKeep = false, keepSyncStatusText = health.message) }
                showBanner(health.message)
                onResult(false, health.message)
            }
        }
    }

    fun syncKeepLists(forceSync: Boolean = true, silent: Boolean = false) {
        val s = _state.value.settings
        if (s.hubServerUrl.isBlank()) {
            if (!silent) showBanner("Set Companion Hub URL in Settings → System & Immich")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSyncingKeep = true) }
            val lists = KeepBridgeService.fetchLists(s.hubServerUrl, s.hubApiKey, forceSync = forceSync)
            if (lists != null) {
                mutateAndSave { st ->
                    st.copy(
                        keepLists = lists,
                        isSyncingKeep = false,
                        keepSyncStatusText = "Synced ${lists.size} Google Keep list(s)"
                    )
                }
                if (!silent) showBanner("Synced ${lists.size} Google Keep list(s)")
            } else {
                _state.update {
                    it.copy(
                        isSyncingKeep = false,
                        keepSyncStatusText = "Keep bridge unreachable (${s.hubServerUrl})"
                    )
                }
                if (!silent) showBanner("Could not reach Keep bridge at ${s.hubServerUrl}")
            }
        }
    }

    fun testAndSyncImmich(
        immichUrl: String,
        immichApiKey: String,
        onResult: (Boolean, String) -> Unit
    ) {
        mutateAndSave { s ->
            s.copy(
                settings = s.settings.copy(
                    enableImmichPhotos = true,
                    immichUrl = immichUrl.trim(),
                    immichApiKey = immichApiKey.trim()
                )
            )
        }
        viewModelScope.launch {
            _state.update { it.copy(isSyncingImmich = true) }
            val cfg = _state.value.settings
            val res = ImmichService.syncAlbumsAndMemories(
                immichUrl = immichUrl,
                apiKey = immichApiKey,
                preferredAlbumId = cfg.selectedAlbumId,
                selectedAlbumIds = cfg.selectedAlbumIds,
                includeSelectedAlbum = cfg.includeSelectedAlbum,
                includeVideos = cfg.includeImmichVideos,
                useRandomLibrary = cfg.useRandomLibraryPhotos,
                randomCount = cfg.randomPhotoCount,
                onlyIdentifiedFaces = cfg.onlyIdentifiedFaces,
                selectedPeopleIds = cfg.selectedPeopleIds
            )
            if (res.ok) {
                val todayStr = LocalDate.now().toString()
                mutateAndSave { s ->
                    val resolvedId = res.resolvedAlbumId.ifBlank { s.settings.selectedAlbumId }
                    val validIds = res.albums.map { it.id }.toSet()
                    val resolvedList = s.settings.selectedAlbumIds.filter { it in validIds }
                        .ifEmpty { if (resolvedId.isNotBlank() && resolvedId in validIds) listOf(resolvedId) else emptyList() }
                    val preservedCloudPhotos = s.photos.filter { it.source != PhotoSourceType.IMMICH }
                    val preservedCloudAlbums = s.albums.filter { it.sourceType != PhotoSourceType.IMMICH }
                    s.copy(
                        albums = res.albums + preservedCloudAlbums,
                        immichPeople = if (res.people.isNotEmpty()) res.people else s.immichPeople,
                        photos = (res.photos + preservedCloudPhotos).distinctBy { it.remoteUrl ?: it.id },
                        settings = s.settings.copy(
                            selectedAlbumId = resolvedId,
                            selectedAlbumIds = resolvedList,
                            lastRandomShuffleDate = if (s.settings.useRandomLibraryPhotos) todayStr else s.settings.lastRandomShuffleDate
                        ),
                        isSyncingImmich = false,
                        immichSyncStatusText = res.message
                    )
                }
                showBanner(res.message)
                onResult(true, res.message)
            } else {
                _state.update { it.copy(isSyncingImmich = false, immichSyncStatusText = res.message) }
                showBanner(res.message)
                onResult(false, res.message)
            }
        }
    }

    fun addExternalPhotoAlbum(
        source: PhotoSourceType,
        name: String,
        url: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            onResult(false, "Paste a shared album link first.")
            return
        }
        viewModelScope.launch {
            val testRes = CloudPhotosService.testSingleAlbumLink(source, name, cleanUrl)
            if (!testRes.ok) {
                onResult(false, testRes.message)
                return@launch
            }
            val resolvedName = name.trim().ifBlank {
                testRes.albums.firstOrNull()?.name ?: "${source.label} Album"
            }
            val newLink = ExternalPhotoAlbumLink(
                name = resolvedName,
                url = cleanUrl,
                enabled = true
            )
            mutateAndSave { st ->
                val cur = st.settings
                val updatedSettings = when (source) {
                    PhotoSourceType.GOOGLE_PHOTOS -> cur.copy(
                        enableGooglePhotos = true,
                        googlePhotoAlbums = cur.googlePhotoAlbums.filterNot { it.url.equals(cleanUrl, ignoreCase = true) } + newLink
                    )
                    PhotoSourceType.AMAZON_PHOTOS -> cur.copy(
                        enableAmazonPhotos = true,
                        amazonPhotoAlbums = cur.amazonPhotoAlbums.filterNot { it.url.equals(cleanUrl, ignoreCase = true) } + newLink
                    )
                    PhotoSourceType.IMMICH -> cur
                }
                st.copy(settings = updatedSettings)
            }
            syncImmichPhotos(silent = true)
            showBanner(testRes.message)
            onResult(true, testRes.message)
        }
    }

    fun testAndSyncExternalPhotoSource(
        source: PhotoSourceType,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val s = _state.value.settings
            val res = when (source) {
                PhotoSourceType.GOOGLE_PHOTOS -> CloudPhotosService.syncGoogleAlbums(s.googlePhotoAlbums)
                PhotoSourceType.AMAZON_PHOTOS -> CloudPhotosService.syncAmazonAlbums(s.amazonPhotoAlbums, includeVideos = s.includeImmichVideos)
                PhotoSourceType.IMMICH -> return@launch
            }
            if (res.ok) {
                mutateAndSave { st ->
                    val updatedSettings = when (source) {
                        PhotoSourceType.GOOGLE_PHOTOS -> st.settings.copy(enableGooglePhotos = true)
                        PhotoSourceType.AMAZON_PHOTOS -> st.settings.copy(enableAmazonPhotos = true)
                        PhotoSourceType.IMMICH -> st.settings
                    }
                    st.copy(settings = updatedSettings)
                }
                syncImmichPhotos(silent = true)
                showBanner(res.message)
                onResult(true, res.message)
            } else {
                showBanner(res.message)
                onResult(false, res.message)
            }
        }
    }

    /**
     * Unified multi-source photo sync: fetches from all enabled sources
     * (Immich Local LAN, Google Photos Shared Albums, Amazon Photos Shared Albums).
     */
    fun syncImmichPhotos(silent: Boolean = false) {
        val s = _state.value.settings
        val anyEnabled = s.enableImmichPhotos || s.enableGooglePhotos || s.enableAmazonPhotos
        if (!anyEnabled) {
            mutateAndSave { st ->
                st.copy(
                    photos = emptyList(),
                    albums = emptyList(),
                    isSyncingImmich = false,
                    immichSyncStatusText = "No photo sources enabled — enable Immich, Google Photos, or Amazon Photos in Settings"
                )
            }
            if (!silent) showBanner("Enable a photo source in Settings → Photo Sources")
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSyncingImmich = true) }

            val allAlbums = mutableListOf<PhotoAlbum>()
            val allPhotos = mutableListOf<PhotoMemory>()
            val statusParts = mutableListOf<String>()
            val errorParts = mutableListOf<String>()
            var newPeople = _state.value.immichPeople
            var resolvedImmichAlbumId = s.selectedAlbumId
            var resolvedImmichAlbumIds = s.selectedAlbumIds
            var updatedShuffleDate = s.lastRandomShuffleDate

            // 1. Immich (Local LAN)
            if (s.enableImmichPhotos) {
                if (s.immichUrl.isNotBlank() && s.immichApiKey.isNotBlank()) {
                    val res = ImmichService.syncAlbumsAndMemories(
                        immichUrl = s.immichUrl,
                        apiKey = s.immichApiKey,
                        preferredAlbumId = s.selectedAlbumId,
                        selectedAlbumIds = s.selectedAlbumIds,
                        includeSelectedAlbum = s.includeSelectedAlbum,
                        includeVideos = s.includeImmichVideos,
                        useRandomLibrary = s.useRandomLibraryPhotos,
                        randomCount = s.randomPhotoCount,
                        onlyIdentifiedFaces = s.onlyIdentifiedFaces,
                        selectedPeopleIds = s.selectedPeopleIds
                    )
                    if (res.ok) {
                        allAlbums += res.albums
                        allPhotos += res.photos
                        if (res.people.isNotEmpty()) newPeople = res.people
                        val validIds = res.albums.map { it.id }.toSet()
                        resolvedImmichAlbumId = res.resolvedAlbumId.ifBlank { s.selectedAlbumId }
                        resolvedImmichAlbumIds = s.selectedAlbumIds.filter { it in validIds }
                            .ifEmpty {
                                if (resolvedImmichAlbumId.isNotBlank() && resolvedImmichAlbumId in validIds) {
                                    listOf(resolvedImmichAlbumId)
                                } else emptyList()
                            }
                        if (s.useRandomLibraryPhotos) {
                            updatedShuffleDate = LocalDate.now().toString()
                        }
                        statusParts += "Immich: ${res.photos.size}"
                    } else {
                        errorParts += res.message
                    }
                } else {
                    errorParts += "Immich enabled but URL/API key missing"
                }
            }

            // 2. Google Photos (Shared Albums)
            if (s.enableGooglePhotos) {
                val gRes = CloudPhotosService.syncGoogleAlbums(s.googlePhotoAlbums)
                if (gRes.ok) {
                    allAlbums += gRes.albums
                    allPhotos += gRes.photos
                    statusParts += "Google Photos: ${gRes.photos.size}"
                } else {
                    errorParts += gRes.message
                }
            }

            // 3. Amazon Photos (Shared Albums)
            if (s.enableAmazonPhotos) {
                val aRes = CloudPhotosService.syncAmazonAlbums(
                    albumLinks = s.amazonPhotoAlbums,
                    includeVideos = s.includeImmichVideos
                )
                if (aRes.ok) {
                    allAlbums += aRes.albums
                    allPhotos += aRes.photos
                    statusParts += "Amazon Photos: ${aRes.photos.size}"
                } else {
                    errorParts += aRes.message
                }
            }

            val dedupedPhotos = allPhotos.distinctBy { it.remoteUrl ?: it.id }
            val summary = when {
                statusParts.isNotEmpty() && errorParts.isEmpty() -> statusParts.joinToString(" • ")
                statusParts.isNotEmpty() -> "${statusParts.joinToString(" • ")} (${errorParts.size} source warning)"
                errorParts.isNotEmpty() -> errorParts.first()
                else -> "No photos returned from enabled sources"
            }

            mutateAndSave { st ->
                st.copy(
                    albums = allAlbums,
                    immichPeople = newPeople,
                    photos = dedupedPhotos,
                    settings = st.settings.copy(
                        selectedAlbumId = resolvedImmichAlbumId,
                        selectedAlbumIds = resolvedImmichAlbumIds,
                        lastRandomShuffleDate = updatedShuffleDate
                    ),
                    isSyncingImmich = false,
                    immichSyncStatusText = summary
                )
            }
            if (!silent) showBanner(summary)
        }
    }

    // --- Google Keep Lists Actions (Bidirectional Sync with Bare-Metal Keep Bridge) ---

    fun toggleKeepItem(listId: String, itemId: String) {
        val currentItem = _state.value.keepLists
            .find { it.id == listId }
            ?.items
            ?.find { it.id == itemId } ?: return
        val nextChecked = !currentItem.checked

        mutateAndSave { s ->
            s.copy(
                keepLists = s.keepLists.map { list ->
                    if (list.id == listId) {
                        list.copy(
                            syncStatus = SyncStatus.PENDING_SYNC,
                            items = list.items.map { item ->
                                if (item.id == itemId) item.copy(checked = nextChecked) else item
                            }
                        )
                    } else list
                }
            )
        }

        val cfg = _state.value.settings
        if (cfg.hubServerUrl.isNotBlank()) {
            viewModelScope.launch {
                val updated = KeepBridgeService.updateItemChecked(
                    cfg.hubServerUrl, cfg.hubApiKey, listId, itemId, nextChecked
                )
                if (updated != null) replaceSyncedKeepList(listId, updated)
            }
        }
    }

    fun addKeepItem(listId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        mutateAndSave { s ->
            s.copy(
                keepLists = s.keepLists.map { list ->
                    if (list.id == listId) {
                        list.copy(
                            syncStatus = SyncStatus.PENDING_SYNC,
                            items = list.items + KeepItem(text = trimmed)
                        )
                    } else list
                }
            )
        }

        val cfg = _state.value.settings
        if (cfg.hubServerUrl.isNotBlank()) {
            viewModelScope.launch {
                val updated = KeepBridgeService.addItem(cfg.hubServerUrl, cfg.hubApiKey, listId, trimmed)
                if (updated != null) replaceSyncedKeepList(listId, updated)
            }
        }
    }

    fun deleteKeepItem(listId: String, itemId: String) {
        mutateAndSave { s ->
            s.copy(
                keepLists = s.keepLists.map { list ->
                    if (list.id == listId) {
                        list.copy(
                            syncStatus = SyncStatus.PENDING_SYNC,
                            items = list.items.filterNot { it.id == itemId }
                        )
                    } else list
                }
            )
        }

        val cfg = _state.value.settings
        if (cfg.hubServerUrl.isNotBlank()) {
            viewModelScope.launch {
                val updated = KeepBridgeService.deleteItem(cfg.hubServerUrl, cfg.hubApiKey, listId, itemId)
                if (updated != null) replaceSyncedKeepList(listId, updated)
            }
        }
    }

    fun createKeepList(title: String, colorHex: Long) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        val localTemp = KeepList(
            title = trimmed,
            colorHex = colorHex,
            pinnedToDashboard = false,
            items = emptyList(),
            syncStatus = SyncStatus.PENDING_SYNC
        )
        mutateAndSave { s -> s.copy(keepLists = listOf(localTemp) + s.keepLists) }
        showBanner("Created Keep list '$trimmed'")

        val cfg = _state.value.settings
        if (cfg.hubServerUrl.isNotBlank()) {
            viewModelScope.launch {
                val created = KeepBridgeService.createList(cfg.hubServerUrl, cfg.hubApiKey, trimmed, colorHex)
                if (created != null) {
                    replaceSyncedKeepList(localTemp.id, created)
                }
            }
        }
    }

    fun togglePinKeepList(listId: String) {
        val nextPinned = !(_state.value.keepLists.find { it.id == listId }?.pinnedToDashboard ?: false)
        mutateAndSave { s ->
            s.copy(
                keepLists = s.keepLists.map { list ->
                    if (list.id == listId) list.copy(pinnedToDashboard = nextPinned) else list
                }
            )
        }
        val cfg = _state.value.settings
        if (cfg.hubServerUrl.isNotBlank()) {
            viewModelScope.launch {
                val updated = KeepBridgeService.updateListPin(cfg.hubServerUrl, cfg.hubApiKey, listId, nextPinned)
                if (updated != null) replaceSyncedKeepList(listId, updated)
            }
        }
    }

    fun deleteKeepList(listId: String) {
        mutateAndSave { s ->
            s.copy(keepLists = s.keepLists.filterNot { it.id == listId })
        }
        val cfg = _state.value.settings
        if (cfg.hubServerUrl.isNotBlank()) {
            viewModelScope.launch {
                KeepBridgeService.deleteList(cfg.hubServerUrl, cfg.hubApiKey, listId)
            }
        }
    }

    private fun replaceSyncedKeepList(oldId: String, synced: KeepList) {
        mutateAndSave { s ->
            s.copy(
                keepLists = s.keepLists.map { if (it.id == oldId) synced else it }
            )
        }
    }

    // --- Photos & Settings Actions ---

    fun selectSlideshowAlbum(albumId: String) {
        mutateAndSave { s ->
            val current = s.settings.selectedAlbumIds.ifEmpty {
                listOf(s.settings.selectedAlbumId).filter { it.isNotBlank() && it != "album_family_favs" }
            }
            val next = if (albumId in current) {
                // Keep at least one album if random library is disabled
                if (current.size <= 1 && !s.settings.useRandomLibraryPhotos) current else current - albumId
            } else {
                current + albumId
            }
            s.copy(
                settings = s.settings.copy(
                    selectedAlbumId = next.firstOrNull() ?: s.settings.selectedAlbumId,
                    selectedAlbumIds = next,
                    includeSelectedAlbum = next.isNotEmpty()
                )
            )
        }
        if (_state.value.settings.immichApiKey.isNotBlank()) {
            syncImmichPhotos(silent = true)
        }
    }

    fun setIncludeSelectedAlbum(include: Boolean) {
        mutateAndSave { s ->
            // Ensure at least one primary source stays enabled if random is also off
            val keepRandom = if (!include && !s.settings.useRandomLibraryPhotos) true else s.settings.useRandomLibraryPhotos
            s.copy(
                settings = s.settings.copy(
                    includeSelectedAlbum = include,
                    useRandomLibraryPhotos = keepRandom
                )
            )
        }
        if (_state.value.settings.immichApiKey.isNotBlank()) {
            syncImmichPhotos(silent = false)
        }
    }

    fun setIncludeOnThisDay(include: Boolean) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(includeOnThisDay = include))
        }
    }

    fun setIncludeImmichVideos(include: Boolean) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(includeImmichVideos = include))
        }
        if (_state.value.settings.immichApiKey.isNotBlank()) {
            syncImmichPhotos(silent = false)
        }
    }

    fun setMuteSlideshowVideos(muted: Boolean) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(muteSlideshowVideos = muted))
        }
    }

    fun setUseRandomLibraryPhotos(enabled: Boolean) {
        mutateAndSave { s ->
            val keepAlbum = if (!enabled && !s.settings.includeSelectedAlbum) true else s.settings.includeSelectedAlbum
            s.copy(
                settings = s.settings.copy(
                    useRandomLibraryPhotos = enabled,
                    includeSelectedAlbum = keepAlbum
                )
            )
        }
        if (_state.value.settings.immichApiKey.isNotBlank()) {
            syncImmichPhotos(silent = false)
        }
    }

    fun setRandomPhotoCount(count: Int) {
        val safe = count.coerceIn(10, 300)
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(randomPhotoCount = safe))
        }
        if (_state.value.settings.useRandomLibraryPhotos && _state.value.settings.immichApiKey.isNotBlank()) {
            syncImmichPhotos(silent = false)
        }
    }

    fun setOnlyIdentifiedFaces(enabled: Boolean) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(onlyIdentifiedFaces = enabled))
        }
        if (_state.value.settings.immichApiKey.isNotBlank()) {
            syncImmichPhotos(silent = false)
        }
    }

    fun toggleSelectedPerson(personId: String) {
        mutateAndSave { s ->
            val current = s.settings.selectedPeopleIds
            val next = if (personId in current) current - personId else current + personId
            s.copy(settings = s.settings.copy(selectedPeopleIds = next))
        }
        if (_state.value.settings.immichApiKey.isNotBlank()) {
            syncImmichPhotos(silent = false)
        }
    }

    fun clearSelectedPeople() {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(selectedPeopleIds = emptyList()))
        }
        if (_state.value.settings.immichApiKey.isNotBlank()) {
            syncImmichPhotos(silent = false)
        }
    }

    fun reshuffleSlideshowBatch(onNewBatchReady: (List<PhotoMemory>) -> Unit) {
        val cfg = _state.value.settings
        if (cfg.enableImmichPhotos && cfg.useRandomLibraryPhotos && cfg.immichApiKey.isNotBlank()) {
            viewModelScope.launch {
                val res = ImmichService.syncAlbumsAndMemories(
                    immichUrl = cfg.immichUrl,
                    apiKey = cfg.immichApiKey,
                    preferredAlbumId = cfg.selectedAlbumId,
                    selectedAlbumIds = cfg.selectedAlbumIds,
                    includeSelectedAlbum = cfg.includeSelectedAlbum,
                    includeVideos = cfg.includeImmichVideos,
                    useRandomLibrary = true,
                    randomCount = cfg.randomPhotoCount,
                    onlyIdentifiedFaces = cfg.onlyIdentifiedFaces,
                    selectedPeopleIds = cfg.selectedPeopleIds
                )
                if (res.ok && res.photos.isNotEmpty()) {
                    val todayStr = LocalDate.now().toString()
                    mutateAndSave { st ->
                        val preservedCloud = st.photos.filter { it.source != PhotoSourceType.IMMICH }
                        st.copy(
                            immichPeople = if (res.people.isNotEmpty()) res.people else st.immichPeople,
                            photos = (res.photos + preservedCloud).distinctBy { it.remoteUrl ?: it.id },
                            settings = st.settings.copy(lastRandomShuffleDate = todayStr),
                            immichSyncStatusText = res.message
                        )
                    }
                    onNewBatchReady(getSlideshowPhotos(startPhotoId = null))
                } else {
                    onNewBatchReady(getSlideshowPhotos(startPhotoId = null))
                }
            }
        } else {
            onNewBatchReady(getSlideshowPhotos(startPhotoId = null))
        }
    }

    fun setSlideshowWidgetStyle(style: SlideshowWidgetStyle) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(slideshowWidgetStyle = style))
        }
    }

    fun setSlideshowFitMode(mode: SlideshowFitMode) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(slideshowFitMode = mode))
        }
    }

    fun setScreensaverMode(mode: com.example.zkylight.model.ScreensaverMode) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(screensaverMode = mode))
        }
        showBanner("Screensaver set to ${mode.displayName}")
    }

    fun setFlipClockStyle(style: com.example.zkylight.model.FlipClockStyle) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(flipClockStyle = style))
        }
    }

    fun setLockedDestination(destination: NavDestination?) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(lockedDestination = destination))
        }
        val msg = if (destination != null) {
            "Locked to ${destination.name.lowercase().replaceFirstChar { it.uppercase() }} • ${state.value.settings.lockUnlockMethod.shortHint}"
        } else {
            "Screen unlocked — all sections accessible"
        }
        showBanner(msg)
    }

    fun setBrandLogoIcon(icon: BrandLogoIcon) {
        mutateAndSave { s ->
            s.copy(settings = s.settings.copy(brandLogoIcon = icon))
        }
        showBanner("App icon changed to ${icon.emoji} ${icon.displayName}")
    }

    // --- Kids Drawing Studio Actions (3-Day Retention + Slideshow Inclusion) ---

    fun saveKidDrawing(
        bitmap: Bitmap,
        artistName: String,
        existingDrawingId: String? = null,
        onSaved: (KidDrawing) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = existingDrawingId ?: "draw_${UUID.randomUUID()}"
            val outFile = File(store.drawingsDir, "$id.png")
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    store.drawingsDir.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
                    }
                    true
                }.getOrDefault(false)
            }
            if (!ok) {
                showBanner("Could not save drawing")
                return@launch
            }
            val nowMs = System.currentTimeMillis()
            val today = LocalDate.now()
            val entry = KidDrawing(
                id = id,
                filePath = outFile.absolutePath,
                artistName = artistName.trim(),
                title = if (artistName.isNotBlank()) "Artwork by ${artistName.trim()}" else "Kids Artwork",
                createdDate = today,
                createdAtMillis = nowMs
            )
            mutateAndSave { s ->
                val updated = listOf(entry) + s.drawings.filterNot { it.id == id }
                val pruned = store.pruneExpiredDrawings(updated)
                s.copy(drawings = pruned)
            }
            showBanner("Drawing saved & added to slideshow (kept for 3 days)")
            onSaved(entry)
        }
    }

    fun deleteKidDrawing(drawingId: String) {
        val target = _state.value.drawings.find { it.id == drawingId }
        if (target != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { File(target.filePath).delete() }
            }
        }
        mutateAndSave { s ->
            s.copy(drawings = s.drawings.filterNot { it.id == drawingId })
        }
        showBanner("Drawing deleted")
    }

    private fun drawingToPhotoMemory(d: KidDrawing): PhotoMemory {
        val today = LocalDate.now()
        val isToday = d.createdDate == today
        return PhotoMemory(
            id = "drawing_${d.id}",
            title = if (d.artistName.isNotBlank()) "Artwork by ${d.artistName}" else "Kids Artwork",
            caption = if (isToday) "Drawn Today 🎨" else "Kids Drawing 🎨",
            albumId = "kids_drawings",
            dateTaken = d.createdDate,
            yearsAgo = null,
            remoteUrl = File(d.filePath).toURI().toString(),
            paletteStartHex = 0xFFFFFFFF,
            paletteEndHex = 0xFFF8FAFC,
            accentEmoji = "🎨",
            location = "",
            isPortrait = false
        )
    }

    fun getSlideshowPhotos(startPhotoId: String? = null): List<PhotoMemory> {
        val s = _state.value
        val activeDrawings = store.pruneExpiredDrawings(s.drawings)
        if (activeDrawings.size != s.drawings.size) {
            mutateAndSave { st -> st.copy(drawings = activeDrawings) }
        }
        val drawingPhotos = if (s.settings.showDrawingModule) {
            activeDrawings.map(::drawingToPhotoMemory)
        } else {
            emptyList()
        }

        val activeAlbumIds = s.settings.selectedAlbumIds.ifEmpty {
            listOf(s.settings.selectedAlbumId).filter { it.isNotBlank() }
        }.toSet()
        val primaryPhotos = buildList {
            if (s.settings.enableImmichPhotos) {
                if (s.settings.useRandomLibraryPhotos) {
                    addAll(s.photos.filter { it.source == PhotoSourceType.IMMICH && it.albumId == "random_library" && it.yearsAgo == null })
                }
                if (s.settings.includeSelectedAlbum || !s.settings.useRandomLibraryPhotos) {
                    addAll(s.photos.filter { it.source == PhotoSourceType.IMMICH && it.albumId in activeAlbumIds && it.yearsAgo == null })
                }
            }
            if (s.settings.enableGooglePhotos) {
                addAll(s.photos.filter { it.source == PhotoSourceType.GOOGLE_PHOTOS && it.yearsAgo == null })
            }
            if (s.settings.enableAmazonPhotos) {
                addAll(s.photos.filter { it.source == PhotoSourceType.AMAZON_PHOTOS && it.yearsAgo == null })
            }
        }
        val memories = if (s.settings.includeOnThisDay) {
            s.photos.filter { it.yearsAgo != null }
        } else {
            emptyList()
        }
        // Always seed with System.nanoTime() so random slideshow never starts at the same photo
        val rng = Random(System.nanoTime())
        val pool = (primaryPhotos + memories + drawingPhotos)
            .distinctBy { it.remoteUrl ?: it.id }
            .ifEmpty { s.photos + drawingPhotos }
            .shuffled(rng)

        if (startPhotoId == null) return pool
        val target = (s.photos + drawingPhotos).find { it.id == startPhotoId } ?: return pool
        return listOf(target) + pool.filterNot { it.id == target.id }
    }

    fun updateSettings(newSettings: AppSettings) {
        val prev = _state.value.settings
        val weatherChanged = newSettings.weatherCity != prev.weatherCity ||
            newSettings.weatherLat != prev.weatherLat ||
            newSettings.weatherLon != prev.weatherLon ||
            (newSettings.showWeatherModule && !prev.showWeatherModule)
        val orthodoxChanged = newSettings.showOrthodoxOldCalendar != prev.showOrthodoxOldCalendar
        val calendarTzChanged = newSettings.calendarUseGoogleLocalTime != prev.calendarUseGoogleLocalTime ||
            newSettings.calendarHourOffset != prev.calendarHourOffset
        val photoSourcesChanged = newSettings.enableImmichPhotos != prev.enableImmichPhotos ||
            newSettings.enableGooglePhotos != prev.enableGooglePhotos ||
            newSettings.googlePhotoAlbums != prev.googlePhotoAlbums ||
            newSettings.enableAmazonPhotos != prev.enableAmazonPhotos ||
            newSettings.amazonPhotoAlbums != prev.amazonPhotoAlbums
        mutateAndSave { s -> s.copy(settings = newSettings) }
        if (!orthodoxChanged && !calendarTzChanged && !photoSourcesChanged) {
            showBanner("Settings saved")
        }
        if (weatherChanged) {
            refreshWeather()
        }
        if (photoSourcesChanged) {
            syncImmichPhotos(silent = false)
        }
        if (calendarTzChanged) {
            syncAllCalendars(silent = false)
        } else if (orthodoxChanged) {
            syncOrthodoxOldCalendar(silent = false)
        }
    }

    fun resetDemoData() {
        val fresh = store.reset()
        _state.value = fresh
        refreshWeather()
        showBanner("Demo data reset to defaults")
    }

    fun kids(): List<FamilyMember> = _state.value.members.filter { it.role == MemberRole.KID }
}
