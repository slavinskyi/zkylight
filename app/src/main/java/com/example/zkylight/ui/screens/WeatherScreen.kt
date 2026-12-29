package com.example.zkylight.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zkylight.data.WeatherClient
import com.example.zkylight.model.DailyForecastItem
import com.example.zkylight.model.HourlyForecastItem
import com.example.zkylight.model.WeatherInfo
import com.example.zkylight.ui.components.formatTemp
import com.example.zkylight.ui.components.formatTimestampShort
import com.example.zkylight.ui.theme.ZkylightColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SkyPalette(
    val start: Color,
    val mid: Color,
    val end: Color,
    val glow: Color
)

private fun skyPaletteFor(weatherCode: Int, isDay: Boolean): SkyPalette = when {
    !isDay -> SkyPalette(
        start = Color(0xFF0F172A),
        mid = Color(0xFF1E293B),
        end = Color(0xFF312E81),
        glow = Color(0xFF818CF8)
    )
    weatherCode in listOf(71, 73, 75, 77, 85, 86) -> SkyPalette(
        start = Color(0xFF234E70),
        mid = Color(0xFF3B6E9C),
        end = Color(0xFF6B9AC4),
        glow = Color(0xFFE0F2FE)
    )
    weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99) -> SkyPalette(
        start = Color(0xFF1E293B),
        mid = Color(0xFF334155),
        end = Color(0xFF1E3A5F),
        glow = Color(0xFF38BDF8)
    )
    weatherCode in listOf(3, 45, 48) -> SkyPalette(
        start = Color(0xFF334155),
        mid = Color(0xFF475569),
        end = Color(0xFF64748B),
        glow = Color(0xFFCBD5E1)
    )
    weatherCode in listOf(1, 2) -> SkyPalette(
        start = Color(0xFF1D4ED8),
        mid = Color(0xFF2563EB),
        end = Color(0xFF38BDF8),
        glow = Color(0xFFFDE68A)
    )
    else -> SkyPalette(
        start = Color(0xFF1A56DB),
        mid = Color(0xFF0284C7),
        end = Color(0xFF38BDF8),
        glow = Color(0xFFFDE047)
    )
}

@Composable
fun WeatherScreen(
    weather: WeatherInfo,
    useFahrenheit: Boolean,
    onToggleUnit: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = remember(weather.weatherCode, weather.isDay) {
        skyPaletteFor(weather.weatherCode, weather.isDay)
    }
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Google Pixel / Samsung One UI Inspired Dynamic Sky Hero + Hourly Strip
        WeatherHeroCard(
            weather = weather,
            palette = palette,
            useFahrenheit = useFahrenheit,
            onToggleUnit = onToggleUnit,
            onRefresh = onRefresh
        )

        // 2. Two-Column Landscape Forecast + Atmospheric Details
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Left: 10-Day Forecast with proportional gradient temperature bars
            TenDayForecastCard(
                daily = weather.daily,
                currentTempC = weather.temperatureC,
                useFahrenheit = useFahrenheit,
                modifier = Modifier.weight(1.28f)
            )

            // Right: 2x2 Atmospheric Metric Cards + Sunrise/Sunset Solar Arc
            Column(
                modifier = Modifier.weight(0.92f),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    FeelsLikeHumidityCard(
                        feelsLikeC = weather.feelsLikeC,
                        humidityPercent = weather.humidityPercent,
                        useFahrenheit = useFahrenheit,
                        modifier = Modifier.weight(1f)
                    )
                    WindCard(
                        windSpeedKmh = weather.windSpeedKmh,
                        windDirectionDeg = weather.windDirectionDeg,
                        dailyMaxKmh = weather.daily.firstOrNull()?.windSpeedMaxKmh ?: weather.windSpeedKmh,
                        useFahrenheit = useFahrenheit,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UvIndexCard(
                        uvIndex = weather.uvIndex,
                        modifier = Modifier.weight(1f)
                    )
                    PrecipitationCard(
                        precipChance = weather.precipProbabilityToday,
                        weatherCode = weather.weatherCode,
                        modifier = Modifier.weight(1f)
                    )
                }

                SunriseSunsetCard(
                    sunrise = weather.sunrise,
                    sunset = weather.sunset,
                    isDay = weather.isDay
                )
            }
        }
    }
}

