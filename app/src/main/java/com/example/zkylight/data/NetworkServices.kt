package com.example.zkylight.data

import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.DailyForecastItem
import com.example.zkylight.model.HourlyForecastItem
import com.example.zkylight.model.ServiceHealthStatus
import com.example.zkylight.model.WeatherCityMatch
import com.example.zkylight.model.WeatherInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object WeatherClient {

    private val hourlyLabelFmt = DateTimeFormatter.ofPattern("h a")

    /**
     * Fetches live current conditions, next 24 hours, and 10-day forecast in ONE tiny ~6 KB JSON call
     * from Open-Meteo (free, keyless, works with zero Google Play Services).
     */
    suspend fun fetchWeather(
        cityName: String,
        lat: Double,
        lon: Double,
        includeFullForecast: Boolean = true
    ): WeatherInfo? =
        withContext(Dispatchers.IO) {
            try {
                val query = buildString {
                    append("https://api.open-meteo.com/v1/forecast")
                    append("?latitude=").append(lat)
                    append("&longitude=").append(lon)
                    append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,wind_direction_10m")
                    if (includeFullForecast) {
                        append("&hourly=temperature_2m,precipitation_probability,weather_code,is_day")
                        append("&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max,wind_speed_10m_max")
                        append("&forecast_days=10")
                    } else {
                        append("&daily=temperature_2m_max,temperature_2m_min")
                        append("&forecast_days=1")
                    }
                    append("&timezone=auto")
                }
                val url = URL(query)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 7000
                }
                try {
                    if (conn.responseCode !in 200..299) return@withContext null
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val current = json.getJSONObject("current")
                    val temp = current.optDouble("temperature_2m", 0.0)
                    val feelsLike = current.optDouble("apparent_temperature", temp)
                    val humidity = current.optInt("relative_humidity_2m", 50)
                    val isDay = current.optInt("is_day", 1) == 1
                    val code = current.optInt("weather_code", 0)
                    val windSpeed = current.optDouble("wind_speed_10m", 0.0)
                    val windDir = current.optInt("wind_direction_10m", 0)
                    val currentTimePrefix = current.optString("time", "").take(13) // "yyyy-MM-ddTHH"

                    val dailyObj = json.optJSONObject("daily")
                    val high = dailyObj?.optJSONArray("temperature_2m_max")?.optDouble(0, temp) ?: temp
                    val low = dailyObj?.optJSONArray("temperature_2m_min")?.optDouble(0, temp) ?: temp
                    val uvToday = dailyObj?.optJSONArray("uv_index_max")?.optDouble(0, 0.0) ?: 0.0
                    val precipToday = dailyObj?.optJSONArray("precipitation_probability_max")?.optInt(0, 0) ?: 0
                    val sunriseToday = dailyObj?.optJSONArray("sunrise")?.optString(0, "")
                        ?.substringAfter('T', "")?.take(5).orEmpty()
                    val sunsetToday = dailyObj?.optJSONArray("sunset")?.optString(0, "")
                        ?.substringAfter('T', "")?.take(5).orEmpty()

                    // Parse next 24 hours starting at current local hour
                    val hourlyList = mutableListOf<HourlyForecastItem>()
                    val hourlyObj = json.optJSONObject("hourly")
                    if (includeFullForecast && hourlyObj != null) {
                        val times = hourlyObj.optJSONArray("time")
                        val temps = hourlyObj.optJSONArray("temperature_2m")
                        val precips = hourlyObj.optJSONArray("precipitation_probability")
                        val codes = hourlyObj.optJSONArray("weather_code")
                        val isDays = hourlyObj.optJSONArray("is_day")
                        if (times != null && temps != null && codes != null) {
                            var startIdx = 0
                            if (currentTimePrefix.isNotBlank()) {
                                for (i in 0 until times.length()) {
                                    if (times.optString(i).startsWith(currentTimePrefix)) {
                                        startIdx = i
                                        break
                                    }
                                }
                            }
                            val endIdx = (startIdx + 24).coerceAtMost(times.length())
                            for (i in startIdx until endIdx) {
                                val rawT = times.optString(i)
                                val label = if (i == startIdx) {
                                    "Now"
                                } else {
                                    runCatching { LocalDateTime.parse(rawT).format(hourlyLabelFmt) }
                                        .getOrDefault(rawT.substringAfter('T', rawT).take(5))
                                }
                                hourlyList += HourlyForecastItem(
                                    isoTime = rawT,
                                    hourLabel = label,
                                    temperatureC = temps.optDouble(i, temp),
                                    weatherCode = codes.optInt(i, code),
                                    precipProbability = precips?.optInt(i, 0) ?: 0,
                                    isDay = (isDays?.optInt(i, 1) ?: 1) == 1
                                )
                            }
                        }
                    }

                    // Parse 10-day forecast
                    val dailyList = mutableListOf<DailyForecastItem>()
                    if (includeFullForecast && dailyObj != null) {
                        val dates = dailyObj.optJSONArray("time")
                        val dCodes = dailyObj.optJSONArray("weather_code")
                        val highs = dailyObj.optJSONArray("temperature_2m_max")
                        val lows = dailyObj.optJSONArray("temperature_2m_min")
                        val precips = dailyObj.optJSONArray("precipitation_probability_max")
                        val uvs = dailyObj.optJSONArray("uv_index_max")
                        val winds = dailyObj.optJSONArray("wind_speed_10m_max")
                        val sunrises = dailyObj.optJSONArray("sunrise")
                        val sunsets = dailyObj.optJSONArray("sunset")
                        if (dates != null && highs != null && lows != null) {
                            for (i in 0 until dates.length()) {
                                val parsedDate = runCatching { LocalDate.parse(dates.optString(i)) }.getOrNull() ?: continue
                                dailyList += DailyForecastItem(
                                    date = parsedDate,
                                    weatherCode = dCodes?.optInt(i, code) ?: code,
                                    highC = highs.optDouble(i, temp),
                                    lowC = lows.optDouble(i, temp),
                                    precipProbabilityMax = precips?.optInt(i, 0) ?: 0,
                                    uvIndexMax = uvs?.optDouble(i, 0.0) ?: 0.0,
                                    windSpeedMaxKmh = winds?.optDouble(i, 0.0) ?: 0.0,
                                    sunrise = sunrises?.optString(i, "")?.substringAfter('T', "")?.take(5).orEmpty(),
                                    sunset = sunsets?.optString(i, "")?.substringAfter('T', "")?.take(5).orEmpty()
                                )
                            }
                        }
                    }

                    WeatherInfo(
                        temperatureC = temp,
                        feelsLikeC = feelsLike,
                        humidityPercent = humidity,
                        windSpeedKmh = windSpeed,
                        windDirectionDeg = windDir,
                        uvIndex = uvToday,
                        precipProbabilityToday = precipToday,
                        isDay = isDay,
                        sunrise = sunriseToday.ifBlank { "08:00" },
                        sunset = sunsetToday.ifBlank { "17:00" },
                        conditionLabel = weatherCodeToLabel(code),
                        weatherCode = code,
                        highC = high,
                        lowC = low,
                        cityName = cityName,
                        hourly = hourlyList,
                        daily = dailyList,
                        isLive = true,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                } finally {
                    conn.disconnect()
                }
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Searches cities worldwide using Open-Meteo's free keyless Geocoding API.
     */
    suspend fun searchCities(query: String): List<WeatherCityMatch> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 6000
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext emptyList()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val name = o.optString("name").trim()
                    if (name.isBlank()) return@mapNotNull null
                    WeatherCityMatch(
                        name = name,
                        admin1 = o.optString("admin1", "").trim(),
                        countryCode = o.optString("country_code", "").trim(),
                        lat = o.optDouble("latitude", 0.0),
                        lon = o.optDouble("longitude", 0.0)
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1 -> "Mostly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        85, 86 -> "Snow Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Mild"
    }

    fun weatherCodeToEmoji(code: Int, isDay: Boolean = true): String = when (code) {
        0 -> if (isDay) "☀️" else "🌙"
        1, 2 -> if (isDay) "⛅" else "☁️"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
        71, 73, 75, 77, 85, 86 -> "❄️"
        95, 96, 99 -> "⛈️"
        else -> if (isDay) "🌤️" else "🌙"
    }

    fun windDirectionToCompass(deg: Int): String {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((deg % 360) + 360) % 360 + 22) / 45 % 8
        return dirs[idx]
    }
}

data class DetectedTelegramChat(
    val chatId: String,
    val displayName: String
)

sealed class TelegramInboundCommand {
    data class AddChore(val title: String, val stars: Int, val category: String) : TelegramInboundCommand()
    data object ListChores : TelegramInboundCommand()
    data object ListStars : TelegramInboundCommand()
    data object Help : TelegramInboundCommand()
}

data class TelegramPollResult(
    val latestUpdateId: Long,
    val commands: List<TelegramInboundCommand>,
    val httpCode: Int = 200,
    val updateCount: Int = 0,
    val mismatchedChatIds: List<String> = emptyList(),
    val statusMessage: String = ""
)

object TelegramService {

    /**
     * Calls Telegram Bot API directly (POST /bot<TOKEN>/sendMessage).
     */
    suspend fun sendBotMessage(
        botToken: String,
        chatId: String,
        text: String
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isBlank() || cleanChatId.isBlank()) {
            return@withContext false to "Bot token or Chat ID not set"
        }
        try {
            val url = URL("https://api.telegram.org/bot$cleanToken/sendMessage")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                val payload = JSONObject().apply {
                    put("chat_id", cleanChatId)
                    put("text", text)
                }
                OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val respText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code in 200..299) {
                    true to "Delivered via Telegram Bot"
                } else {
                    val desc = runCatching { JSONObject(respText).optString("description") }.getOrDefault("")
                    false to "Telegram error ($code): ${desc.ifBlank { "Check token & chat ID" }}"
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            false to "Telegram network error (${e.javaClass.simpleName})"
        }
    }

    /**
     * Reads recent bot updates so the user can send "hi" to their bot and auto-detect Chat ID in 1 tap.
     */
    suspend fun detectLatestChatId(botToken: String): Result<DetectedTelegramChat> = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        if (cleanToken.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter your Telegram Bot Token first."))
        }
        try {
            val url = URL("https://api.telegram.org/bot$cleanToken/getUpdates")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val desc = runCatching { JSONObject(body).optString("description") }.getOrDefault("HTTP $code")
                    return@withContext Result.failure(IllegalStateException("Telegram API error: $desc"))
                }
                val resultArr = JSONObject(body).optJSONArray("result")
                if (resultArr == null || resultArr.length() == 0) {
                    return@withContext Result.failure(
                        IllegalStateException("No messages found yet. Open Telegram, send '/start' to your bot, then tap Detect again.")
                    )
                }
                for (i in resultArr.length() - 1 downTo 0) {
                    val update = resultArr.getJSONObject(i)
                    val msg = update.optJSONObject("message")
                        ?: update.optJSONObject("channel_post")
                        ?: update.optJSONObject("edited_message")
                        ?: continue
                    val chat = msg.optJSONObject("chat") ?: continue
                    val chatId = chat.getLong("id").toString()
                    val title = chat.optString("title").ifBlank {
                        listOf(chat.optString("first_name"), chat.optString("last_name"))
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                            .ifBlank { chat.optString("username", "Chat $chatId") }
                    }
                    return@withContext Result.success(DetectedTelegramChat(chatId, title))
                }
                Result.failure(IllegalStateException("No chat message found. Send a message to your bot first."))
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Polls Telegram Bot API `getUpdates` for inbound chore commands from the configured family chat.
     * Supported commands:
     *   /addchore Empty dishwasher 100
     *   /addchore@MyBot Empty dishwasher 100
     *   /chore Take out trash | 75 | Outdoor
     *   /chores
     *   /stars
     *   /help
     */
    suspend fun pollInboundCommands(
        botToken: String,
        allowedChatId: String,
        lastUpdateId: Long
    ): TelegramPollResult? = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        val cleanChat = allowedChatId.trim()
        if (cleanToken.isBlank() || cleanChat.isBlank()) return@withContext null

        val offsetParam = if (lastUpdateId > 0L) "?offset=${lastUpdateId + 1}&limit=25&timeout=0" else "?limit=25&timeout=0"
        try {
            val url = URL("https://api.telegram.org/bot$cleanToken/getUpdates$offsetParam")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 6000
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code == 409) {
                    return@withContext TelegramPollResult(
                        latestUpdateId = lastUpdateId,
                        commands = emptyList(),
                        httpCode = 409,
                        statusMessage = "HTTP 409 Conflict: A webhook is active on this bot (e.g. n8n), which blocks Telegram polling. Tap 'Clear Webhook' below to let Zkylight read commands directly."
                    )
                }
                if (code !in 200..299) {
                    val desc = runCatching { JSONObject(body).optString("description") }.getOrDefault("HTTP $code")
                    return@withContext TelegramPollResult(
                        latestUpdateId = lastUpdateId,
                        commands = emptyList(),
                        httpCode = code,
                        statusMessage = "Telegram getUpdates error ($code): ${desc.ifBlank { "Check bot token" }}"
                    )
                }
                val arr = JSONObject(body).optJSONArray("result")
                    ?: return@withContext TelegramPollResult(
                        latestUpdateId = lastUpdateId,
                        commands = emptyList(),
                        httpCode = code,
                        statusMessage = "Connected (HTTP $code), empty response."
                    )
                var maxId = lastUpdateId
                val commands = mutableListOf<TelegramInboundCommand>()
                val otherChats = linkedSetOf<String>()
                val nowEpochSec = System.currentTimeMillis() / 1000L

                for (i in 0 until arr.length()) {
                    val upd = arr.getJSONObject(i)
                    val uid = upd.optLong("update_id", 0L)
                    if (uid > maxId) maxId = uid

                    val msg = upd.optJSONObject("message")
                        ?: upd.optJSONObject("edited_message")
                        ?: upd.optJSONObject("channel_post")
                        ?: continue

                    // On initial bootstrap (lastUpdateId == 0), only skip stale messages older than 15 minutes
                    // so a freshly sent /addchore executes immediately on the very first poll.
                    val msgDateSec = msg.optLong("date", 0L)
                    if (lastUpdateId == 0L && msgDateSec > 0L && (nowEpochSec - msgDateSec) > 15 * 60L) {
                        continue
                    }

                    val chatId = msg.optJSONObject("chat")?.optLong("id")?.toString().orEmpty()
                    if (chatId.isBlank()) continue
                    if (chatId != cleanChat) {
                        otherChats += chatId
                        continue
                    }
                    val text = msg.optString("text", "")
                        .ifBlank { msg.optString("caption", "") }
                        .trim()
                    if (text.isBlank()) continue

                    parseCommand(text)?.let { commands += it }
                }

                val statusMsg = when {
                    commands.isNotEmpty() ->
                        "Processed ${commands.size} Telegram command(s)!"
                    otherChats.isNotEmpty() ->
                        "Saw ${arr.length()} message(s), but from Chat ID ${otherChats.joinToString()} instead of configured $cleanChat. Tap Auto-Detect or update Chat ID."
                    arr.length() == 0 ->
                        "Connected (HTTP 200), 0 new messages in inbox. In a group chat, ensure @BotFather /setprivacy is Disabled (or bot is Group Admin), then send /addchore again."
                    else ->
                        "Connected (HTTP 200), checked ${arr.length()} update(s), no /addchore command matched."
                }

                TelegramPollResult(
                    latestUpdateId = maxId,
                    commands = commands,
                    httpCode = code,
                    updateCount = arr.length(),
                    mismatchedChatIds = otherChats.toList(),
                    statusMessage = statusMsg
                )
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            TelegramPollResult(
                latestUpdateId = lastUpdateId,
                commands = emptyList(),
                httpCode = -1,
                statusMessage = "Network error checking Telegram (${e.javaClass.simpleName})"
            )
        }
    }

    /**
     * Removes an active Telegram webhook so `getUpdates` polling can work directly on the tablet.
     */
    suspend fun clearWebhook(botToken: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        if (cleanToken.isBlank()) return@withContext false to "Enter your Telegram Bot Token first."
        try {
            val url = URL("https://api.telegram.org/bot$cleanToken/deleteWebhook?drop_pending_updates=false")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 7000
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code in 200..299) {
                    true to "Webhook cleared! Now send /addchore in Telegram and tap 'Check Bot Inbox Now'."
                } else {
                    val desc = runCatching { JSONObject(body).optString("description") }.getOrDefault("HTTP $code")
                    false to "Could not clear webhook ($code): $desc"
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            false to "Network error clearing webhook (${e.javaClass.simpleName})"
        }
    }

    private fun parseCommand(raw: String): TelegramInboundCommand? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("/")) return null
        val firstWs = trimmed.indexOfFirst { it.isWhitespace() }
        val commandToken = (if (firstWs >= 0) trimmed.substring(0, firstWs) else trimmed)
            .lowercase()
            .substringBefore('@')
        val payload = if (firstWs >= 0) trimmed.substring(firstWs + 1).trim() else ""

        return when (commandToken) {
            "/chores" -> TelegramInboundCommand.ListChores
            "/stars" -> TelegramInboundCommand.ListStars
            "/help" -> TelegramInboundCommand.Help
            "/addchore", "/chore" -> {
                if (payload.isBlank()) return null
                if ('|' in payload) {
                    val parts = payload.split('|').map { it.trim() }
                    val title = parts.getOrNull(0).orEmpty()
                    val stars = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(10, 2000) ?: 75
                    val category = parts.getOrNull(2).orEmpty().ifBlank { "Telegram" }
                    if (title.isNotBlank()) TelegramInboundCommand.AddChore(title, stars, category) else null
                } else {
                    val tokens = payload.split(Regex("\\s+"))
                    val lastAsNumber = tokens.lastOrNull()?.toIntOrNull()
                    if (lastAsNumber != null && tokens.size >= 2) {
                        val title = tokens.dropLast(1).joinToString(" ")
                        TelegramInboundCommand.AddChore(title, lastAsNumber.coerceIn(10, 2000), "Telegram")
                    } else {
                        TelegramInboundCommand.AddChore(payload, 75, "Telegram")
                    }
                }
            }
            else -> null
        }
    }

    /**
     * Dispatches an event to Direct Telegram Bot API and/or an optional n8n webhook.
     */
    suspend fun dispatchAlert(
        settings: AppSettings,
        eventType: String,
        text: String,
        kidName: String,
        detail: String,
        stars: Int
    ): String = withContext(Dispatchers.IO) {
        val statuses = mutableListOf<String>()

        if (settings.telegramBotToken.isNotBlank() && settings.telegramChatId.isNotBlank()) {
            val (_, botStatus) = sendBotMessage(settings.telegramBotToken, settings.telegramChatId, text)
            statuses += botStatus
        }

        if (settings.telegramWebhookUrl.isNotBlank()) {
            val webhookStatus = postWebhook(settings.telegramWebhookUrl, eventType, text, kidName, detail, stars)
            statuses += webhookStatus
        }

        if (statuses.isEmpty()) {
            "Local log only (Configure Telegram Bot in Settings)"
        } else {
            statuses.joinToString(" • ")
        }
    }

    private fun postWebhook(
        webhookUrl: String,
        eventType: String,
        payloadText: String,
        kidName: String,
        detail: String,
        stars: Int
    ): String {
        return try {
            val conn = (URL(webhookUrl.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                val json = JSONObject().apply {
                    put("source", "zkylight")
                    put("event", eventType)
                    put("kid", kidName)
                    put("detail", detail)
                    put("stars", stars)
                    put("text", payloadText)
                }
                OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }
                val code = conn.responseCode
                if (code in 200..299) "Webhook HTTP $code" else "Webhook failed ($code)"
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            "Webhook unreachable (${e.javaClass.simpleName})"
        }
    }
}

