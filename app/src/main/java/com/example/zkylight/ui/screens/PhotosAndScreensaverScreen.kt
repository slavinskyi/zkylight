package com.example.zkylight.ui.screens

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.graphics.Bitmap
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.imageLoader
import coil.request.ImageRequest
import com.example.zkylight.data.WeatherClient
import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.CalendarEvent
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.FlipClockStyle
import com.example.zkylight.model.ImmichPersonInfo
import com.example.zkylight.model.PhotoAlbum
import com.example.zkylight.model.PhotoMemory
import com.example.zkylight.model.PhotoSourceType
import com.example.zkylight.model.ScreensaverMode
import com.example.zkylight.model.SlideshowFitMode
import com.example.zkylight.model.SlideshowWidgetStyle
import com.example.zkylight.model.WeatherInfo
import com.example.zkylight.ui.components.FlipClockStylePreviewDialog
import com.example.zkylight.ui.components.LocalImmichApiKey
import com.example.zkylight.ui.components.PhotoMemoryArtwork
import com.example.zkylight.ui.components.ZkylightSwitch
import com.example.zkylight.ui.components.formatHourMinute
import com.example.zkylight.ui.components.formatTemp
import com.example.zkylight.ui.components.rememberCurrentDateTime
import com.example.zkylight.ui.theme.ZkylightColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.random.Random

