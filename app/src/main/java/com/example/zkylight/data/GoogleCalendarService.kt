package com.example.zkylight.data

import android.util.Base64
import com.example.zkylight.model.CalendarEvent
import com.example.zkylight.model.GoogleAccountConfig
import com.example.zkylight.model.GoogleCalendarInfo
import com.example.zkylight.model.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

sealed class GoogleAuthResult {
    data class Success(val account: GoogleAccountConfig) : GoogleAuthResult()
    data class Failure(val error: String) : GoogleAuthResult()
}

sealed class TokenRefreshResult {
    data class Fresh(val account: GoogleAccountConfig) : TokenRefreshResult()
    data class ExpiredOrRevoked(val reason: String) : TokenRefreshResult()
    data class NetworkError(val reason: String) : TokenRefreshResult()
}

data class GoogleEventsFetchResult(
    val events: List<CalendarEvent>,
    val authError: String? = null
)

object GoogleCalendarService {

    private const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
    private const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
    private const val USERINFO_ENDPOINT = "https://www.googleapis.com/oauth2/v2/userinfo"
    private const val CALENDAR_API_BASE = "https://www.googleapis.com/calendar/v3"
    private const val SCOPES = "https://www.googleapis.com/auth/calendar https://www.googleapis.com/auth/userinfo.email"

