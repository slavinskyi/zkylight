package com.example.zkylight.model

import java.time.LocalDate
import java.util.UUID

enum class MemberRole {
    FAMILY,
    PARENT,
    KID
}

enum class CalendarLinkType {
    LOCAL_ONLY,
    GOOGLE_OAUTH,
    ICAL_URL
}

enum class SyncStatus {
    SYNCED,
    PENDING_SYNC,
    LOCAL_ONLY
}

enum class ChoreStatus {
    AVAILABLE,
    CLAIMED,
    COMPLETED
}

enum class RewardType {
    TABLET_TIME,
    CASH_CAD
}

enum class NavDestination {
    DASHBOARD,
    CALENDAR,
    CHORES,
    LISTS,
    PHOTOS,
    DRAW,
    WEATHER,
    SKI_CAMS,
    SERVICES,
    SETTINGS
}

enum class CalendarViewMode {
    WEEK,
    SUMMARY,
    MONTH,
    DAY
}

enum class AppThemePreset(
    val displayName: String,
    val previewBgHex: Long,
    val previewNavHex: Long,
    val previewAccentHex: Long
) {
    SKYLIGHT_LIGHT("Skylight Light", 0xFFF5F7FB, 0xFF1A2234, 0xFF0F766E),
    MIDNIGHT_DARK("Midnight Dark", 0xFF0F172A, 0xFF090E1A, 0xFF2DD4BF),
    WARM_SAND("Warm Sand", 0xFFFAF6F0, 0xFF2D221D, 0xFFC26D3A),
    NORDIC_FOREST("Nordic Forest", 0xFFF2F7F4, 0xFF142821, 0xFF15803D),
    OCEAN_BREEZE("Ocean Breeze", 0xFFF0F7FF, 0xFF0E253D, 0xFF2563EB)
}

enum class SlideshowWidgetStyle(val displayName: String) {
    TRANSPARENT_BOLD_SANS("Bold Sans Transparent"),
    TRANSPARENT_CLEAN("Light Sans Transparent"),
    TRANSPARENT_MONO("Monospace Transparent"),
    ELEGANT_SERIF("Classic Serif Transparent"),
    BOLD_SERIF_TRANSPARENT("Bold Serif Transparent"),
    CONDENSED_DISPLAY("Ultra-Bold Display"),
    STACKED_EDITORIAL("Stacked Big Clock"),
    FROSTED_GLASS("Frosted Glass Card"),
    BOLD_MINIMAL("Minimal Pill"),
    HIDDEN("Hidden")
}

enum class ScreensaverMode(val displayName: String) {
    PHOTO_SLIDESHOW("Photo Slideshow"),
    FLIP_CLOCK("Fullscreen Flip Clock")
}

enum class FlipClockStyle(
    val displayName: String,
    val description: String
) {
    CLASSIC_SPLIT("Classic Flip", "Clean iconic split-flap cards matching your app theme"),
    THEME_TINTED("Theme Tinted", "Accent-tinted flip cards with date, weekday & seconds"),
    SCENIC_HORIZON("Scenic Horizon", "Lightweight vector landscape silhouette behind split cards"),
    RETRO_CONTRAST("High Contrast", "Deep charcoal cards with bold accent-colored digits"),
    MINIMAL_SPLIT("Minimal Floating", "Frameless giant split digits with crisp center line")
}

enum class SlideshowFitMode(val displayName: String) {
    ADAPTIVE_SMART("Portrait Tiled + Blur Landscape"),
    BLUR_FILL("Smart Blur Fit"),
    FIT_CLEAN("Fit (No Crop)"),
    FILL_CROP("Fill & Crop"),
    COLLAGE_TILED("Tiled Side-by-Side"),
    STRETCH("Stretched")
}

enum class LockUnlockMethod(
    val displayName: String,
    val shortHint: String,
    val description: String
) {
    SWIPE_UP_AND_HOLD_5S(
        displayName = "Swipe Up + Hold 5s",
        shortHint = "Tap Unlock → Swipe up & hold 5s",
        description = "Tap Unlock, swipe the handle up to the top, then hold for 5 seconds."
    ),
    HOLD_5S(
        displayName = "Hold 5 Seconds",
        shortHint = "Tap Unlock → Hold circle 5s",
        description = "Tap Unlock and press & hold the big circle continuously for 5 seconds."
    ),
    SEQUENCE_123_HOLD(
        displayName = "Tap 1 → 2 → 3 + Hold 3s",
        shortHint = "Tap Unlock → Tap 1-2-3 & hold 3s",
        description = "Tap numbered circles 1, 2, 3 in order, then hold for 3 seconds."
    ),
    SIMPLE_MATH(
        displayName = "Quick Math Problem",
        shortHint = "Tap Unlock → Solve math problem",
        description = "Answer a simple addition question — easy for older kids, stops toddlers."
    ),
    PARENT_PIN(
        displayName = "Parent PIN",
        shortHint = "Tap Unlock → Enter Parent PIN",
        description = "Requires your 4-digit Parent PIN to leave the locked section."
    )
}

