package com.example.zkylight.data

import com.example.zkylight.model.SkiCamFeed
import com.example.zkylight.model.SkiResortStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * Provides curated live webcam feeds and Open-Meteo snowfall/temperature telemetry
 * for 9 Alberta & BC Rockies ski resorts in ONE lightweight batch HTTP request (~10 KB JSON).
 */
object SkiResortsService {

    val DEFAULT_RESORTS: List<SkiResortStatus> = listOf(
        SkiResortStatus(
            id = "nakiska",
            name = "Nakiska",
            region = "Kananaskis, AB",
            lat = 50.9426,
            lon = -115.1511,
            cams = listOf(
                SkiCamFeed("Mid-Mountain", "https://secure.skircr.com/cams/nacam5/nacam5.jpg"),
                SkiCamFeed("Gold Chair", "https://secure.skircr.com/cams/nacam2/nacam2.jpg"),
                SkiCamFeed("Base Area", "https://secure.skircr.com/cams/nacam3/nacam3.jpg"),
                SkiCamFeed("Upper Slope", "https://secure.skircr.com/cams/nacam6/nacam6.jpg")
            )
        ),
        SkiResortStatus(
            id = "lake_louise",
            name = "Lake Louise",
            region = "Banff NP, AB",
            lat = 51.4419,
            lon = -116.1622,
            cams = listOf(
                SkiCamFeed("Gondola Top", "https://cams.skilouise.com/cam1.jpg"),
                SkiCamFeed("Base Area", "https://cams.skilouise.com/cam2.jpg"),
                SkiCamFeed("Ptarmigan", "https://cams.skilouise.com/cam3.jpg"),
                SkiCamFeed("Summit", "https://cams.skilouise.com/cam8.jpg")
            )
        ),
        SkiResortStatus(
            id = "sunshine",
            name = "Sunshine Village",
            region = "Banff NP, AB",
            lat = 51.1150,
            lon = -115.7633,
            cams = listOf(
                SkiCamFeed(
                    label = "Lookout / Mountain",
                    imageUrl = "https://i.ytimg.com/vi/MoqbQfOSTF8/hqdefault_live.jpg",
                    liveWebUrl = "https://www.youtube.com/embed/MoqbQfOSTF8?autoplay=1&mute=1"
                ),
                SkiCamFeed(
                    label = "Village Cam",
                    imageUrl = "https://i.ytimg.com/vi/q0V9PZ7wBDE/hqdefault_live.jpg",
                    liveWebUrl = "https://www.youtube.com/embed/q0V9PZ7wBDE?autoplay=1&mute=1"
                ),
                SkiCamFeed(
                    label = "Summit Live",
                    imageUrl = "https://i.ytimg.com/vi/_i6YKfZRtNM/hqdefault_live.jpg",
                    liveWebUrl = "https://www.youtube.com/embed/_i6YKfZRtNM?autoplay=1&mute=1"
                )
            )
        ),
        SkiResortStatus(
            id = "norquay",
            name = "Mt. Norquay",
            region = "Banff, AB",
            lat = 51.2036,
            lon = -115.6003,
            cams = listOf(
                SkiCamFeed(
                    label = "Summit View",
                    // Public resort webcam embed key published on banffnorquay.com (not a personal API key)
                    imageUrl = "https://api.skaping.com/media/getLatest?format=jpg&api_key=smLPA-pXIuF-y7Tnn-2kFGW&quality=large"
                )
            )
        ),
        SkiResortStatus(
            id = "panorama",
            name = "Panorama",
            region = "Invermere, BC",
            lat = 50.4602,
            lon = -116.2381,
            cams = listOf(
                SkiCamFeed("Mile 1 / Mountain", "https://www.panoramaresort.com/webcam-api/latest/10/1280/720"),
                SkiCamFeed("Showoff", "https://www.panoramaresort.com/webcam-api/latest/21/1280/720")
            )
        ),
        SkiResortStatus(
            id = "kicking_horse",
            name = "Kicking Horse",
            region = "Golden, BC",
            lat = 51.2977,
            lon = -117.0483,
            cams = listOf(
                SkiCamFeed("Eagle's Eye", "https://secure.skircr.com/cams/khcam3/eagleeyecam.jpg"),
                SkiCamFeed("Crystal Bowl", "https://secure.skircr.com/cams/KHCAM7/CrystalBowl.jpg"),
                SkiCamFeed("Terminator", "https://secure.skircr.com/cams/khcam6/terminator.jpg"),
                SkiCamFeed("Stairway", "https://secure.skircr.com/cams/khcam5/stairway.jpg")
            )
        ),
        SkiResortStatus(
            id = "fernie",
            name = "Fernie Alpine",
            region = "Fernie, BC",
            lat = 49.4628,
            lon = -115.0872,
            cams = listOf(
                SkiCamFeed("Upper Mountain", "https://secure.skircr.com/cams/fecam6/image.jpg"),
                SkiCamFeed("Base Plaza", "https://secure.skircr.com/cams/fecam1/image.jpg"),
                SkiCamFeed("Timber Bowl", "https://secure.skircr.com/cams/fecam8/image.jpg")
            )
        ),
        SkiResortStatus(
            id = "castle",
            name = "Castle Mountain",
            region = "Pincher Creek, AB",
            lat = 49.3177,
            lon = -114.4148,
            cams = listOf(
                SkiCamFeed("Base / Huckleberry", "https://skicastle.ca/images/7081/video.jpg")
            )
        ),
        SkiResortStatus(
            id = "pass_powderkeg",
            name = "Pass Powderkeg",
            region = "Crowsnest Pass, AB",
            lat = 49.6005,
            lon = -114.4557,
            cams = listOf(
                SkiCamFeed(
                    label = "Live Nest Snowcam",
                    imageUrl = null,
                    liveWebUrl = "https://video.nest.com/embedded/live/xoH5x41WHn?autoplay=1"
                )
            )
        )
    )

