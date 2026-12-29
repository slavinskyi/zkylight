package com.example.zkylight.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.zkylight.model.MediaSource
import com.example.zkylight.model.MediaUpdateItem
import com.example.zkylight.model.ServiceHealthStatus
import com.example.zkylight.ui.components.ParentPinDialog
import com.example.zkylight.ui.theme.LocalZkylightPalette
import com.example.zkylight.ui.theme.ZkylightColors
import com.example.zkylight.ui.theme.ZkylightPalette

private enum class ServicesViewTab { DASHBOARD, WHATS_NEW }

private fun Color.toCssHex(): String {
    val rgb = toArgb() and 0x00FFFFFF
    return String.format("#%06X", rgb)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ServicesScreen(
    dashboardUrl: String,
    parentPin: String,
    isParentUnlocked: Boolean,
    onParentUnlocked: () -> Unit,
    onParentLocked: () -> Unit,
    serviceStatuses: List<ServiceHealthStatus>,
    isCheckingServices: Boolean,
    embyLatest: List<MediaUpdateItem>,
    bookOrbitLatest: List<MediaUpdateItem>,
    bookOrbitApiKey: String,
    isSyncingMedia: Boolean,
    mediaSyncStatusText: String,
    openWhatsNewNonce: Int = 0,
    cachedWebView: WebView?,
    onCacheWebView: (WebView) -> Unit,
    onRefreshServices: () -> Unit,
    onRefreshMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalZkylightPalette.current
    val cleanUrl = remember(dashboardUrl) {
        dashboardUrl.trim()
    }
    var activeTab by remember { mutableStateOf(ServicesViewTab.DASHBOARD) }
    LaunchedEffect(openWhatsNewNonce) {
        if (openWhatsNewNonce > 0) {
            activeTab = ServicesViewTab.WHATS_NEW
        }
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var webError by remember { mutableStateOf<String?>(null) }
    var currentPageUrl by remember(cleanUrl) { mutableStateOf(cleanUrl) }

    var showPinDialog by remember { mutableStateOf(false) }

    // Injects lightweight JS/CSS to sync the embedded dashboard's background, cards, and typography to the active Zkylight light/dark theme
    fun injectDashboardThemeAndTrim(view: WebView?, activePalette: ZkylightPalette) {
        if (view == null) return
        view.setBackgroundColor(activePalette.canvas.toArgb())
        val bgHex = activePalette.canvas.toCssHex()
        val elevHex = activePalette.surfaceMuted.toCssHex()
        val cardHex = activePalette.surface.toCssHex()
        val borderHex = activePalette.border.toCssHex()
        val textHex = activePalette.textPrimary.toCssHex()
        val mutedHex = activePalette.textSecondary.toCssHex()
        val accentHex = activePalette.primary.toCssHex()
        val greenHex = if (activePalette.isDark) "#34D399" else "#059669"
        val amberHex = if (activePalette.isDark) "#FBBF24" else "#D97706"
        val redHex = if (activePalette.isDark) "#F87171" else "#DC2626"
        val cardShadow = if (activePalette.isDark) "0 8px 22px rgba(0, 0, 0, 0.25)" else "0 4px 14px rgba(15, 23, 42, 0.06)"
        val btnHoverBg = if (activePalette.isDark) "#273549" else elevHex
        val css = """
            :root {
              --bg: $bgHex !important;
              --bg-elev: $elevHex !important;
              --card: $cardHex !important;
              --card-border: $borderHex !important;
              --text: $textHex !important;
              --muted: $mutedHex !important;
              --accent: $accentHex !important;
              --green: $greenHex !important;
              --amber: $amberHex !important;
              --red: $redHex !important;
            }
            html, body {
              background: $bgHex !important;
              background-image: none !important;
              color: $textHex !important;
              padding-top: 4px !important;
              margin-top: 0 !important;
            }
            .wrap { padding-top: 10px !important; padding-bottom: 24px !important; }
            .card, details.panel, .panel {
              background: $cardHex !important;
              border-color: $borderHex !important;
              box-shadow: $cardShadow !important;
              color: $textHex !important;
            }
            .service-name, .service-name a, .pill strong, td, th, summary {
              color: $textHex !important;
            }
            .sub, .pill, .path-key { color: $mutedHex !important; }
            .pill, .metric, .btn, code, pre.raw-cfg {
              background: $elevHex !important;
              border-color: $borderHex !important;
              color: $textHex !important;
            }
            .btn:hover:not(:disabled) { background: $btnHoverBg !important; border-color: $accentHex !important; }
            .btn-start { color: $greenHex !important; border-color: $greenHex !important; }
            .btn-stop { color: $redHex !important; border-color: $redHex !important; }
            .btn-accent { color: $accentHex !important; border-color: $accentHex !important; }
            #immich-progress-widget, .progress-widget, [id*="immich-progress"], [class*="progress-widget"] {
              display: none !important;
            }
        """.trimIndent().replace("\\", "\\\\").replace("`", "\\`").replace("$", "\\$")

        val js = """
            (function() {
              function applyThemeAndTrim() {
                var styleEl = document.getElementById('zkylight-theme-css');
                if (!styleEl) {
                  styleEl = document.createElement('style');
                  styleEl.id = 'zkylight-theme-css';
                  (document.head || document.documentElement).appendChild(styleEl);
                }
                styleEl.textContent = `$css`;

                var headers = document.querySelectorAll('header, .header, .top-bar, .navbar');
                for (var h = 0; h < headers.length; h++) {
                  if (headers[h].offsetHeight > 0 && headers[h].offsetHeight < 220) {
                    headers[h].style.display = 'none';
                  }
                }
                var nodes = document.querySelectorAll('div, section, article, nav, h1, h2, h3, p, span');
                for (var i = 0; i < nodes.length; i++) {
                  var el = nodes[i];
                  var txt = (el.innerText || '').toLowerCase();
                  if (txt.length > 0 && txt.length < 240 &&
                      (txt.indexOf('updated every') !== -1 ||
                       txt.indexOf('home server dashboard') !== -1 ||
                       (txt.indexOf('y4') !== -1 && txt.indexOf('dashboard') !== -1))) {
                    if (el.offsetHeight > 0 && el.offsetHeight < 180) {
                      el.style.display = 'none';
                    }
                  }
                  if (el.id === 'pw-import-label' || el.id === 'pw-jobs-grid') {
                    var parentCard = el.closest('section, article, .card, .progress-widget, div');
                    if (parentCard && parentCard.id !== 'services-grid') {
                      parentCard.style.display = 'none';
                    }
                  }
                }
              }
              applyThemeAndTrim();
              setTimeout(applyThemeAndTrim, 350);
              setTimeout(applyThemeAndTrim, 1100);
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    LaunchedEffect(Unit) {
        onRefreshServices()
    }

    // Re-apply theme CSS immediately whenever user switches Light/Dark theme in Settings
    LaunchedEffect(palette, webViewRef) {
        webViewRef?.let { injectDashboardThemeAndTrim(it, palette) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact Top Controls + View Switcher + PIN Lock
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Services",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ZkylightColors.TextPrimary
                )
                SingleChoiceSegmentedButtonRow {
                    SegmentedButton(
                        selected = activeTab == ServicesViewTab.DASHBOARD,
                        onClick = { activeTab = ServicesViewTab.DASHBOARD },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text("Server Modules")
                    }
                    SegmentedButton(
                        selected = activeTab == ServicesViewTab.WHATS_NEW,
                        onClick = { activeTab = ServicesViewTab.WHATS_NEW },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        val totalNew = embyLatest.size + bookOrbitLatest.size
                        Text(if (totalNew > 0) "What's New ($totalNew)" else "What's New")
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeTab == ServicesViewTab.DASHBOARD) {
                    if (isParentUnlocked) {
                        Button(
                            onClick = onParentLocked,
                            colors = ButtonDefaults.buttonColors(containerColor = ZkylightColors.Primary)
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock Controls")
                        }
                    } else {
                        OutlinedButton(onClick = { showPinDialog = true }) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unlock Start/Stop (PIN)")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ZkylightColors.Surface,
                        border = BorderStroke(1.dp, ZkylightColors.Border)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                enabled = isParentUnlocked,
                                onClick = { webViewRef?.goBack() }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            IconButton(
                                enabled = isParentUnlocked,
                                onClick = { webViewRef?.goForward() }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                            }
                            IconButton(onClick = {
                                webError = null
                                webViewRef?.loadUrl(cleanUrl)
                            }) {
                                Icon(Icons.Default.Home, contentDescription = "Dashboard Home")
                            }
                            IconButton(onClick = {
                                webError = null
                                webViewRef?.reload()
                                onRefreshServices()
                            }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reload")
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onRefreshMedia,
                        enabled = !isSyncingMedia
                    ) {
                        if (isSyncingMedia) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSyncingMedia) "Updating..." else "Refresh Emby & BookOrbit")
                    }
                }

                OutlinedButton(
                    onClick = onRefreshServices,
                    enabled = !isCheckingServices
                ) {
                    if (isCheckingServices) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Check")
                }
            }
        }

        // Live Service Availability Cards (Dashboard, Keep Bridge, Immich)
        if (serviceStatuses.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                serviceStatuses.forEach { svc ->
                    val statusColor = when (svc.isOnline) {
                        true -> Color(0xFF10B981)
                        false -> Color(0xFFEF4444)
                        null -> ZkylightColors.AccentGold
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = ZkylightColors.Surface,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                        shadowElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Column {
                                    Text(
                                        text = svc.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ZkylightColors.TextPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = svc.detail,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ZkylightColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = when (svc.isOnline) {
                                        true -> "ONLINE"
                                        false -> "OFFLINE"
                                        null -> "..."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                                if (svc.latencyMs != null) {
                                    Text(
                                        text = "${svc.latencyMs} ms",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ZkylightColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == ServicesViewTab.WHATS_NEW) {
            WhatsNewMediaPane(
                embyLatest = embyLatest,
                bookOrbitLatest = bookOrbitLatest,
                bookOrbitApiKey = bookOrbitApiKey,
                syncStatusText = mediaSyncStatusText,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else if (cleanUrl.isBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(18.dp),
                color = ZkylightColors.Surface,
                border = BorderStroke(1.dp, ZkylightColors.Border),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = ZkylightColors.Primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Home Server Dashboard URL Configured",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZkylightColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Configure your local dashboard URL (e.g. Homepage, Dashy, or custom status page) in Settings → System.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                }
            }
        } else {
            // Embedded Home Server Dashboard WebView (theme-synced to app theme + PIN touch-lock shield when locked)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Canvas,
            border = BorderStroke(
                width = if (isParentUnlocked) 2.dp else 1.dp,
                color = if (isParentUnlocked) ZkylightColors.Primary else ZkylightColors.Border
            ),
            shadowElevation = 2.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        val existing = cachedWebView
                        val view = if (existing != null) {
                            (existing.parent as? ViewGroup)?.removeView(existing)
                            isLoading = false
                            injectDashboardThemeAndTrim(existing, palette)
                            existing
                        } else {
                            WebView(context).apply {
                                setBackgroundColor(palette.canvas.toArgb())
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                loadUrl(cleanUrl)
                                onCacheWebView(this)
                            }
                        }
                        view.webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(v: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                isLoading = newProgress < 100
                            }
                        }
                        view.webViewClient = object : WebViewClient() {
                            override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                webError = null
                                if (!url.isNullOrBlank()) currentPageUrl = url
                            }

                            override fun onPageFinished(v: WebView?, url: String?) {
                                isLoading = false
                                if (!url.isNullOrBlank()) currentPageUrl = url
                                injectDashboardThemeAndTrim(v, palette)
                            }

                            override fun onReceivedError(
                                v: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    webError = "Could not load $cleanUrl (${error?.description ?: "Network error"})"
                                }
                            }
                        }
                        webViewRef = view
                        view
                    },
                    update = { view ->
                        webViewRef = view
                        injectDashboardThemeAndTrim(view, palette)
                    }
                )

                // Transparent view-only shield when locked: keeps dashboard 100% visible
                // while gating any Start / Stop / Restart tap behind Parent PIN
                if (!isParentUnlocked && webError == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                showPinDialog = true
                            }
                    ) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(14.dp),
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "View-only • Tap & enter PIN to start/stop services",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                if (isLoading && loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.TopCenter)
                    )
                }

                webError?.let { err ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = ZkylightColors.Surface,
                        border = BorderStroke(1.dp, ZkylightColors.Border),
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Server Dashboard Unavailable",
                                style = MaterialTheme.typography.titleLarge,
                                color = ZkylightColors.TextPrimary
                            )
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.TextSecondary
                            )
                            OutlinedButton(onClick = {
                                webError = null
                                webViewRef?.loadUrl(cleanUrl)
                                onRefreshServices()
                            }) {
                                Text("Retry $cleanUrl")
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showPinDialog) {
        ParentPinDialog(
            expectedPin = parentPin,
            title = "Unlock Service Controls",
            subtitle = "Enter the 4-digit parent PIN to start or stop services (stays unlocked for 3 min)",
            onDismiss = { showPinDialog = false },
            onSuccess = {
                onParentUnlocked()
                showPinDialog = false
            }
        )
    }
}

@Composable
private fun WhatsNewMediaPane(
    embyLatest: List<MediaUpdateItem>,
    bookOrbitLatest: List<MediaUpdateItem>,
    bookOrbitApiKey: String,
    syncStatusText: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (syncStatusText.isNotBlank()) {
            Text(
                text = "Auto-updated every 3 hours • $syncStatusText",
                style = MaterialTheme.typography.bodyMedium,
                color = ZkylightColors.TextSecondary
            )
        }

        // Emby Newly Added Movies & Series
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            border = BorderStroke(1.dp, ZkylightColors.Border),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = ZkylightColors.Primary)
                    Text(
                        text = "New on Emby (${embyLatest.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZkylightColors.TextPrimary
                    )
                }

                if (embyLatest.isEmpty()) {
                    Text(
                        text = "No recently added Emby movies/shows loaded yet. Tap 'Refresh Emby & BookOrbit' above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(
                            items = embyLatest,
                            key = { it.id },
                            contentType = { "emby_poster" }
                        ) { item ->
                            MediaPosterCard(
                                item = item,
                                context = context,
                                bookOrbitApiKey = bookOrbitApiKey
                            )
                        }
                    }
                }
            }
        }

        // BookOrbit Newly Added Books
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            border = BorderStroke(1.dp, ZkylightColors.Border),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = ZkylightColors.Primary)
                    Text(
                        text = "New on BookOrbit (${bookOrbitLatest.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZkylightColors.TextPrimary
                    )
                }

                if (bookOrbitLatest.isEmpty()) {
                    Text(
                        text = "No recently added BookOrbit books loaded yet. Tap 'Refresh Emby & BookOrbit' above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(
                            items = bookOrbitLatest,
                            key = { it.id },
                            contentType = { "book_cover" }
                        ) { item ->
                            MediaPosterCard(
                                item = item,
                                context = context,
                                bookOrbitApiKey = bookOrbitApiKey
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaPosterCard(
    item: MediaUpdateItem,
    context: android.content.Context,
    bookOrbitApiKey: String
) {
    Surface(
        modifier = Modifier.width(148.dp),
        shape = RoundedCornerShape(14.dp),
        color = ZkylightColors.SurfaceMuted,
        border = BorderStroke(1.dp, ZkylightColors.Border)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(195.dp)
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                if (!item.posterUrl.isNullOrBlank()) {
                    val req = remember(item.posterUrl, bookOrbitApiKey) {
                        ImageRequest.Builder(context)
                            .data(item.posterUrl)
                            .size(300, 420)
                            .apply {
                                if (item.source == MediaSource.BOOKORBIT && bookOrbitApiKey.isNotBlank()) {
                                    addHeader("Authorization", "Bearer $bookOrbitApiKey")
                                    addHeader("X-Api-Key", bookOrbitApiKey)
                                }
                            }
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (item.source == MediaSource.EMBY) Icons.Default.Movie else Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(40.dp)
                    )
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.68f)
                ) {
                    Text(
                        text = item.badge,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = ZkylightColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = ZkylightColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
