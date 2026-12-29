package com.example.zkylight.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zkylight.data.DetectedTelegramChat
import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.AppThemePreset
import com.example.zkylight.model.BrandLogoIcon
import com.example.zkylight.model.CalendarLinkType
import com.example.zkylight.model.ExternalPhotoAlbumLink
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.FlipClockStyle
import com.example.zkylight.model.GoogleAccountConfig
import com.example.zkylight.model.LockUnlockMethod
import com.example.zkylight.model.MemberRole
import com.example.zkylight.model.PhotoMemory
import com.example.zkylight.model.PhotoSourceType
import com.example.zkylight.model.ScreensaverMode
import com.example.zkylight.model.SlideshowFitMode
import com.example.zkylight.model.SlideshowWidgetStyle
import com.example.zkylight.model.WeatherCityMatch
import com.example.zkylight.model.WeatherInfo
import com.example.zkylight.ui.components.FlipClockStylePreviewDialog
import com.example.zkylight.ui.components.MemberAvatar
import com.example.zkylight.ui.components.ParentPinDialog
import com.example.zkylight.ui.components.ZkylightSwitch
import com.example.zkylight.ui.components.formatTimestampShort
import com.example.zkylight.ui.theme.ZkylightColors

private enum class SettingsTab(val label: String) {
    PROFILES("Profiles"),
    GOOGLE_CALENDAR("Calendar"),
    PHOTO_SOURCES("Photo Sources"),
    TELEGRAM("Telegram"),
    THEMES_DISPLAY("Display"),
    SYSTEM("System")
}

private data class CityPreset(val name: String, val lat: Double, val lon: Double)

private val CITY_PRESETS = listOf(
    CityPreset("New York, NY", 40.7128, -74.0060),
    CityPreset("Los Angeles, CA", 34.0522, -118.2437),
    CityPreset("Chicago, IL", 41.8781, -87.6298),
    CityPreset("Toronto, ON", 43.6532, -79.3832),
    CityPreset("London, UK", 51.5072, -0.1276),
    CityPreset("Tokyo, JP", 35.6762, 139.6503)
)

private val PROFILE_COLORS = listOf(
    0xFF00897BL, 0xFF5C6BC0L, 0xFF26A69AL, 0xFFEC407AL,
    0xFF42A5F5L, 0xFFAB47BCL, 0xFFFFA726L, 0xFF66BB6AL,
    0xFFEF5350L, 0xFF29B6F6L, 0xFF8D6E63L, 0xFF78909CL
)

private val PROFILE_EMOJIS = listOf(
    "🏠", "👩", "👨", "🦋", "🚀", "🌸", "🌟", "⚽",
    "🎨", "🎵", "🦄", "🦖", "🐱", "🐶", "🚲", "⭐"
)

@Composable
fun SettingsScreen(
    members: List<FamilyMember>,
    settings: AppSettings,
    weather: WeatherInfo,
    samplePhoto: PhotoMemory?,
    isParentUnlocked: Boolean,
    onParentUnlocked: () -> Unit,
    onParentLocked: () -> Unit,
    isSyncingCalendar: Boolean,
    calendarSyncStatusText: String,
    isSyncingPhotos: Boolean,
    photoSyncStatusText: String,
    onSaveSettings: (AppSettings) -> Unit,
    onUpsertMember: (FamilyMember) -> Unit,
    onDeleteMember: (String) -> Unit,
    onConnectGoogleBrowser: (clientId: String, clientSecret: String, onOpenUrl: (String) -> Unit, onDone: (Boolean, String) -> Unit) -> Unit,
    onConnectGoogleRefreshToken: (clientId: String, clientSecret: String, refreshToken: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onRemoveGoogleAccount: (String) -> Unit,
    onRefreshGoogleCalendars: (String) -> Unit,
    onSyncCalendarsNow: () -> Unit,
    onClearSampleEvents: () -> Unit,
    onDetectTelegramChatId: (botToken: String, onResult: (Result<DetectedTelegramChat>) -> Unit) -> Unit,
    onSendTestTelegram: (botToken: String, chatId: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onPollTelegramNow: (botToken: String, chatId: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onClearTelegramWebhook: (botToken: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncKeepBridge: (hubUrl: String, hubApiKey: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncImmich: (immichUrl: String, immichApiKey: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onAddExternalPhotoAlbum: (source: PhotoSourceType, name: String, url: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncExternalPhotoSource: (source: PhotoSourceType, onResult: (Boolean, String) -> Unit) -> Unit,
    onSyncAllPhotosNow: () -> Unit,
    onTestAndSyncMedia: (embyUrl: String, embyKey: String, bookOrbitUrl: String, bookOrbitKey: String, onResult: (String) -> Unit) -> Unit,
    onSearchWeatherCities: (query: String, onResult: (List<WeatherCityMatch>) -> Unit) -> Unit,
    onPreviewFlipClock: () -> Unit,
    onTestNightMode: () -> Unit,
    onResetDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPinPrompt by remember { mutableStateOf(false) }

    if (!isParentUnlocked) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = ZkylightColors.Primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Parent Settings Locked",
                style = MaterialTheme.typography.headlineMedium,
                color = ZkylightColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Enter your Parent PIN to manage family profiles, Google Calendar, Telegram Bot, and themes. Stays unlocked for 3 minutes.",
                style = MaterialTheme.typography.bodyMedium,
                color = ZkylightColors.TextSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { showPinPrompt = true }) {
                Text("Unlock with Parent PIN")
            }
        }

        if (showPinPrompt) {
            ParentPinDialog(
                expectedPin = settings.parentPin,
                title = "Unlock Parent Settings",
                subtitle = "Enter the 4-digit parent PIN (stays unlocked for 3 minutes)",
                onDismiss = { showPinPrompt = false },
                onSuccess = {
                    onParentUnlocked()
                    showPinPrompt = false
                }
            )
        }
        return
    }

    var activeTab by remember { mutableStateOf(SettingsTab.PROFILES) }
    var showHeaderChangePinDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Quick Change PIN + Tab Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text(
                        text = "Zkylight Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ZkylightColors.TextPrimary
                    )
                    Text(
                        text = "PIN unlocked (3 min session)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZkylightColors.Primary
                    )
                }
                OutlinedButton(
                    onClick = { showHeaderChangePinDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Change PIN")
                }
                OutlinedButton(
                    onClick = onParentLocked,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lock")
                }
            }

            SingleChoiceSegmentedButtonRow {
                SettingsTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(index, SettingsTab.entries.size)
                    ) {
                        Text(tab.label, maxLines = 1)
                    }
                }
            }
        }

        if (showHeaderChangePinDialog) {
            ChangePinDialog(
                onDismiss = { showHeaderChangePinDialog = false },
                onPinChanged = { newPin ->
                    onSaveSettings(settings.copy(parentPin = newPin))
                    showHeaderChangePinDialog = false
                }
            )
        }

        // Tab Body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            when (activeTab) {
                SettingsTab.PROFILES -> ProfilesSettingsTab(
                    members = members,
                    googleAccounts = settings.googleAccounts,
                    onUpsertMember = onUpsertMember,
                    onDeleteMember = onDeleteMember
                )

                SettingsTab.GOOGLE_CALENDAR -> GoogleCalendarSettingsTab(
                    settings = settings,
                    isSyncingCalendar = isSyncingCalendar,
                    syncStatusText = calendarSyncStatusText,
                    onSaveSettings = onSaveSettings,
                    onConnectBrowser = onConnectGoogleBrowser,
                    onConnectRefreshToken = onConnectGoogleRefreshToken,
                    onRemoveAccount = onRemoveGoogleAccount,
                    onRefreshCalendars = onRefreshGoogleCalendars,
                    onSyncNow = onSyncCalendarsNow,
                    onClearSampleEvents = onClearSampleEvents
                )

                SettingsTab.PHOTO_SOURCES -> PhotoSourcesSettingsTab(
                    settings = settings,
                    isSyncingPhotos = isSyncingPhotos,
                    photoSyncStatusText = photoSyncStatusText,
                    onSaveSettings = onSaveSettings,
                    onTestAndSyncImmich = onTestAndSyncImmich,
                    onAddExternalPhotoAlbum = onAddExternalPhotoAlbum,
                    onTestAndSyncExternalPhotoSource = onTestAndSyncExternalPhotoSource,
                    onSyncAllPhotosNow = onSyncAllPhotosNow
                )

                SettingsTab.TELEGRAM -> TelegramSettingsTab(
                    settings = settings,
                    onSaveSettings = onSaveSettings,
                    onDetectChatId = onDetectTelegramChatId,
                    onSendTest = onSendTestTelegram,
                    onPollNow = onPollTelegramNow,
                    onClearWebhook = onClearTelegramWebhook
                )

                SettingsTab.THEMES_DISPLAY -> ThemesDisplaySettingsTab(
                    settings = settings,
                    weather = weather,
                    samplePhoto = samplePhoto,
                    onSaveSettings = onSaveSettings,
                    onSearchWeatherCities = onSearchWeatherCities,
                    onPreviewFlipClock = onPreviewFlipClock,
                    onTestNightMode = onTestNightMode
                )

                SettingsTab.SYSTEM -> SystemSettingsTab(
                    settings = settings,
                    onSaveSettings = onSaveSettings,
                    onTestAndSyncKeepBridge = onTestAndSyncKeepBridge,
                    onTestAndSyncImmich = onTestAndSyncImmich,
                    onTestAndSyncMedia = onTestAndSyncMedia,
                    onResetDemoData = onResetDemoData
                )
            }
        }
    }
}