@Composable
fun PhotosScreen(
    albums: List<PhotoAlbum>,
    people: List<ImmichPersonInfo>,
    photos: List<PhotoMemory>,
    weather: WeatherInfo,
    settings: AppSettings,
    isSectionLocked: Boolean = false,
    isSyncingImmich: Boolean = false,
    immichSyncStatusText: String = "",
    onSyncImmich: () -> Unit = {},
    onSelectAlbum: (String) -> Unit,
    onToggleIncludeSelectedAlbum: (Boolean) -> Unit,
    onToggleIncludeOnThisDay: (Boolean) -> Unit,
    onToggleIncludeVideos: (Boolean) -> Unit,
    onToggleMuteVideos: (Boolean) -> Unit,
    onToggleRandomLibrary: (Boolean) -> Unit,
    onToggleOnlyIdentifiedFaces: (Boolean) -> Unit,
    onTogglePersonSelected: (String) -> Unit,
    onClearSelectedPeople: () -> Unit,
    onSelectRandomCount: (Int) -> Unit,
    onSelectFitMode: (SlideshowFitMode) -> Unit,
    onSelectWidgetStyle: (SlideshowWidgetStyle) -> Unit,
    onSelectScreensaverMode: (ScreensaverMode) -> Unit = {},
    onSelectFlipClockStyle: (FlipClockStyle) -> Unit = {},
    onToggleFlipClock24Hour: (Boolean) -> Unit = {},
    onToggleFlipClockSeconds: (Boolean) -> Unit = {},
    onStartSlideshow: (startPhotoId: String?) -> Unit,
    onStartFlipClock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Hoist CompositionLocals once outside lazy layouts for smooth scrolling
    val context = LocalContext.current
    val immichApiKey = LocalImmichApiKey.current

    val onThisDayPhotos = remember(photos) {
        photos.filter { it.yearsAgo != null }.sortedBy { it.yearsAgo }
    }
    val selectedAlbumIdSet = remember(settings.selectedAlbumIds, settings.selectedAlbumId) {
        settings.selectedAlbumIds.ifEmpty {
            listOf(settings.selectedAlbumId).filter { it.isNotBlank() }
        }.toSet()
    }
    val mainPhotos = remember(
        photos,
        selectedAlbumIdSet,
        settings.enableImmichPhotos,
        settings.enableGooglePhotos,
        settings.enableAmazonPhotos,
        settings.includeSelectedAlbum,
        settings.useRandomLibraryPhotos
    ) {
        val combined = buildList {
            if (settings.enableImmichPhotos) {
                if (settings.useRandomLibraryPhotos) {
                    addAll(photos.filter { it.source == PhotoSourceType.IMMICH && it.albumId == "random_library" && it.yearsAgo == null })
                }
                if (settings.includeSelectedAlbum || !settings.useRandomLibraryPhotos) {
                    addAll(photos.filter { it.source == PhotoSourceType.IMMICH && it.albumId in selectedAlbumIdSet && it.yearsAgo == null })
                }
            }
            if (settings.enableGooglePhotos) {
                addAll(photos.filter { it.source == PhotoSourceType.GOOGLE_PHOTOS && it.yearsAgo == null })
            }
            if (settings.enableAmazonPhotos) {
                addAll(photos.filter { it.source == PhotoSourceType.AMAZON_PHOTOS && it.yearsAgo == null })
            }
        }
        combined.distinctBy { it.remoteUrl ?: it.id }
            .ifEmpty { photos.filter { it.yearsAgo == null } }
    }

    val activeSourcesLabel = remember(
        settings.enableImmichPhotos,
        settings.enableGooglePhotos,
        settings.enableAmazonPhotos
    ) {
        buildList {
            if (settings.enableImmichPhotos) add("Immich")
            if (settings.enableGooglePhotos) add("Google Photos")
            if (settings.enableAmazonPhotos) add("Amazon Photos")
        }.joinToString(" + ").ifBlank { "No sources enabled" }
    }

    var optionsExpanded by remember { mutableStateOf(false) }
    var peopleSearchQuery by remember { mutableStateOf("") }
    var showClockPreviewDialog by remember { mutableStateOf(false) }
    var showFlipClockPreviewDialog by remember { mutableStateOf(false) }

    // Automatically collapse options whenever Lock Mode activates
    LaunchedEffect(isSectionLocked) {
        if (isSectionLocked) optionsExpanded = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(if (isSectionLocked) 14.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // When locked, hide ALL header controls, refresh button, and expandable options — show ONLY the fetched photos!
        if (!isSectionLocked) {
            // Header + Launch Slideshow
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Family Photos & Slideshow",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ZkylightColors.TextPrimary
                    )
                    Text(
                        text = immichSyncStatusText.ifBlank {
                            "Sources: $activeSourcesLabel • Auto-screensaver after ${settings.screensaverTimeoutMinutes} min"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSyncImmich,
                        enabled = !isSyncingImmich,
                        modifier = Modifier.height(46.dp)
                    ) {
                        if (isSyncingImmich) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSyncingImmich) "Syncing" else "Sync Photos")
                    }

                    OutlinedButton(
                        onClick = onStartFlipClock,
                        modifier = Modifier.height(46.dp)
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Flip Clock")
                    }

                    Button(
                        onClick = { onStartSlideshow(null) },
                        modifier = Modifier.height(46.dp)
                    ) {
                        Icon(Icons.Default.Slideshow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start Slideshow")
                    }
                }
            }

            // Expandable Preview & Slideshow Options Bar (collapsed by default to maximize photo space)
            val selectedAlbumNames = remember(albums, selectedAlbumIdSet) {
                albums.filter { it.id in selectedAlbumIdSet }.map { it.name }
            }
            val activeSummary = remember(
                settings.includeSelectedAlbum,
                selectedAlbumNames,
                settings.useRandomLibraryPhotos,
                settings.randomPhotoCount,
                settings.onlyIdentifiedFaces,
                settings.selectedPeopleIds,
                settings.includeOnThisDay,
                settings.slideshowFitMode,
                settings.slideshowWidgetStyle
            ) {
                buildList {
                    if (settings.includeSelectedAlbum && selectedAlbumNames.isNotEmpty()) {
                        if (selectedAlbumNames.size == 1) {
                            add("Album: ${selectedAlbumNames.first()}")
                        } else {
                            add("${selectedAlbumNames.size} Albums")
                        }
                    }
                    if (settings.useRandomLibraryPhotos) add("Random ${settings.randomPhotoCount}")
                    if (settings.includeOnThisDay) add("On This Day")
                    if (settings.selectedPeopleIds.isNotEmpty()) {
                        add("${settings.selectedPeopleIds.size} people")
                    } else if (settings.onlyIdentifiedFaces) {
                        add("Faces Only")
                    }
                    add(settings.slideshowFitMode.displayName)
                }.joinToString(" • ")
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ZkylightColors.Surface,
                border = BorderStroke(1.dp, ZkylightColors.Border)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { optionsExpanded = !optionsExpanded }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = ZkylightColors.Primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Preview & Slideshow Options",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ZkylightColors.TextPrimary
                            )
                            Text(
                                text = activeSummary,
                                style = MaterialTheme.typography.labelMedium,
                                color = ZkylightColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (optionsExpanded) "Hide" else "Configure",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZkylightColors.Primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = if (optionsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (optionsExpanded) "Collapse options" else "Expand options",
                                tint = ZkylightColors.Primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = optionsExpanded,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        Column(
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = ZkylightColors.Border)

                            // Row 1: Sources & Face Toggles (Album + Random + On This Day can all be combined!)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = ZkylightColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Include Album", style = MaterialTheme.typography.labelLarge, color = ZkylightColors.TextPrimary)
                                    ZkylightSwitch(
                                        checked = settings.includeSelectedAlbum,
                                        onCheckedChange = onToggleIncludeSelectedAlbum
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shuffle,
                                        contentDescription = null,
                                        tint = ZkylightColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Random Library", style = MaterialTheme.typography.labelLarge, color = ZkylightColors.TextPrimary)
                                    ZkylightSwitch(
                                        checked = settings.useRandomLibraryPhotos,
                                        onCheckedChange = onToggleRandomLibrary
                                    )
                                }

                                if (settings.useRandomLibraryPhotos) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("Count:", style = MaterialTheme.typography.labelMedium, color = ZkylightColors.TextSecondary)
                                        listOf(25, 50, 100, 200).forEach { count ->
                                            FilterChip(
                                                selected = settings.randomPhotoCount == count,
                                                onClick = { onSelectRandomCount(count) },
                                                label = { Text("$count") }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Mix 'On This Day'", style = MaterialTheme.typography.labelLarge, color = ZkylightColors.TextPrimary)
                                    ZkylightSwitch(
                                        checked = settings.includeOnThisDay,
                                        onCheckedChange = onToggleIncludeOnThisDay
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = null,
                                        tint = ZkylightColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Stream Videos", style = MaterialTheme.typography.labelLarge, color = ZkylightColors.TextPrimary)
                                    ZkylightSwitch(
                                        checked = settings.includeImmichVideos,
                                        onCheckedChange = onToggleIncludeVideos
                                    )
                                }

                                if (settings.includeImmichVideos) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Mute Videos", style = MaterialTheme.typography.labelLarge, color = ZkylightColors.TextPrimary)
                                        ZkylightSwitch(
                                            checked = settings.muteSlideshowVideos,
                                            onCheckedChange = onToggleMuteVideos
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Face,
                                        contentDescription = null,
                                        tint = ZkylightColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Identified Faces Only", style = MaterialTheme.typography.labelLarge, color = ZkylightColors.TextPrimary)
                                    ZkylightSwitch(
                                        checked = settings.onlyIdentifiedFaces,
                                        onCheckedChange = onToggleOnlyIdentifiedFaces
                                    )
                                }
                            }

                            // Row 2: Multi-Album Picker — shown when Include Album is toggled ON so you can pick albums to add
                            AnimatedVisibility(
                                visible = settings.includeSelectedAlbum && albums.isNotEmpty(),
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    item(key = "album_header", contentType = "header") {
                                        Text(
                                            text = "Albums to add (${selectedAlbumNames.size}):",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ZkylightColors.TextSecondary
                                        )
                                    }
                                    items(
                                        items = albums,
                                        key = { it.id },
                                        contentType = { "album_chip" }
                                    ) { album ->
                                        val checked = album.id in selectedAlbumIdSet
                                        FilterChip(
                                            selected = checked,
                                            onClick = { onSelectAlbum(album.id) },
                                            label = {
                                                Text(
                                                    if (checked) "✓ ${album.name} (${album.photoCount})"
                                                    else "${album.name} (${album.photoCount})"
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            // Row 3: People Picker (choose specific named people from Immich for slideshow & sync)
                            if (people.isNotEmpty()) {
                                val selectedSet = remember(settings.selectedPeopleIds) {
                                    settings.selectedPeopleIds.toSet()
                                }
                                val filteredPeople = remember(people, peopleSearchQuery, selectedSet) {
                                    val q = peopleSearchQuery.trim()
                                    val baseList = if (q.isBlank()) {
                                        people
                                    } else {
                                        people.filter { it.name.contains(q, ignoreCase = true) }
                                    }
                                    // Keep selected people pinned first so you can always see & uncheck them
                                    val selectedFirst = baseList.filter { it.id in selectedSet }
                                    val rest = baseList.filterNot { it.id in selectedSet }.take(60)
                                    selectedFirst + rest
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "People:",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ZkylightColors.TextSecondary
                                    )
                                    OutlinedTextField(
                                        value = peopleSearchQuery,
                                        onValueChange = { peopleSearchQuery = it },
                                        placeholder = { Text("Filter name…", style = MaterialTheme.typography.labelMedium) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            if (peopleSearchQuery.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { peopleSearchQuery = "" },
                                                    modifier = Modifier.size(20.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Clear search",
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier
                                            .width(175.dp)
                                            .height(48.dp)
                                    )
                                    LazyRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        item(key = "people_all_chip", contentType = "person_clear") {
                                            FilterChip(
                                                selected = selectedSet.isEmpty(),
                                                onClick = onClearSelectedPeople,
                                                label = {
                                                    Text(
                                                        if (selectedSet.isEmpty()) "All People" else "Clear (${selectedSet.size})"
                                                    )
                                                }
                                            )
                                        }
                                        items(
                                            items = filteredPeople,
                                            key = { it.id },
                                            contentType = { "person_chip" }
                                        ) { person ->
                                            FilterChip(
                                                selected = person.id in selectedSet,
                                                onClick = { onTogglePersonSelected(person.id) },
                                                label = { Text(person.name) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Row 4: Quick Photo Fit & Clock Widget Style pickers
                            // Row 4: Screensaver Mode (Photos vs Fullscreen Flip Clock) + Live Clock Preview Popups
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Screensaver:", style = MaterialTheme.typography.labelLarge, color = ZkylightColors.TextSecondary)
                                ScreensaverMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.screensaverMode == mode,
                                        onClick = { onSelectScreensaverMode(mode) },
                                        label = { Text(mode.displayName) }
                                    )
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                OutlinedButton(
                                    onClick = { showClockPreviewDialog = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Photo Clock: ${settings.slideshowWidgetStyle.displayName}")
                                }

                                OutlinedButton(
                                    onClick = { showFlipClockPreviewDialog = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Flip Style: ${settings.flipClockStyle.displayName}")
                                }
                            }

                            // Row 5: Photo Fit Mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Fit:", style = MaterialTheme.typography.labelLarge, color = ZkylightColors.TextSecondary)
                                SlideshowFitMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.slideshowFitMode == mode,
                                        onClick = { onSelectFitMode(mode) },
                                        label = { Text(mode.displayName) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showClockPreviewDialog) {
                SlideshowClockPreviewDialog(
                    selectedStyle = settings.slideshowWidgetStyle,
                    samplePhoto = mainPhotos.firstOrNull() ?: photos.firstOrNull(),
                    weather = weather,
                    useFahrenheit = settings.useFahrenheit,
                    onSelectStyle = onSelectWidgetStyle,
                    onDismiss = { showClockPreviewDialog = false }
                )
            }

            if (showFlipClockPreviewDialog) {
                FlipClockStylePreviewDialog(
                    selectedStyle = settings.flipClockStyle,
                    use24Hour = settings.flipClock24Hour,
                    showSeconds = settings.flipClockShowSeconds,
                    weather = weather,
                    useFahrenheit = settings.useFahrenheit,
                    onSelectStyle = onSelectFlipClockStyle,
                    onToggle24Hour = onToggleFlipClock24Hour,
                    onToggleShowSeconds = onToggleFlipClockSeconds,
                    onLaunchNow = onStartFlipClock,
                    onDismiss = { showFlipClockPreviewDialog = false }
                )
            }
        }

        if (photos.isEmpty() && albums.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(20.dp),
                color = ZkylightColors.Surface,
                border = BorderStroke(1.dp, ZkylightColors.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = ZkylightColors.Primary,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Photos Loaded Yet",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ZkylightColors.TextPrimary
                    )
                    if (!isSectionLocked) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Active sources: $activeSourcesLabel. Tap 'Sync Photos' or configure Immich, Google Photos & Amazon Photos in Settings → Photo Sources.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onSyncImmich, enabled = !isSyncingImmich) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isSyncingImmich) "Syncing Photos..." else "Sync Photos Now")
                        }
                    }
                }
            }
            return
        }

        // On This Day Strip (clean previews, no metadata text)
        if (onThisDayPhotos.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "On This Day Over the Years (${onThisDayPhotos.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZkylightColors.TextPrimary
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        items = onThisDayPhotos,
                        key = { it.id },
                        contentType = { "memory_card" }
                    ) { memory ->
                        Surface(
                            modifier = Modifier
                                .width(240.dp)
                                .height(138.dp)
                                .clickable { onStartSlideshow(memory.id) },
                            shape = RoundedCornerShape(14.dp),
                            shadowElevation = 2.dp
                        ) {
                            PhotoMemoryArtwork(
                                photo = memory,
                                modifier = Modifier.fillMaxSize(),
                                showOverlayText = false,
                                showYearsAgoBadge = false,
                                resolvedContext = context,
                                resolvedApiKey = immichApiKey
                            )
                        }
                    }
                }
            }
        }

        // Photos Grid (Album + Random combined) — clean previews with no metadata text
        if (mainPhotos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isSectionLocked) {
                        "No photos available."
                    } else {
                        "Open 'Preview & Slideshow Options' to pick an album, people, or random photos, then tap 'Sync Immich'."
                    },
                    color = ZkylightColors.TextSecondary
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 210.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(
                    items = mainPhotos,
                    key = { it.id },
                    contentType = { "grid_photo" }
                ) { photo ->
                    Surface(
                        modifier = Modifier
                            .height(150.dp)
                            .clickable { onStartSlideshow(photo.id) },
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 2.dp
                    ) {
                        PhotoMemoryArtwork(
                            photo = photo,
                            modifier = Modifier.fillMaxSize(),
                            showOverlayText = false,
                            showYearsAgoBadge = false,
                            resolvedContext = context,
                            resolvedApiKey = immichApiKey
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScreensaverSlideshowOverlay(
    photos: List<PhotoMemory>,
    initialPhotoId: String?,
    events: List<CalendarEvent> = emptyList(),
    members: List<FamilyMember> = emptyList(),
    weather: WeatherInfo,
    useFahrenheit: Boolean,
    widgetStyle: SlideshowWidgetStyle,
    fitMode: SlideshowFitMode,
    muteVideos: Boolean = false,
    onToggleMuteVideos: (Boolean) -> Unit = {},
    onBatchExhausted: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val immichApiKey = LocalImmichApiKey.current
    val now = rememberCurrentDateTime()
    val timeText = remember(now) { now.format(DateTimeFormatter.ofPattern("h:mm")) }
    val amPmText = remember(now) { now.format(DateTimeFormatter.ofPattern("a")) }
    val dateText = remember(now) { now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")) }

    // Clean ambient Clock & Weather screensaver if Immich has not loaded photos yet
    if (photos.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF0B1120), Color(0xFF1E293B))
                    )
                )
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onDismiss() })
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        fontSize = 96.sp,
                        fontWeight = FontWeight.Light,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = amPmText,
                        fontSize = 30.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(text = WeatherClient.weatherCodeToEmoji(weather.weatherCode), fontSize = 32.sp)
                    Text(
                        text = "${formatTemp(weather.temperatureC, useFahrenheit)} • ${weather.conditionLabel} • ${weather.cityName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
            }
        }
        return
    }

    // Build presentation slides:
    // - If user clicked a specific photo in PhotosScreen (`initialPhotoId`), place that exact photo FIRST as slide 0
    //   and continue seamlessly into the slideshow playlist!
    // - ADAPTIVE_SMART: pairs vertical portrait photos 2-up side-by-side and shows landscape photos full-screen with soft background blur
    // - COLLAGE_TILED: pairs all photos 2-up side-by-side
    // - Other fit modes: 1 photo per slide
    val slides = remember(photos, fitMode, initialPhotoId) {
        buildSlideshowSlides(photos, fitMode, initialPhotoId)
    }

    val slideCount = slides.size
    val virtualCount = if (slideCount > 1) slideCount * 1000 else 1
    val startSlideIndex = remember(initialPhotoId, slides) {
        if (initialPhotoId != null) {
            slides.indexOfFirst { it.containsPhoto(initialPhotoId) }.coerceAtLeast(0)
        } else if (slideCount > 1) {
            // Fresh random starting index every session so playback never starts at the same photo
            Random(System.nanoTime()).nextInt(slideCount)
        } else {
            0
        }
    }
    val initialPage = remember(virtualCount, startSlideIndex, slideCount) {
        if (slideCount > 1) {
            val midCycle = (virtualCount / 2) - ((virtualCount / 2) % slideCount)
            midCycle + startSlideIndex
        } else {
            0
        }
    }

    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { virtualCount }
    )

    // Track which photo IDs have been shown in the current batch; reshuffle when all have been displayed
    val shownIds = remember(photos) { mutableSetOf<String>() }
    LaunchedEffect(pagerState.settledPage, slides) {
        if (slides.isEmpty()) return@LaunchedEffect
        val slide = slides[pagerState.settledPage % slideCount]
        slide.photoIds().forEach { shownIds.add(it) }
        if (photos.size > 1 && shownIds.size >= photos.size) {
            shownIds.clear()
            onBatchExhausted()
        }
    }

    val videoEndedChannel = remember { Channel<Int>(Channel.CONFLATED) }

    // Keyed ONLY on (pagerState, slideCount, slides) — never on currentPage — so auto-advance never hangs!
    // For photo slides: advances every 7s. For video slides: waits until playback finishes (up to 90s cap).
    LaunchedEffect(pagerState, slideCount, slides) {
        if (slideCount <= 1) return@LaunchedEffect
        while (true) {
            snapshotFlow { pagerState.isScrollInProgress }.first { !it }
            val currentPage = pagerState.currentPage
            val currentSlide = slides[currentPage % slideCount]
            val isVideoSlide = (currentSlide as? SlideshowSlide.Single)?.photo?.isVideo == true

            if (isVideoSlide) {
                while (videoEndedChannel.tryReceive().isSuccess) { /* drain stale signals */ }
                withTimeoutOrNull(90_000L) {
                    while (true) {
                        val finishedPage = videoEndedChannel.receive()
                        if (finishedPage == currentPage) break
                    }
                }
            } else {
                delay(7_000L)
            }

            if (!pagerState.isScrollInProgress && pagerState.currentPage == currentPage) {
                val nextPage = (currentPage + 1) % virtualCount
                try {
                    pagerState.animateScrollToPage(
                        page = nextPage,
                        animationSpec = tween(durationMillis = 650)
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    pagerState.scrollToPage(nextPage)
                }
            }
        }
    }

    // Prefetch ONLY the single next slide's foreground image into Coil's capped 16 MB cache
    // so transitions stay smooth while beyondViewportPageCount = 0 keeps RAM minimal.
    LaunchedEffect(pagerState.settledPage, slides, immichApiKey) {
        if (slideCount <= 1) return@LaunchedEffect
        val nextSlide = slides[(pagerState.settledPage + 1) % slideCount]
        val itemsToPrefetch: List<Pair<PhotoMemory, Pair<Int, Int>>> = when (nextSlide) {
            is SlideshowSlide.PortraitPair -> listOf(
                nextSlide.left to (720 to 960),
                nextSlide.right to (720 to 960)
            )
            is SlideshowSlide.Single -> listOf(
                nextSlide.photo to (if (nextSlide.photo.isVideo) 420 to 300 else 1280 to 720)
            )
        }
        itemsToPrefetch.forEach { (photoItem, dims) ->
            val url = photoItem.remoteUrl?.takeIf { it.isNotBlank() } ?: return@forEach
            val req = ImageRequest.Builder(context)
                .data(url)
                .size(dims.first, dims.second)
                .bitmapConfig(Bitmap.Config.RGB_565)
                .allowHardware(false)
                .apply {
                    if (photoItem.source == PhotoSourceType.IMMICH && immichApiKey.isNotBlank()) {
                        addHeader("x-api-key", immichApiKey)
                    } else {
                        addHeader("User-Agent", "Mozilla/5.0")
                    }
                }
                .build()
            context.imageLoader.enqueue(req)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onDismiss() })
            }
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val isActivePage = page == pagerState.settledPage && !pagerState.isScrollInProgress
            when (val slide = slides[page % slideCount]) {
                is SlideshowSlide.PortraitPair -> {
                    val tileFit = if (fitMode == SlideshowFitMode.ADAPTIVE_SMART) {
                        SlideshowFitMode.BLUR_FILL
                    } else {
                        SlideshowFitMode.FILL_CROP
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0C10))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PhotoMemoryArtwork(
                            photo = slide.left,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp)),
                            showOverlayText = true,
                            showYearsAgoBadge = false,
                            largePresentation = false,
                            highRes = true,
                            halfWidth = true,
                            overlayAlignEnd = false,
                            fitMode = tileFit,
                            resolvedContext = context,
                            resolvedApiKey = immichApiKey
                        )
                        PhotoMemoryArtwork(
                            photo = slide.right,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp)),
                            showOverlayText = true,
                            showYearsAgoBadge = false,
                            largePresentation = false,
                            highRes = true,
                            halfWidth = true,
                            overlayAlignEnd = false,
                            fitMode = tileFit,
                            resolvedContext = context,
                            resolvedApiKey = immichApiKey
                        )
                    }
                }

                is SlideshowSlide.Single -> {
                    val effectiveFit = if (fitMode == SlideshowFitMode.ADAPTIVE_SMART) {
                        SlideshowFitMode.BLUR_FILL
                    } else {
                        fitMode
                    }
                    if (slide.photo.isVideo && !slide.photo.videoStreamUrl.isNullOrBlank()) {
                        ImmichVideoSlidePlayer(
                            photo = slide.photo,
                            isActivePage = isActivePage,
                            isMuted = muteVideos,
                            onToggleMute = { onToggleMuteVideos(!muteVideos) },
                            onVideoFinished = { videoEndedChannel.trySend(page) },
                            resolvedContext = context,
                            resolvedApiKey = immichApiKey,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PhotoMemoryArtwork(
                            photo = slide.photo,
                            modifier = Modifier.fillMaxSize(),
                            showOverlayText = true,
                            showYearsAgoBadge = false,
                            largePresentation = true,
                            highRes = true,
                            overlayAlignEnd = false,
                            fitMode = effectiveFit,
                            resolvedContext = context,
                            resolvedApiKey = immichApiKey
                        )
                    }
                }
            }
        }

        // Configurable Clock & Weather Widget (top-right)
        if (widgetStyle != SlideshowWidgetStyle.HIDDEN) {
            SlideshowClockWeatherWidget(
                style = widgetStyle,
                timeText = timeText,
                amPmText = amPmText,
                dateText = dateText,
                weather = weather,
                useFahrenheit = useFahrenheit,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(28.dp)
            )
        }

        // Bottom-Right: Subtle Next Event / Today's Schedule Summary (no yellow icon, understated)
        SlideshowDaySummaryWidget(
            events = events,
            members = members,
            now = now,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 28.dp, vertical = 24.dp)
        )
    }
}

