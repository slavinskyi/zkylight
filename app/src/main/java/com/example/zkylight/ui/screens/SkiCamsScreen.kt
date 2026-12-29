package com.example.zkylight.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.zkylight.data.SkiResortsService
import com.example.zkylight.data.WeatherClient
import com.example.zkylight.model.SkiResortStatus
import com.example.zkylight.ui.components.formatTemp
import com.example.zkylight.ui.components.formatTimestampShort
import com.example.zkylight.ui.theme.ZkylightColors
import kotlinx.coroutines.delay
import java.util.Locale

private fun formatSnowCm(cm: Double): String {
    if (cm <= 0.05) return "0 cm"
    return if (cm < 10.0 && cm % 1.0 >= 0.1) {
        String.format(Locale.US, "%.1f cm", cm)
    } else {
        "${kotlin.math.round(cm).toInt()} cm"
    }
}

@Composable
fun SkiCamsScreen(
    resorts: List<SkiResortStatus>,
    isActive: Boolean,
    isSyncing: Boolean,
    refreshNonce: Long,
    refreshMinutes: Int,
    useFahrenheit: Boolean,
    onSelectRefreshMinutes: (Int) -> Unit,
    onRefreshNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val effectiveResorts = remember(resorts) {
        resorts.ifEmpty { SkiResortsService.DEFAULT_RESORTS }
    }

    // Auto-refresh ONLY while this tab is actively visible (zero background CPU/network/RAM overhead!)
    LaunchedEffect(isActive, refreshMinutes) {
        if (!isActive) return@LaunchedEffect
        if (refreshNonce == 0L) {
            onRefreshNow()
        }
        while (true) {
            delay(refreshMinutes.coerceIn(5, 10) * 60_000L)
            onRefreshNow()
        }
    }

    var fullscreenResortIndex by remember { mutableStateOf<Int?>(null) }

    val lastUpdatedMs = remember(effectiveResorts) {
        effectiveResorts.maxOfOrNull { it.updatedAtMillis } ?: 0L
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row + Auto-Refresh Interval (5m / 10m) + Refresh Button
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
                    Icon(
                        imageVector = Icons.Default.AcUnit,
                        contentDescription = null,
                        tint = ZkylightColors.Primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Rockies Ski Cams & Snow",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ZkylightColors.TextPrimary
                    )
                }
                Text(
                    text = if (lastUpdatedMs > 0L) {
                        "Tap any resort for fullscreen & extra camera angles • Updated ${formatTimestampShort(lastUpdatedMs)}"
                    } else {
                        "9 Alberta & BC resorts • Auto-refreshes every ${refreshMinutes}m only while open"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Refresh:",
                    style = MaterialTheme.typography.labelLarge,
                    color = ZkylightColors.TextSecondary
                )
                listOf(5, 10).forEach { mins ->
                    FilterChip(
                        selected = refreshMinutes == mins,
                        onClick = { onSelectRefreshMinutes(mins) },
                        label = { Text("${mins}m") }
                    )
                }
                OutlinedButton(
                    onClick = onRefreshNow,
                    enabled = !isSyncing
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSyncing) "Updating..." else "Refresh")
                }
            }
        }

        // 3-Column Landscape Grid of all 9 Ski Resorts
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            itemsIndexed(
                items = effectiveResorts,
                key = { _, r -> r.id },
                contentType = { _, _ -> "ski_resort_card" }
            ) { index, resort ->
                SkiResortCamCard(
                    resort = resort,
                    refreshNonce = refreshNonce,
                    useFahrenheit = useFahrenheit,
                    context = context,
                    onClick = { fullscreenResortIndex = index }
                )
            }
        }
    }

    // Fullscreen Camera Viewer Dialog (supports switching camera angles, cycling resorts, and live embeds on demand)
    val selectedIdx = fullscreenResortIndex
    if (selectedIdx != null && selectedIdx in effectiveResorts.indices) {
        FullscreenSkiCamDialog(
            resorts = effectiveResorts,
            initialIndex = selectedIdx,
            refreshNonce = refreshNonce,
            useFahrenheit = useFahrenheit,
            onRefreshNow = onRefreshNow,
            onDismiss = { fullscreenResortIndex = null }
        )
    }
}

