package com.example.zkylight.data

import com.example.zkylight.model.CalendarEvent
import com.example.zkylight.model.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

data class OrthodoxSyncResult(
    val events: List<CalendarEvent>,
    val liveVerifiedCount: Int,
    val totalCount: Int
)

/**
 * Fetches Eastern Orthodox Old Calendar (Julian) major feasts via the open-source Orthocal API:
 *   https://orthocal.info/api/julian/{year}/{month}/{day}/
 *
 * Verified Old Calendar dates (Gregorian civil dates in 1900–2099):
 *   - Nativity of Christ: January 7 (Julian Dec 25)
 *   - Theophany of Our Lord: January 19 (Julian Jan 6)
 *   - Holy Pascha & movable Great Feasts: Orthodox Paschalion
 */
object OrthodoxCalendarService {

    const val EVENT_ID_PREFIX = "orthocal_julian_"

    private data class FeastSeed(
        val key: String,
        val date: LocalDate,
        val fallbackTitle: String,
        val fallbackOldDateLabel: String
    )

    suspend fun fetchMajorFeasts(
        memberId: String,
        years: List<Int> = listOf(LocalDate.now().year, LocalDate.now().year + 1)
    ): OrthodoxSyncResult = withContext(Dispatchers.IO) {
        val seeds = years.distinct().flatMap { buildYearFeastSeeds(it) }
        val semaphore = Semaphore(6)

        val fetched = coroutineScope {
            seeds.map { seed ->
                async(Dispatchers.IO) {
                    val live = semaphore.withPermit {
                        fetchOrthocalJulianDay(seed.date)
                    }
                    val title = live?.summaryTitle?.takeIf { it.isNotBlank() } ?: seed.fallbackTitle
                    val notes = buildString {
                        val julianLabel = live?.julianDateLabel?.takeIf { it.isNotBlank() } ?: seed.fallbackOldDateLabel
                        append("Old Calendar (Julian): $julianLabel")
                        if (live != null && live.feastLevelDesc.isNotBlank()) {
                            append(" • ${live.feastLevelDesc}")
                        }
                        if (live != null && live.fastDesc.isNotBlank()) {
                            append("\nFast: ${live.fastDesc}")
                        }
                        append("\nSource: orthocal.info/api/julian")
                    }
                    val event = CalendarEvent(
                        id = "${EVENT_ID_PREFIX}${seed.date}_${seed.key}",
                        title = "☦️ $title",
                        memberId = memberId,
                        date = seed.date,
                        startHour = 7,
                        startMinute = 0,
                        endHour = 8,
                        endMinute = 0,
                        isAllDay = true,
                        location = "Orthodox Old Calendar",
                        notes = notes,
                        syncStatus = SyncStatus.SYNCED,
                        externalId = "${EVENT_ID_PREFIX}${seed.date}_${seed.key}",
                        isReadOnly = true
                    )
                    event to (live != null)
                }
            }.awaitAll()
        }

        val liveCount = fetched.count { it.second }
        OrthodoxSyncResult(
            events = fetched.map { it.first }.sortedBy { it.date },
            liveVerifiedCount = liveCount,
            totalCount = fetched.size
        )
    }

    private data class OrthocalDayInfo(
        val summaryTitle: String,
        val feastLevelDesc: String,
        val fastDesc: String,
        val julianDateLabel: String
    )

