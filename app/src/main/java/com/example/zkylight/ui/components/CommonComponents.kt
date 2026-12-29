package com.example.zkylight.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.zkylight.data.WeatherClient
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.PhotoMemory
import com.example.zkylight.model.PhotoSourceType
import com.example.zkylight.model.SlideshowFitMode
import com.example.zkylight.model.WeatherInfo
import com.example.zkylight.ui.theme.ZkylightColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun rememberCurrentDateTime(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(15_000L)
        }
    }
    return now
}

fun formatTemp(tempC: Double, useFahrenheit: Boolean): String {
    val value = if (useFahrenheit) (tempC * 9.0 / 5.0) + 32.0 else tempC
    val unit = if (useFahrenheit) "°F" else "°C"
    return "${value.roundToInt()}$unit"
}

fun formatHourMinute(hour: Int, minute: Int): String {
    val amPm = if (hour < 12) "AM" else "PM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return if (minute == 0) "$h12 $amPm" else "$h12:${minute.toString().padStart(2, '0')} $amPm"
}

fun formatTimestampShort(millis: Long): String {
    val dt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()
    return dt.format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
}

@Composable
fun ZkylightSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = ZkylightColors.Primary,
            checkedBorderColor = ZkylightColors.Primary,
            uncheckedThumbColor = ZkylightColors.TextPrimary.copy(alpha = 0.78f),
            uncheckedTrackColor = ZkylightColors.Surface,
            uncheckedBorderColor = ZkylightColors.TextPrimary.copy(alpha = 0.48f)
        )
    )
}

@Composable
fun MemberAvatar(
    member: FamilyMember,
    size: Dp = 36.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(member.colorHex)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = member.emoji.ifBlank { member.name.take(1) },
            fontSize = (size.value * 0.48f).sp,
            color = Color.White
        )
    }
}