enum class BrandLogoIcon(
    val displayName: String,
    val emoji: String
) {
    STAR("Star", "⭐"),
    BEAR("Bear", "🐻"),
    SUN("Sun", "☀️"),
    RAINBOW("Rainbow", "🌈"),
    UNICORN("Unicorn", "🦄"),
    CAT("Kitty", "🐱"),
    DOG("Puppy", "🐶"),
    FOX("Fox", "🦊"),
    OWL("Owl", "🦉"),
    BUTTERFLY("Butterfly", "🦋"),
    FLOWER("Flower", "🌸"),
    HOUSE("Home", "🏡")
}

data class GoogleCalendarInfo(
    val id: String,
    val summary: String,
    val primary: Boolean = false,
    val timeZone: String = ""
)

data class GoogleAccountConfig(
    val id: String = UUID.randomUUID().toString(),
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val tokenExpiresAtMillis: Long = 0L,
    val calendars: List<GoogleCalendarInfo> = emptyList()
)

data class FamilyMember(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val role: MemberRole,
    val colorHex: Long,
    val emoji: String,
    val stars: Int = 0,
    val calendarEmail: String = "",
    val calendarLinkType: CalendarLinkType = CalendarLinkType.LOCAL_ONLY,
    val googleAccountId: String? = null,
    val googleCalendarId: String? = null,
    val icalUrl: String = ""
)

data class CalendarEvent(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val memberId: String,
    val date: LocalDate,
    val startHour: Int,
    val startMinute: Int = 0,
    val endHour: Int,
    val endMinute: Int = 0,
    val isAllDay: Boolean = false,
    val location: String = "",
    val notes: String = "",
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val externalId: String? = null,
    val googleAccountId: String? = null,
    val googleCalendarId: String? = null,
    val isReadOnly: Boolean = false
)

data class Chore(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val stars: Int = 50,
    val category: String = "Household",
    val status: ChoreStatus = ChoreStatus.AVAILABLE,
    val claimedById: String? = null,
    val completedAtMillis: Long? = null,
    val repeatable: Boolean = true
)

data class RedemptionRecord(
    val id: String = UUID.randomUUID().toString(),
    val kidId: String,
    val kidName: String,
    val starsSpent: Int,
    val rewardType: RewardType,
    val rewardSummary: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class TelegramAlert(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val deliveryStatus: String = "Not configured"
)

data class KeepItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val checked: Boolean = false
)