@Composable
private fun SkiResortCamCard(
    resort: SkiResortStatus,
    refreshNonce: Long,
    useFahrenheit: Boolean,
    context: android.content.Context,
    onClick: () -> Unit
) {
    val primaryCam = resort.cams.firstOrNull()
    val imageUrl = remember(primaryCam?.imageUrl, refreshNonce) {
        primaryCam?.imageUrl?.let { SkiResortsService.cacheBustedUrl(it, refreshNonce) }
    }
    val hasFreshSnow = resort.snow24hCm >= 1.0 || resort.snowTodayCm >= 1.0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ZkylightColors.Surface,
        border = BorderStroke(
            width = if (hasFreshSnow) 1.5.dp else 1.dp,
            color = if (hasFreshSnow) Color(0xFF38BDF8).copy(alpha = 0.65f) else ZkylightColors.Border
        ),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 16:9 Live Webcam Snapshot Frame (memory-bounded 640x360 RGB_565!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF0F172A))
            ) {
                if (!imageUrl.isNullOrBlank()) {
                    val req = remember(imageUrl) {
                        ImageRequest.Builder(context)
                            .data(imageUrl)
                            .size(640, 360)
                            .bitmapConfig(Bitmap.Config.RGB_565)
                            .allowHardware(false)
                            .addHeader("User-Agent", "Mozilla/5.0")
                            .crossfade(180)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = "${resort.name} webcam",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Clean lightweight fallback for live-stream-only cams (e.g. Pass Powderkeg Nest Snowcam)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF1E3A5F), Color(0xFF0F172A))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LiveTv,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = primaryCam?.label ?: "Live Snowcam",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Tap to open live feed fullscreen",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }

                // Top & bottom soft dark scrim for legible badges
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.55f)
                                )
                            )
                        )
                )

                // Top-left: Resort name & active cam angle
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = resort.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = primaryCam?.label ?: resort.region,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                }

                // Top-right: Live Mountain Temperature
                if (resort.temperatureC != null) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.58f)
                    ) {
                        Text(
                            text = "${WeatherClient.weatherCodeToEmoji(resort.weatherCode)} ${formatTemp(resort.temperatureC, useFahrenheit)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                // Bottom-right: Cam count + Fullscreen cue
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (resort.cams.size > 1) {
                            Text(
                                text = "${resort.cams.size} cams",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Fullscreen",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Bottom Snowfall Telemetry Strip: Last 24h • Today • Snow Depth
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SnowMetricBadge(
                    label = "24h",
                    value = formatSnowCm(resort.snow24hCm),
                    highlight = resort.snow24hCm >= 1.0
                )
                SnowMetricBadge(
                    label = "Today",
                    value = formatSnowCm(resort.snowTodayCm),
                    highlight = resort.snowTodayCm >= 1.0
                )
                SnowMetricBadge(
                    label = "Depth",
                    value = if (resort.snowDepthCm > 0) "${resort.snowDepthCm} cm" else "—",
                    highlight = false
                )
            }
        }
    }
}