    /**
     * Runs OAuth 2.0 Authorization Code + PKCE using a local loopback ServerSocket on 127.0.0.1.
     * Works with zero Google Play Services using a Google Cloud "Desktop App" OAuth Client ID.
     */
    suspend fun signInWithLoopbackBrowser(
        clientId: String,
        clientSecret: String,
        onAuthUrlReady: (String) -> Unit
    ): GoogleAuthResult = withContext(Dispatchers.IO) {
        val cleanId = clientId.trim()
        if (cleanId.isBlank()) {
            return@withContext GoogleAuthResult.Failure("Please enter your Google OAuth Client ID first.")
        }

        val verifierBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val codeVerifier = Base64.encodeToString(verifierBytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        val challengeHash = MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        val codeChallenge = Base64.encodeToString(challengeHash, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

        var serverSocket: ServerSocket? = null
        try {
            serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).apply {
                soTimeout = 180_000 // 3 minutes for user to complete sign-in
            }
            val port = serverSocket.localPort
            val redirectUri = "http://127.0.0.1:$port/callback"

            val authUrl = buildString {
                append(AUTH_ENDPOINT)
                append("?client_id=").append(urlEncode(cleanId))
                append("&redirect_uri=").append(urlEncode(redirectUri))
                append("&response_type=code")
                append("&scope=").append(urlEncode(SCOPES))
                append("&access_type=offline")
                append("&prompt=consent")
                append("&code_challenge=").append(urlEncode(codeChallenge))
                append("&code_challenge_method=S256")
            }

            withContext(Dispatchers.Main) {
                onAuthUrlReady(authUrl)
            }

            // Wait for browser callback
            val client = serverSocket.accept()
            val requestLine = BufferedReader(InputStreamReader(client.getInputStream())).readLine().orEmpty()
            val queryParams = parseQueryFromHttpRequestLine(requestLine)
            val code = queryParams["code"]
            val error = queryParams["error"]

            val html = if (code != null) {
                "<html><body style='font-family:sans-serif;text-align:center;padding:48px;background:#f5f7fb;'>" +
                    "<h1 style='color:#0f766e;'>Zkylight Connected!</h1>" +
                    "<p>Google Calendar access was authorized. You can return to Zkylight now.</p>" +
                    "</body></html>"
            } else {
                "<html><body style='font-family:sans-serif;text-align:center;padding:48px;'>" +
                    "<h1 style='color:#dc2626;'>Authorization Cancelled</h1>" +
                    "<p>${error ?: "No authorization code received."}</p>" +
                    "</body></html>"
            }
            val response = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n" +
                "Content-Length: ${html.toByteArray().size}\r\nConnection: close\r\n\r\n$html"
            client.getOutputStream().use {
                it.write(response.toByteArray())
                it.flush()
            }
            client.close()

            if (code == null) {
                return@withContext GoogleAuthResult.Failure("Sign-in cancelled or failed (${error ?: "no code"}). ")
            }

            // Exchange auth code for access + refresh token
            val form = mutableMapOf(
                "client_id" to cleanId,
                "code" to code,
                "code_verifier" to codeVerifier,
                "grant_type" to "authorization_code",
                "redirect_uri" to redirectUri
            )
            if (clientSecret.isNotBlank()) {
                form["client_secret"] = clientSecret.trim()
            }
            val tokenJson = postForm(TOKEN_ENDPOINT, form)
                ?: return@withContext GoogleAuthResult.Failure("Token exchange failed. Verify your Client ID and Client Secret.")

            val accessToken = tokenJson.optString("access_token")
            val refreshToken = tokenJson.optString("refresh_token")
            val expiresIn = tokenJson.optLong("expires_in", 3600L)
            if (accessToken.isBlank()) {
                val errDesc = tokenJson.optString("error_description", tokenJson.optString("error", "Unknown error"))
                return@withContext GoogleAuthResult.Failure("Google OAuth error: $errDesc")
            }

            val email = fetchUserEmail(accessToken) ?: "Google Account"
            val calendars = fetchCalendarList(accessToken)

            GoogleAuthResult.Success(
                GoogleAccountConfig(
                    email = email,
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    tokenExpiresAtMillis = System.currentTimeMillis() + (expiresIn * 1000L),
                    calendars = calendars
                )
            )
        } catch (e: Exception) {
            GoogleAuthResult.Failure("OAuth sign-in error: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            runCatching { serverSocket?.close() }
        }
    }

    /**
     * Fallback for tablets without a browser: connect directly using a Refresh Token obtained on a PC.
     */
    suspend fun connectWithRefreshToken(
        clientId: String,
        clientSecret: String,
        refreshToken: String
    ): GoogleAuthResult = withContext(Dispatchers.IO) {
        val cleanId = clientId.trim()
        val cleanRefresh = refreshToken.trim()
        if (cleanId.isBlank() || cleanRefresh.isBlank()) {
            return@withContext GoogleAuthResult.Failure("Client ID and Refresh Token are both required.")
        }
        try {
            val form = mutableMapOf(
                "client_id" to cleanId,
                "refresh_token" to cleanRefresh,
                "grant_type" to "refresh_token"
            )
            if (clientSecret.isNotBlank()) {
                form["client_secret"] = clientSecret.trim()
            }
            val tokenJson = postForm(TOKEN_ENDPOINT, form)
                ?: return@withContext GoogleAuthResult.Failure("Failed to refresh token from Google.")
            val accessToken = tokenJson.optString("access_token")
            val expiresIn = tokenJson.optLong("expires_in", 3600L)
            if (accessToken.isBlank()) {
                val err = tokenJson.optString("error_description", tokenJson.optString("error", "Invalid refresh token"))
                return@withContext GoogleAuthResult.Failure("Google rejected token: $err")
            }
            val grantedScope = tokenJson.optString("scope", "")
            val email = fetchUserEmail(accessToken) ?: "Google Account"
            val (calHttpCode, calBody) = httpGetDetailed("$CALENDAR_API_BASE/users/me/calendarList", accessToken)
            if (calHttpCode == 401 || calHttpCode == 403 || (grantedScope.isNotBlank() && !grantedScope.contains("calendar", ignoreCase = true))) {
                return@withContext GoogleAuthResult.Failure(
                    "Connected to $email, but Google Calendar permission was not granted (HTTP $calHttpCode). Re-run auth and approve Calendar access."
                )
            }
            val calendars = parseCalendarListJson(calBody)
            GoogleAuthResult.Success(
                GoogleAccountConfig(
                    email = email,
                    accessToken = accessToken,
                    refreshToken = cleanRefresh,
                    tokenExpiresAtMillis = System.currentTimeMillis() + (expiresIn * 1000L),
                    calendars = calendars
                )
            )
        } catch (e: Exception) {
            GoogleAuthResult.Failure("Connection error: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    suspend fun ensureFreshAccountDetailed(
        account: GoogleAccountConfig,
        clientId: String,
        clientSecret: String
    ): TokenRefreshResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (account.accessToken.isNotBlank() && account.tokenExpiresAtMillis > now + 60_000L) {
            return@withContext TokenRefreshResult.Fresh(account)
        }
        if (account.refreshToken.isBlank() || clientId.isBlank()) {
            return@withContext if (account.accessToken.isNotBlank()) {
                TokenRefreshResult.Fresh(account)
            } else {
                TokenRefreshResult.ExpiredOrRevoked(
                    "Google Calendar (${account.email}) is missing a refresh token â€” reconnect in Settings â†’ Calendar."
                )
            }
        }
        val form = mutableMapOf(
            "client_id" to clientId.trim(),
            "refresh_token" to account.refreshToken,
            "grant_type" to "refresh_token"
        )
        if (clientSecret.isNotBlank()) {
            form["client_secret"] = clientSecret.trim()
        }
        val tokenJson = postForm(TOKEN_ENDPOINT, form)
            ?: return@withContext TokenRefreshResult.NetworkError("Could not reach Google OAuth server (network error)")
        val newAccess = tokenJson.optString("access_token")
        if (newAccess.isBlank()) {
            val errCode = tokenJson.optString("error", "invalid_grant")
            val errDesc = tokenJson.optString("error_description", errCode)
            val isAuthExpired = errCode in setOf("invalid_grant", "invalid_client", "unauthorized_client", "access_denied")
            return@withContext if (isAuthExpired) {
                TokenRefreshResult.ExpiredOrRevoked(
                    "Google Calendar token expired or revoked for ${account.email} ($errDesc). Reconnect in Settings â†’ Calendar."
                )
            } else {
                TokenRefreshResult.NetworkError("Google token refresh failed ($errDesc)")
            }
        }
        val expiresIn = tokenJson.optLong("expires_in", 3600L)
        TokenRefreshResult.Fresh(
            account.copy(
                accessToken = newAccess,
                tokenExpiresAtMillis = now + (expiresIn * 1000L)
            )
        )
    }

    suspend fun ensureFreshAccount(
        account: GoogleAccountConfig,
        clientId: String,
        clientSecret: String
    ): GoogleAccountConfig? = when (val res = ensureFreshAccountDetailed(account, clientId, clientSecret)) {
        is TokenRefreshResult.Fresh -> res.account
        else -> null
    }

    private fun parseCalendarListJson(body: String?): List<GoogleCalendarInfo> {
        if (body.isNullOrBlank()) return emptyList()
        return try {
            val items = JSONObject(body).optJSONArray("items") ?: return emptyList()
            (0 until items.length()).map { i ->
                val item = items.getJSONObject(i)
                GoogleCalendarInfo(
                    id = item.getString("id"),
                    summary = item.optString("summaryOverride", item.optString("summary", item.getString("id"))),
                    primary = item.optBoolean("primary", false),
                    timeZone = item.optString("timeZone", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchCalendarList(accessToken: String): List<GoogleCalendarInfo> = withContext(Dispatchers.IO) {
        parseCalendarListJson(httpGet("$CALENDAR_API_BASE/users/me/calendarList", accessToken))
    }

    suspend fun fetchGoogleEventsDetailed(
        account: GoogleAccountConfig,
        calendarId: String,
        memberId: String,
        startDate: LocalDate,
        endDate: LocalDate,
        useGoogleLocalTime: Boolean = true,
        hourOffset: Int = 0
    ): GoogleEventsFetchResult = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        // Widen query bounds by 1 day on each side so edge-of-day events aren't clipped by TZ offset differences
        val timeMin = startDate.minusDays(1).atStartOfDay(zone).toInstant().toString()
        val timeMax = endDate.plusDays(2).atStartOfDay(zone).toInstant().toString()
        val encodedCalId = urlEncode(calendarId)
        val url = "$CALENDAR_API_BASE/calendars/$encodedCalId/events" +
            "?singleEvents=true&orderBy=startTime&maxResults=250" +
            "&timeMin=${urlEncode(timeMin)}&timeMax=${urlEncode(timeMax)}"

        val (httpCode, body) = httpGetDetailed(url, account.accessToken)
        if (httpCode == 401 || httpCode == 403) {
            val reason = if (httpCode == 401) {
                "Google Calendar session expired for ${account.email} (HTTP 401). Reconnect in Settings â†’ Calendar."
            } else {
                "Google Calendar permission missing or revoked for ${account.email} (HTTP 403). Reconnect in Settings â†’ Calendar."
            }
            return@withContext GoogleEventsFetchResult(emptyList(), authError = reason)
        }
        if (body == null) return@withContext GoogleEventsFetchResult(emptyList())
        GoogleEventsFetchResult(
            events = parseGoogleEventsBody(body, account, calendarId, memberId, useGoogleLocalTime, hourOffset)
        )
    }

    suspend fun fetchGoogleEvents(
        account: GoogleAccountConfig,
        calendarId: String,
        memberId: String,
        startDate: LocalDate,
        endDate: LocalDate,
        useGoogleLocalTime: Boolean = true,
        hourOffset: Int = 0
    ): List<CalendarEvent> = fetchGoogleEventsDetailed(
        account, calendarId, memberId, startDate, endDate, useGoogleLocalTime, hourOffset
    ).events

    private fun parseGoogleEventsBody(
        body: String,
        account: GoogleAccountConfig,
        calendarId: String,
        memberId: String,
        useGoogleLocalTime: Boolean,
        hourOffset: Int
    ): List<CalendarEvent> {
        val zone = ZoneId.systemDefault()
        val rootJson = JSONObject(body)
        val calendarTimeZone = rootJson.optString("timeZone", "")
        val items = rootJson.optJSONArray("items") ?: return emptyList()
        val results = mutableListOf<CalendarEvent>()
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            if (item.optString("status") == "cancelled") continue
            val externalId = item.optString("id")
            val summary = item.optString("summary", "(No Title)")
            val location = item.optString("location", "")
            val description = item.optString("description", "")
            val startObj = item.optJSONObject("start") ?: continue
            val endObj = item.optJSONObject("end") ?: continue

            val startDateTimeStr = startObj.optString("dateTime")
            val startDateStr = startObj.optString("date")

            if (startDateTimeStr.isNotBlank()) {
                val startOdt = runCatching { OffsetDateTime.parse(startDateTimeStr) }.getOrNull() ?: continue
                val endDateTimeStr = endObj.optString("dateTime")
                val endOdt = runCatching { OffsetDateTime.parse(endDateTimeStr) }
                    .getOrDefault(startOdt.plusHours(1))

                // Google Calendar returns start.dateTime already formatted in the calendar's own timezone
                // using Google's up-to-date server tzdata. Keeping its wall-clock LocalDateTime bypasses
                // stale Android 12 DST/tzdata rules.
                val isUtcCalendar = startDateTimeStr.endsWith("Z", ignoreCase = true) &&
                    (calendarTimeZone.isBlank() ||
                        calendarTimeZone.equals("UTC", ignoreCase = true) ||
                        calendarTimeZone.equals("Etc/UTC", ignoreCase = true))

                val baseStartLdt = if (useGoogleLocalTime && !isUtcCalendar) {
                    startOdt.toLocalDateTime()
                } else {
                    startOdt.atZoneSameInstant(zone).toLocalDateTime()
                }
                val baseEndLdt = if (useGoogleLocalTime && !isUtcCalendar) {
                    endOdt.toLocalDateTime()
                } else {
                    endOdt.atZoneSameInstant(zone).toLocalDateTime()
                }

                val startLdt = if (hourOffset != 0) baseStartLdt.plusHours(hourOffset.toLong()) else baseStartLdt
                val endLdt = if (hourOffset != 0) baseEndLdt.plusHours(hourOffset.toLong()) else baseEndLdt

                var endH = endLdt.hour
                var endM = endLdt.minute
                if (endLdt.toLocalDate() != startLdt.toLocalDate()) {
                    endH = 23
                    endM = 59
                }
                results += CalendarEvent(
                    id = "gcal_${memberId}_$externalId",
                    title = summary,
                    memberId = memberId,
                    date = startLdt.toLocalDate(),
                    startHour = startLdt.hour,
                    startMinute = startLdt.minute,
                    endHour = endH.coerceAtLeast(startLdt.hour),
                    endMinute = endM,
                    isAllDay = false,
                    location = location,
                    notes = description,
                    syncStatus = SyncStatus.SYNCED,
                    externalId = externalId,
                    googleAccountId = account.id,
                    googleCalendarId = calendarId,
                    isReadOnly = false
                )
            } else if (startDateStr.isNotBlank()) {
                val localDate = runCatching { LocalDate.parse(startDateStr) }.getOrNull() ?: continue
                results += CalendarEvent(
                    id = "gcal_${memberId}_$externalId",
                    title = summary,
                    memberId = memberId,
                    date = localDate,
                    startHour = 8,
                    startMinute = 0,
                    endHour = 9,
                    endMinute = 0,
                    isAllDay = true,
                    location = location,
                    notes = description,
                    syncStatus = SyncStatus.SYNCED,
                    externalId = externalId,
                    googleAccountId = account.id,
                    googleCalendarId = calendarId,
                    isReadOnly = false
                )
            }
        }
        return results
    }

    suspend fun pushCreateEvent(
        accessToken: String,
        calendarId: String,
        event: CalendarEvent,
        calendarTimeZone: String = "",
        useGoogleLocalTime: Boolean = true,
        hourOffset: Int = 0
    ): String? = withContext(Dispatchers.IO) {
        val encodedCalId = urlEncode(calendarId)
        val resolvedTz = if (useGoogleLocalTime && calendarTimeZone.isBlank()) {
            fetchCalendarTimeZone(accessToken, encodedCalId)
        } else {
            calendarTimeZone
        }
        val payload = buildGoogleEventJson(event, resolvedTz, useGoogleLocalTime, hourOffset)
        val response = httpJsonRequest(
            method = "POST",
            urlString = "$CALENDAR_API_BASE/calendars/$encodedCalId/events",
            accessToken = accessToken,
            bodyJson = payload.toString()
        ) ?: return@withContext null
        runCatching { JSONObject(response).optString("id").takeIf { it.isNotBlank() } }.getOrNull()
    }

    suspend fun pushUpdateEvent(
        accessToken: String,
        calendarId: String,
        externalId: String,
        event: CalendarEvent,
        calendarTimeZone: String = "",
        useGoogleLocalTime: Boolean = true,
        hourOffset: Int = 0
    ): Boolean = withContext(Dispatchers.IO) {
        val encodedCalId = urlEncode(calendarId)
        val encodedEventId = urlEncode(externalId)
        val resolvedTz = if (useGoogleLocalTime && calendarTimeZone.isBlank()) {
            fetchCalendarTimeZone(accessToken, encodedCalId)
        } else {
            calendarTimeZone
        }
        val payload = buildGoogleEventJson(event, resolvedTz, useGoogleLocalTime, hourOffset)
        val response = httpJsonRequest(
            method = "PUT",
            urlString = "$CALENDAR_API_BASE/calendars/$encodedCalId/events/$encodedEventId",
            accessToken = accessToken,
            bodyJson = payload.toString()
        )
        response != null
    }

    private fun fetchCalendarTimeZone(accessToken: String, encodedCalId: String): String {
        val body = httpGet("$CALENDAR_API_BASE/calendars/$encodedCalId", accessToken) ?: return ""
        return runCatching { JSONObject(body).optString("timeZone", "") }.getOrDefault("")
    }

    suspend fun pushDeleteEvent(
        accessToken: String,
        calendarId: String,
        externalId: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val encodedCalId = urlEncode(calendarId)
            val encodedEventId = urlEncode(externalId)
            val conn = (URL("$CALENDAR_API_BASE/calendars/$encodedCalId/events/$encodedEventId").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            try {
                conn.responseCode in 200..299 || conn.responseCode == 404 || conn.responseCode == 410
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Fetches and parses any Google Calendar "Secret address in iCal format" (.ics) URL.
     * Works immediately with zero Google Cloud Console setup!
     */
    suspend fun fetchIcalEvents(
        icalUrl: String,
        memberId: String,
        startDate: LocalDate,
        endDate: LocalDate,
        useSourceLocalTime: Boolean = true,
        hourOffset: Int = 0
    ): List<CalendarEvent> = withContext(Dispatchers.IO) {
        val trimmed = icalUrl.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val raw = try {
            val conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", "Zkylight/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext emptyList()
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        parseIcsText(raw, memberId, startDate, endDate, useSourceLocalTime, hourOffset)
    }

    private fun parseIcsText(
        raw: String,
        memberId: String,
        windowStart: LocalDate,
        windowEnd: LocalDate,
        useSourceLocalTime: Boolean,
        hourOffset: Int
    ): List<CalendarEvent> {
        // RFC 5545 line unfolding (CRLF or LF followed by single space or tab)
        val unfolded = raw.replace("\r\n ", "").replace("\r\n\t", "")
            .replace("\n ", "").replace("\n\t", "")
        val lines = unfolded.lines()
        val zone = ZoneId.systemDefault()
        val events = mutableListOf<CalendarEvent>()

        var inEvent = false
        var uid = ""
        var summary = ""
        var location = ""
        var description = ""
        var dtStartRaw = ""
        var dtStartTz: String? = null
        var dtEndRaw = ""
        var dtEndTz: String? = null
        var rrule = ""

        fun emitCurrentEvent() {
            if (summary.isBlank() || dtStartRaw.isBlank()) return
            val parsedStart = parseIcsDateTime(dtStartRaw, dtStartTz, zone, useSourceLocalTime, hourOffset) ?: return
            val parsedEnd = parseIcsDateTime(dtEndRaw, dtEndTz, zone, useSourceLocalTime, hourOffset)
            val isAllDay = parsedStart.second
            val baseStartDt = parsedStart.first
            val durationMinutes = if (parsedEnd != null && !isAllDay) {
                val mins = java.time.Duration.between(baseStartDt, parsedEnd.first).toMinutes().toInt()
                if (mins > 0) mins else 60
            } else {
                60
            }

            val datesToEmit = expandRruleDates(baseStartDt.toLocalDate(), rrule, windowStart, windowEnd)
            datesToEmit.forEach { d ->
                val endDt = baseStartDt.withYear(d.year).withDayOfYear(d.dayOfYear).plusMinutes(durationMinutes.toLong())
                val startH = if (isAllDay) 8 else baseStartDt.hour
                val startM = if (isAllDay) 0 else baseStartDt.minute
                val endH = if (isAllDay) 9 else if (endDt.toLocalDate() != d) 23 else endDt.hour
                val endM = if (isAllDay) 0 else if (endDt.toLocalDate() != d) 59 else endDt.minute

                events += CalendarEvent(
                    id = "ics_${memberId}_${uid.ifBlank { summary.hashCode() }}_$d",
                    title = unescapeIcsText(summary),
                    memberId = memberId,
                    date = d,
                    startHour = startH,
                    startMinute = startM,
                    endHour = endH.coerceAtLeast(startH),
                    endMinute = endM,
                    isAllDay = isAllDay,
                    location = unescapeIcsText(location),
                    notes = unescapeIcsText(description),
                    syncStatus = SyncStatus.SYNCED,
                    externalId = uid.ifBlank { null },
                    isReadOnly = true
                )
            }
        }

        for (line in lines) {
            when {
                line == "BEGIN:VEVENT" -> {
                    inEvent = true
                    uid = ""
                    summary = ""
                    location = ""
                    description = ""
                    dtStartRaw = ""
                    dtStartTz = null
                    dtEndRaw = ""
                    dtEndTz = null
                    rrule = ""
                }
                line == "END:VEVENT" -> {
                    if (inEvent) emitCurrentEvent()
                    inEvent = false
                }
                inEvent -> {
                    val colon = line.indexOf(':')
                    if (colon <= 0) continue
                    val keyPart = line.substring(0, colon)
                    val valuePart = line.substring(colon + 1)
                    val keyName = keyPart.substringBefore(';').uppercase()
                    val tzid = Regex("TZID=([^;]+)").find(keyPart)?.groupValues?.getOrNull(1)
                    when (keyName) {
                        "UID" -> uid = valuePart
                        "SUMMARY" -> summary = valuePart
                        "LOCATION" -> location = valuePart
                        "DESCRIPTION" -> description = valuePart
                        "DTSTART" -> {
                            dtStartRaw = valuePart
                            dtStartTz = tzid
                        }
                        "DTEND" -> {
                            dtEndRaw = valuePart
                            dtEndTz = tzid
                        }
                        "RRULE" -> rrule = valuePart
                    }
                }
            }
        }
        return events
    }

    private fun parseIcsDateTime(
        raw: String,
        tzid: String?,
        targetZone: ZoneId,
        useSourceLocalTime: Boolean,
        hourOffset: Int
    ): Pair<LocalDateTime, Boolean>? {
        val v = raw.trim()
        if (v.isBlank()) return null
        // All-day date: YYYYMMDD
        if (v.length == 8 && v.all { it.isDigit() }) {
            val d = runCatching { LocalDate.parse(v, DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull() ?: return null
            return d.atTime(8, 0) to true
        }
        // Timed: YYYYMMDDTHHMMSSZ or YYYYMMDDTHHMMSS
        val clean = v.removeSuffix("Z")
        val fmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
        val ldt = runCatching { LocalDateTime.parse(clean, fmt) }.getOrNull() ?: return null
        val converted = when {
            v.endsWith("Z") -> ldt.atZone(ZoneOffset.UTC).withZoneSameInstant(targetZone).toLocalDateTime()
            !tzid.isNullOrBlank() -> {
                val isUtcTz = tzid.equals("UTC", ignoreCase = true) || tzid.equals("Etc/UTC", ignoreCase = true)
                if (useSourceLocalTime && !isUtcTz) {
                    ldt
                } else {
                    val srcZone = runCatching { ZoneId.of(tzid) }.getOrDefault(targetZone)
                    ldt.atZone(srcZone).withZoneSameInstant(targetZone).toLocalDateTime()
                }
            }
            else -> ldt
        }
        val adjusted = if (hourOffset != 0) converted.plusHours(hourOffset.toLong()) else converted
        return adjusted to false
    }

    private fun expandRruleDates(
        baseDate: LocalDate,
        rrule: String,
        windowStart: LocalDate,
        windowEnd: LocalDate
    ): List<LocalDate> {
        if (rrule.isBlank()) {
            return if (!baseDate.isBefore(windowStart) && !baseDate.isAfter(windowEnd)) listOf(baseDate) else emptyList()
        }
        val parts = rrule.split(';').mapNotNull {
            val idx = it.indexOf('=')
            if (idx > 0) it.substring(0, idx).uppercase() to it.substring(idx + 1) else null
        }.toMap()

        val freq = parts["FREQ"] ?: return emptyList()
        val interval = parts["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val countLimit = parts["COUNT"]?.toIntOrNull()
        val untilDate = parts["UNTIL"]?.take(8)?.let {
            runCatching { LocalDate.parse(it, DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()
        }
        val effectiveEnd = if (untilDate != null && untilDate.isBefore(windowEnd)) untilDate else windowEnd
        if (baseDate.isAfter(effectiveEnd)) return emptyList()

        val results = mutableListOf<LocalDate>()
        var emittedTotal = 0

        when (freq) {
            "DAILY" -> {
                var d = baseDate
                while (!d.isAfter(effectiveEnd)) {
                    emittedTotal++
                    if (countLimit != null && emittedTotal > countLimit) break
                    if (!d.isBefore(windowStart)) results += d
                    d = d.plusDays(interval.toLong())
                }
            }
            "WEEKLY" -> {
                val byDays = parts["BYDAY"]?.split(',')?.mapNotNull(::parseIcsDayOfWeek)?.toSet()
                    ?: setOf(baseDate.dayOfWeek)
                var weekCursor = baseDate.with(DayOfWeek.MONDAY)
                var guard = 0
                while (!weekCursor.isAfter(effectiveEnd) && guard < 400) {
                    guard++
                    for (offset in 0..6) {
                        val candidate = weekCursor.plusDays(offset.toLong())
                        if (candidate.isBefore(baseDate) || candidate.isAfter(effectiveEnd)) continue
                        if (candidate.dayOfWeek in byDays) {
                            emittedTotal++
                            if (countLimit != null && emittedTotal > countLimit) return results
                            if (!candidate.isBefore(windowStart)) results += candidate
                        }
                    }
                    weekCursor = weekCursor.plusWeeks(interval.toLong())
                }
            }
            "MONTHLY" -> {
                var d = baseDate
                var guard = 0
                while (!d.isAfter(effectiveEnd) && guard < 120) {
                    guard++
                    emittedTotal++
                    if (countLimit != null && emittedTotal > countLimit) break
                    if (!d.isBefore(windowStart)) results += d
                    d = d.plusMonths(interval.toLong())
                }
            }
            "YEARLY" -> {
                var d = baseDate
                var guard = 0
                while (!d.isAfter(effectiveEnd) && guard < 50) {
                    guard++
                    emittedTotal++
                    if (countLimit != null && emittedTotal > countLimit) break
                    if (!d.isBefore(windowStart)) results += d
                    d = d.plusYears(interval.toLong())
                }
            }
        }
        return results
    }

    private fun parseIcsDayOfWeek(code: String): DayOfWeek? = when (code.trim().takeLast(2).uppercase()) {
        "MO" -> DayOfWeek.MONDAY
        "TU" -> DayOfWeek.TUESDAY
        "WE" -> DayOfWeek.WEDNESDAY
        "TH" -> DayOfWeek.THURSDAY
        "FR" -> DayOfWeek.FRIDAY
        "SA" -> DayOfWeek.SATURDAY
        "SU" -> DayOfWeek.SUNDAY
        else -> null
    }

    private fun unescapeIcsText(s: String): String =
        s.replace("\\n", "\n").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\")

    private fun buildGoogleEventJson(
        event: CalendarEvent,
        calendarTimeZone: String = "",
        useGoogleLocalTime: Boolean = true,
        hourOffset: Int = 0
    ): JSONObject {
        val baseStart = event.date.atTime(event.startHour, event.startMinute).minusHours(hourOffset.toLong())
        val baseEnd = event.date.atTime(event.endHour, event.endMinute).minusHours(hourOffset.toLong())
        return JSONObject().apply {
            put("summary", event.title)
            if (event.location.isNotBlank()) put("location", event.location)
            if (event.notes.isNotBlank()) put("description", event.notes)
            if (useGoogleLocalTime && calendarTimeZone.isNotBlank()) {
                // Send naive local ISO datetime + Google Calendar's IANA timeZone so Google's up-to-date server tzdata resolves the offset
                put("start", JSONObject().apply {
                    put("dateTime", baseStart.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                    put("timeZone", calendarTimeZone)
                })
                put("end", JSONObject().apply {
                    put("dateTime", baseEnd.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                    put("timeZone", calendarTimeZone)
                })
            } else {
                val zone = ZoneId.systemDefault()
                val startZdt = ZonedDateTime.of(baseStart, zone)
                val endZdt = ZonedDateTime.of(baseEnd, zone)
                put("start", JSONObject().apply {
                    put("dateTime", startZdt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                })
                put("end", JSONObject().apply {
                    put("dateTime", endZdt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                })
            }
        }
    }

    private fun fetchUserEmail(accessToken: String): String? {
        val body = httpGet(USERINFO_ENDPOINT, accessToken) ?: return null
        return runCatching { JSONObject(body).optString("email").takeIf { it.isNotBlank() } }.getOrNull()
    }

    private fun httpGetDetailed(urlString: String, accessToken: String): Pair<Int, String?> {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) return code to null
                code to conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            -1 to null
        }
    }

    private fun httpGet(urlString: String, accessToken: String): String? =
        httpGetDetailed(urlString, accessToken).second

    private fun httpJsonRequest(method: String, urlString: String, accessToken: String, bodyJson: String): String? {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                doOutput = true
                connectTimeout = 8000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                OutputStreamWriter(conn.outputStream).use { it.write(bodyJson) }
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun postForm(urlString: String, params: Map<String, String>): JSONObject? {
        return try {
            val formBody = params.entries.joinToString("&") { (k, v) ->
                "${urlEncode(k)}=${urlEncode(v)}"
            }
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 10_000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            try {
                OutputStreamWriter(conn.outputStream).use { it.write(formBody) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() } ?: return null
                JSONObject(text)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQueryFromHttpRequestLine(line: String): Map<String, String> {
        val path = line.split(' ').getOrNull(1) ?: return emptyMap()
        val query = path.substringAfter('?', "")
        if (query.isBlank()) return emptyMap()
        return query.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                URLDecoder.decode(pair.substring(0, idx), "UTF-8") to
                    URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
            } else null
        }.toMap()
    }

    private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