@Composable
private fun SlideshowDaySummaryWidget(
    events: List<CalendarEvent>,
    members: List<FamilyMember>,
    now: java.time.LocalDateTime,
    modifier: Modifier = Modifier
) {
    val today = now.toLocalDate()
    val tomorrow = today.plusDays(1)
    val nowMinutes = now.hour * 60 + now.minute
    val memberById = remember(members) { members.associateBy { it.id } }
    val softShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.7f),
            offset = Offset(0f, 1.5f),
            blurRadius = 6f
        )
    }

    val summaryPair = remember(events, today, nowMinutes) {
        val todayAll = events.filter { it.date == today }
        val todayAllDay = todayAll.filter { it.isAllDay }
        val todayUpcoming = todayAll
            .filterNot { it.isAllDay }
            .filter { (it.endHour * 60 + it.endMinute) > nowMinutes }
            .sortedBy { it.startHour * 60 + it.startMinute }
        val todayCombined = (todayAllDay + todayUpcoming)

        if (todayCombined.isNotEmpty()) {
            val header = if (todayUpcoming.isNotEmpty()) "Up Next" else "Today"
            header to todayCombined.take(3)
        } else {
            val tomorrowEvents = events
                .filter { it.date == tomorrow }
                .sortedWith(compareBy<CalendarEvent> { !it.isAllDay }.thenBy { it.startHour * 60 + it.startMinute })
            if (tomorrowEvents.isNotEmpty()) {
                "Tomorrow" to tomorrowEvents.take(2)
            } else {
                "" to emptyList()
            }
        }
    }
    val headerLabel = summaryPair.first
    val displayEvents = summaryPair.second
    if (displayEvents.isEmpty()) return

    Surface(
        modifier = modifier.widthIn(max = 360.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.22f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = headerLabel,
                style = MaterialTheme.typography.labelSmall.copy(shadow = softShadow),
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.65f)
            )
            displayEvents.forEach { ev ->
                val dotColor = if (ev.id.startsWith("orthocal_julian_")) {
                    Color(0xFFD97706).copy(alpha = 0.85f)
                } else {
                    Color(memberById[ev.memberId]?.colorHex ?: 0xFF94A3B8).copy(alpha = 0.85f)
                }
                val timeLabel = if (ev.isAllDay) {
                    "All Day"
                } else {
                    formatHourMinute(ev.startHour, ev.startMinute)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = ev.title,
                        style = MaterialTheme.typography.labelLarge.copy(shadow = softShadow),
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(shadow = softShadow),
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

@Composable
fun SlideshowClockWeatherWidget(
    style: SlideshowWidgetStyle,
    timeText: String,
    amPmText: String,
    dateText: String,
    weather: WeatherInfo,
    useFahrenheit: Boolean,
    scale: Float = 1f,
    modifier: Modifier = Modifier
) {
    val dropShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.78f),
            offset = Offset(0f, 3f),
            blurRadius = 11f
        )
    }
    val emoji = WeatherClient.weatherCodeToEmoji(weather.weatherCode, weather.isDay)
    val tempStr = formatTemp(weather.temperatureC, useFahrenheit)
    val rangeStr = "${weather.cityName}  H:${formatTemp(weather.highC, useFahrenheit)}  L:${formatTemp(weather.lowC, useFahrenheit)}"

    when (style) {
        SlideshowWidgetStyle.TRANSPARENT_BOLD_SANS -> {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontSize = (92f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = (-2f * scale).sp,
                            color = Color.White,
                            shadow = dropShadow
                        )
                    )
                    Spacer(modifier = Modifier.width((8f * scale).dp))
                    Text(
                        text = amPmText,
                        style = TextStyle(
                            fontSize = (28f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif,
                            color = Color.White.copy(alpha = 0.92f),
                            shadow = dropShadow
                        ),
                        modifier = Modifier.padding(bottom = (16f * scale).dp)
                    )
                }
                Text(
                    text = dateText,
                    style = TextStyle(
                        fontSize = (21f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.SansSerif,
                        color = Color.White.copy(alpha = 0.95f),
                        shadow = dropShadow
                    )
                )
                Spacer(modifier = Modifier.height((4f * scale).dp))
                Text(
                    text = "$emoji $tempStr • ${weather.conditionLabel}",
                    style = TextStyle(
                        fontSize = (20f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.SansSerif,
                        color = Color.White,
                        shadow = dropShadow
                    )
                )
            }
        }

        SlideshowWidgetStyle.TRANSPARENT_CLEAN -> {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontSize = (92f * scale).sp,
                            fontWeight = FontWeight.ExtraLight,
                            fontFamily = FontFamily.SansSerif,
                            color = Color.White,
                            shadow = dropShadow
                        )
                    )
                    Spacer(modifier = Modifier.width((8f * scale).dp))
                    Text(
                        text = amPmText,
                        style = TextStyle(
                            fontSize = (28f * scale).sp,
                            fontWeight = FontWeight.Light,
                            color = Color.White.copy(alpha = 0.9f),
                            shadow = dropShadow
                        ),
                        modifier = Modifier.padding(bottom = (16f * scale).dp)
                    )
                }
                Text(
                    text = dateText,
                    style = TextStyle(
                        fontSize = (21f * scale).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.95f),
                        shadow = dropShadow
                    )
                )
                Spacer(modifier = Modifier.height((4f * scale).dp))
                Text(
                    text = "$emoji $tempStr • ${weather.conditionLabel}",
                    style = TextStyle(
                        fontSize = (20f * scale).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        shadow = dropShadow
                    )
                )
            }
        }

        SlideshowWidgetStyle.TRANSPARENT_MONO -> {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontSize = (84f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = (-3f * scale).sp,
                            color = Color.White,
                            shadow = dropShadow
                        )
                    )
                    Spacer(modifier = Modifier.width((6f * scale).dp))
                    Text(
                        text = amPmText,
                        style = TextStyle(
                            fontSize = (24f * scale).sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White.copy(alpha = 0.9f),
                            shadow = dropShadow
                        ),
                        modifier = Modifier.padding(bottom = (14f * scale).dp)
                    )
                }
                Text(
                    text = dateText.uppercase(),
                    style = TextStyle(
                        fontSize = (16f * scale).sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = (1.2f * scale).sp,
                        color = Color.White.copy(alpha = 0.92f),
                        shadow = dropShadow
                    )
                )
                Spacer(modifier = Modifier.height((4f * scale).dp))
                Text(
                    text = "$emoji $tempStr  |  ${weather.cityName}",
                    style = TextStyle(
                        fontSize = (17f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                        shadow = dropShadow
                    )
                )
            }
        }

        SlideshowWidgetStyle.ELEGANT_SERIF -> {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontSize = (90f * scale).sp,
                            fontWeight = FontWeight.Normal,
                            fontFamily = FontFamily.Serif,
                            color = Color.White,
                            shadow = dropShadow
                        )
                    )
                    Spacer(modifier = Modifier.width((8f * scale).dp))
                    Text(
                        text = amPmText.lowercase(),
                        style = TextStyle(
                            fontSize = (28f * scale).sp,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            color = Color.White.copy(alpha = 0.9f),
                            shadow = dropShadow
                        ),
                        modifier = Modifier.padding(bottom = (16f * scale).dp)
                    )
                }
                Text(
                    text = dateText,
                    style = TextStyle(
                        fontSize = (21f * scale).sp,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        color = Color.White.copy(alpha = 0.92f),
                        shadow = dropShadow
                    )
                )
                Spacer(modifier = Modifier.height((4f * scale).dp))
                Text(
                    text = "$emoji $tempStr  ·  ${weather.cityName}",
                    style = TextStyle(
                        fontSize = (19f * scale).sp,
                        fontFamily = FontFamily.Serif,
                        color = Color.White,
                        shadow = dropShadow
                    )
                )
            }
        }

        SlideshowWidgetStyle.BOLD_SERIF_TRANSPARENT -> {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontSize = (92f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            letterSpacing = (-1.5f * scale).sp,
                            color = Color.White,
                            shadow = dropShadow
                        )
                    )
                    Spacer(modifier = Modifier.width((8f * scale).dp))
                    Text(
                        text = amPmText,
                        style = TextStyle(
                            fontSize = (26f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            color = Color.White.copy(alpha = 0.9f),
                            shadow = dropShadow
                        ),
                        modifier = Modifier.padding(bottom = (16f * scale).dp)
                    )
                }
                Text(
                    text = dateText,
                    style = TextStyle(
                        fontSize = (21f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Serif,
                        color = Color.White.copy(alpha = 0.95f),
                        shadow = dropShadow
                    )
                )
                Spacer(modifier = Modifier.height((4f * scale).dp))
                Text(
                    text = "$emoji $tempStr • ${weather.conditionLabel}",
                    style = TextStyle(
                        fontSize = (19f * scale).sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Serif,
                        color = Color.White,
                        shadow = dropShadow
                    )
                )
            }
        }

        SlideshowWidgetStyle.CONDENSED_DISPLAY -> {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = timeText,
                    style = TextStyle(
                        fontSize = (98f * scale).sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = (-4f * scale).sp,
                        color = Color.White,
                        shadow = dropShadow
                    )
                )
                Text(
                    text = "$dateText  •  $emoji $tempStr",
                    style = TextStyle(
                        fontSize = (19f * scale).sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.SansSerif,
                        color = Color.White.copy(alpha = 0.94f),
                        shadow = dropShadow
                    )
                )
            }
        }

        SlideshowWidgetStyle.STACKED_EDITORIAL -> {
            val parts = timeText.split(":")
            val hh = parts.getOrNull(0).orEmpty().padStart(2, '0')
            val mm = parts.getOrNull(1).orEmpty().padStart(2, '0')
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy((14f * scale).dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy((3f * scale).dp),
                    modifier = Modifier.padding(bottom = (10f * scale).dp)
                ) {
                    Text(
                        text = dateText,
                        style = TextStyle(
                            fontSize = (17f * scale).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.94f),
                            shadow = dropShadow
                        )
                    )
                    Text(
                        text = "$emoji $tempStr • ${weather.conditionLabel}",
                        style = TextStyle(
                            fontSize = (17f * scale).sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            shadow = dropShadow
                        )
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = hh,
                        style = TextStyle(
                            fontSize = (76f * scale).sp,
                            lineHeight = (70f * scale).sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.SansSerif,
                            color = Color.White,
                            shadow = dropShadow
                        )
                    )
                    Text(
                        text = mm,
                        style = TextStyle(
                            fontSize = (76f * scale).sp,
                            lineHeight = (70f * scale).sp,
                            fontWeight = FontWeight.Light,
                            fontFamily = FontFamily.SansSerif,
                            color = Color.White.copy(alpha = 0.92f),
                            shadow = dropShadow
                        )
                    )
                }
            }
        }

        SlideshowWidgetStyle.FROSTED_GLASS -> {
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape((24f * scale).dp),
                color = Color.Black.copy(alpha = 0.48f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = (24f * scale).dp, vertical = (18f * scale).dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(text = timeText, fontSize = (74f * scale).sp, fontWeight = FontWeight.Light, color = Color.White)
                        Spacer(modifier = Modifier.width((6f * scale).dp))
                        Text(
                            text = amPmText,
                            fontSize = (26f * scale).sp,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = (14f * scale).dp)
                        )
                    }
                    Text(text = dateText, fontSize = (18f * scale).sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.92f))
                    Spacer(modifier = Modifier.height((5f * scale).dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((8f * scale).dp)) {
                        Text(text = emoji, fontSize = (22f * scale).sp)
                        Text(text = "$tempStr • ${weather.conditionLabel}", fontSize = (16f * scale).sp, color = Color.White)
                    }
                    Text(text = rangeStr, fontSize = (12f * scale).sp, color = Color.White.copy(alpha = 0.78f))
                }
            }
        }

        SlideshowWidgetStyle.BOLD_MINIMAL -> {
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape((16f * scale).dp),
                color = Color.Black.copy(alpha = 0.36f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = (20f * scale).dp, vertical = (14f * scale).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((16f * scale).dp)
                ) {
                    Text(
                        text = "$timeText $amPmText",
                        style = TextStyle(
                            fontSize = (52f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White
                        )
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "$emoji $tempStr",
                            style = TextStyle(
                                fontSize = (22f * scale).sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                        Text(
                            text = dateText,
                            fontSize = (13f * scale).sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        SlideshowWidgetStyle.HIDDEN -> Unit
    }
}

/**
 * Interactive pop-up window showing a live preview of the selected clock overlaid on a picture
 * so the user can compare fonts, weights, and transparency styles before applying.
 */
@Composable
fun SlideshowClockPreviewDialog(
    selectedStyle: SlideshowWidgetStyle,
    samplePhoto: PhotoMemory?,
    weather: WeatherInfo,
    useFahrenheit: Boolean,
    onSelectStyle: (SlideshowWidgetStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val now = rememberCurrentDateTime()
    val timeText = remember(now) { now.format(DateTimeFormatter.ofPattern("h:mm")) }
    val amPmText = remember(now) { now.format(DateTimeFormatter.ofPattern("a")) }
    val dateText = remember(now) { now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .widthIn(max = 880.dp),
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
                            text = "Slideshow Clock Styles",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ZkylightColors.TextPrimary
                        )
                        Text(
                            text = "Live preview over your slideshow picture — tap any font or style below",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                    Button(onClick = onDismiss) {
                        Text("Done")
                    }
                }

                // Live Preview Canvas with a real photo (or rich scenic gradient) behind the clock widget
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(275.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ZkylightColors.Border)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (samplePhoto != null && !samplePhoto.remoteUrl.isNullOrBlank()) {
                            PhotoMemoryArtwork(
                                photo = samplePhoto,
                                modifier = Modifier.fillMaxSize(),
                                showOverlayText = false,
                                showYearsAgoBadge = false,
                                largePresentation = false,
                                highRes = false,
                                fitMode = SlideshowFitMode.FILL_CROP
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                Color(0xFF1E3A5F),
                                                Color(0xFF2D5B7B),
                                                Color(0xFF7C4D3B),
                                                Color(0xFF1B263B)
                                            )
                                        )
                                    )
                            )
                        }

                        // Subtle vignette so preview matches real fullscreen slideshow readability
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.25f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.45f)
                                        )
                                    )
                                )
                        )

                        if (selectedStyle == SlideshowWidgetStyle.HIDDEN) {
                            Surface(
                                modifier = Modifier.align(Alignment.Center),
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.55f)
                            ) {
                                Text(
                                    text = "Clock hidden during photo slideshow",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        } else {
                            SlideshowClockWeatherWidget(
                                style = selectedStyle,
                                timeText = timeText,
                                amPmText = amPmText,
                                dateText = dateText,
                                weather = weather,
                                useFahrenheit = useFahrenheit,
                                scale = 0.72f,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(22.dp)
                            )
                        }

                        // Subtle bottom-left sample caption to show full visual balance
                        Text(
                            text = samplePhoto?.location?.ifBlank { "Family Memory" } ?: "Family Memory",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        )
                    }
                }

                // Style Picker Grid (2 clean rows of chips)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SlideshowWidgetStyle.entries.chunked(5).forEach { rowStyles ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowStyles.forEach { st ->
                                FilterChip(
                                    selected = selectedStyle == st,
                                    onClick = { onSelectStyle(st) },
                                    label = { Text(st.displayName) }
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
fun NightModeOverlay(
    activeStartHour: Int,
    activeEndHour: Int,
    onWakeTemporarily: () -> Unit
) {
    val now = rememberCurrentDateTime()
    val timeText = remember(now) { now.format(DateTimeFormatter.ofPattern("h:mm a")) }
    val dateText = remember(now) { now.format(DateTimeFormatter.ofPattern("EEEE, MMM d")) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF040609))
            .clickable { onWakeTemporarily() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Nightlight,
                contentDescription = null,
                tint = Color(0xFF475569),
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = timeText,
                fontSize = 72.sp,
                fontWeight = FontWeight.Thin,
                color = Color(0xFF94A3B8)
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFF64748B)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Night Sleep Schedule (${activeEndHour}:00 – ${activeStartHour}:00) • Tap anywhere to wake",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF475569)
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ImmichVideoSlidePlayer(
    photo: PhotoMemory,
    isActivePage: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onVideoFinished: () -> Unit,
    resolvedContext: android.content.Context,
    resolvedApiKey: String,
    modifier: Modifier = Modifier
) {
    val videoUrl = photo.videoStreamUrl.orEmpty()
    val latestFinished by rememberUpdatedState(onVideoFinished)
    var hasRenderedFirstFrame by remember(videoUrl, isActivePage) { mutableStateOf(false) }
    var playbackFailed by remember(videoUrl, isActivePage) { mutableStateOf(false) }
    // Always start silent in slideshow mode until the user taps the sound button!
    var soundEnabled by remember(videoUrl, isActivePage) { mutableStateOf(false) }
    val effectiveMuted = !soundEnabled

    Box(modifier = modifier.background(Color.Black)) {
        // Low-res blurred poster stays visible behind vertical videos & while first frame buffers
        PhotoMemoryArtwork(
            photo = photo,
            modifier = Modifier.fillMaxSize(),
            showOverlayText = false,
            showYearsAgoBadge = false,
            largePresentation = false,
            highRes = false,
            fitMode = SlideshowFitMode.BLUR_FILL,
            resolvedContext = resolvedContext,
            resolvedApiKey = resolvedApiKey
        )

        if (isActivePage && videoUrl.isNotBlank() && !playbackFailed) {
            var attachedView by remember(videoUrl, resolvedApiKey) { mutableStateOf<PlayerView?>(null) }
            val exoPlayer = remember(videoUrl, resolvedApiKey) {
                val httpFactory = DefaultHttpDataSource.Factory()
                    .setConnectTimeoutMs(8_000)
                    .setReadTimeoutMs(15_000)
                    .setAllowCrossProtocolRedirects(true)
                    .apply {
                        if (photo.source == PhotoSourceType.IMMICH && resolvedApiKey.isNotBlank()) {
                            setDefaultRequestProperties(mapOf("x-api-key" to resolvedApiKey))
                        }
                    }
                // Tightly bound video buffer for 2 GB RAM tablet (10 MB / 8s max vs default 131 MB / 50s!)
                val loadControl = DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        /* minBufferMs = */ 2_500,
                        /* maxBufferMs = */ 8_000,
                        /* bufferForPlaybackMs = */ 1_000,
                        /* bufferForPlaybackAfterRebufferMs = */ 2_000
                    )
                    .setTargetBufferBytes(10 * 1024 * 1024)
                    .setPrioritizeTimeOverSizeThresholds(false)
                    .build()
                ExoPlayer.Builder(resolvedContext)
                    .setLoadControl(loadControl)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                    .build()
                    .apply {
                        repeatMode = Player.REPEAT_MODE_OFF
                        volume = 0f
                        playWhenReady = true
                        setMediaItem(MediaItem.fromUri(videoUrl))
                        prepare()
                    }
            }

            LaunchedEffect(exoPlayer, effectiveMuted) {
                exoPlayer.volume = if (effectiveMuted) 0f else 1f
            }

            DisposableEffect(exoPlayer) {
                val listener = object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        hasRenderedFirstFrame = true
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            latestFinished()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        playbackFailed = true
                    }
                }
                exoPlayer.addListener(listener)
                onDispose {
                    // Detach surface BEFORE releasing codec so Rockchip BufferQueue frees buffers cleanly
                    attachedView?.player = null
                    attachedView = null
                    exoPlayer.removeListener(listener)
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                    exoPlayer.release()
                }
            }

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        isClickable = false
                        isFocusable = false
                        player = exoPlayer
                        attachedView = this
                    }
                },
                update = { view ->
                    attachedView = view
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                onRelease = { view ->
                    view.player = null
                    if (attachedView === view) attachedView = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // If a video stream fails to decode, show its preview briefly and advance cleanly
        LaunchedEffect(playbackFailed, isActivePage) {
            if (playbackFailed && isActivePage) {
                delay(5_000L)
                latestFinished()
            }
        }

        // Subtle dark gradient scrim & metadata at bottom-left
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.58f)
                        )
                    )
                )
        )

        val cleanTitle = remember(photo.title, photo.location) {
            val raw = photo.title.trim()
            when {
                raw.equals("Library Photo", ignoreCase = true) ||
                    raw.equals("Family Photo", ignoreCase = true) -> photo.location.trim()
                else -> raw
            }
        }
        val dateStr = remember(photo.dateTaken) {
            photo.dateTaken.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(28.dp),
            horizontalAlignment = Alignment.Start
        ) {
            if (cleanTitle.isNotBlank()) {
                Text(
                    text = cleanTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1
                )
            }
            if (photo.caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = photo.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = buildString {
                    append("▶ ")
                    if (photo.durationLabel.isNotBlank()) {
                        append(photo.durationLabel)
                        append(" • ")
                    }
                    append(dateStr)
                    val loc = photo.location.trim()
                    if (loc.isNotBlank() && !cleanTitle.contains(loc, ignoreCase = true)) {
                        append(" • ")
                        append(loc)
                    }
                },
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.9f)
            )
        }

        // Bottom-center "Tap for sound" / "Sound on" pill (never touches bottom-left metadata or bottom-right events)
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (effectiveMuted) Color.Black.copy(alpha = 0.45f) else ZkylightColors.Primary.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .clickable {
                    soundEnabled = !soundEnabled
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (effectiveMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (effectiveMuted) "Tap for sound" else "Mute video",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (effectiveMuted) "Tap for sound" else "Sound On",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        // Subtle buffering spinner while video loads its first frame
        if (isActivePage && !hasRenderedFirstFrame && !playbackFailed) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.8f),
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp)
            )
        }
    }
}

