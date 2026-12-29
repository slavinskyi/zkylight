package com.example.zkylight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import android.graphics.Typeface
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.zkylight.data.WeatherClient
import com.example.zkylight.model.CalendarEvent
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.FlipClockStyle
import com.example.zkylight.model.WeatherInfo
import com.example.zkylight.ui.theme.LocalZkylightPalette
import com.example.zkylight.ui.theme.ZkylightColors
import com.example.zkylight.ui.theme.ZkylightPalette
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class FlipClockColors(
    val backdropTop: Color,
    val backdropBottom: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val cardBorder: Color,
    val digitColor: Color,
    val metaColor: Color,
    val hingeColor: Color,
    val footerColor: Color,
    val showCardBox: Boolean = true,
    val showScenicCanvas: Boolean = false,
    val scenicHillFar: Color = Color.Transparent,
    val scenicHillNear: Color = Color.Transparent,
    val scenicCelestial: Color = Color.Transparent
)

private fun resolveFlipColors(style: FlipClockStyle, palette: ZkylightPalette): FlipClockColors {
    return when (style) {
        FlipClockStyle.CLASSIC_SPLIT -> {
            if (palette.isDark) {
                FlipClockColors(
                    backdropTop = Color(0xFF04060A),
                    backdropBottom = Color(0xFF080C14),
                    cardTop = Color(0xFF1D1F24),
                    cardBottom = Color(0xFF17191D),
                    cardBorder = Color(0xFF2B2E36),
                    digitColor = Color(0xFFDDE2EA),
                    metaColor = Color(0xFF8B95A5),
                    hingeColor = Color(0xFF06070A),
                    footerColor = Color(0xFF94A3B8)
                )
            } else {
                val cardBase = lerp(palette.surface, palette.surfaceMuted, 0.25f)
                FlipClockColors(
                    backdropTop = palette.canvas,
                    backdropBottom = lerp(palette.canvas, palette.surfaceMuted, 0.55f),
                    cardTop = palette.surface,
                    cardBottom = cardBase,
                    cardBorder = palette.border,
                    digitColor = palette.textPrimary,
                    metaColor = palette.textSecondary,
                    hingeColor = lerp(palette.border, palette.textSecondary, 0.35f),
                    footerColor = palette.textSecondary
                )
            }
        }

        FlipClockStyle.THEME_TINTED -> {
            if (palette.isDark) {
                val tintedBg = lerp(palette.canvas, palette.primary, 0.14f)
                val cardBase = lerp(palette.surface, palette.primary, 0.24f)
                FlipClockColors(
                    backdropTop = palette.navRail,
                    backdropBottom = tintedBg,
                    cardTop = lerp(cardBase, Color.White, 0.04f),
                    cardBottom = cardBase,
                    cardBorder = palette.primary.copy(alpha = 0.35f),
                    digitColor = Color(0xFFF8FAFC),
                    metaColor = Color(0xFFCCFBF1).copy(alpha = 0.85f),
                    hingeColor = palette.navRail.copy(alpha = 0.85f),
                    footerColor = palette.textSecondary
                )
            } else {
                val cardBase = lerp(palette.primary, palette.navRail, 0.35f)
                FlipClockColors(
                    backdropTop = lerp(palette.canvas, palette.primarySoft, 0.55f),
                    backdropBottom = palette.canvas,
                    cardTop = lerp(cardBase, Color.White, 0.08f),
                    cardBottom = cardBase,
                    cardBorder = palette.primary.copy(alpha = 0.35f),
                    digitColor = Color(0xFFFFFBF2),
                    metaColor = Color(0xFFFFFBF2).copy(alpha = 0.78f),
                    hingeColor = Color.Black.copy(alpha = 0.38f),
                    footerColor = palette.textSecondary
                )
            }
        }

        FlipClockStyle.SCENIC_HORIZON -> {
            if (palette.isDark) {
                FlipClockColors(
                    backdropTop = Color(0xFF0A1226),
                    backdropBottom = lerp(Color(0xFF15223E), palette.primary, 0.18f),
                    cardTop = Color(0xFF192438).copy(alpha = 0.92f),
                    cardBottom = Color(0xFF131C2D).copy(alpha = 0.94f),
                    cardBorder = Color.White.copy(alpha = 0.14f),
                    digitColor = Color(0xFFF1F5F9),
                    metaColor = Color(0xFFCBD5E1),
                    hingeColor = Color(0xFF090D16),
                    footerColor = Color(0xFFCBD5E1),
                    showScenicCanvas = true,
                    scenicHillFar = lerp(Color(0xFF1D314F), palette.primary, 0.2f),
                    scenicHillNear = Color(0xFF0B1424),
                    scenicCelestial = Color(0xFFE2E8F0)
                )
            } else {
                val warmSkyTop = lerp(palette.primarySoft, palette.accentGoldSoft, 0.45f)
                val warmSkyBot = lerp(palette.canvas, palette.primary, 0.22f)
                val slateCard = lerp(palette.navRail, palette.primary, 0.22f)
                FlipClockColors(
                    backdropTop = warmSkyTop,
                    backdropBottom = warmSkyBot,
                    cardTop = lerp(slateCard, Color.White, 0.06f).copy(alpha = 0.94f),
                    cardBottom = slateCard.copy(alpha = 0.96f),
                    cardBorder = Color.White.copy(alpha = 0.24f),
                    digitColor = Color(0xFFF8FAFC),
                    metaColor = Color(0xFFE2E8F0),
                    hingeColor = Color.Black.copy(alpha = 0.42f),
                    footerColor = palette.textPrimary,
                    showScenicCanvas = true,
                    scenicHillFar = lerp(palette.primary, palette.canvas, 0.45f),
                    scenicHillNear = lerp(palette.navRail, palette.primary, 0.25f),
                    scenicCelestial = Color(0xFFFFFBEB)
                )
            }
        }

        FlipClockStyle.RETRO_CONTRAST -> {
            val digitAccent = if (palette.isDark) palette.primary else lerp(palette.primary, palette.accentGold, 0.35f)
            val bg = if (palette.isDark) Color(0xFF0B0D12) else lerp(palette.navRail, Color.Black, 0.35f)
            FlipClockColors(
                backdropTop = bg,
                backdropBottom = lerp(bg, palette.primary, 0.12f),
                cardTop = Color(0xFF1D1F23),
                cardBottom = Color(0xFF15171B),
                cardBorder = digitAccent.copy(alpha = 0.28f),
                digitColor = digitAccent,
                metaColor = digitAccent.copy(alpha = 0.78f),
                hingeColor = Color(0xFF07080B),
                footerColor = Color(0xFFCBD5E1)
            )
        }

        FlipClockStyle.MINIMAL_SPLIT -> {
            FlipClockColors(
                backdropTop = palette.canvas,
                backdropBottom = lerp(palette.canvas, palette.surfaceMuted, 0.45f),
                cardTop = Color.Transparent,
                cardBottom = Color.Transparent,
                cardBorder = Color.Transparent,
                digitColor = palette.textPrimary,
                metaColor = palette.textSecondary,
                hingeColor = palette.canvas.copy(alpha = 0.85f),
                footerColor = palette.textSecondary,
                showCardBox = false
            )
        }
    }
}