@Composable
private fun SnowMetricBadge(
    label: String,
    value: String,
    highlight: Boolean
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlight) Color(0xFF0EA5E9).copy(alpha = 0.16f) else ZkylightColors.SurfaceMuted
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) Color(0xFF0284C7) else ZkylightColors.TextSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (highlight) Color(0xFF0284C7) else ZkylightColors.TextPrimary
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun FullscreenSkiCamDialog(
    resorts: List<SkiResortStatus>,
    initialIndex: Int,
    refreshNonce: Long,
    useFahrenheit: Boolean,
    onRefreshNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var resortIndex by remember(initialIndex) { mutableIntStateOf(initialIndex) }
    val resort = resorts[resortIndex.coerceIn(0, resorts.lastIndex)]
    var camIndex by remember(resort.id) { mutableIntStateOf(0) }
    val activeCam = resort.cams.getOrNull(camIndex) ?: resort.cams.firstOrNull()
    var showLiveEmbed by remember(resort.id, camIndex) {
        mutableStateOf(activeCam?.imageUrl.isNullOrBlank() && !activeCam?.liveWebUrl.isNullOrBlank())
    }

    val fullImageUrl = remember(activeCam?.imageUrl, refreshNonce) {
        activeCam?.imageUrl?.let { SkiResortsService.cacheBustedUrl(it, refreshNonce) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (showLiveEmbed && !activeCam?.liveWebUrl.isNullOrBlank()) {
                // Scoped on-demand WebView ONLY when user explicitly opens a live Nest/YouTube stream; destroyed on close!
                var webViewInstance by remember { mutableStateOf<WebView?>(null) }
                DisposableEffect(activeCam.liveWebUrl) {
                    onDispose {
                        runCatching {
                            webViewInstance?.onPause()
                            webViewInstance?.destroy()
                            webViewInstance = null
                        }
                    }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            webChromeClient = WebChromeClient()
                            webViewClient = WebViewClient()
                            loadUrl(activeCam.liveWebUrl)
                            webViewInstance = this
                        }
                    },
                    update = { view ->
                        if (view.url != activeCam.liveWebUrl) {
                            view.loadUrl(activeCam.liveWebUrl)
                        }
                    }
                )
            } else if (!fullImageUrl.isNullOrBlank()) {
                val req = remember(fullImageUrl) {
                    ImageRequest.Builder(context)
                        .data(fullImageUrl)
                        .size(1280, 720)
                        .bitmapConfig(Bitmap.Config.RGB_565)
                        .allowHardware(false)
                        .addHeader("User-Agent", "Mozilla/5.0")
                        .crossfade(200)
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = "${resort.name} fullscreen cam",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top Floating Control Bar (Resort Name, Camera Angle Chips, Live Stream Toggle, Refresh, Close)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${resort.name}  •  ${resort.region}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    if (resort.cams.size > 1) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            resort.cams.forEachIndexed { idx, cam ->
                                val selected = idx == camIndex
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { camIndex = idx },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) ZkylightColors.Primary else Color.White.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = cam.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Allow toggling between lightweight Snapshot and Live Stream if the cam has both (e.g. Sunshine)
                    if (!activeCam?.imageUrl.isNullOrBlank() && !activeCam.liveWebUrl.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showLiveEmbed = !showLiveEmbed },
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (showLiveEmbed) Icons.Default.PhotoCamera else Icons.Default.LiveTv,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (showLiveEmbed) "Snapshot" else "Live Stream",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.18f)) {
                        IconButton(onClick = onRefreshNow) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                        }
                    }
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.18f)) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }
            }

            // Left / Right Resort Navigation Arrows
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                IconButton(
                    onClick = {
                        resortIndex = if (resortIndex <= 0) resorts.lastIndex else resortIndex - 1
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Resort",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                IconButton(
                    onClick = {
                        resortIndex = (resortIndex + 1) % resorts.size
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Resort",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            // Bottom Frosted Snow Report Bar
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.68f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (resort.temperatureC != null) {
                        val hiLo = if (resort.highC != null && resort.lowC != null) {
                            " (H:${formatTemp(resort.highC, useFahrenheit)} / L:${formatTemp(resort.lowC, useFahrenheit)})"
                        } else ""
                        Text(
                            text = "${WeatherClient.weatherCodeToEmoji(resort.weatherCode)} ${formatTemp(resort.temperatureC, useFahrenheit)}$hiLo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "❄️ Last 24h: ${formatSnowCm(resort.snow24hCm)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (resort.snow24hCm >= 1.0) Color(0xFF7DD3FC) else Color.White
                    )
                    Text(
                        text = "Today: ${formatSnowCm(resort.snowTodayCm)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    if (resort.snowDepthCm > 0) {
                        Text(
                            text = "Depth: ${resort.snowDepthCm} cm",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}