private sealed interface SlideshowSlide {
    fun containsPhoto(photoId: String): Boolean
    fun photoIds(): List<String>

    data class Single(val photo: PhotoMemory) : SlideshowSlide {
        override fun containsPhoto(photoId: String): Boolean = photo.id == photoId
        override fun photoIds(): List<String> = listOf(photo.id)
    }

    data class PortraitPair(val left: PhotoMemory, val right: PhotoMemory) : SlideshowSlide {
        override fun containsPhoto(photoId: String): Boolean = left.id == photoId || right.id == photoId
        override fun photoIds(): List<String> = listOf(left.id, right.id)
    }
}

private fun buildSlideshowSlides(
    photos: List<PhotoMemory>,
    fitMode: SlideshowFitMode,
    initialPhotoId: String? = null
): List<SlideshowSlide> {
    if (photos.isEmpty()) return emptyList()
    // If only 2 items exist, keep them as 2 individual slides so slideshow can still advance instead of stalling at 1 static pair
    if (photos.size <= 2) return photos.map { SlideshowSlide.Single(it) }

    // If user clicked a specific photo in PhotosScreen, guarantee that exact photo opens FIRST as Slide 0
    val leadingSlide = initialPhotoId?.let { id ->
        photos.find { it.id == id }?.let { SlideshowSlide.Single(it) }
    }
    val remaining = if (leadingSlide != null) {
        photos.filterNot { it.id == leadingSlide.photo.id }
    } else {
        photos
    }

    val restSlides = when (fitMode) {
        SlideshowFitMode.ADAPTIVE_SMART -> {
            val out = mutableListOf<SlideshowSlide>()
            var pendingPortrait: PhotoMemory? = null
            for (photo in remaining) {
                // Videos always get their own full-screen slide (never paired side-by-side)
                if (photo.isVideo) {
                    out += SlideshowSlide.Single(photo)
                } else if (photo.isPortrait == true) {
                    val waiting = pendingPortrait
                    if (waiting == null) {
                        pendingPortrait = photo
                    } else {
                        out += SlideshowSlide.PortraitPair(waiting, photo)
                        pendingPortrait = null
                    }
                } else {
                    out += SlideshowSlide.Single(photo)
                }
            }
            if (pendingPortrait != null) {
                out += SlideshowSlide.Single(pendingPortrait)
            }
            out
        }

        SlideshowFitMode.COLLAGE_TILED -> {
            val out = mutableListOf<SlideshowSlide>()
            var pendingPhoto: PhotoMemory? = null
            for (photo in remaining) {
                if (photo.isVideo) {
                    out += SlideshowSlide.Single(photo)
                } else {
                    val waiting = pendingPhoto
                    if (waiting == null) {
                        pendingPhoto = photo
                    } else {
                        out += SlideshowSlide.PortraitPair(waiting, photo)
                        pendingPhoto = null
                    }
                }
            }
            if (pendingPhoto != null) {
                out += SlideshowSlide.Single(pendingPhoto)
            }
            out
        }

        else -> remaining.map { SlideshowSlide.Single(it) }
    }

    return if (leadingSlide != null) listOf(leadingSlide) + restSlides else restSlides
}