@Composable
private fun WeatherHeroCard(
    weather: WeatherInfo,
    palette: SkyPalette,
    useFahrenheit: Boolean,
    onToggleUnit: (Boolean) -> Unit,
    onRefresh: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 4.dp,
        color = palette.start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(palette.start, palette.mid, palette.end)
                    )
                )
        ) {
            // Ultra-lightweight vector atmospheric glow (0 bitmap RAM!)
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.glow.copy(alpha = 0.28f),
                            palette.glow.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.86f, size.height * 0.18f),
                        radius = size.height * 0.85f
                    ),
                    radius = size.height * 0.85f,
                    center = Offset(size.width * 0.86f, size.height * 0.18f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    // Left: City, Huge Temp, Condition & High/Low
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = weather.cityName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            if (weather.isLive) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "Updated ${formatTimestampShort(weather.updatedAtMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Text(
                                text = formatTemp(weather.temperatureC, useFahrenheit),
                                fontSize = 68.sp,
                                fontWeight = FontWeight.Light,
                                color = Color.White,
                                lineHeight = 72.sp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = weather.conditionLabel,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Feels like ${formatTemp(weather.feelsLikeC, useFahrenheit)}   •   " +
                                        "H: ${formatTemp(weather.highC, useFahrenheit)}   L: ${formatTemp(weather.lowC, useFahrenheit)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }

                    // Right: Weather Visual + °C/°F pill + Refresh
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // °C / °F Pill Toggle
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Row(modifier = Modifier.padding(2.dp)) {
                                    UnitPillOption("°C", selected = !useFahrenheit) { onToggleUnit(false) }
                                    UnitPillOption("°F", selected = useFahrenheit) { onToggleUnit(true) }
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Refresh Weather",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = WeatherClient.weatherCodeToEmoji(weather.weatherCode, weather.isDay),
                            fontSize = 54.sp
                        )
                    }
                }

                // 24-Hour Horizontal Forecast Strip (Google / Samsung style)
                if (weather.hourly.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.13f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(weather.hourly, key = { idx, item -> "${idx}_${item.isoTime}" }) { index, hour ->
                                HourlyForecastChip(
                                    item = hour,
                                    isNow = index == 0,
                                    useFahrenheit = useFahrenheit
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitPillOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) Color.White else Color.Transparent
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color(0xFF0F172A) else Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun HourlyForecastChip(
    item: HourlyForecastItem,
    isNow: Boolean,
    useFahrenheit: Boolean
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isNow) Color.White.copy(alpha = 0.24f) else Color.Transparent,
        border = if (isNow) BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)) else null
    ) {
        Column(
            modifier = Modifier
                .width(68.dp)
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = item.hourLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
                color = Color.White.copy(alpha = if (isNow) 1f else 0.85f),
                maxLines = 1
            )
            Text(
                text = WeatherClient.weatherCodeToEmoji(item.weatherCode, item.isDay),
                fontSize = 22.sp
            )
            Text(
                text = formatTemp(item.temperatureC, useFahrenheit),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Text(
                text = if (item.precipProbability >= 10) "💧${item.precipProbability}%" else " ",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFBAE6FD),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TenDayForecastCard(
    daily: List<DailyForecastItem>,
    currentTempC: Double,
    useFahrenheit: Boolean,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d") }
    val globalMin = remember(daily) { daily.minOfOrNull { it.lowC } ?: -10.0 }
    val globalMax = remember(daily) { daily.maxOfOrNull { it.highC } ?: 10.0 }
    val tempSpan = (globalMax - globalMin).coerceAtLeast(1.0)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = ZkylightColors.Surface,
        border = BorderStroke(1.dp, ZkylightColors.Border),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (daily.isNotEmpty()) "${daily.size}-Day Forecast" else "10-Day Forecast",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ZkylightColors.TextPrimary
                )
                Text(
                    text = "Low  —  High",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZkylightColors.TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            if (daily.isEmpty()) {
                Text(
                    text = "Tap refresh to load the 10-day forecast.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                daily.forEachIndexed { idx, day ->
                    val isToday = day.date == today || idx == 0
                    val dayName = if (isToday) "Today" else day.date.format(dayFmt)
                    val shortDate = day.date.format(dateFmt)
                    val startFrac = ((day.lowC - globalMin) / tempSpan).toFloat().coerceIn(0f, 1f)
                    val endFrac = ((day.highC - globalMin) / tempSpan).toFloat().coerceIn(startFrac, 1f)
                    val currentFrac = if (isToday) {
                        ((currentTempC - globalMin) / tempSpan).toFloat().coerceIn(startFrac, endFrac)
                    } else null

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Day + Date
                        Column(modifier = Modifier.width(66.dp)) {
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                color = if (isToday) ZkylightColors.Primary else ZkylightColors.TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = shortDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = ZkylightColors.TextSecondary,
                                maxLines = 1
                            )
                        }

                        // Condition Emoji + Precip %
                        Row(
                            modifier = Modifier.width(74.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = WeatherClient.weatherCodeToEmoji(day.weatherCode, isDay = true),
                                fontSize = 22.sp
                            )
                            if (day.precipProbabilityMax >= 10) {
                                Text(
                                    text = "${day.precipProbabilityMax}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0284C7),
                                    maxLines = 1
                                )
                            }
                        }

                        // Low temp
                        Text(
                            text = formatTemp(day.lowC, useFahrenheit),
                            style = MaterialTheme.typography.titleMedium,
                            color = ZkylightColors.TextSecondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(46.dp)
                        )

                        // Google / Samsung-style proportional color-graded temperature range bar
                        TemperatureRangeBar(
                            startFraction = startFrac,
                            endFraction = endFrac,
                            currentDotFraction = currentFrac,
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                        )

                        // High temp
                        Text(
                            text = formatTemp(day.highC, useFahrenheit),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ZkylightColors.TextPrimary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(46.dp)
                        )
                    }

                    if (idx < daily.lastIndex) {
                        HorizontalDivider(color = ZkylightColors.Border.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TemperatureRangeBar(
    startFraction: Float,
    endFraction: Float,
    currentDotFraction: Float?,
    modifier: Modifier = Modifier
) {
    val trackColor = ZkylightColors.SurfaceMuted
    Canvas(modifier = modifier) {
        val h = size.height
        val cy = h / 2f
        val barH = h * 0.72f
        val radius = barH / 2f

        // Background track
        drawLine(
            color = trackColor,
            start = Offset(radius, cy),
            end = Offset(size.width - radius, cy),
            strokeWidth = barH,
            cap = StrokeCap.Round
        )

        // Proportional gradient fill spanning full 10-day temperature spectrum
        val startX = (radius + startFraction * (size.width - 2f * radius)).coerceIn(radius, size.width - radius)
        val endX = (radius + endFraction * (size.width - 2f * radius)).coerceIn(startX + 4f, size.width - radius)

        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF38BDF8), // Cold icy blue
                    Color(0xFF2DD4BF), // Cool teal
                    Color(0xFFFBBF24), // Mild amber
                    Color(0xFFF97316)  // Warm coral
                ),
                startX = 0f,
                endX = size.width
            ),
            start = Offset(startX, cy),
            end = Offset(endX, cy),
            strokeWidth = barH,
            cap = StrokeCap.Round
        )

        // Current temperature dot on Today's bar
        if (currentDotFraction != null) {
            val dotX = (radius + currentDotFraction * (size.width - 2f * radius))
                .coerceIn(startX, endX)
            drawCircle(
                color = Color(0xFF0F172A).copy(alpha = 0.28f),
                radius = h * 0.56f,
                center = Offset(dotX, cy)
            )
            drawCircle(
                color = Color.White,
                radius = h * 0.44f,
                center = Offset(dotX, cy)
            )
        }
    }
}

@Composable
private fun MetricTileContainer(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = ZkylightColors.Surface,
        border = BorderStroke(1.dp, ZkylightColors.Border),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = ZkylightColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
        }
    }
}