/**
 * Fullscreen, theme-aware split-flap Flip Clock screensaver.
 * Zero bitmaps, minimal allocations, tap anywhere to wake.
 */
@Composable
fun FlipClockScreensaverOverlay(
    style: FlipClockStyle,
    use24Hour: Boolean,
    showSeconds: Boolean,
    weather: WeatherInfo,
    useFahrenheit: Boolean,
    events: List<CalendarEvent>,
    members: List<FamilyMember>,
    onSwitchToPhotoSlideshow: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalZkylightPalette.current
    val tickMs = if (showSeconds) 1_000L else 5_000L
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(tickMs) {
        while (true) {
            now = LocalDateTime.now()
            delay(tickMs)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onDismiss() })
            }
    ) {
        FlipClockSurface(
            now = now,
            style = style,
            palette = palette,
            use24Hour = use24Hour,
            showSeconds = showSeconds,
            weather = weather,
            useFahrenheit = useFahrenheit,
            events = events,
            members = members,
            compactPreview = false,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle bottom-left switch back to Photo Slideshow (consumes its own tap so it switches smoothly)
        if (onSwitchToPhotoSlideshow != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(22.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onSwitchToPhotoSlideshow() },
                shape = RoundedCornerShape(999.dp),
                color = if (palette.isDark || style == FlipClockStyle.RETRO_CONTRAST) {
                    Color.White.copy(alpha = 0.08f)
                } else {
                    Color.Black.copy(alpha = 0.07f)
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = if (palette.isDark || style == FlipClockStyle.RETRO_CONTRAST) {
                            Color.White.copy(alpha = 0.65f)
                        } else {
                            palette.textSecondary
                        },
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Photos",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (palette.isDark || style == FlipClockStyle.RETRO_CONTRAST) {
                            Color.White.copy(alpha = 0.72f)
                        } else {
                            palette.textSecondary
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FlipClockSurface(
    now: LocalDateTime,
    style: FlipClockStyle,
    palette: ZkylightPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    weather: WeatherInfo?,
    useFahrenheit: Boolean,
    events: List<CalendarEvent> = emptyList(),
    members: List<FamilyMember> = emptyList(),
    compactPreview: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = remember(style, palette) { resolveFlipColors(style, palette) }

    val hourText = remember(now.hour, use24Hour) {
        if (use24Hour) {
            String.format(Locale.US, "%02d", now.hour)
        } else {
            val h12 = when {
                now.hour == 0 -> 12
                now.hour > 12 -> now.hour - 12
                else -> now.hour
            }
            String.format(Locale.US, "%02d", h12)
        }
    }
    val minuteText = remember(now.minute) { String.format(Locale.US, "%02d", now.minute) }
    val secondsText = remember(now.second) { String.format(Locale.US, "%02d", now.second) }
    val amPmText = remember(now.hour) { if (now.hour < 12) "AM" else "PM" }
    val dateSlash = remember(now.toLocalDate()) { now.format(DateTimeFormatter.ofPattern("yyyy/MM/dd")) }
    val weekdayText = remember(now.toLocalDate()) { now.format(DateTimeFormatter.ofPattern("EEEE")) }
    val fullDateText = remember(now.toLocalDate()) { now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")) }

    val showMetaInCards = style == FlipClockStyle.THEME_TINTED ||
        style == FlipClockStyle.SCENIC_HORIZON ||
        style == FlipClockStyle.RETRO_CONTRAST

    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(listOf(colors.backdropTop, colors.backdropBottom))
            )
    ) {
        // Optional lightweight vector scenic horizon backdrop (0 bitmaps!)
        if (colors.showScenicCanvas) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Celestial moon / sun disc
                val orbCenter = Offset(w * 0.80f, h * 0.18f)
                val orbRadius = h * 0.095f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.scenicCelestial.copy(alpha = 0.30f),
                            Color.Transparent
                        ),
                        center = orbCenter,
                        radius = orbRadius * 2.5f
                    ),
                    radius = orbRadius * 2.5f,
                    center = orbCenter
                )
                drawCircle(
                    color = colors.scenicCelestial.copy(alpha = 0.85f),
                    radius = orbRadius,
                    center = orbCenter
                )

                // Far rolling ridge
                val farPath = Path().apply {
                    moveTo(0f, h * 0.72f)
                    cubicTo(w * 0.22f, h * 0.56f, w * 0.45f, h * 0.76f, w * 0.68f, h * 0.62f)
                    cubicTo(w * 0.84f, h * 0.53f, w * 0.94f, h * 0.64f, w, h * 0.60f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(farPath, color = colors.scenicHillFar.copy(alpha = 0.72f))

                // Near silhouette ridge + pine silhouettes
                val nearPath = Path().apply {
                    moveTo(0f, h * 0.84f)
                    cubicTo(w * 0.25f, h * 0.74f, w * 0.52f, h * 0.90f, w * 0.78f, h * 0.76f)
                    cubicTo(w * 0.90f, h * 0.70f, w * 0.96f, h * 0.78f, w, h * 0.74f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(nearPath, color = colors.scenicHillNear.copy(alpha = 0.88f))
            }
        }

        // Tighter horizontal margins & larger split-flap cards matching classic industrial flip clocks
        val tileGap = if (compactPreview) 10.dp else 18.dp
        val tileCorner = if (compactPreview) 16.dp else 38.dp
        val metaSp = if (compactPreview) 9.sp else 20.sp
        val secSp = if (compactPreview) 11.sp else 26.sp
        val hingeHeight = if (compactPreview) 2.dp else 5.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (compactPreview) 12.dp else 20.dp,
                    vertical = if (compactPreview) 10.dp else 18.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Two large side-by-side split-flap tiles: [ HH ] [ MM ]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(tileGap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SplitFlapTile(
                    value = hourText,
                    colors = colors,
                    cornerRadius = tileCorner,
                    hingeHeight = hingeHeight,
                    topCenterLabel = if (showMetaInCards) dateSlash else null,
                    bottomLeftLabel = if (!use24Hour) amPmText else null,
                    bottomRightLabel = null,
                    metaFontSize = metaSp,
                    secFontSize = secSp,
                    compactPreview = compactPreview,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                SplitFlapTile(
                    value = minuteText,
                    colors = colors,
                    cornerRadius = tileCorner,
                    hingeHeight = hingeHeight,
                    topCenterLabel = if (showMetaInCards) weekdayText else null,
                    bottomLeftLabel = null,
                    bottomRightLabel = if (showSeconds) secondsText else null,
                    metaFontSize = metaSp,
                    secFontSize = secSp,
                    compactPreview = compactPreview,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            // Clean understated bottom info strip (Date • Weather • Next Event)
            if (!compactPreview) {
                val nextEventTitle = remember(events, now.toLocalDate(), now.hour, now.minute) {
                    val today = now.toLocalDate()
                    val nowMins = now.hour * 60 + now.minute
                    events
                        .filter { it.date == today && !it.isAllDay && (it.endHour * 60 + it.endMinute) > nowMins }
                        .minByOrNull { it.startHour * 60 + it.startMinute }
                        ?.let { ev -> "${formatHourMinute(ev.startHour, ev.startMinute)} ${ev.title}" }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!showMetaInCards) {
                        Text(
                            text = fullDateText,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.footerColor.copy(alpha = 0.85f)
                        )
                    }
                    if (weather != null) {
                        val emoji = WeatherClient.weatherCodeToEmoji(weather.weatherCode, weather.isDay)
                        val tempStr = formatTemp(weather.temperatureC, useFahrenheit)
                        Text(
                            text = "$emoji $tempStr • ${weather.conditionLabel}",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.footerColor.copy(alpha = 0.85f)
                        )
                    }
                    if (!nextEventTitle.isNullOrBlank()) {
                        Text(
                            text = "•  Up next: $nextEventTitle",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.footerColor.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private val IndustrialFlipFontFamily: FontFamily by lazy {
    FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
}

@Composable
private fun SplitFlapTile(
    value: String,
    colors: FlipClockColors,
    cornerRadius: Dp,
    hingeHeight: Dp,
    topCenterLabel: String?,
    bottomLeftLabel: String?,
    bottomRightLabel: String?,
    metaFontSize: TextUnit,
    secFontSize: TextUnit,
    compactPreview: Boolean,
    modifier: Modifier = Modifier
) {
    // Subtle mechanical flap settle pulse ONLY when the 2-digit text actually changes (once per minute!)
    val flipProgress = remember { Animatable(1f) }
    LaunchedEffect(value) {
        flipProgress.snapTo(0.86f)
        flipProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
        )
    }

    val hasTopMeta = !topCenterLabel.isNullOrBlank()
    val hasBottomMeta = !bottomLeftLabel.isNullOrBlank() || !bottomRightLabel.isNullOrBlank()

    Surface(
        modifier = modifier.graphicsLayer {
            scaleY = flipProgress.value
        },
        shape = RoundedCornerShape(cornerRadius),
        color = Color.Transparent,
        border = if (colors.showCardBox && colors.cardBorder != Color.Transparent) {
            BorderStroke(1.5.dp, colors.cardBorder)
        } else null,
        shadowElevation = if (colors.showCardBox) 10.dp else 0.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
        ) {
            // Top & bottom half card shading (classic split-flap depth)
            if (colors.showCardBox) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(colors.cardTop)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(colors.cardBottom)
                    )
                }
            }

            // Size industrial condensed digits directly to the tile bounds so they fill ~82-88% of the card!
            val tileW = maxWidth.value
            val tileH = maxHeight.value
            val verticalBudget = when {
                hasTopMeta && hasBottomMeta -> 0.84f
                hasTopMeta || hasBottomMeta -> 0.88f
                else -> 0.94f
            }
            val computedSp = minOf(tileW * 0.96f, tileH * verticalBudget).sp
            val tallStretchY = if (hasTopMeta) 1.18f else 1.24f

            Text(
                text = value,
                style = TextStyle(
                    fontSize = computedSp,
                    lineHeight = computedSp,
                    fontWeight = FontWeight.Black,
                    fontFamily = IndustrialFlipFontFamily,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-0.03f).em,
                    color = colors.digitColor,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        scaleX = 0.96f
                        scaleY = tallStretchY
                    }
            )

            // Iconic split-flap center horizontal hinge line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(hingeHeight)
                    .align(Alignment.Center)
                    .background(colors.hingeColor)
            )

            // Optional top-center date or weekday (clean industrial header like reference)
            if (!topCenterLabel.isNullOrBlank()) {
                Text(
                    text = topCenterLabel,
                    fontSize = metaFontSize,
                    fontWeight = FontWeight.Bold,
                    fontFamily = IndustrialFlipFontFamily,
                    letterSpacing = 0.04.em,
                    color = colors.metaColor,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (compactPreview) 6.dp else 14.dp)
                )
            }

            // Optional AM / PM badge (bottom-left of hour card when 12h)
            if (!bottomLeftLabel.isNullOrBlank()) {
                Text(
                    text = bottomLeftLabel,
                    fontSize = metaFontSize,
                    fontWeight = FontWeight.Bold,
                    fontFamily = IndustrialFlipFontFamily,
                    color = colors.metaColor,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            horizontal = if (compactPreview) 10.dp else 22.dp,
                            vertical = if (compactPreview) 6.dp else 14.dp
                        )
                )
            }

            // Optional seconds badge (bottom-right of minute card)
            if (!bottomRightLabel.isNullOrBlank()) {
                Text(
                    text = bottomRightLabel,
                    fontSize = secFontSize,
                    fontWeight = FontWeight.Bold,
                    fontFamily = IndustrialFlipFontFamily,
                    color = colors.metaColor,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            horizontal = if (compactPreview) 10.dp else 22.dp,
                            vertical = if (compactPreview) 6.dp else 12.dp
                        )
                )
            }
        }
    }
}