    fun cacheBustedUrl(baseUrl: String, refreshNonce: Long): String {
        if (refreshNonce <= 0L) return baseUrl
        val sep = if ('?' in baseUrl) '&' else '?'
        return "$baseUrl${sep}zk_t=$refreshNonce"
    }

    /**
     * Fetches live mountain temperature, weather code, snow depth (cm), last 24h snowfall (cm),
     * and today's forecast snowfall (cm) for all 9 ski resorts in a single Open-Meteo batch call.
     */
    suspend fun fetchAllResortConditions(
        existing: List<SkiResortStatus> = DEFAULT_RESORTS
    ): List<SkiResortStatus> = withContext(Dispatchers.IO) {
        val baseList = existing.ifEmpty { DEFAULT_RESORTS }
        val lats = baseList.joinToString(",") { it.lat.toString() }
        val lons = baseList.joinToString(",") { it.lon.toString() }
        val urlStr = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lats" +
            "&longitude=$lons" +
            "&current=temperature_2m,weather_code,snow_depth" +
            "&hourly=snowfall" +
            "&daily=snowfall_sum,temperature_2m_max,temperature_2m_min" +
            "&past_days=1" +
            "&forecast_days=2" +
            "&timezone=America%2FEdmonton"

        try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 8000
                setRequestProperty("User-Agent", "Zkylight/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext baseList
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = if (body.trimStart().startsWith("[")) {
                    JSONArray(body)
                } else {
                    JSONArray().put(JSONObject(body))
                }
                val nowMillis = System.currentTimeMillis()
                baseList.mapIndexed { idx, resort ->
                    val obj = arr.optJSONObject(idx) ?: return@mapIndexed resort
                    parseSingleResortWeather(resort, obj, nowMillis)
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            baseList
        }
    }

    private fun parseSingleResortWeather(
        resort: SkiResortStatus,
        json: JSONObject,
        nowMillis: Long
    ): SkiResortStatus {
        val current = json.optJSONObject("current")
        val tempC = current?.optDouble("temperature_2m")?.takeIf { !it.isNaN() }
        val weatherCode = current?.optInt("weather_code", resort.weatherCode) ?: resort.weatherCode
        val snowDepthMeters = current?.optDouble("snow_depth", 0.0)?.takeIf { !it.isNaN() } ?: 0.0
        val snowDepthCm = (snowDepthMeters * 100.0).roundToInt().coerceAtLeast(0)
        val currentHourPrefix = current?.optString("time", "").orEmpty().take(13) // "yyyy-MM-ddTHH"

        // Sum hourly snowfall (in cm) for the exact rolling past 24 hours up to current hour
        var snow24h = 0.0
        val hourly = json.optJSONObject("hourly")
        val hTimes = hourly?.optJSONArray("time")
        val hSnow = hourly?.optJSONArray("snowfall")
        if (hTimes != null && hSnow != null && hTimes.length() > 0) {
            var currentIdx = (hTimes.length() - 1).coerceAtLeast(0)
            if (currentHourPrefix.isNotBlank()) {
                for (i in 0 until hTimes.length()) {
                    if (hTimes.optString(i).startsWith(currentHourPrefix)) {
                        currentIdx = i
                        break
                    }
                }
            }
            val startIdx = (currentIdx - 23).coerceAtLeast(0)
            for (i in startIdx..currentIdx) {
                val v = hSnow.optDouble(i, 0.0)
                if (!v.isNaN() && v > 0.0) snow24h += v
            }
        }

        // With past_days=1, daily index 0 = yesterday, index 1 = today
        val daily = json.optJSONObject("daily")
        val snowSums = daily?.optJSONArray("snowfall_sum")
        val maxTemps = daily?.optJSONArray("temperature_2m_max")
        val minTemps = daily?.optJSONArray("temperature_2m_min")
        val todayIdx = if ((snowSums?.length() ?: 0) > 1) 1 else 0
        val snowToday = snowSums?.optDouble(todayIdx, 0.0)?.takeIf { !it.isNaN() }?.coerceAtLeast(0.0) ?: 0.0
        val highC = maxTemps?.optDouble(todayIdx)?.takeIf { !it.isNaN() }
        val lowC = minTemps?.optDouble(todayIdx)?.takeIf { !it.isNaN() }

        return resort.copy(
            temperatureC = tempC,
            highC = highC,
            lowC = lowC,
            weatherCode = weatherCode,
            snow24hCm = snow24h,
            snowTodayCm = snowToday,
            snowDepthCm = snowDepthCm,
            updatedAtMillis = nowMillis
        )
    }
}