data class KeepList(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val colorHex: Long = 0xFFFFF8E1,
    val pinnedToDashboard: Boolean = false,
    val items: List<KeepItem> = emptyList(),
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

enum class PhotoSourceType(val label: String, val badge: String) {
    IMMICH("Immich (Local LAN)", "Immich"),
    GOOGLE_PHOTOS("Google Photos", "Google"),
    AMAZON_PHOTOS("Amazon Photos", "Amazon")
}

data class ExternalPhotoAlbumLink(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val enabled: Boolean = true
)

data class PhotoAlbum(
    val id: String,
    val name: String,
    val photoCount: Int,
    val source: String = "Immich Local",
    val sourceType: PhotoSourceType = PhotoSourceType.IMMICH
)

data class ImmichPersonInfo(
    val id: String,
    val name: String
)

data class KidDrawing(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val artistName: String = "",
    val title: String = "",
    val createdDate: LocalDate = LocalDate.now(),
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class PhotoMemory(
    val id: String,
    val title: String,
    val caption: String,
    val albumId: String,
    val dateTaken: LocalDate,
    val yearsAgo: Int? = null,
    val remoteUrl: String? = null,
    val paletteStartHex: Long,
    val paletteEndHex: Long,
    val accentEmoji: String,
    val location: String = "",
    val isPortrait: Boolean? = null,
    val isVideo: Boolean = false,
    val videoStreamUrl: String? = null,
    val durationLabel: String = "",
    val source: PhotoSourceType = PhotoSourceType.IMMICH
)

data class HourlyForecastItem(
    val isoTime: String,
    val hourLabel: String,
    val temperatureC: Double,
    val weatherCode: Int,
    val precipProbability: Int = 0,
    val isDay: Boolean = true
)

data class DailyForecastItem(
    val date: LocalDate,
    val weatherCode: Int,
    val highC: Double,
    val lowC: Double,
    val precipProbabilityMax: Int = 0,
    val uvIndexMax: Double = 0.0,
    val windSpeedMaxKmh: Double = 0.0,
    val sunrise: String = "",
    val sunset: String = ""
)

data class WeatherCityMatch(
    val name: String,
    val admin1: String = "",
    val countryCode: String = "",
    val lat: Double,
    val lon: Double
) {
    val displayLabel: String
        get() = listOf(name, admin1, countryCode).filter { it.isNotBlank() }.joinToString(", ")

    val shortCityLabel: String
        get() = if (admin1.isNotBlank()) "$name, $admin1" else if (countryCode.isNotBlank()) "$name, $countryCode" else name
}

data class WeatherInfo(
    val temperatureC: Double = 18.0,
    val feelsLikeC: Double = 17.0,
    val humidityPercent: Int = 55,
    val windSpeedKmh: Double = 12.0,
    val windDirectionDeg: Int = 270,
    val uvIndex: Double = 3.0,
    val precipProbabilityToday: Int = 10,
    val isDay: Boolean = true,
    val sunrise: String = "06:45",
    val sunset: String = "19:30",
    val conditionLabel: String = "Partly Cloudy",
    val weatherCode: Int = 2,
    val highC: Double = 21.0,
    val lowC: Double = 12.0,
    val cityName: String = "Set city in Settings",
    val hourly: List<HourlyForecastItem> = emptyList(),
    val daily: List<DailyForecastItem> = emptyList(),
    val isLive: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class MediaSource {
    EMBY,
    BOOKORBIT
}

data class MediaUpdateItem(
    val id: String,
    val source: MediaSource,
    val title: String,
    val subtitle: String,
    val badge: String,
    val posterUrl: String?,
    val addedDateLabel: String = ""
)

data class ServiceHealthStatus(
    val id: String,
    val name: String,
    val url: String,
    val isOnline: Boolean? = null,
    val detail: String = "Checking...",
    val latencyMs: Long? = null
)

data class SkiCamFeed(
    val label: String,
    val imageUrl: String?,
    val liveWebUrl: String? = null
)

data class SkiResortStatus(
    val id: String,
    val name: String,
    val region: String,
    val lat: Double,
    val lon: Double,
    val cams: List<SkiCamFeed>,
    val temperatureC: Double? = null,
    val highC: Double? = null,
    val lowC: Double? = null,
    val weatherCode: Int = 71,
    val snow24hCm: Double = 0.0,
    val snowTodayCm: Double = 0.0,
    val snowDepthCm: Int = 0,
    val updatedAtMillis: Long = 0L
)

data class AppSettings(
    val parentPin: String = "1234",
    // Google Calendar OAuth 2.0 (Desktop Client ID / Secret — works without Google Play Services)
    val googleClientId: String = "",
    val googleClientSecret: String = "",
    val googleAccounts: List<GoogleAccountConfig> = emptyList(),
    val calendarSyncIntervalMinutes: Int = 10,
    val lastCalendarSyncMillis: Long = 0L,
    // Keep Google Calendar's exact wall-clock time (bypasses stale Android 12 DST/tzdata rules)
    val calendarUseGoogleLocalTime: Boolean = true,
    // Optional manual hour shift (-2..+2) if a feed/timezone still needs adjustment
    val calendarHourOffset: Int = 0,
    // Optional Eastern Orthodox Old Calendar (Julian) major feasts via Orthocal API
    val showOrthodoxOldCalendar: Boolean = false,
    // Telegram Bot API (direct) + optional n8n webhook
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val telegramNotifyOnGrab: Boolean = false,
    val telegramNotifyOnComplete: Boolean = true,
    val telegramNotifyOnRedeem: Boolean = true,
    val telegramAllowInboundCommands: Boolean = true,
    val telegramLastUpdateId: Long = 0L,
    val telegramWebhookUrl: String = "",
    // Photo Display Sources (Immich Local LAN, Google Photos Shared Albums, Amazon Photos Shared Albums)
    val enableImmichPhotos: Boolean = true,
    val immichUrl: String = "",
    val immichApiKey: String = "",
    val enableGooglePhotos: Boolean = false,
    val googlePhotoAlbums: List<ExternalPhotoAlbumLink> = emptyList(),
    val enableAmazonPhotos: Boolean = false,
    val amazonPhotoAlbums: List<ExternalPhotoAlbumLink> = emptyList(),
    val selectedAlbumId: String = "",
    val selectedAlbumIds: List<String> = emptyList(),
    val includeSelectedAlbum: Boolean = true,
    val includeOnThisDay: Boolean = true,
    val includeImmichVideos: Boolean = true,
    val muteSlideshowVideos: Boolean = true,
    val useRandomLibraryPhotos: Boolean = false,
    val randomPhotoCount: Int = 50,
    val onlyIdentifiedFaces: Boolean = false,
    val selectedPeopleIds: List<String> = emptyList(),
    val lastRandomShuffleDate: String = "",
    val slideshowWidgetStyle: SlideshowWidgetStyle = SlideshowWidgetStyle.TRANSPARENT_BOLD_SANS,
    val slideshowFitMode: SlideshowFitMode = SlideshowFitMode.ADAPTIVE_SMART,
    val screensaverMode: ScreensaverMode = ScreensaverMode.PHOTO_SLIDESHOW,
    val flipClockStyle: FlipClockStyle = FlipClockStyle.CLASSIC_SPLIT,
    val flipClock24Hour: Boolean = false,
    val flipClockShowSeconds: Boolean = true,
    val calendarViewMode: CalendarViewMode = CalendarViewMode.WEEK,
    val lockedDestination: NavDestination? = null,
    val lockUnlockMethod: LockUnlockMethod = LockUnlockMethod.SWIPE_UP_AND_HOLD_5S,
    val brandLogoIcon: BrandLogoIcon = BrandLogoIcon.STAR,
    val showListsModule: Boolean = true,
    val showDrawingModule: Boolean = true,
    val showWeatherModule: Boolean = true,
    val showSkiCamsModule: Boolean = false,
    val skiCamsRefreshMinutes: Int = 5,
    val hubServerUrl: String = "",
    val hubApiKey: String = "",
    val serverDashboardUrl: String = "",
    val embyUrl: String = "",
    val embyApiKey: String = "",
    val bookOrbitUrl: String = "",
    val bookOrbitApiKey: String = "",
    val n8nUrl: String = "",
    // Display, Schedule & Weather
    val screensaverTimeoutMinutes: Int = 5,
    val activeStartHour: Int = 7,
    val activeEndHour: Int = 22,
    val weatherCity: String = "",
    val weatherLat: Double = 0.0,
    val weatherLon: Double = 0.0,
    val useFahrenheit: Boolean = false,
    // Star conversion: 300 stars = 30 min tablet time or $3.00 USD
    val starsPer30Min: Int = 300,
    val starsPer3Cad: Int = 300,
    val themePreset: AppThemePreset = AppThemePreset.SKYLIGHT_LIGHT
) {
    fun starsToMinutes(stars: Int): Int {
        if (starsPer30Min <= 0) return 0
        return (stars * 30) / starsPer30Min
    }

    fun starsToCad(stars: Int): Double {
        if (starsPer3Cad <= 0) return 0.0
        return (stars.toDouble() * 3.0) / starsPer3Cad.toDouble()
    }
}

data class ZkylightState(
    val members: List<FamilyMember> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val chores: List<Chore> = emptyList(),
    val redemptions: List<RedemptionRecord> = emptyList(),
    val telegramAlerts: List<TelegramAlert> = emptyList(),
    val keepLists: List<KeepList> = emptyList(),
    val albums: List<PhotoAlbum> = emptyList(),
    val immichPeople: List<ImmichPersonInfo> = emptyList(),
    val photos: List<PhotoMemory> = emptyList(),
    val drawings: List<KidDrawing> = emptyList(),
    val weather: WeatherInfo = WeatherInfo(),
    val settings: AppSettings = AppSettings(),
    val isSyncingCalendar: Boolean = false,
    val calendarSyncStatusText: String = "",
    val calendarAuthWarning: String? = null,
    val isSyncingKeep: Boolean = false,
    val keepSyncStatusText: String = "",
    val isSyncingImmich: Boolean = false,
    val immichSyncStatusText: String = "",
    val serviceStatuses: List<ServiceHealthStatus> = emptyList(),
    val skiResorts: List<SkiResortStatus> = emptyList(),
    val isSyncingSkiCams: Boolean = false,
    val skiCamsRefreshNonce: Long = 0L,
    val isCheckingServices: Boolean = false,
    val embyLatest: List<MediaUpdateItem> = emptyList(),
    val bookOrbitLatest: List<MediaUpdateItem> = emptyList(),
    val isSyncingMedia: Boolean = false,
    val mediaSyncStatusText: String = ""
)