/**
 * Interactive pop-up preview window to browse and test Flip Clock styles in the current app theme.
 */
@Composable
fun FlipClockStylePreviewDialog(
    selectedStyle: FlipClockStyle,
    use24Hour: Boolean,
    showSeconds: Boolean,
    weather: WeatherInfo,
    useFahrenheit: Boolean,
    onSelectStyle: (FlipClockStyle) -> Unit,
    onToggle24Hour: (Boolean) -> Unit,
    onToggleShowSeconds: (Boolean) -> Unit,
    onLaunchNow: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalZkylightPalette.current
    val now = remember { LocalDateTime.now() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 860.dp),
            shape = RoundedCornerShape(24.dp),
            color = ZkylightColors.Surface,
            border = BorderStroke(1.dp, ZkylightColors.Border),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Fullscreen Flip Clock Styles",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ZkylightColors.TextPrimary
                        )
                        Text(
                            text = "${selectedStyle.displayName} — ${selectedStyle.description}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                    if (onLaunchNow != null) {
                        Button(onClick = {
                            onDismiss()
                            onLaunchNow()
                        }) {
                            Text("Preview Fullscreen")
                        }
                    }
                }

                // Live miniature Flip Clock preview synced to active app theme
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ZkylightColors.Border)
                ) {
                    FlipClockSurface(
                        now = now,
                        style = selectedStyle,
                        palette = palette,
                        use24Hour = use24Hour,
                        showSeconds = showSeconds,
                        weather = weather,
                        useFahrenheit = useFahrenheit,
                        compactPreview = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Style selector chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlipClockStyle.entries.forEach { st ->
                        FilterChip(
                            selected = selectedStyle == st,
                            onClick = { onSelectStyle(st) },
                            label = { Text(st.displayName) }
                        )
                    }
                }

                // Quick options row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("24-Hour Clock", style = MaterialTheme.typography.titleMedium, color = ZkylightColors.TextPrimary)
                            ZkylightSwitch(checked = use24Hour, onCheckedChange = onToggle24Hour)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Show Seconds", style = MaterialTheme.typography.titleMedium, color = ZkylightColors.TextPrimary)
                            ZkylightSwitch(checked = showSeconds, onCheckedChange = onToggleShowSeconds)
                        }
                    }

                    Button(onClick = onDismiss) {
                        Text("Done")
                    }
                }
            }
        }
    }
}