object ServerHealthMonitor {

    suspend fun checkAllServices(settings: AppSettings): List<ServiceHealthStatus> = coroutineScope {
        val bookOrbitProbe = if (settings.bookOrbitUrl.isBlank()) {
            ""
        } else if (settings.bookOrbitApiKey.isNotBlank()) {
            settings.bookOrbitUrl.trimEnd('/') + "/api/v1/auth/me"
        } else {
            settings.bookOrbitUrl.trim()
        }
        val targets = listOf(
            Triple("dashboard", "Server Dashboard", settings.serverDashboardUrl.trim()),
            Triple("keepbridge", "Keep Bridge", if (settings.hubServerUrl.isBlank()) "" else settings.hubServerUrl.trimEnd('/') + "/api/health"),
            Triple("immich", "Immich Photos", if (settings.immichUrl.isBlank()) "" else settings.immichUrl.trimEnd('/') + "/api/server/ping"),
            Triple("emby", "Emby Media", if (settings.embyUrl.isBlank()) "" else settings.embyUrl.trimEnd('/') + "/System/Ping"),
            Triple("bookorbit", "BookOrbit", bookOrbitProbe),
            Triple("n8n", "n8n", if (settings.n8nUrl.isBlank()) "" else settings.n8nUrl.trimEnd('/') + "/healthz")
        )
        targets.map { (id, name, probeUrl) ->
            async(Dispatchers.IO) {
                val displayUrl = when (id) {
                    "keepbridge" -> settings.hubServerUrl
                    "immich" -> settings.immichUrl
                    "emby" -> settings.embyUrl
                    "bookorbit" -> settings.bookOrbitUrl
                    "n8n" -> settings.n8nUrl
                    else -> settings.serverDashboardUrl
                }
                val headers = when (id) {
                    "keepbridge" -> if (settings.hubApiKey.isNotBlank()) mapOf("X-Hub-Key" to settings.hubApiKey) else emptyMap()
                    "emby" -> if (settings.embyApiKey.isNotBlank()) mapOf("X-Emby-Token" to settings.embyApiKey) else emptyMap()
                    "bookorbit" -> if (settings.bookOrbitApiKey.isNotBlank()) {
                        mapOf(
                            "Authorization" to "Bearer ${settings.bookOrbitApiKey}",
                            "X-Api-Key" to settings.bookOrbitApiKey
                        )
                    } else emptyMap()
                    else -> emptyMap()
                }
                val primary = probeEndpoint(
                    id = id,
                    name = name,
                    displayUrl = displayUrl,
                    probeUrl = probeUrl,
                    extraHeaders = headers
                )
                if ((id == "emby" || id == "bookorbit" || id == "n8n") && primary.isOnline == false && displayUrl.isNotBlank() && probeUrl != displayUrl) {
                    probeEndpoint(id = id, name = name, displayUrl = displayUrl, probeUrl = displayUrl, extraHeaders = headers)
                } else {
                    primary
                }
            }
        }.awaitAll()
    }