@Composable
private fun FeelsLikeHumidityCard(
    feelsLikeC: Double,
    humidityPercent: Int,
    useFahrenheit: Boolean,
    modifier: Modifier = Modifier
) {
    MetricTileContainer(
        icon = Icons.Default.Thermostat,
        iconTint = Color(0xFFF59E0B),
        title = "Feels Like & Humidity",
        modifier = modifier
    ) {
        Text(
            text = formatTemp(feelsLikeC, useFahrenheit),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = ZkylightColors.TextPrimary
        )
        Text(
            text = "Humidity $humidityPercent%",
            style = MaterialTheme.typography.bodyMedium,
            color = ZkylightColors.TextSecondary
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ZkylightColors.SurfaceMuted)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((humidityPercent.coerceIn(0, 100)) / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF0EA5E9))
            )
        }
    }
}

@Composable
private fun WindCard(
    windSpeedKmh: Double,
    windDirectionDeg: Int,
    dailyMaxKmh: Double,
    useFahrenheit: Boolean,
    modifier: Modifier = Modifier
) {
    val compass = WeatherClient.windDirectionToCompass(windDirectionDeg)
    val speedLabel = if (useFahrenheit) {
        "${(windSpeedKmh * 0.621371).roundToInt()} mph"
    } else {
        "${windSpeedKmh.roundToInt()} km/h"
    }
    val maxLabel = if (useFahrenheit) {
        "${(dailyMaxKmh * 0.621371).roundToInt()} mph"
    } else {
        "${dailyMaxKmh.roundToInt()} km/h"
    }
    MetricTileContainer(
        icon = Icons.Default.Air,
        iconTint = Color(0xFF06B6D4),
        title = "Wind",
        modifier = modifier
    ) {
        Text(
            text = speedLabel,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = ZkylightColors.TextPrimary
        )
        Text(
            text = "From $compass  •  Max $maxLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = ZkylightColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun UvIndexCard(
    uvIndex: Double,
    modifier: Modifier = Modifier
) {
    val uvVal = uvIndex.coerceAtLeast(0.0)
    val uvLabel = when {
        uvVal < 3.0 -> "Low"
        uvVal < 6.0 -> "Moderate"
        uvVal < 8.0 -> "High"
        uvVal < 11.0 -> "Very High"
        else -> "Extreme"
    }
    val uvColor = when {
        uvVal < 3.0 -> Color(0xFF22C55E)
        uvVal < 6.0 -> Color(0xFFEAB308)
        uvVal < 8.0 -> Color(0xFFF97316)
        else -> Color(0xFFEF4444)
    }
    val uvAdvice = when {
        uvVal < 3.0 -> "No sun protection needed"
        uvVal < 6.0 -> "Wear sunglasses outside"
        uvVal < 8.0 -> "Use SPF 30+ sunscreen"
        else -> "Limit midday sun exposure"
    }
    MetricTileContainer(
        icon = Icons.Default.WbSunny,
        iconTint = uvColor,
        title = "UV Index",
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = uvVal.roundToInt().toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = ZkylightColors.TextPrimary
            )
            Text(
                text = uvLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = uvColor,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Text(
            text = uvAdvice,
            style = MaterialTheme.typography.bodyMedium,
            color = ZkylightColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ZkylightColors.SurfaceMuted)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((uvVal / 11.0).toFloat().coerceIn(0.06f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(uvColor)
            )
        }
    }
}

@Composable
private fun PrecipitationCard(
    precipChance: Int,
    weatherCode: Int,
    modifier: Modifier = Modifier
) {
    val precipType = when (weatherCode) {
        71, 73, 75, 77, 85, 86 -> "Snow chance today"
        51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99 -> "Rain chance today"
        else -> "Precipitation today"
    }
    MetricTileContainer(
        icon = Icons.Default.WaterDrop,
        iconTint = Color(0xFF3B82F6),
        title = "Precipitation",
        modifier = modifier
    ) {
        Text(
            text = "${precipChance.coerceIn(0, 100)}%",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = ZkylightColors.TextPrimary
        )
        Text(
            text = precipType,
            style = MaterialTheme.typography.bodyMedium,
            color = ZkylightColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ZkylightColors.SurfaceMuted)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((precipChance.coerceIn(0, 100)) / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF3B82F6))
            )
        }
    }
}