    private fun fetchOrthocalJulianDay(date: LocalDate): OrthocalDayInfo? {
        val url = "https://orthocal.info/api/julian/${date.year}/${date.monthValue}/${date.dayOfMonth}/"
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 7000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "ZkylightTablet/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return null
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(raw)
                val summary = json.optString("summary_title", "").trim()
                    .ifBlank { json.optJSONArray("feasts")?.optString(0)?.trim().orEmpty() }
                val feastDesc = json.optString("feast_level_description", "").trim()
                val fastDesc = json.optString("fast_level_desc", "").trim()
                val jMonth = json.optInt("month", 0)
                val jDay = json.optInt("day", 0)
                val julianLabel = if (jMonth in 1..12 && jDay in 1..31) {
                    val mName = Month.of(jMonth).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                    "$mName $jDay"
                } else ""
                OrthocalDayInfo(
                    summaryTitle = summary,
                    feastLevelDesc = feastDesc,
                    fastDesc = fastDesc,
                    julianDateLabel = julianLabel
                )
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Exact Julian (Old Calendar) major feast dates mapped to civil Gregorian dates.
     * Verified against https://orthocal.info/api/julian/ (e.g. Jan 7 = Nativity, Jan 19 = Theophany).
     */
    private fun buildYearFeastSeeds(year: Int): List<FeastSeed> {
        val pascha = computeOrthodoxPaschaGregorian(year)
        return listOf(
            // Fixed Old Calendar Great Feasts & Major Celebrations (Julian + 13 days)
            FeastSeed("nativity", LocalDate.of(year, 1, 7), "Nativity of Christ", "Dec 25"),
            FeastSeed("circumcision", LocalDate.of(year, 1, 14), "Circumcision of Our Lord & St. Basil", "Jan 1"),
            FeastSeed("theophany", LocalDate.of(year, 1, 19), "Theophany of Our Lord", "Jan 6"),
            FeastSeed("meeting", LocalDate.of(year, 2, 15), "Meeting of Our Lord in the Temple", "Feb 2"),
            FeastSeed("annunciation", LocalDate.of(year, 4, 7), "Annunciation of the Most Holy Theotokos", "Mar 25"),
            FeastSeed("john_nativity", LocalDate.of(year, 7, 7), "Nativity of St. John the Baptist", "Jun 24"),
            FeastSeed("peter_paul", LocalDate.of(year, 7, 12), "Holy Apostles Peter and Paul", "Jun 29"),
            FeastSeed("transfiguration", LocalDate.of(year, 8, 19), "Transfiguration of Our Lord", "Aug 6"),
            FeastSeed("dormition", LocalDate.of(year, 8, 28), "Dormition of the Most Holy Theotokos", "Aug 15"),
            FeastSeed("john_beheading", LocalDate.of(year, 9, 11), "Beheading of St. John the Baptist", "Aug 29"),
            FeastSeed("theotokos_nativity", LocalDate.of(year, 9, 21), "Nativity of the Most Holy Theotokos", "Sep 8"),
            FeastSeed("cross", LocalDate.of(year, 9, 27), "Exaltation of the Precious Cross", "Sep 14"),
            FeastSeed("pokrova", LocalDate.of(year, 10, 14), "Protection of the Most Holy Theotokos (Pokrova)", "Oct 1"),
            FeastSeed("entry_temple", LocalDate.of(year, 12, 4), "Entry of the Most Holy Theotokos into the Temple", "Nov 21"),
            FeastSeed("st_nicholas", LocalDate.of(year, 12, 19), "St. Nicholas the Wonderworker", "Dec 6"),
            // Movable Great Feasts anchored to Orthodox Pascha
            FeastSeed("palm_sunday", pascha.minusDays(7), "Palm Sunday (Entry into Jerusalem)", "Pascha -7d"),
            FeastSeed("great_friday", pascha.minusDays(2), "Great and Holy Friday", "Pascha -2d"),
            FeastSeed("pascha", pascha, "Holy Pascha (Resurrection of Our Lord)", "Pascha"),
            FeastSeed("ascension", pascha.plusDays(39), "Ascension of Our Lord", "Pascha +39d"),
            FeastSeed("pentecost", pascha.plusDays(49), "Holy Pentecost (Trinity Sunday)", "Pascha +49d")
        )
    }

    /**
     * Meeus Julian Easter algorithm converted to civil Gregorian calendar (+13 days for 1900–2099).
     * Examples: 2026 -> Apr 12, 2027 -> May 2, 2028 -> Apr 16.
     */
    fun computeOrthodoxPaschaGregorian(year: Int): LocalDate {
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val julianMonth = (d + e + 114) / 31 // 3 = March, 4 = April
        val julianDay = ((d + e + 114) % 31) + 1
        val julianOffsetDays = (year / 100) - (year / 400) - 2L // 13 days for 1900..2099
        return LocalDate.of(year, julianMonth, julianDay).plusDays(julianOffsetDays)
    }
}