// =========================================================================
// TAB 1: FAMILY PROFILES CONFIGURATION
// =========================================================================

@Composable
private fun ProfilesSettingsTab(
    members: List<FamilyMember>,
    googleAccounts: List<GoogleAccountConfig>,
    onUpsertMember: (FamilyMember) -> Unit,
    onDeleteMember: (String) -> Unit
) {
    var editingMember by remember { mutableStateOf<FamilyMember?>(null) }
    var creatingNew by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Family Members & Calendar Links",
                            style = MaterialTheme.typography.titleLarge,
                            color = ZkylightColors.TextPrimary
                        )
                        Text(
                            text = "Add/edit parents, kids, colors, avatars, and link each profile to a Google Calendar or private iCal (.ics) URL.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                    Button(onClick = { creatingNew = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Profile")
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)

                members.forEach { member ->
                    val linkedAccount = googleAccounts.find { it.id == member.googleAccountId }
                    val linkedCalendar = linkedAccount?.calendars?.find { it.id == member.googleCalendarId }
                    val calSourceLabel = when (member.calendarLinkType) {
                        CalendarLinkType.GOOGLE_OAUTH -> {
                            if (linkedAccount != null && linkedCalendar != null) {
                                "Google 2-Way: ${linkedCalendar.summary} (${linkedAccount.email})"
                            } else {
                                "Google 2-Way (Select account & calendar)"
                            }
                        }
                        CalendarLinkType.ICAL_URL -> {
                            if (member.icalUrl.isNotBlank()) "Private iCal (.ics) Linked" else "iCal URL empty"
                        }
                        CalendarLinkType.LOCAL_ONLY -> "Local Only (Tap Edit to link Google Calendar)"
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ZkylightColors.SurfaceMuted,
                        border = BorderStroke(1.dp, Color(member.colorHex).copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                MemberAvatar(member, size = 42.dp)
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ZkylightColors.TextPrimary
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(member.colorHex).copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = member.role.name,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(member.colorHex),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (member.role == MemberRole.KID) {
                                            Text(
                                                text = "${member.stars} ⭐",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ZkylightColors.AccentGold
                                            )
                                        }
                                    }
                                    Text(
                                        text = calSourceLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ZkylightColors.TextSecondary
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { editingMember = member },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Configure")
                                }
                                if (members.size > 1) {
                                    IconButton(onClick = { onDeleteMember(member.id) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete profile",
                                            tint = ZkylightColors.Danger
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (creatingNew) {
        ProfileEditorDialog(
            initial = FamilyMember(
                name = "",
                role = MemberRole.KID,
                colorHex = PROFILE_COLORS.random(),
                emoji = "🌟"
            ),
            isNew = true,
            googleAccounts = googleAccounts,
            onDismiss = { creatingNew = false },
            onSave = {
                onUpsertMember(it)
                creatingNew = false
            }
        )
    }

    editingMember?.let { member ->
        ProfileEditorDialog(
            initial = member,
            isNew = false,
            googleAccounts = googleAccounts,
            onDismiss = { editingMember = null },
            onSave = {
                onUpsertMember(it)
                editingMember = null
            }
        )
    }
}

@Composable
private fun ProfileEditorDialog(
    initial: FamilyMember,
    isNew: Boolean,
    googleAccounts: List<GoogleAccountConfig>,
    onDismiss: () -> Unit,
    onSave: (FamilyMember) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial.name) }
    var role by remember(initial) { mutableStateOf(initial.role) }
    var colorHex by remember(initial) { mutableLongStateOf(initial.colorHex) }
    var emoji by remember(initial) { mutableStateOf(initial.emoji) }
    var starsText by remember(initial) { mutableStateOf(initial.stars.toString()) }
    var linkType by remember(initial) { mutableStateOf(initial.calendarLinkType) }
    var selectedAccountId by remember(initial) {
        mutableStateOf(initial.googleAccountId ?: googleAccounts.firstOrNull()?.id)
    }
    var selectedCalendarId by remember(initial) { mutableStateOf(initial.googleCalendarId) }
    var icalUrl by remember(initial) { mutableStateOf(initial.icalUrl) }

    val activeAccount = googleAccounts.find { it.id == selectedAccountId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New Family Profile" else "Configure ${initial.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    placeholder = { Text("e.g., Mom, Dad, Alex, Family") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Role", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MemberRole.entries.forEachIndexed { idx, r ->
                        SegmentedButton(
                            selected = role == r,
                            onClick = { role = r },
                            shape = SegmentedButtonDefaults.itemShape(idx, MemberRole.entries.size)
                        ) {
                            Text(r.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    }
                }

                if (role == MemberRole.KID) {
                    OutlinedTextField(
                        value = starsText,
                        onValueChange = { if (it.all { c -> c.isDigit() }) starsText = it },
                        label = { Text("Star Balance (⭐)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Avatar Emoji", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PROFILE_EMOJIS.forEach { e ->
                        val selected = emoji == e
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { emoji = e },
                            color = if (selected) Color(colorHex) else ZkylightColors.SurfaceMuted,
                            shape = CircleShape
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(e, fontSize = 18.sp)
                            }
                        }
                    }
                }

                Text("Calendar Color", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PROFILE_COLORS.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)
                Text("Calendar Sync Source", style = MaterialTheme.typography.titleMedium)

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val options = listOf(
                        CalendarLinkType.LOCAL_ONLY to "Local",
                        CalendarLinkType.GOOGLE_OAUTH to "Google 2-Way",
                        CalendarLinkType.ICAL_URL to "iCal (.ics)"
                    )
                    options.forEachIndexed { idx, (type, label) ->
                        SegmentedButton(
                            selected = linkType == type,
                            onClick = { linkType = type },
                            shape = SegmentedButtonDefaults.itemShape(idx, options.size)
                        ) {
                            Text(label)
                        }
                    }
                }

                when (linkType) {
                    CalendarLinkType.GOOGLE_OAUTH -> {
                        if (googleAccounts.isEmpty()) {
                            Text(
                                text = "No Google account connected yet. Go to the 'Google Calendar' tab in Settings to sign in first.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.Danger
                            )
                        } else {
                            Text("Select Google Account:", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                googleAccounts.forEach { acc ->
                                    FilterChip(
                                        selected = selectedAccountId == acc.id,
                                        onClick = {
                                            selectedAccountId = acc.id
                                            selectedCalendarId = acc.calendars.firstOrNull { it.primary }?.id
                                                ?: acc.calendars.firstOrNull()?.id
                                        },
                                        label = { Text(acc.email) }
                                    )
                                }
                            }
                            if (activeAccount != null && activeAccount.calendars.isNotEmpty()) {
                                Text("Select Calendar to Sync:", style = MaterialTheme.typography.labelLarge)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeAccount.calendars.forEach { cal ->
                                        val isPicked = selectedCalendarId == cal.id
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { selectedCalendarId = cal.id },
                                            color = if (isPicked) ZkylightColors.PrimarySoft else ZkylightColors.SurfaceMuted,
                                            border = if (isPicked) BorderStroke(1.5.dp, ZkylightColors.Primary) else null,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (cal.primary) "${cal.summary} (Primary)" else cal.summary,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = ZkylightColors.TextPrimary
                                                )
                                                if (isPicked) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = ZkylightColors.Primary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CalendarLinkType.ICAL_URL -> {
                        OutlinedTextField(
                            value = icalUrl,
                            onValueChange = { icalUrl = it },
                            label = { Text("Google Calendar Secret iCal URL (.ics)") },
                            placeholder = { Text("https://calendar.google.com/calendar/ical/.../basic.ics") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "In Google Calendar on web: Settings → Select calendar → 'Secret address in iCal format'.",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }

                    CalendarLinkType.LOCAL_ONLY -> {
                        Text(
                            text = "Events created for this profile stay saved locally on the tablet.",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            role = role,
                            colorHex = colorHex,
                            emoji = emoji,
                            stars = starsText.toIntOrNull()?.coerceAtLeast(0) ?: initial.stars,
                            calendarLinkType = linkType,
                            googleAccountId = if (linkType == CalendarLinkType.GOOGLE_OAUTH) selectedAccountId else null,
                            googleCalendarId = if (linkType == CalendarLinkType.GOOGLE_OAUTH) selectedCalendarId else null,
                            icalUrl = if (linkType == CalendarLinkType.ICAL_URL) icalUrl.trim() else initial.icalUrl
                        )
                    )
                }
            ) {
                Text("Save Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// =========================================================================
// TAB 2: GOOGLE CALENDAR OAUTH 2.0 & SYNC ENGINE
// =========================================================================

@Composable
private fun GoogleCalendarSettingsTab(
    settings: AppSettings,
    isSyncingCalendar: Boolean,
    syncStatusText: String,
    onSaveSettings: (AppSettings) -> Unit,
    onConnectBrowser: (String, String, (String) -> Unit, (Boolean, String) -> Unit) -> Unit,
    onConnectRefreshToken: (String, String, String, (Boolean, String) -> Unit) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onRefreshCalendars: (String) -> Unit,
    onSyncNow: () -> Unit,
    onClearSampleEvents: () -> Unit
) {
    val context = LocalContext.current
    var clientId by remember(settings.googleClientId) { mutableStateOf(settings.googleClientId) }
    var clientSecret by remember(settings.googleClientSecret) { mutableStateOf(settings.googleClientSecret) }
    var syncInterval by remember(settings.calendarSyncIntervalMinutes) { mutableIntStateOf(settings.calendarSyncIntervalMinutes) }

    var authInProgress by remember { mutableStateOf(false) }
    var authFeedback by remember { mutableStateOf<String?>(null) }
    var showRefreshTokenDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left: Two-Way OAuth 2.0 Account Connection (No Play Services Needed!)
        Surface(
            modifier = Modifier.weight(1.15f),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = ZkylightColors.Primary)
                    Text(
                        "Google Calendar Accounts (2-Way Sync)",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZkylightColors.TextPrimary
                    )
                }
                Text(
                    text = "Works on Skylight 15 without Google Play Services. Create a 'Desktop App' OAuth Client in Google Cloud Console (enable Google Calendar API), enter credentials below, and connect one or multiple family Gmail accounts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary
                )

                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("Google OAuth Client ID (Desktop App)") },
                    placeholder = { Text("123456789-xxxx.apps.googleusercontent.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientSecret,
                    onValueChange = { clientSecret = it },
                    label = { Text("Google OAuth Client Secret") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        enabled = clientId.isNotBlank() && !authInProgress,
                        onClick = {
                            authInProgress = true
                            authFeedback = "Waiting for Google sign-in in browser..."
                            onConnectBrowser(
                                clientId,
                                clientSecret,
                                { url ->
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }.onFailure {
                                        authFeedback = "No browser app found on tablet. Use 'Connect via Refresh Token' instead."
                                    }
                                },
                                { _, msg ->
                                    authInProgress = false
                                    authFeedback = msg
                                }
                            )
                        }
                    ) {
                        if (authInProgress) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Sign in with Google")
                    }

                    OutlinedButton(
                        enabled = clientId.isNotBlank() && !authInProgress,
                        onClick = { showRefreshTokenDialog = true }
                    ) {
                        Text("Paste Refresh Token")
                    }
                }

                authFeedback?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ZkylightColors.PrimarySoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.Primary
                        )
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)
                Text(
                    "Connected Google Accounts (${settings.googleAccounts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZkylightColors.TextPrimary
                )

                if (settings.googleAccounts.isEmpty()) {
                    Text(
                        text = "No Google accounts connected yet. You can also use instant read-only Private iCal (.ics) links per member in the Profiles tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                } else {
                    settings.googleAccounts.forEach { acc ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ZkylightColors.SurfaceMuted,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = acc.email,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ZkylightColors.TextPrimary
                                    )
                                    Text(
                                        text = "${acc.calendars.size} calendars available • Map to family members in Profiles tab",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ZkylightColors.TextSecondary
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onRefreshCalendars(acc.id) }) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Refresh calendars")
                                    }
                                    IconButton(onClick = { onRemoveAccount(acc.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Disconnect", tint = ZkylightColors.Danger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right: Sync Schedule & Data Controls
        Surface(
            modifier = Modifier.weight(0.85f),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Calendar Sync Status", style = MaterialTheme.typography.titleLarge, color = ZkylightColors.TextPrimary)

                val lastSyncStr = if (settings.lastCalendarSyncMillis > 0L) {
                    formatTimestampShort(settings.lastCalendarSyncMillis)
                } else {
                    "Never synced yet"
                }
                Text(
                    text = "Last Sync: $lastSyncStr",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZkylightColors.Primary
                )
                if (syncStatusText.isNotBlank()) {
                    Text(
                        text = syncStatusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                }

                Button(
                    onClick = onSyncNow,
                    enabled = !isSyncingCalendar,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSyncingCalendar) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isSyncingCalendar) "Syncing..." else "Sync All Calendars Now")
                }

                HorizontalDivider(color = ZkylightColors.Border)

                Text("Auto-Sync Interval", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { mins ->
                        FilterChip(
                            selected = syncInterval == mins,
                            onClick = {
                                syncInterval = mins
                                onSaveSettings(settings.copy(calendarSyncIntervalMinutes = mins))
                            },
                            label = { Text("${mins}m") }
                        )
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Match Google Calendar Local Time",
                            style = MaterialTheme.typography.titleMedium,
                            color = ZkylightColors.TextPrimary
                        )
                        Text(
                            text = "Uses Google's exact wall-clock event time instead of converting through Android's device timezone (${java.time.ZoneId.systemDefault().id}). Fixes 1-hour DST shifts on older Android tablets with outdated timezone rules.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    ZkylightSwitch(
                        checked = settings.calendarUseGoogleLocalTime,
                        onCheckedChange = { enabled ->
                            onSaveSettings(settings.copy(calendarUseGoogleLocalTime = enabled))
                        }
                    )
                }

                Text("Manual Hour Shift (if still offset)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-2, -1, 0, 1, 2).forEach { hrs ->
                        val label = when {
                            hrs > 0 -> "+${hrs}h"
                            hrs == 0 -> "0h"
                            else -> "${hrs}h"
                        }
                        FilterChip(
                            selected = settings.calendarHourOffset == hrs,
                            onClick = {
                                onSaveSettings(settings.copy(calendarHourOffset = hrs))
                            },
                            label = { Text(label) }
                        )
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "☦️ Orthodox Old Calendar (Julian)",
                            style = MaterialTheme.typography.titleMedium,
                            color = ZkylightColors.TextPrimary
                        )
                        Text(
                            text = "Shows major Old Calendar celebrations (Nativity Jan 7, Theophany Jan 19, Pascha, Ascension, Pentecost & Great Feasts) via orthocal.info/api/julian",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    ZkylightSwitch(
                        checked = settings.showOrthodoxOldCalendar,
                        onCheckedChange = { enabled ->
                            onSaveSettings(settings.copy(showOrthodoxOldCalendar = enabled))
                        }
                    )
                }

                HorizontalDivider(color = ZkylightColors.Border)

                Text("Production Cleanup", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "Remove local demo/sample calendar events while keeping all real Google / iCal synced events.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary
                )
                OutlinedButton(
                    onClick = onClearSampleEvents,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Clear Local Sample Events")
                }
            }
        }
    }

    if (showRefreshTokenDialog) {
        var refreshToken by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRefreshTokenDialog = false },
            title = { Text("Connect via Refresh Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste a Google OAuth Refresh Token generated with your Client ID (e.g., from Google OAuth 2.0 Playground with scope https://www.googleapis.com/auth/calendar).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                    OutlinedTextField(
                        value = refreshToken,
                        onValueChange = { refreshToken = it },
                        label = { Text("Refresh Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = refreshToken.isNotBlank(),
                    onClick = {
                        showRefreshTokenDialog = false
                        authInProgress = true
                        onConnectRefreshToken(clientId, clientSecret, refreshToken) { _, msg ->
                            authInProgress = false
                            authFeedback = msg
                        }
                    }
                ) {
                    Text("Connect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRefreshTokenDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// =========================================================================
// TAB 3: TELEGRAM BOT INTEGRATION (DIRECT API + OPTIONAL N8N WEBHOOK)
// =========================================================================

@Composable
private fun TelegramSettingsTab(
    settings: AppSettings,
    onSaveSettings: (AppSettings) -> Unit,
    onDetectChatId: (String, (Result<DetectedTelegramChat>) -> Unit) -> Unit,
    onSendTest: (String, String, (Boolean, String) -> Unit) -> Unit,
    onPollNow: (String, String, (Boolean, String) -> Unit) -> Unit,
    onClearWebhook: (String, (Boolean, String) -> Unit) -> Unit
) {
    var botToken by remember(settings.telegramBotToken) { mutableStateOf(settings.telegramBotToken) }
    var chatId by remember(settings.telegramChatId) { mutableStateOf(settings.telegramChatId) }
    var webhookUrl by remember(settings.telegramWebhookUrl) { mutableStateOf(settings.telegramWebhookUrl) }
    var notifyOnGrab by remember(settings.telegramNotifyOnGrab) { mutableStateOf(settings.telegramNotifyOnGrab) }
    var notifyOnComplete by remember(settings.telegramNotifyOnComplete) { mutableStateOf(settings.telegramNotifyOnComplete) }
    var notifyOnRedeem by remember(settings.telegramNotifyOnRedeem) { mutableStateOf(settings.telegramNotifyOnRedeem) }
    var allowInboundCommands by remember(settings.telegramAllowInboundCommands) { mutableStateOf(settings.telegramAllowInboundCommands) }

    var busy by remember { mutableStateOf(false) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left: Direct Telegram Bot API
        Surface(
            modifier = Modifier.weight(1.1f),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = ZkylightColors.Primary)
                    Text("Telegram Bot Integration", style = MaterialTheme.typography.titleLarge, color = ZkylightColors.TextPrimary)
                }
                Text(
                    text = "1. Create a bot with @BotFather on Telegram and paste the Bot Token below.\n2. Send '/start' to your bot (or add it to your family group & send a message), then tap Auto-Detect Chat ID.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary
                )

                OutlinedTextField(
                    value = botToken,
                    onValueChange = { botToken = it },
                    label = { Text("Telegram Bot Token (from @BotFather)") },
                    placeholder = { Text("123456789:ABCdefGHI...") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = chatId,
                        onValueChange = { chatId = it },
                        label = { Text("Chat ID (Personal or Family Group)") },
                        placeholder = { Text("-1001234567890") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        enabled = botToken.isNotBlank() && !busy,
                        onClick = {
                            busy = true
                            onDetectChatId(botToken) { res ->
                                busy = false
                                res.onSuccess { d ->
                                    chatId = d.chatId
                                    statusFeedback = "Found chat '${d.displayName}' (ID: ${d.chatId})"
                                }.onFailure { err ->
                                    statusFeedback = err.message
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Auto-Detect")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !busy,
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    telegramBotToken = botToken.trim(),
                                    telegramChatId = chatId.trim(),
                                    telegramWebhookUrl = webhookUrl.trim(),
                                    telegramNotifyOnGrab = notifyOnGrab,
                                    telegramNotifyOnComplete = notifyOnComplete,
                                    telegramNotifyOnRedeem = notifyOnRedeem,
                                    telegramAllowInboundCommands = allowInboundCommands
                                )
                            )
                            statusFeedback = "Telegram configuration saved."
                        }
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Settings")
                    }

                    OutlinedButton(
                        enabled = botToken.isNotBlank() && chatId.isNotBlank() && !busy,
                        onClick = {
                            busy = true
                            onSendTest(botToken, chatId) { _, msg ->
                                busy = false
                                statusFeedback = msg
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send Test")
                    }

                    OutlinedButton(
                        enabled = botToken.isNotBlank() && chatId.isNotBlank() && !busy,
                        onClick = {
                            busy = true
                            allowInboundCommands = true
                            onPollNow(botToken, chatId) { _, msg ->
                                busy = false
                                statusFeedback = msg
                            }
                        }
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check Inbox Now")
                    }
                }

                statusFeedback?.let { msg ->
                    val showWebhookReset = msg.contains("409", ignoreCase = true) ||
                        msg.contains("webhook", ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ZkylightColors.PrimarySoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.Primary
                            )
                            if (showWebhookReset && botToken.isNotBlank()) {
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        busy = true
                                        onClearWebhook(botToken) { _, resMsg ->
                                            busy = false
                                            statusFeedback = resMsg
                                        }
                                    }
                                ) {
                                    Text("Clear Active Webhook")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right: Trigger Rules + Optional n8n Webhook
        Surface(
            modifier = Modifier.weight(0.9f),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Notification Triggers", style = MaterialTheme.typography.titleLarge, color = ZkylightColors.TextPrimary)

                SettingToggleRow(
                    title = "Chore Completed",
                    subtitle = "Notify parents when a kid finishes a chore & earns stars",
                    checked = notifyOnComplete,
                    onCheckedChange = {
                        notifyOnComplete = it
                        onSaveSettings(settings.copy(telegramNotifyOnComplete = it))
                    }
                )
                SettingToggleRow(
                    title = "Chore Grabbed",
                    subtitle = "Notify when a kid claims an open chore from the board",
                    checked = notifyOnGrab,
                    onCheckedChange = {
                        notifyOnGrab = it
                        onSaveSettings(settings.copy(telegramNotifyOnGrab = it))
                    }
                )
                SettingToggleRow(
                    title = "Reward Redeemed",
                    subtitle = "Log to Telegram when stars are converted to Tablet Time or Cash",
                    checked = notifyOnRedeem,
                    onCheckedChange = {
                        notifyOnRedeem = it
                        onSaveSettings(settings.copy(telegramNotifyOnRedeem = it))
                    }
                )
                SettingToggleRow(
                    title = "Add Chores from Telegram Bot",
                    subtitle = "Polls Telegram every 10s for /addchore commands from your configured Chat ID",
                    checked = allowInboundCommands,
                    onCheckedChange = {
                        allowInboundCommands = it
                        onSaveSettings(settings.copy(telegramAllowInboundCommands = it))
                    }
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZkylightColors.SurfaceMuted,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Telegram Bot Commands (Ready to Use)",
                            style = MaterialTheme.typography.labelLarge,
                            color = ZkylightColors.Primary
                        )
                        Text(
                            text = "/addchore Empty dishwasher 100\n/chore Take out trash | 75 | Outdoor\n/chores  •  /stars  •  /help",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextPrimary
                        )
                        Text(
                            text = "Group chat tip: In @BotFather run /setprivacy → Disable (or make the bot a Group Admin) so it can read group commands.",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)

                Text("Optional n8n / Home Server Webhook", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = webhookUrl,
                    onValueChange = { webhookUrl = it },
                    label = { Text("Webhook URL (optional)") },
                    placeholder = { Text("http://your-n8n-host:5678/webhook/zkylight") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "If set, Zkylight posts JSON payloads here in addition to the direct Telegram Bot.",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZkylightColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ZkylightColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = ZkylightColors.TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        ZkylightSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// =========================================================================
// TAB 4: THEMES, DISPLAY SCHEDULE & WEATHER
// =========================================================================

@Composable
private fun ThemesDisplaySettingsTab(
    settings: AppSettings,
    weather: WeatherInfo,
    samplePhoto: PhotoMemory?,
    onSaveSettings: (AppSettings) -> Unit,
    onSearchWeatherCities: (String, (List<WeatherCityMatch>) -> Unit) -> Unit,
    onPreviewFlipClock: () -> Unit,
    onTestNightMode: () -> Unit
) {
    var timeoutMinutes by remember(settings) { mutableIntStateOf(settings.screensaverTimeoutMinutes) }
    var activeStartHour by remember(settings) { mutableIntStateOf(settings.activeStartHour) }
    var activeEndHour by remember(settings) { mutableIntStateOf(settings.activeEndHour) }
    var weatherCity by remember(settings) { mutableStateOf(settings.weatherCity) }
    var weatherLat by remember(settings) { mutableDoubleStateOf(settings.weatherLat) }
    var weatherLon by remember(settings) { mutableDoubleStateOf(settings.weatherLon) }
    var useFahrenheit by remember(settings) { mutableStateOf(settings.useFahrenheit) }
    var citySearchQuery by remember { mutableStateOf("") }
    var citySearchResults by remember { mutableStateOf<List<WeatherCityMatch>>(emptyList()) }
    var isSearchingCities by remember { mutableStateOf(false) }
    var citySearchNote by remember { mutableStateOf<String?>(null) }
    var showPhotoClockPreview by remember { mutableStateOf(false) }
    var showFlipClockPreview by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Theme Picker
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = ZkylightColors.Primary)
                    Text("App Theme", style = MaterialTheme.typography.titleLarge, color = ZkylightColors.TextPrimary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppThemePreset.entries.forEach { preset ->
                        val isSelected = settings.themePreset == preset
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSaveSettings(settings.copy(themePreset = preset)) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) ZkylightColors.PrimarySoft else ZkylightColors.SurfaceMuted,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) ZkylightColors.Primary else ZkylightColors.Border
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(preset.previewBgHex))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(34.dp)
                                            .background(Color(preset.previewNavHex))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color(preset.previewAccentHex))
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = preset.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ZkylightColors.TextPrimary,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = ZkylightColors.Primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Schedule + Weather
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                color = ZkylightColors.Surface,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Screensaver & Active Hours", style = MaterialTheme.typography.titleLarge)
                    Text("Auto-Screensaver Timeout", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 3, 5, 10, 15).forEach { mins ->
                            FilterChip(
                                selected = timeoutMinutes == mins,
                                onClick = {
                                    timeoutMinutes = mins
                                    onSaveSettings(settings.copy(screensaverTimeoutMinutes = mins))
                                },
                                label = { Text("${mins}m") }
                            )
                        }
                    }

                    Text("Keep Screen On Window (Night Mode outside hours)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { activeStartHour = (activeStartHour - 1).coerceAtLeast(4) }) { Text("-") }
                        Text("${activeStartHour}:00", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { activeStartHour = (activeStartHour + 1).coerceAtMost(11) }) { Text("+") }
                        Text("to")
                        OutlinedButton(onClick = { activeEndHour = (activeEndHour - 1).coerceAtLeast(18) }) { Text("-") }
                        Text("${activeEndHour}:00", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { activeEndHour = (activeEndHour + 1).coerceAtMost(23) }) { Text("+") }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onTestNightMode) {
                            Icon(Icons.Default.Nightlight, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview Night Mode")
                        }
                        Button(
                            onClick = {
                                onSaveSettings(
                                    settings.copy(
                                        screensaverTimeoutMinutes = timeoutMinutes,
                                        activeStartHour = activeStartHour,
                                        activeEndHour = activeEndHour
                                    )
                                )
                            }
                        ) {
                            Text("Save Schedule")
                        }
                    }

                    HorizontalDivider(color = ZkylightColors.Border)

                    // Screensaver Mode Toggle: Photo Slideshow vs Fullscreen Flip Clock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fullscreen Flip Clock Screensaver",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZkylightColors.TextPrimary
                            )
                            Text(
                                text = "Toggle between Photo Slideshow and Fullscreen Flip Clock (follows your selected app theme)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        ZkylightSwitch(
                            checked = settings.screensaverMode == ScreensaverMode.FLIP_CLOCK,
                            onCheckedChange = { useFlip ->
                                onSaveSettings(
                                    settings.copy(
                                        screensaverMode = if (useFlip) ScreensaverMode.FLIP_CLOCK else ScreensaverMode.PHOTO_SLIDESHOW
                                    )
                                )
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showFlipClockPreview = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Flip Clock: ${settings.flipClockStyle.displayName}")
                        }
                        OutlinedButton(
                            onClick = { showPhotoClockPreview = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Photo Clock: ${settings.slideshowWidgetStyle.displayName}")
                        }
                    }

                    Text("Flip Clock Quick Styles", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlipClockStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.flipClockStyle == style,
                                onClick = { onSaveSettings(settings.copy(flipClockStyle = style)) },
                                label = { Text(style.displayName) }
                            )
                        }
                    }

                    HorizontalDivider(color = ZkylightColors.Border)

                    Text("Slideshow Photo Fit Mode", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SlideshowFitMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.slideshowFitMode == mode,
                                onClick = { onSaveSettings(settings.copy(slideshowFitMode = mode)) },
                                label = { Text(mode.displayName) }
                            )
                        }
                    }

                    Text("Slideshow Clock & Weather Style (Tap button above to preview on photo)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SlideshowWidgetStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.slideshowWidgetStyle == style,
                                onClick = { onSaveSettings(settings.copy(slideshowWidgetStyle = style)) },
                                label = { Text(style.displayName) }
                            )
                        }
                    }

                    HorizontalDivider(color = ZkylightColors.Border)

                    Text("Kid-Safe Lock Unlock Method", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = settings.lockUnlockMethod.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LockUnlockMethod.entries.forEach { method ->
                            FilterChip(
                                selected = settings.lockUnlockMethod == method,
                                onClick = { onSaveSettings(settings.copy(lockUnlockMethod = method)) },
                                label = { Text(method.displayName) }
                            )
                        }
                    }

                    HorizontalDivider(color = ZkylightColors.Border)

                    Text("App Logo Icon (Kids can also long-press the top-left icon)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BrandLogoIcon.entries.forEach { icon ->
                            FilterChip(
                                selected = settings.brandLogoIcon == icon,
                                onClick = { onSaveSettings(settings.copy(brandLogoIcon = icon)) },
                                label = { Text("${icon.emoji} ${icon.displayName}") }
                            )
                        }
                    }

                    HorizontalDivider(color = ZkylightColors.Border)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lists & Google Keep Module",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZkylightColors.TextPrimary
                            )
                            Text(
                                text = "Show the Lists tab and Dashboard pinned list card. Turn off if you don't use checklists or Keep Bridge.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        ZkylightSwitch(
                            checked = settings.showListsModule,
                            onCheckedChange = { enabled ->
                                onSaveSettings(
                                    settings.copy(
                                        showListsModule = enabled,
                                        lockedDestination = if (!enabled && settings.lockedDestination == com.example.zkylight.model.NavDestination.LISTS) {
                                            null
                                        } else {
                                            settings.lockedDestination
                                        }
                                    )
                                )
                            }
                        )
                    }

                    HorizontalDivider(color = ZkylightColors.Border)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kids Drawing Module",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZkylightColors.TextPrimary
                            )
                            Text(
                                text = "Show the Draw tab on the menu and mix kids' art into the Dashboard & slideshow",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        ZkylightSwitch(
                            checked = settings.showDrawingModule,
                            onCheckedChange = { enabled ->
                                onSaveSettings(
                                    settings.copy(
                                        showDrawingModule = enabled,
                                        lockedDestination = if (!enabled && settings.lockedDestination == com.example.zkylight.model.NavDestination.DRAW) {
                                            null
                                        } else {
                                            settings.lockedDestination
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                color = ZkylightColors.Surface,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Weather Module & City (Open-Meteo)", style = MaterialTheme.typography.titleLarge)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show Weather Module",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZkylightColors.TextPrimary
                            )
                            Text(
                                text = "Displays the Weather tab with today's 24-hour & 10-day forecast. Turn off to disable completely.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        ZkylightSwitch(
                            checked = settings.showWeatherModule,
                            onCheckedChange = { enabled ->
                                onSaveSettings(
                                    settings.copy(
                                        showWeatherModule = enabled,
                                        lockedDestination = if (!enabled && settings.lockedDestination == com.example.zkylight.model.NavDestination.WEATHER) {
                                            null
                                        } else {
                                            settings.lockedDestination
                                        }
                                    )
                                )
                            }
                        )
                    }

                    HorizontalDivider(color = ZkylightColors.Border)

                    Text(
                        text = "Active City: ${weatherCity.ifBlank { "Not set — pick or search a city below" }}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ZkylightColors.Primary
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CITY_PRESETS.forEach { preset ->
                            val isSelected = weatherCity.equals(preset.name, ignoreCase = true) ||
                                weatherCity.equals(preset.name.substringBefore(','), ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    weatherCity = preset.name
                                    weatherLat = preset.lat
                                    weatherLon = preset.lon
                                    citySearchResults = emptyList()
                                    citySearchNote = null
                                    onSaveSettings(
                                        settings.copy(
                                            weatherCity = preset.name,
                                            weatherLat = preset.lat,
                                            weatherLon = preset.lon,
                                            useFahrenheit = useFahrenheit
                                        )
                                    )
                                },
                                label = { Text(preset.name) }
                            )
                        }
                    }

                    // Search any city worldwide via Open-Meteo Geocoding
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = citySearchQuery,
                            onValueChange = { citySearchQuery = it },
                            label = { Text("Search any city (e.g. Boston, Austin, London)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            enabled = citySearchQuery.trim().length >= 2 && !isSearchingCities,
                            onClick = {
                                isSearchingCities = true
                                citySearchNote = null
                                onSearchWeatherCities(citySearchQuery) { matches ->
                                    isSearchingCities = false
                                    citySearchResults = matches
                                    if (matches.isEmpty()) {
                                        citySearchNote = "No matching cities found."
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSearchingCities) "..." else "Find")
                        }
                    }

                    if (citySearchResults.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            citySearchResults.forEach { match ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val chosenLabel = match.shortCityLabel
                                            weatherCity = chosenLabel
                                            weatherLat = match.lat
                                            weatherLon = match.lon
                                            citySearchQuery = ""
                                            citySearchResults = emptyList()
                                            citySearchNote = "Weather set to $chosenLabel"
                                            onSaveSettings(
                                                settings.copy(
                                                    weatherCity = chosenLabel,
                                                    weatherLat = match.lat,
                                                    weatherLon = match.lon,
                                                    useFahrenheit = useFahrenheit
                                                )
                                            )
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = ZkylightColors.SurfaceMuted,
                                    border = BorderStroke(1.dp, ZkylightColors.Border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = match.displayLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ZkylightColors.TextPrimary
                                        )
                                        Text(
                                            text = "Select",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ZkylightColors.Primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    citySearchNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.Primary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Use Fahrenheit (°F)", style = MaterialTheme.typography.bodyLarge)
                        ZkylightSwitch(
                            checked = useFahrenheit,
                            onCheckedChange = { f ->
                                useFahrenheit = f
                                onSaveSettings(settings.copy(useFahrenheit = f))
                            }
                        )
                    }
                }
            }

            // Rockies Ski Resort Webcams & Snowfall toggle
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ZkylightColors.Surface,
                border = BorderStroke(1.dp, ZkylightColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Rockies Ski Resort Webcams", style = MaterialTheme.typography.titleLarge)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show Ski Cams Module",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZkylightColors.TextPrimary
                            )
                            Text(
                                text = "Live webcams & 24h snowfall for Nakiska, Lake Louise, Sunshine, Norquay, Panorama, Kicking Horse, Fernie, Castle & Pass Powderkeg. Only loads while open.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        ZkylightSwitch(
                            checked = settings.showSkiCamsModule,
                            onCheckedChange = { enabled ->
                                onSaveSettings(
                                    settings.copy(
                                        showSkiCamsModule = enabled,
                                        lockedDestination = if (!enabled && settings.lockedDestination == com.example.zkylight.model.NavDestination.SKI_CAMS) {
                                            null
                                        } else {
                                            settings.lockedDestination
                                        }
                                    )
                                )
                            }
                        )
                    }

                    if (settings.showSkiCamsModule) {
                        HorizontalDivider(color = ZkylightColors.Border)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Refresh Interval",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZkylightColors.TextPrimary
                                )
                                Text(
                                    text = "Refreshes snapshots & snowfall only while the Ski Cams tab is visible",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZkylightColors.TextSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(5, 10).forEach { mins ->
                                    FilterChip(
                                        selected = settings.skiCamsRefreshMinutes == mins,
                                        onClick = {
                                            onSaveSettings(settings.copy(skiCamsRefreshMinutes = mins))
                                        },
                                        label = { Text("${mins} min") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPhotoClockPreview) {
        SlideshowClockPreviewDialog(
            selectedStyle = settings.slideshowWidgetStyle,
            samplePhoto = samplePhoto,
            weather = weather,
            useFahrenheit = settings.useFahrenheit,
            onSelectStyle = { style -> onSaveSettings(settings.copy(slideshowWidgetStyle = style)) },
            onDismiss = { showPhotoClockPreview = false }
        )
    }

    if (showFlipClockPreview) {
        FlipClockStylePreviewDialog(
            selectedStyle = settings.flipClockStyle,
            use24Hour = settings.flipClock24Hour,
            showSeconds = settings.flipClockShowSeconds,
            weather = weather,
            useFahrenheit = settings.useFahrenheit,
            onSelectStyle = { style -> onSaveSettings(settings.copy(flipClockStyle = style)) },
            onToggle24Hour = { v -> onSaveSettings(settings.copy(flipClock24Hour = v)) },
            onToggleShowSeconds = { v -> onSaveSettings(settings.copy(flipClockShowSeconds = v)) },
            onLaunchNow = onPreviewFlipClock,
            onDismiss = { showFlipClockPreview = false }
        )
    }
}

// =========================================================================
// TAB 5: SYSTEM, IMMICH & SECURITY
// =========================================================================

@Composable
private fun SystemSettingsTab(
    settings: AppSettings,
    onSaveSettings: (AppSettings) -> Unit,
    onTestAndSyncKeepBridge: (String, String, (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncImmich: (String, String, (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncMedia: (String, String, String, String, (String) -> Unit) -> Unit,
    onResetDemoData: () -> Unit
) {
    val context = LocalContext.current
    var immichUrl by remember(settings) { mutableStateOf(settings.immichUrl) }
    var immichApiKey by remember(settings) { mutableStateOf(settings.immichApiKey) }
    var showImmichKey by remember { mutableStateOf(false) }
    var hubServerUrl by remember(settings) { mutableStateOf(settings.hubServerUrl) }
    var hubApiKey by remember(settings) { mutableStateOf(settings.hubApiKey) }
    var serverDashboardUrl by remember(settings) { mutableStateOf(settings.serverDashboardUrl) }
    var embyUrl by remember(settings) { mutableStateOf(settings.embyUrl) }
    var embyApiKey by remember(settings) { mutableStateOf(settings.embyApiKey) }
    var showEmbyKey by remember { mutableStateOf(false) }
    var bookOrbitUrl by remember(settings) { mutableStateOf(settings.bookOrbitUrl) }
    var bookOrbitApiKey by remember(settings) { mutableStateOf(settings.bookOrbitApiKey) }
    var showBookOrbitKey by remember { mutableStateOf(false) }
    var n8nUrl by remember(settings) { mutableStateOf(settings.n8nUrl) }
    var immichBusy by remember { mutableStateOf(false) }
    var immichFeedback by remember { mutableStateOf<String?>(null) }
    var keepBusy by remember { mutableStateOf(false) }
    var keepFeedback by remember { mutableStateOf<String?>(null) }
    var mediaBusy by remember { mutableStateOf(false) }
    var mediaFeedback by remember { mutableStateOf<String?>(null) }
    var showChangePinDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.weight(1.1f),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Immich Photos Server (LAN)", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = immichUrl,
                    onValueChange = { immichUrl = it },
                    label = { Text("Immich LAN URL") },
                    placeholder = { Text("http://your-immich-server:2283") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = immichApiKey,
                    onValueChange = { immichApiKey = it },
                    label = { Text("Immich API Key (Editable)") },
                    visualTransformation = if (showImmichKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showImmichKey = !showImmichKey }) {
                            Icon(
                                imageVector = if (showImmichKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showImmichKey) "Hide key" else "Show key"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        enabled = !immichBusy && immichUrl.isNotBlank() && immichApiKey.isNotBlank(),
                        onClick = {
                            immichBusy = true
                            onTestAndSyncImmich(immichUrl, immichApiKey) { _, msg ->
                                immichBusy = false
                                immichFeedback = msg
                            }
                        }
                    ) {
                        if (immichBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Test & Sync Immich")
                    }
                }
                immichFeedback?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = ZkylightColors.Primary)
                }

                HorizontalDivider(color = ZkylightColors.Border)

                Text("Google Keep Bridge (Bare-Metal Server)", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = hubServerUrl,
                    onValueChange = { hubServerUrl = it },
                    label = { Text("Keep Bridge URL") },
                    placeholder = { Text("http://your-keepbridge-host:8080") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hubApiKey,
                    onValueChange = { hubApiKey = it },
                    label = { Text("Hub API Key (optional, matches HUB_API_KEY in .env)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = serverDashboardUrl,
                        onValueChange = { serverDashboardUrl = it },
                        label = { Text("Server Dashboard URL") },
                        placeholder = { Text("http://your-dashboard.local/") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = n8nUrl,
                        onValueChange = { n8nUrl = it },
                        label = { Text("n8n Status URL") },
                        placeholder = { Text("http://your-n8n-host:5678") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = embyUrl,
                        onValueChange = { embyUrl = it },
                        label = { Text("Emby URL") },
                        placeholder = { Text("http://your-emby-server:8096") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = embyApiKey,
                        onValueChange = { embyApiKey = it },
                        label = { Text("Emby API Key (Editable)") },
                        visualTransformation = if (showEmbyKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showEmbyKey = !showEmbyKey }) {
                                Icon(
                                    imageVector = if (showEmbyKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = bookOrbitUrl,
                        onValueChange = { bookOrbitUrl = it },
                        label = { Text("BookOrbit URL") },
                        placeholder = { Text("http://your-bookorbit-host") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bookOrbitApiKey,
                        onValueChange = { bookOrbitApiKey = it },
                        label = { Text("BookOrbit API Key (Editable)") },
                        visualTransformation = if (showBookOrbitKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showBookOrbitKey = !showBookOrbitKey }) {
                                Icon(
                                    imageVector = if (showBookOrbitKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        enabled = !keepBusy && hubServerUrl.isNotBlank(),
                        onClick = {
                            keepBusy = true
                            onTestAndSyncKeepBridge(hubServerUrl, hubApiKey) { _, msg ->
                                keepBusy = false
                                keepFeedback = msg
                            }
                        }
                    ) {
                        if (keepBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Sync Keep")
                    }
                    Button(
                        enabled = !mediaBusy,
                        onClick = {
                            mediaBusy = true
                            onTestAndSyncMedia(embyUrl, embyApiKey, bookOrbitUrl, bookOrbitApiKey) { summary ->
                                mediaBusy = false
                                mediaFeedback = summary
                            }
                        }
                    ) {
                        if (mediaBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Sync Emby & BookOrbit")
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    immichUrl = immichUrl.trim(),
                                    immichApiKey = immichApiKey.trim(),
                                    hubServerUrl = hubServerUrl.trim(),
                                    hubApiKey = hubApiKey.trim(),
                                    serverDashboardUrl = serverDashboardUrl.trim(),
                                    embyUrl = embyUrl.trim(),
                                    embyApiKey = embyApiKey.trim(),
                                    bookOrbitUrl = bookOrbitUrl.trim(),
                                    bookOrbitApiKey = bookOrbitApiKey.trim(),
                                    n8nUrl = n8nUrl.trim()
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save All")
                    }
                }
                keepFeedback?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = ZkylightColors.Primary)
                }
                mediaFeedback?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = ZkylightColors.Primary)
                }
            }
        }

        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Skylight 15 Launcher & Security", style = MaterialTheme.typography.titleLarge)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Default Home App")
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.SettingsApplications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Android Settings")
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = ZkylightColors.TextSecondary)
                        Column {
                            Text("Parent PIN: ••••", style = MaterialTheme.typography.titleMedium)
                            Text("Hidden from kids", style = MaterialTheme.typography.labelMedium, color = ZkylightColors.TextSecondary)
                        }
                    }
                    OutlinedButton(onClick = { showChangePinDialog = true }) {
                        Text("Change PIN")
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)

                OutlinedButton(
                    onClick = onResetDemoData,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ZkylightColors.Danger),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Factory Reset Demo Data")
                }
            }
        }
    }

    if (showChangePinDialog) {
        ChangePinDialog(
            onDismiss = { showChangePinDialog = false },
            onPinChanged = { newPin ->
                onSaveSettings(settings.copy(parentPin = newPin))
                showChangePinDialog = false
            }
        )
    }
}

@Composable
private fun ChangePinDialog(
    onDismiss: () -> Unit,
    onPinChanged: (String) -> Unit
) {
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    val mismatch = confirmPin.length == 4 && newPin != confirmPin
    val valid = newPin.length == 4 && newPin == confirmPin

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Parent PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) newPin = it },
                    label = { Text("New 4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) confirmPin = it },
                    label = { Text("Confirm New PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        { Text("PINs do not match") }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = { onPinChanged(newPin) }
            ) {
                Text("Update PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// =========================================================================
// TAB: PHOTO DISPLAY SOURCES (IMMICH, GOOGLE PHOTOS & AMAZON PHOTOS)
// =========================================================================

@Composable
private fun PhotoSourcesSettingsTab(
    settings: AppSettings,
    isSyncingPhotos: Boolean,
    photoSyncStatusText: String,
    onSaveSettings: (AppSettings) -> Unit,
    onTestAndSyncImmich: (String, String, (Boolean, String) -> Unit) -> Unit,
    onAddExternalPhotoAlbum: (PhotoSourceType, String, String, (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncExternalPhotoSource: (PhotoSourceType, (Boolean, String) -> Unit) -> Unit,
    onSyncAllPhotosNow: () -> Unit
) {
    var immichUrl by remember(settings.immichUrl) { mutableStateOf(settings.immichUrl) }
    var immichApiKey by remember(settings.immichApiKey) { mutableStateOf(settings.immichApiKey) }
    var showImmichKey by remember { mutableStateOf(false) }
    var immichBusy by remember { mutableStateOf(false) }
    var immichFeedback by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Active Source Picker & Quick Presets
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            border = BorderStroke(1.dp, ZkylightColors.Border),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = ZkylightColors.Primary)
                            Text(
                                text = "Photo Display Sources",
                                style = MaterialTheme.typography.titleLarge,
                                color = ZkylightColors.TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = photoSyncStatusText.ifBlank {
                                "Choose one or combine multiple sources for your Photos tab, dashboard widget & slideshow."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        enabled = !isSyncingPhotos,
                        onClick = onSyncAllPhotosNow
                    ) {
                        if (isSyncingPhotos) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(if (isSyncingPhotos) "Syncing..." else "Sync Active Sources")
                    }
                }

                // Quick 1-Tap Source Selector Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick Select:",
                        style = MaterialTheme.typography.labelLarge,
                        color = ZkylightColors.TextSecondary
                    )
                    FilterChip(
                        selected = settings.enableImmichPhotos && !settings.enableGooglePhotos && !settings.enableAmazonPhotos,
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    enableImmichPhotos = true,
                                    enableGooglePhotos = false,
                                    enableAmazonPhotos = false
                                )
                            )
                        },
                        label = { Text("Immich Only") }
                    )
                    FilterChip(
                        selected = !settings.enableImmichPhotos && settings.enableGooglePhotos && !settings.enableAmazonPhotos,
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    enableImmichPhotos = false,
                                    enableGooglePhotos = true,
                                    enableAmazonPhotos = false
                                )
                            )
                        },
                        label = { Text("Google Photos Only") }
                    )
                    FilterChip(
                        selected = !settings.enableImmichPhotos && !settings.enableGooglePhotos && settings.enableAmazonPhotos,
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    enableImmichPhotos = false,
                                    enableGooglePhotos = false,
                                    enableAmazonPhotos = true
                                )
                            )
                        },
                        label = { Text("Amazon Photos Only") }
                    )
                    FilterChip(
                        selected = listOf(
                            settings.enableImmichPhotos,
                            settings.enableGooglePhotos,
                            settings.enableAmazonPhotos
                        ).count { it } >= 2,
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    enableImmichPhotos = settings.immichApiKey.isNotBlank(),
                                    enableGooglePhotos = settings.googlePhotoAlbums.isNotEmpty(),
                                    enableAmazonPhotos = settings.amazonPhotoAlbums.isNotEmpty()
                                )
                            )
                        },
                        label = { Text("Mix All Configured") }
                    )
                }
            }
        }

        // Two-Column Provider Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Left Column: Immich (LAN) + Amazon Photos
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Immich Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ZkylightColors.Surface,
                    border = BorderStroke(
                        width = if (settings.enableImmichPhotos) 1.5.dp else 1.dp,
                        color = if (settings.enableImmichPhotos) ZkylightColors.Primary else ZkylightColors.Border
                    ),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Immich (Local LAN)",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ZkylightColors.TextPrimary
                                )
                                Text(
                                    text = "Streams albums, face-filtered people, videos & 'On This Day' from your home server.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZkylightColors.TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            ZkylightSwitch(
                                checked = settings.enableImmichPhotos,
                                onCheckedChange = { enabled ->
                                    onSaveSettings(settings.copy(enableImmichPhotos = enabled))
                                }
                            )
                        }

                        if (settings.enableImmichPhotos) {
                            HorizontalDivider(color = ZkylightColors.Border)
                            OutlinedTextField(
                                value = immichUrl,
                                onValueChange = { immichUrl = it },
                                label = { Text("Immich LAN URL") },
                                placeholder = { Text("http://your-immich-server:2283") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = immichApiKey,
                                onValueChange = { immichApiKey = it },
                                label = { Text("Immich API Key") },
                                visualTransformation = if (showImmichKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showImmichKey = !showImmichKey }) {
                                        Icon(
                                            imageVector = if (showImmichKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showImmichKey) "Hide key" else "Show key"
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !immichBusy && immichUrl.isNotBlank() && immichApiKey.isNotBlank(),
                                    onClick = {
                                        immichBusy = true
                                        onTestAndSyncImmich(immichUrl, immichApiKey) { _, msg ->
                                            immichBusy = false
                                            immichFeedback = msg
                                        }
                                    }
                                ) {
                                    if (immichBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text("Test & Sync Immich")
                                }
                            }
                            immichFeedback?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.labelMedium, color = ZkylightColors.Primary)
                            }
                        }
                    }
                }

                // 2. Amazon Photos Shared Albums Card
                CloudPhotoSourceCard(
                    source = PhotoSourceType.AMAZON_PHOTOS,
                    title = "Amazon Photos",
                    subtitle = "In Amazon Photos (.ca or .com), open any album → Share → Copy Link and paste it below. Signed links auto-refresh every 30 min.",
                    urlPlaceholder = "https://www.amazon.ca/photos/share/...",
                    enabled = settings.enableAmazonPhotos,
                    albums = settings.amazonPhotoAlbums,
                    onToggleEnabled = { on ->
                        onSaveSettings(settings.copy(enableAmazonPhotos = on))
                    },
                    onToggleAlbumEnabled = { albumId, on ->
                        val updated = settings.amazonPhotoAlbums.map {
                            if (it.id == albumId) it.copy(enabled = on) else it
                        }
                        onSaveSettings(settings.copy(amazonPhotoAlbums = updated))
                    },
                    onRemoveAlbum = { albumId ->
                        val updated = settings.amazonPhotoAlbums.filterNot { it.id == albumId }
                        onSaveSettings(settings.copy(amazonPhotoAlbums = updated))
                    },
                    onAddAlbum = onAddExternalPhotoAlbum,
                    onTestAndSync = onTestAndSyncExternalPhotoSource
                )
            }

            // Right Column: Google Photos Shared Albums Card
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CloudPhotoSourceCard(
                    source = PhotoSourceType.GOOGLE_PHOTOS,
                    title = "Google Photos",
                    subtitle = "Open any Google Photos album (including auto-updating People & Pets albums) → Share → Create link → paste below. Auto-updates whenever you add photos — no Google Play Services needed.",
                    urlPlaceholder = "https://photos.app.goo.gl/...",
                    enabled = settings.enableGooglePhotos,
                    albums = settings.googlePhotoAlbums,
                    onToggleEnabled = { on ->
                        onSaveSettings(settings.copy(enableGooglePhotos = on))
                    },
                    onToggleAlbumEnabled = { albumId, on ->
                        val updated = settings.googlePhotoAlbums.map {
                            if (it.id == albumId) it.copy(enabled = on) else it
                        }
                        onSaveSettings(settings.copy(googlePhotoAlbums = updated))
                    },
                    onRemoveAlbum = { albumId ->
                        val updated = settings.googlePhotoAlbums.filterNot { it.id == albumId }
                        onSaveSettings(settings.copy(googlePhotoAlbums = updated))
                    },
                    onAddAlbum = onAddExternalPhotoAlbum,
                    onTestAndSync = onTestAndSyncExternalPhotoSource
                )
            }
        }
    }
}