@Composable
private fun SunriseSunsetCard(
    sunrise: String,
    sunset: String,
    isDay: Boolean
) {
    val progress = remember(sunrise, sunset) {
        val sr = runCatching { LocalTime.parse(sunrise) }.getOrDefault(LocalTime.of(8, 0))
        val ss = runCatching { LocalTime.parse(sunset) }.getOrDefault(LocalTime.of(17, 0))
        val now = LocalTime.now()
        val srMin = sr.hour * 60 + sr.minute
        val ssMin = ss.hour * 60 + ss.minute
        val nowMin = now.hour * 60 + now.minute
        val span = (ssMin - srMin).coerceAtLeast(1)
        ((nowMin - srMin).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    val srDisplay = remember(sunrise) {
        runCatching { LocalTime.parse(sunrise).format(DateTimeFormatter.ofPattern("h:mm a")) }.getOrDefault(sunrise)
    }
    val ssDisplay = remember(sunset) {
        runCatching { LocalTime.parse(sunset).format(DateTimeFormatter.ofPattern("h:mm a")) }.getOrDefault(sunset)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ZkylightColors.Surface,
        border = BorderStroke(1.dp, ZkylightColors.Border),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sunrise & Sunset",
                        style = MaterialTheme.typography.labelLarge,
                        color = ZkylightColors.TextSecondary
                    )
                }
                Text(
                    text = if (isDay) "Daylight" else "Night",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZkylightColors.Primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Lightweight vector solar horizon arc
            val borderColor = ZkylightColors.Border
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                val padX = 24f
                val horizonY = size.height - 10f
                val arcW = size.width - padX * 2f
                val arcH = size.height - 18f

                // Horizon baseline
                drawLine(
                    color = borderColor,
                    start = Offset(padX, horizonY),
                    end = Offset(size.width - padX, horizonY),
                    strokeWidth = 2f
                )

                // Full solar arc track
                val fullPath = Path()
                val steps = 36
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = padX + t * arcW
                    val y = horizonY - sin(t * PI).toFloat() * arcH
                    if (i == 0) fullPath.moveTo(x, y) else fullPath.lineTo(x, y)
                }
                drawPath(
                    path = fullPath,
                    color = Color(0xFFF59E0B).copy(alpha = 0.25f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )

                // Elapsed daylight arc + sun dot
                if (isDay && progress > 0f) {
                    val elapsedPath = Path()
                    val activeSteps = (steps * progress).roundToInt().coerceAtLeast(1)
                    for (i in 0..activeSteps) {
                        val t = (i.toFloat() / steps).coerceAtMost(progress)
                        val x = padX + t * arcW
                        val y = horizonY - sin(t * PI).toFloat() * arcH
                        if (i == 0) elapsedPath.moveTo(x, y) else elapsedPath.lineTo(x, y)
                    }
                    drawPath(
                        path = elapsedPath,
                        color = Color(0xFFF59E0B),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                    val sunX = padX + progress * arcW
                    val sunY = horizonY - sin(progress * PI).toFloat() * arcH
                    drawCircle(
                        color = Color(0xFFF59E0B).copy(alpha = 0.25f),
                        radius = 13f,
                        center = Offset(sunX, sunY)
                    )
                    drawCircle(
                        color = Color(0xFFFBBF24),
                        radius = 7f,
                        center = Offset(sunX, sunY)
                    )
                } else {
                    // Subtle moon marker at sunset edge
                    val mx = padX + (if (progress >= 0.99f) arcW else 0f)
                    drawCircle(
                        color = Color(0xFF94A3B8),
                        radius = 5f,
                        center = Offset(mx, horizonY)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Sunrise", style = MaterialTheme.typography.labelSmall, color = ZkylightColors.TextSecondary)
                    Text(srDisplay, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ZkylightColors.TextPrimary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Sunset", style = MaterialTheme.typography.labelSmall, color = ZkylightColors.TextSecondary)
                    Text(ssDisplay, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ZkylightColors.TextPrimary)
                }
            }
        }
    }
}