    private fun probeEndpoint(
        id: String,
        name: String,
        displayUrl: String,
        probeUrl: String,
        extraHeaders: Map<String, String>
    ): ServiceHealthStatus {
        val started = System.currentTimeMillis()
        return try {
            val conn = (URL(probeUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                instanceFollowRedirects = true
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val code = conn.responseCode
                val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                if (code in 200..399) {
                    val extra = if (id == "keepbridge") {
                        runCatching {
                            val body = conn.inputStream.bufferedReader().use { it.readText() }
                            val j = JSONObject(body)
                            val keepOk = j.optBoolean("keep_connected", false)
                            val count = j.optInt("list_count", 0)
                            if (keepOk) "Keep Connected ($count lists)" else "Hub up • Keep offline"
                        }.getOrDefault("Online (HTTP $code)")
                    } else {
                        "Online (HTTP $code)"
                    }
                    ServiceHealthStatus(
                        id = id,
                        name = name,
                        url = displayUrl,
                        isOnline = true,
                        detail = extra,
                        latencyMs = latency
                    )
                } else {
                    ServiceHealthStatus(
                        id = id,
                        name = name,
                        url = displayUrl,
                        isOnline = false,
                        detail = "HTTP $code",
                        latencyMs = latency
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            ServiceHealthStatus(
                id = id,
                name = name,
                url = displayUrl,
                isOnline = false,
                detail = "Unreachable (${e.javaClass.simpleName})",
                latencyMs = null
            )
        }
    }
}