@Composable
private fun CloudPhotoSourceCard(
    source: PhotoSourceType,
    title: String,
    subtitle: String,
    urlPlaceholder: String,
    enabled: Boolean,
    albums: List<ExternalPhotoAlbumLink>,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleAlbumEnabled: (String, Boolean) -> Unit,
    onRemoveAlbum: (String) -> Unit,
    onAddAlbum: (PhotoSourceType, String, String, (Boolean, String) -> Unit) -> Unit,
    onTestAndSync: (PhotoSourceType, (Boolean, String) -> Unit) -> Unit
) {
    var albumNameInput by remember { mutableStateOf("") }
    var albumUrlInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackError by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ZkylightColors.Surface,
        border = BorderStroke(
            width = if (enabled) 1.5.dp else 1.dp,
            color = if (enabled) ZkylightColors.Primary else ZkylightColors.Border
        ),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ZkylightColors.TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZkylightColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                ZkylightSwitch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled
                )
            }

            HorizontalDivider(color = ZkylightColors.Border)

            // Existing linked albums
            if (albums.isEmpty()) {
                Text(
                    text = "No shared albums linked yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    albums.forEach { album ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ZkylightColors.SurfaceMuted,
                            border = BorderStroke(1.dp, ZkylightColors.Border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = album.name.ifBlank { "${source.badge} Shared Album" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ZkylightColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = album.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ZkylightColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ZkylightSwitch(
                                        checked = album.enabled,
                                        onCheckedChange = { on -> onToggleAlbumEnabled(album.id, on) }
                                    )
                                    IconButton(onClick = { onRemoveAlbum(album.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Remove album",
                                            tint = ZkylightColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Inline Add Shared Album form
            OutlinedTextField(
                value = albumNameInput,
                onValueChange = { albumNameInput = it },
                label = { Text("Album Label (optional — auto-detected)") },
                placeholder = { Text("Family Highlights") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = albumUrlInput,
                onValueChange = { albumUrlInput = it },
                label = { Text("Shared Album Link") },
                placeholder = { Text(urlPlaceholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    enabled = !busy && albumUrlInput.isNotBlank(),
                    onClick = {
                        busy = true
                        feedback = null
                        onAddAlbum(source, albumNameInput, albumUrlInput) { ok, msg ->
                            busy = false
                            feedbackError = !ok
                            feedback = msg
                            if (ok) {
                                albumNameInput = ""
                                albumUrlInput = ""
                            }
                        }
                    }
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                    } else {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Add & Sync Album")
                }

                if (albums.isNotEmpty()) {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            feedback = null
                            onTestAndSync(source) { ok, msg ->
                                busy = false
                                feedbackError = !ok
                                feedback = msg
                            }
                        }
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync Now")
                    }
                }
            }

            feedback?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (feedbackError) MaterialTheme.colorScheme.error else ZkylightColors.Primary
                )
            }
        }
    }
}