@Composable
fun ClockWeatherPill(
    weather: WeatherInfo,
    useFahrenheit: Boolean,
    onRefreshWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val now = rememberCurrentDateTime()
    val timeText = remember(now) { now.format(DateTimeFormatter.ofPattern("h:mm a")) }
    val dateText = remember(now) { now.format(DateTimeFormatter.ofPattern("EEEE, MMM d")) }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = ZkylightColors.Surface,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleLarge,
                    color = ZkylightColors.TextPrimary
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelMedium,
                    color = ZkylightColors.TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(ZkylightColors.Border)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = WeatherClient.weatherCodeToEmoji(weather.weatherCode),
                    fontSize = 26.sp
                )
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatTemp(weather.temperatureC, useFahrenheit),
                            style = MaterialTheme.typography.titleMedium,
                            color = ZkylightColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = weather.conditionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                    Text(
                        text = "${weather.cityName} • H:${formatTemp(weather.highC, useFahrenheit)} L:${formatTemp(weather.lowC, useFahrenheit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZkylightColors.TextSecondary
                    )
                }
                IconButton(
                    onClick = onRefreshWeather,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh weather",
                        tint = ZkylightColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

val LocalImmichApiKey = compositionLocalOf { "" }

private val PHOTO_DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d, yyyy")

@Composable
fun PhotoMemoryArtwork(
    photo: PhotoMemory,
    modifier: Modifier = Modifier,
    showOverlayText: Boolean = true,
    showYearsAgoBadge: Boolean = true,
    largePresentation: Boolean = false,
    highRes: Boolean = largePresentation,
    halfWidth: Boolean = false,
    overlayAlignEnd: Boolean = false,
    fitMode: SlideshowFitMode = SlideshowFitMode.FILL_CROP,
    resolvedContext: Context? = null,
    resolvedApiKey: String? = null
) {
    val context = resolvedContext ?: LocalContext.current
    val immichApiKey = resolvedApiKey ?: LocalImmichApiKey.current
    // Memory-tuned decode targets for 2 GB RAM tablet (RGB_565 = 2 bytes/px)
    val targetW = when {
        highRes && halfWidth -> 720
        highRes -> 1280
        else -> 420
    }
    val targetH = when {
        highRes && halfWidth -> 960
        highRes -> 720
        else -> 300
    }

    val cleanTitle = remember(photo.title, photo.location) {
        val raw = photo.title.trim()
        when {
            raw.equals("Library Photo", ignoreCase = true) ||
                raw.equals("Family Photo", ignoreCase = true) -> photo.location.trim()
            else -> raw
        }
    }

    Box(
        modifier = modifier.background(Color.Black)
    ) {
        if (!photo.remoteUrl.isNullOrBlank()) {
            val sendImmichKey = photo.source == PhotoSourceType.IMMICH && immichApiKey.isNotBlank()
            val request = remember(photo.remoteUrl, immichApiKey, sendImmichKey, targetW, targetH) {
                ImageRequest.Builder(context)
                    .data(photo.remoteUrl)
                    .size(targetW, targetH)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .allowHardware(false)
                    .apply {
                        if (sendImmichKey) {
                            addHeader("x-api-key", immichApiKey)
                        } else {
                            addHeader("User-Agent", "Mozilla/5.0")
                        }
                    }
                    .crossfade(180)
                    .build()
            }

            when (fitMode) {
                SlideshowFitMode.ADAPTIVE_SMART, SlideshowFitMode.BLUR_FILL -> {
                    // Ultra-light 160x90 ambient blur backdrop (~28 KB vs 25+ MB for full-res blur FBO!)
                    val blurBgRequest = remember(photo.remoteUrl, immichApiKey, sendImmichKey) {
                        ImageRequest.Builder(context)
                            .data(photo.remoteUrl)
                            .size(160, 90)
                            .bitmapConfig(Bitmap.Config.RGB_565)
                            .allowHardware(false)
                            .memoryCachePolicy(CachePolicy.DISABLED)
                            .apply {
                                if (sendImmichKey) {
                                    addHeader("x-api-key", immichApiKey)
                                } else {
                                    addHeader("User-Agent", "Mozilla/5.0")
                                }
                            }
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = blurBgRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(14.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                    )
                    AsyncImage(
                        model = request,
                        contentDescription = cleanTitle.ifBlank { photo.location.ifBlank { "Photo" } },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                SlideshowFitMode.FIT_CLEAN -> {
                    AsyncImage(
                        model = request,
                        contentDescription = cleanTitle.ifBlank { photo.location.ifBlank { "Photo" } },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                SlideshowFitMode.STRETCH -> {
                    AsyncImage(
                        model = request,
                        contentDescription = cleanTitle.ifBlank { photo.location.ifBlank { "Photo" } },
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                SlideshowFitMode.FILL_CROP, SlideshowFitMode.COLLAGE_TILED -> {
                    AsyncImage(
                        model = request,
                        contentDescription = cleanTitle.ifBlank { photo.location.ifBlank { "Photo" } },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(photo.paletteStartHex), Color(photo.paletteEndHex))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = photo.accentEmoji,
                    fontSize = if (largePresentation) 110.sp else 54.sp
                )
            }
        }

        // Subtle dark gradient scrim at bottom for readable captions
        if (showOverlayText) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.62f)
                            )
                        )
                    )
            )
        }

        // Optional "On This Day" yellow badge (hidden during slideshow to avoid duplicating bottom caption)
        if (showYearsAgoBadge && photo.yearsAgo != null) {
            val badgeText = if (photo.yearsAgo == 1) {
                "On This Day • 1 Year Ago"
            } else {
                "On This Day • ${photo.yearsAgo} Years Ago"
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (largePresentation) 24.dp else 12.dp),
                shape = RoundedCornerShape(999.dp),
                color = ZkylightColors.AccentGold
            ) {
                Text(
                    text = badgeText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF1F1600),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Compact Video badge on small preview thumbnails (e.g., "▶ 0:14")
        if (photo.isVideo && !largePresentation) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                Text(
                    text = if (photo.durationLabel.isNotBlank()) "▶ ${photo.durationLabel}" else "▶ Video",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (showOverlayText) {
            Column(
                modifier = Modifier
                    .align(if (overlayAlignEnd) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(if (largePresentation) 28.dp else 14.dp),
                horizontalAlignment = if (overlayAlignEnd) Alignment.End else Alignment.Start
            ) {
                if (cleanTitle.isNotBlank()) {
                    Text(
                        text = cleanTitle,
                        style = if (largePresentation) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (photo.caption.isNotBlank()) {
                    if (cleanTitle.isNotBlank()) Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = photo.caption,
                        style = if (largePresentation) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (cleanTitle.isNotBlank() || photo.caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = buildString {
                        append(photo.dateTaken.format(PHOTO_DATE_FORMATTER))
                        val loc = photo.location.trim()
                        if (loc.isNotBlank() && !cleanTitle.contains(loc, ignoreCase = true)) {
                            append(" • ")
                            append(loc)
                        }
                    },
                    style = if (cleanTitle.isBlank() && largePresentation) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    color = Color.White.copy(alpha = if (cleanTitle.isBlank()) 0.92f else 0.82f)
                )
            }
        }
    }
}

@Composable
fun ParentPinDialog(
    expectedPin: String,
    title: String = "Parent PIN Required",
    subtitle: String = "Enter the 4-digit parent PIN to continue",
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun appendDigit(digit: String) {
        if (entered.length >= 4) return
        val next = entered + digit
        entered = next
        error = null
        if (next.length == 4) {
            if (next == expectedPin) {
                onSuccess()
            } else {
                error = "Incorrect PIN. Try again."
                entered = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = ZkylightColors.Primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(text = title, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))

                // 4 PIN dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (filled) ZkylightColors.Primary else Color.Transparent)
                                .border(2.dp, ZkylightColors.Primary, CircleShape)
                        )
                    }
                }

                if (error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error!!,
                        color = ZkylightColors.Danger,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "⌫")
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { key ->
                                Surface(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            when (key) {
                                                "C" -> {
                                                    entered = ""
                                                    error = null
                                                }
                                                "⌫" -> {
                                                    if (entered.isNotEmpty()) {
                                                        entered = entered.dropLast(1)
                                                    }
                                                }
                                                else -> appendDigit(key)
                                            }
                                        },
                                    color = ZkylightColors.SurfaceMuted,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "⌫") {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Backspace",
                                                tint = ZkylightColors.TextPrimary
                                            )
                                        } else {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = ZkylightColors.TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
