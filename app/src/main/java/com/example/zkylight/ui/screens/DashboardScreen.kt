package com.example.zkylight.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.zkylight.model.ChoreStatus
import com.example.zkylight.model.MediaSource
import com.example.zkylight.model.MemberRole
import com.example.zkylight.model.NavDestination
import com.example.zkylight.model.SlideshowFitMode
import com.example.zkylight.model.ZkylightState
import com.example.zkylight.ui.components.ClockWeatherPill
import com.example.zkylight.ui.components.MemberAvatar
import com.example.zkylight.ui.components.PhotoMemoryArtwork
import com.example.zkylight.ui.components.formatHourMinute
import com.example.zkylight.ui.theme.ZkylightColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    state: ZkylightState,
    isActive: Boolean = true,
    onNavigate: (NavDestination) -> Unit,
    onOpenWhatsNew: () -> Unit = { onNavigate(NavDestination.SERVICES) },
    onRefreshMedia: () -> Unit = {},
    onStartSlideshow: (startPhotoId: String?) -> Unit,
    onRefreshWeather: () -> Unit,
    onToggleKeepItem: (listId: String, itemId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val memberById = remember(state.members) { state.members.associateBy { it.id } }
    val kids = remember(state.members) { state.members.filter { it.role == MemberRole.KID } }

    val upcomingEvents = remember(state.events, today) {
        state.events
            .filter { !it.date.isBefore(today) && !it.date.isAfter(today.plusDays(3)) }
            .sortedWith(compareBy({ it.date }, { it.startHour * 60 + it.startMinute }))
            .take(6)
    }

    val openChores = remember(state.chores) {
        state.chores.filter { it.status == ChoreStatus.AVAILABLE }.take(4)
    }

    val pinnedKeepList = remember(state.keepLists) {
        state.keepLists.firstOrNull { it.pinnedToDashboard } ?: state.keepLists.firstOrNull()
    }

    val onThisDayMemories = remember(state.photos) {
        state.photos.filter { it.yearsAgo != null }.sortedBy { it.yearsAgo }
    }
    val dashboardPhotos = remember(state.photos, onThisDayMemories) {
        (onThisDayMemories + state.photos.filter { it.yearsAgo == null })
            .distinctBy { it.remoteUrl ?: it.id }
            .take(25)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Welcome + Clock & Weather + Slideshow Trigger
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Family Dashboard",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ZkylightColors.TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Active ${state.settings.activeStartHour}:00 â€“ ${state.settings.activeEndHour}:00",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary
                    )
                    if (state.serviceStatuses.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onNavigate(NavDestination.SERVICES) },
                            shape = RoundedCornerShape(999.dp),
                            color = ZkylightColors.Surface,
                            border = BorderStroke(1.dp, ZkylightColors.Border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.serviceStatuses.forEach { svc ->
                                    val dot = when (svc.isOnline) {
                                        true -> Color(0xFF10B981)
                                        false -> Color(0xFFEF4444)
                                        null -> ZkylightColors.AccentGold
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(dot)
                                        )
                                        Text(
                                            text = svc.name.substringBefore(" "),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ZkylightColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.embyLatest.isNotEmpty() || state.bookOrbitLatest.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onOpenWhatsNew() },
                            shape = RoundedCornerShape(999.dp),
                            color = ZkylightColors.PrimarySoft
                        ) {
                            Text(
                                text = "ðŸŽ¬ ${state.embyLatest.size}  ðŸ“š ${state.bookOrbitLatest.size} new",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = ZkylightColors.Primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ClockWeatherPill(
                    weather = state.weather,
                    useFahrenheit = state.settings.useFahrenheit,
                    onRefreshWeather = onRefreshWeather
                )
                Button(
                    onClick = { onStartSlideshow(null) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    Icon(Icons.Default.Slideshow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Slideshow")
                }
            }
        }

        // Main 2-column Dashboard Grid
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left Column: Upcoming Family Calendar + Kids Stars & Open Chores
            Column(
                modifier = Modifier
                    .weight(1.3f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Calendar Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.15f),
                    shape = RoundedCornerShape(20.dp),
                    color = ZkylightColors.Surface,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Today & Upcoming Schedule",
                                style = MaterialTheme.typography.titleLarge,
                                color = ZkylightColors.TextPrimary
                            )
                            TextButton(onClick = { onNavigate(NavDestination.CALENDAR) }) {
                                Text("Full Calendar")
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }

                        state.calendarAuthWarning?.let { warning ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFDC2626).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(NavDestination.SETTINGS) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = warning,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ZkylightColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Reconnect →",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFEF4444)
                                    )
                                }
                            }
                        }

                        if (upcomingEvents.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No upcoming events in the next 3 days.", color = ZkylightColors.TextSecondary)
                            }
                        } else {
                            val dayFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(upcomingEvents, key = { it.id }) { event ->
                                    val member = memberById[event.memberId]
                                    val color = Color(member?.colorHex ?: 0xFF00897B)
                                    val dayLabel = if (event.date == today) "Today" else event.date.format(dayFmt)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = color.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onNavigate(NavDestination.CALENDAR) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(color)
                                                )
                                                Column {
                                                    Text(
                                                        text = event.title,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = ZkylightColors.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${member?.emoji.orEmpty()} ${member?.name.orEmpty()}" +
                                                            if (event.location.isNotBlank()) " â€¢ ${event.location}" else "",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = ZkylightColors.TextSecondary
                                                    )
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = dayLabel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = color
                                                )
                                                Text(
                                                    text = "${formatHourMinute(event.startHour, event.startMinute)} â€“ ${formatHourMinute(event.endHour, event.endMinute)}",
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
                }

                // Kids Stars + Chores for Grabs Summary Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.95f),
                    shape = RoundedCornerShape(20.dp),
                    color = ZkylightColors.Surface,
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kids' Stars & Chores for Grabs",
                                style = MaterialTheme.typography.titleLarge,
                                color = ZkylightColors.TextPrimary
                            )
                            TextButton(onClick = { onNavigate(NavDestination.CHORES) }) {
                                Text("Open Chores")
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }

                        // Compact 4-kid strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            kids.forEach { kid ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onNavigate(NavDestination.CHORES) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(kid.colorHex).copy(alpha = 0.12f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        MemberAvatar(kid, size = 30.dp)
                                        Column {
                                            Text(
                                                text = kid.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ZkylightColors.TextPrimary,
                                                maxLines = 1
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Star,
                                                    contentDescription = null,
                                                    tint = ZkylightColors.AccentGold,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${kid.stars}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ZkylightColors.AccentGold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Open chores preview
                        if (openChores.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clickable { onNavigate(NavDestination.CHORES) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No open chores yet â€” tap Open Chores to add jobs for grabs",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ZkylightColors.TextSecondary
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                openChores.take(3).forEach { chore ->
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onNavigate(NavDestination.CHORES) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = ZkylightColors.SurfaceMuted
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = chore.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ZkylightColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "+${chore.stars} â­ â€¢ Open",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ZkylightColors.Primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Right Column: "On This Day" Memory + Pinned Google Keep List
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Swipeable & Auto-Rotating Immich Photos / Memories Carousel Card (same swipe experience as Lists & Art!)
                val photoCount = dashboardPhotos.size
                val photoCircularCount = if (photoCount > 1) photoCount * 1000 else 1
                val initialPhotoCircular = remember(photoCount) {
                    if (photoCount > 1) {
                        val mid = photoCircularCount / 2
                        mid - (mid % photoCount)
                    } else 0
                }
                val photoPagerState = rememberPagerState(
                    initialPage = initialPhotoCircular,
                    pageCount = { photoCircularCount }
                )
                val photoPagerScope = rememberCoroutineScope()

                LaunchedEffect(photoPagerState, photoCount, isActive) {
                    if (!isActive || photoCount <= 1) return@LaunchedEffect
                    while (true) {
                        snapshotFlow { photoPagerState.isScrollInProgress }.first { !it }
                        val pageBeforeWait = photoPagerState.currentPage
                        delay(5_000L)
                        if (!photoPagerState.isScrollInProgress && photoPagerState.currentPage == pageBeforeWait) {
                            val nextPage = (pageBeforeWait + 1) % photoCircularCount
                            try {
                                photoPagerState.animateScrollToPage(nextPage)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                photoPagerState.scrollToPage(nextPage)
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 2.dp
                ) {
                    if (dashboardPhotos.isNotEmpty()) {
                        val currentPhotoLogical = photoPagerState.currentPage % photoCount
                        Box(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = photoPagerState,
                                beyondViewportPageCount = 0,
                                userScrollEnabled = true,
                                modifier = Modifier.fillMaxSize()
                            ) { rawPage ->
                                val item = dashboardPhotos[rawPage % photoCount]
                                PhotoMemoryArtwork(
                                    photo = item,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable { onStartSlideshow(item.id) },
                                    showOverlayText = true,
                                    showYearsAgoBadge = item.yearsAgo != null,
                                    largePresentation = false,
                                    fitMode = SlideshowFitMode.BLUR_FILL
                                )
                            }

                            // Top-right Photos / Memories shortcut badge
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                                    .clickable { onNavigate(NavDestination.PHOTOS) },
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.45f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (onThisDayMemories.isNotEmpty()) "${onThisDayMemories.size} Memories" else "Photos",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }

                            // Bottom-right swipe indicator pills
                            if (photoCount > 1) {
                                val visibleDots = photoCount.coerceAtMost(6)
                                val activeDot = currentPhotoLogical % visibleDots
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(visibleDots) { idx ->
                                        val active = idx == activeDot
                                        Box(
                                            modifier = Modifier
                                                .width(if (active) 20.dp else 8.dp)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    if (active) Color.White
                                                    else Color.White.copy(alpha = 0.42f)
                                                )
                                                .clickable {
                                                    val delta = idx - activeDot
                                                    photoPagerScope.launch {
                                                        photoPagerState.animateScrollToPage(photoPagerState.currentPage + delta)
                                                    }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ZkylightColors.Surface)
                                .clickable { onNavigate(NavDestination.PHOTOS) }
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = ZkylightColors.Primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Family Photos & Memories",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZkylightColors.TextPrimary
                                )
                                Text(
                                    text = "Tap to sync Immich, Google Photos, or Amazon Photos",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZkylightColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                // Swipeable & 4-Second Auto-Rotating Carousel: Pinned Keep List <-> Today's Kids Art (respects module toggles)
                val showLists = state.settings.showListsModule
                val showDrawing = state.settings.showDrawingModule
                val todaysArt = remember(state.drawings, today, showDrawing) {
                    if (showDrawing) state.drawings.filter { it.createdDate == today } else emptyList()
                }
                if (showLists || showDrawing) {
                val listPageCount = if (showLists) 1 else 0
                val artPageCount = if (showDrawing) todaysArt.size.coerceAtLeast(1) else 0
                val logicalPageCount = (listPageCount + artPageCount).coerceAtLeast(1)
                val circularCount = if (logicalPageCount > 1) logicalPageCount * 1000 else 1
                val initialCircularPage = remember(logicalPageCount) {
                    if (logicalPageCount > 1) {
                        val mid = circularCount / 2
                        mid - (mid % logicalPageCount)
                    } else 0
                }
                val listArtPagerState = rememberPagerState(
                    initialPage = initialCircularPage,
                    pageCount = { circularCount }
                )
                val pagerScope = rememberCoroutineScope()
                val currentLogicalPage = listArtPagerState.currentPage % logicalPageCount
                val isArtPage = !showLists || currentLogicalPage >= listPageCount

                // Auto-rotate every 4 seconds between Keep Lists & Today's Kids Art (pauses when hidden or swiping)
                LaunchedEffect(listArtPagerState, logicalPageCount, todaysArt.size, isActive) {
                    if (!isActive || logicalPageCount <= 1 || (showLists && todaysArt.isEmpty())) return@LaunchedEffect
                    while (true) {
                        snapshotFlow { listArtPagerState.isScrollInProgress }.first { !it }
                        val pageBeforeWait = listArtPagerState.currentPage
                        delay(4_000L)
                        if (!listArtPagerState.isScrollInProgress && listArtPagerState.currentPage == pageBeforeWait) {
                            val nextPage = (pageBeforeWait + 1) % circularCount
                            try {
                                listArtPagerState.animateScrollToPage(nextPage)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                listArtPagerState.scrollToPage(nextPage)
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isArtPage) ZkylightColors.Surface else Color(pinnedKeepList?.colorHex ?: 0xFFFFF8E1),
                    border = BorderStroke(1.dp, ZkylightColors.Border),
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Full-card HorizontalPager so swiping left OR right works anywhere on the card
                        HorizontalPager(
                            state = listArtPagerState,
                            beyondViewportPageCount = 0,
                            userScrollEnabled = logicalPageCount > 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) { rawPage ->
                            val page = rawPage % logicalPageCount
                            val pageIsList = showLists && page == 0
                            val artIdx = (page - listPageCount).coerceIn(0, (todaysArt.size - 1).coerceAtLeast(0))
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (pageIsList) {
                                            "ðŸ“Œ ${pinnedKeepList?.title ?: "Google Keep List"}"
                                        } else if (todaysArt.isNotEmpty()) {
                                            val art = todaysArt[artIdx]
                                            val label = art.artistName.ifBlank { "Today's Art" }
                                            "ðŸŽ¨ $label (${artIdx + 1}/${todaysArt.size})"
                                        } else {
                                            "ðŸŽ¨ Today's Kids Art"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (!pageIsList) ZkylightColors.TextPrimary else ZkylightColors.KeepInkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    TextButton(
                                        onClick = {
                                            onNavigate(if (!pageIsList) NavDestination.DRAW else NavDestination.LISTS)
                                        }
                                    ) {
                                        Text(if (!pageIsList) "Draw" else "All Lists")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }

                                if (pageIsList) {
                                    if (pinnedKeepList != null) {
                                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                                            items(pinnedKeepList.items, key = { it.id }) { item ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { onToggleKeepItem(pinnedKeepList.id, item.id) },
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = item.checked,
                                                        onCheckedChange = { onToggleKeepItem(pinnedKeepList.id, item.id) }
                                                    )
                                                    Text(
                                                        text = item.text,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = if (item.checked) ZkylightColors.KeepInkSecondary else ZkylightColors.KeepInkPrimary,
                                                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clickable { onNavigate(NavDestination.LISTS) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "No pinned Keep lists yet â€” swipe for Today's Art or tap All Lists",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ZkylightColors.KeepInkSecondary
                                            )
                                        }
                                    }
                                } else if (todaysArt.isNotEmpty()) {
                                    val art = todaysArt[artIdx]
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { onNavigate(NavDestination.DRAW) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, ZkylightColors.Border)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            val artRequest = remember(art.filePath, art.createdAtMillis) {
                                                ImageRequest.Builder(context)
                                                    .data(File(art.filePath))
                                                    .memoryCacheKey("dash_${art.id}_${art.createdAtMillis}")
                                                    .crossfade(true)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = artRequest,
                                                contentDescription = art.title,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Surface(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(8.dp),
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color.Black.copy(alpha = 0.58f)
                                            ) {
                                                Text(
                                                    text = if (art.artistName.isNotBlank()) "ðŸŽ¨ ${art.artistName} â€¢ Drawn Today" else "ðŸŽ¨ Drawn Today",
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ZkylightColors.SurfaceMuted)
                                            .clickable { onNavigate(NavDestination.DRAW) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Brush,
                                                contentDescription = null,
                                                tint = ZkylightColors.Primary,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Text(
                                                text = "No drawings created today yet",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = ZkylightColors.TextPrimary
                                            )
                                            Text(
                                                text = "Tap to draw â€” today's art will rotate here every 4s!",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ZkylightColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Larger, easy-to-tap pill indicators at bottom of card (shown when swipeable with Today's Art)
                        if (logicalPageCount > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(logicalPageCount.coerceAtMost(6)) { idx ->
                                    val active = currentLogicalPage == idx
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                val delta = idx - currentLogicalPage
                                                pagerScope.launch {
                                                    listArtPagerState.animateScrollToPage(listArtPagerState.currentPage + delta)
                                                }
                                            }
                                            .padding(vertical = 4.dp, horizontal = 2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(if (active) 26.dp else 12.dp)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    if (active) ZkylightColors.Primary
                                                    else ZkylightColors.TextSecondary.copy(alpha = 0.35f)
                                                )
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

        // Always-Visible Compact "New on Emby & BookOrbit" Releases Strip
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
            shape = RoundedCornerShape(16.dp),
            color = ZkylightColors.Surface,
            border = BorderStroke(1.dp, ZkylightColors.Border),
            shadowElevation = 1.dp
        ) {
            val combinedMedia = remember(state.embyLatest, state.bookOrbitLatest) {
                val out = mutableListOf<com.example.zkylight.model.MediaUpdateItem>()
                val maxLen = maxOf(state.embyLatest.size, state.bookOrbitLatest.size)
                for (i in 0 until maxLen) {
                    if (i < state.embyLatest.size) out += state.embyLatest[i]
                    if (i < state.bookOrbitLatest.size) out += state.bookOrbitLatest[i]
                }
                out
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.width(155.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "New Releases",
                            style = MaterialTheme.typography.titleMedium,
                            color = ZkylightColors.TextPrimary
                        )
                        IconButton(
                            onClick = onRefreshMedia,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Emby & BookOrbit",
                                tint = ZkylightColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "ðŸŽ¬ ${state.embyLatest.size} Emby â€¢ ðŸ“š ${state.bookOrbitLatest.size} Books",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZkylightColors.TextSecondary
                    )
                    Text(
                        text = "View All â†’",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZkylightColors.Primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onOpenWhatsNew() }
                    )
                }

                if (combinedMedia.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onOpenWhatsNew() },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = state.mediaSyncStatusText.ifBlank {
                                "Syncing latest Emby movies & BookOrbit books..."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(
                            items = combinedMedia.take(12),
                            key = { it.id },
                            contentType = { "dashboard_media_chip" }
                        ) { item ->
                            Surface(
                                modifier = Modifier
                                    .width(210.dp)
                                    .fillMaxHeight()
                                    .clickable { onOpenWhatsNew() },
                                shape = RoundedCornerShape(12.dp),
                                color = ZkylightColors.SurfaceMuted,
                                border = BorderStroke(1.dp, ZkylightColors.Border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF1E293B)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!item.posterUrl.isNullOrBlank()) {
                                            val req = remember(item.posterUrl, state.settings.bookOrbitApiKey) {
                                                ImageRequest.Builder(context)
                                                    .data(item.posterUrl)
                                                    .size(140, 200)
                                                    .apply {
                                                        if (item.source == MediaSource.BOOKORBIT && state.settings.bookOrbitApiKey.isNotBlank()) {
                                                            addHeader("Authorization", "Bearer ${state.settings.bookOrbitApiKey}")
                                                            addHeader("X-Api-Key", state.settings.bookOrbitApiKey)
                                                        }
                                                    }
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
                                                tint = Color.White.copy(alpha = 0.7f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ZkylightColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (item.source == MediaSource.EMBY) "Emby â€¢ ${item.badge}" else "BookOrbit â€¢ ${item.badge}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ZkylightColors.Primary,
                                            maxLines = 1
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
                    }
                }
            }
        }
    }
}
