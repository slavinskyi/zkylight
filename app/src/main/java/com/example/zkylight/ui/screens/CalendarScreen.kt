package com.example.zkylight.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zkylight.model.CalendarEvent
import com.example.zkylight.model.CalendarViewMode
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.SyncStatus
import com.example.zkylight.ui.components.formatHourMinute
import com.example.zkylight.ui.theme.ZkylightColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val HOURS_LIST = (6..22).toList()
private const val CALENDAR_PAGER_BASE_PAGE = 5_000
private const val CALENDAR_PAGER_PAGE_COUNT = 10_000

private fun dateForCalendarPage(
    baseDate: LocalDate,
    mode: CalendarViewMode,
    page: Int
): LocalDate {
    val offset = (page - CALENDAR_PAGER_BASE_PAGE).toLong()
    return when (mode) {
        CalendarViewMode.WEEK, CalendarViewMode.SUMMARY -> baseDate.plusWeeks(offset)
        CalendarViewMode.MONTH -> baseDate.plusMonths(offset)
        CalendarViewMode.DAY -> baseDate.plusDays(offset)
    }
}

private data class EventDialogDraft(
    val existingId: String? = null,
    val externalId: String? = null,
    val googleAccountId: String? = null,
    val googleCalendarId: String? = null,
    val isReadOnly: Boolean = false,
    val date: LocalDate,
    val startHour: Int,
    val startMinute: Int = 0,
    val endHour: Int,
    val endMinute: Int = 0,
    val title: String = "",
    val memberId: String = "family",
    val location: String = "",
    val notes: String = ""
)

@Composable
fun CalendarScreen(
    members: List<FamilyMember>,
    events: List<CalendarEvent>,
    viewMode: CalendarViewMode,
    onViewModeChange: (CalendarViewMode) -> Unit,
    isSyncing: Boolean = false,
    calendarAuthWarning: String? = null,
    onOpenSettings: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onUpsertEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var baseAnchorDate by remember { mutableStateOf(LocalDate.now()) }
    var activePagerMode by remember { mutableStateOf(viewMode) }
    val pagerState = rememberPagerState(
        initialPage = CALENDAR_PAGER_BASE_PAGE,
        pageCount = { CALENDAR_PAGER_PAGE_COUNT }
    )
    val coroutineScope = rememberCoroutineScope()

    // Preserve the exact date the user was viewing when switching between Week / Summary / Month / Day
    LaunchedEffect(viewMode) {
        if (viewMode != activePagerMode) {
            val currentViewed = dateForCalendarPage(baseAnchorDate, activePagerMode, pagerState.currentPage)
            baseAnchorDate = currentViewed
            activePagerMode = viewMode
            pagerState.scrollToPage(CALENDAR_PAGER_BASE_PAGE)
        }
    }

    val anchorDate = dateForCalendarPage(baseAnchorDate, activePagerMode, pagerState.currentPage)
    var selectedMemberIds by remember(members) { mutableStateOf(members.map { it.id }.toSet()) }
    var activeDraft by remember { mutableStateOf<EventDialogDraft?>(null) }

    val memberById = remember(members) { members.associateBy { it.id } }
    val filteredEvents = remember(events, selectedMemberIds) {
        events.filter { it.memberId in selectedMemberIds }
    }

    fun openNewEventForSlot(date: LocalDate, hour: Int) {
        val clampedStart = hour.coerceIn(0, 22)
        activeDraft = EventDialogDraft(
            date = date,
            startHour = clampedStart,
            endHour = (clampedStart + 1).coerceAtMost(23),
            memberId = if (selectedMemberIds.size == 1) selectedMemberIds.first() else "family"
        )
    }

    fun openEditEvent(event: CalendarEvent) {
        activeDraft = EventDialogDraft(
            existingId = event.id,
            externalId = event.externalId,
            googleAccountId = event.googleAccountId,
            googleCalendarId = event.googleCalendarId,
            isReadOnly = event.isReadOnly,
            date = event.date,
            startHour = event.startHour,
            startMinute = event.startMinute,
            endHour = event.endHour,
            endMinute = event.endMinute,
            title = event.title,
            memberId = event.memberId,
            location = event.location,
            notes = event.notes
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header: Period navigation + View Mode toggle + hint
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = periodTitle(anchorDate, activePagerMode),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ZkylightColors.TextPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        baseAnchorDate = LocalDate.now()
                        coroutineScope.launch {
                            if (kotlin.math.abs(pagerState.currentPage - CALENDAR_PAGER_BASE_PAGE) <= 2) {
                                pagerState.animateScrollToPage(CALENDAR_PAGER_BASE_PAGE)
                            } else {
                                pagerState.scrollToPage(CALENDAR_PAGER_BASE_PAGE)
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Today")
                }
                IconButton(onClick = {
                    val target = (pagerState.currentPage - 1).coerceAtLeast(0)
                    coroutineScope.launch { pagerState.animateScrollToPage(target) }
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
                }
                IconButton(onClick = {
                    val target = (pagerState.currentPage + 1).coerceAtMost(CALENDAR_PAGER_PAGE_COUNT - 1)
                    coroutineScope.launch { pagerState.animateScrollToPage(target) }
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSyncing) "Syncing" else "Sync")
                }

                SingleChoiceSegmentedButtonRow {
                    val modes = listOf(
                        CalendarViewMode.WEEK to "Week",
                        CalendarViewMode.SUMMARY to "Summary",
                        CalendarViewMode.MONTH to "Month",
                        CalendarViewMode.DAY to "Day"
                    )
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = viewMode == mode,
                            onClick = { onViewModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size)
                        ) {
                            Text(label)
                        }
                    }
                }
            }
        }

        // Family Member Color Filter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val allSelected = selectedMemberIds.size == members.size
            FilterChip(
                selected = allSelected,
                onClick = {
                    selectedMemberIds = if (allSelected) emptySet() else members.map { it.id }.toSet()
                },
                label = { Text("All Calendars") }
            )
            members.forEach { member ->
                val isSelected = member.id in selectedMemberIds
                val chipColor = Color(member.colorHex)
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        selectedMemberIds = if (isSelected) {
                            selectedMemberIds - member.id
                        } else {
                            selectedMemberIds + member.id
                        }
                    },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color.White else chipColor)
                        )
                    },
                    label = { Text("${member.emoji} ${member.name}") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = chipColor,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        // Visible Token Expiration / Auth Error Banner (clears automatically once reconnected)
        calendarAuthWarning?.let { warning ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFDC2626).copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onOpenSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Reconnect in Settings", color = Color.White)
                    }
                }
            }
        }

        // Main Calendar Grid (swipe left / right to browse forward & backward across weeks, months, or days)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = ZkylightColors.Surface,
            shadowElevation = 2.dp
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageDate = dateForCalendarPage(baseAnchorDate, activePagerMode, page)
                when (activePagerMode) {
                    CalendarViewMode.WEEK -> WeekGridView(
                        anchorDate = pageDate,
                        events = filteredEvents,
                        memberById = memberById,
                        onSlotClick = ::openNewEventForSlot,
                        onEventClick = ::openEditEvent
                    )

                    CalendarViewMode.SUMMARY -> WeekSummaryView(
                        anchorDate = pageDate,
                        events = filteredEvents,
                        memberById = memberById,
                        onAddForDay = { clickedDate -> openNewEventForSlot(clickedDate, 10) },
                        onEventClick = ::openEditEvent
                    )

                    CalendarViewMode.MONTH -> MonthGridView(
                        anchorDate = pageDate,
                        events = filteredEvents,
                        memberById = memberById,
                        onDayClick = { clickedDate ->
                            openNewEventForSlot(clickedDate, 10)
                        },
                        onOpenDayGrid = { clickedDate ->
                            baseAnchorDate = clickedDate
                            activePagerMode = CalendarViewMode.DAY
                            coroutineScope.launch { pagerState.scrollToPage(CALENDAR_PAGER_BASE_PAGE) }
                            onViewModeChange(CalendarViewMode.DAY)
                        },
                        onEventClick = ::openEditEvent
                    )

                    CalendarViewMode.DAY -> DayGridView(
                        date = pageDate,
                        events = filteredEvents.filter { it.date == pageDate },
                        memberById = memberById,
                        onSlotClick = { hour -> openNewEventForSlot(pageDate, hour) },
                        onEventClick = ::openEditEvent
                    )
                }
            }
        }
    }

    activeDraft?.let { draft ->
        EventEditorDialog(
            draft = draft,
            members = members,
            onDismiss = { activeDraft = null },
            onSave = { updated ->
                onUpsertEvent(updated)
                activeDraft = null
            },
            onDelete = if (draft.existingId != null) {
                {
                    onDeleteEvent(draft.existingId)
                    activeDraft = null
                }
            } else {
                null
            }
        )
    }
}

private fun periodTitle(date: LocalDate, mode: CalendarViewMode): String = when (mode) {
    CalendarViewMode.WEEK, CalendarViewMode.SUMMARY -> {
        val start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val end = start.plusDays(6)
        val fmt = DateTimeFormatter.ofPattern("MMM d")
        "${start.format(fmt)} – ${end.format(fmt)}, ${end.year}"
    }
    CalendarViewMode.MONTH -> date.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    CalendarViewMode.DAY -> date.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy"))
}

@Composable
private fun WeekSummaryView(
    anchorDate: LocalDate,
    events: List<CalendarEvent>,
    memberById: Map<String, FamilyMember>,
    onAddForDay: (LocalDate) -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    val weekStart = remember(anchorDate) {
        anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    }
    val days = remember(weekStart) { (0..6).map { weekStart.plusDays(it.toLong()) } }
    val today = remember { LocalDate.now() }
    val dayFmt = remember { DateTimeFormatter.ofPattern("MMM d") }
    // Pre-group once O(N) instead of filtering 7 times during composition
    val eventsByDate = remember(events) {
        events.groupBy { it.date }.mapValues { (_, list) ->
            list.sortedBy { it.startHour * 60 + it.startMinute }
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        days.forEach { day ->
            val isToday = day == today
            val dayEvents = eventsByDate[day].orEmpty()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .border(0.5.dp, ZkylightColors.Border)
                    .background(
                        if (isToday) ZkylightColors.PrimarySoft.copy(alpha = 0.25f)
                        else Color.Transparent
                    )
            ) {
                // Day header + quick add
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isToday) ZkylightColors.PrimarySoft else ZkylightColors.SurfaceMuted)
                        .clickable { onAddForDay(day) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isToday) ZkylightColors.Primary else ZkylightColors.TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = day.format(dayFmt),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isToday) ZkylightColors.Primary else ZkylightColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ZkylightColors.Surface,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add event",
                                tint = ZkylightColors.Primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = ZkylightColors.Border)

                // Stacked events summary list (no time grid)
                if (dayEvents.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onAddForDay(day) }
                            .padding(10.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Text(
                            text = "No events",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.TextSecondary.copy(alpha = 0.55f),
                            modifier = Modifier.padding(top = 14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onAddForDay(day) },
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = dayEvents,
                            key = { it.id },
                            contentType = { "summary_event" }
                        ) { event ->
                            val member = memberById[event.memberId]
                            val color = if (event.id.startsWith("orthocal_julian_")) {
                                Color(0xFFB45309)
                            } else {
                                Color(member?.colorHex ?: 0xFF00897B)
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEventClick(event) },
                                shape = RoundedCornerShape(10.dp),
                                color = color.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = color
                                    ) {
                                        Text(
                                            text = if (event.isAllDay) {
                                                "All Day"
                                            } else {
                                                "${formatHourMinute(event.startHour, event.startMinute)} – ${formatHourMinute(event.endHour, event.endMinute)}"
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ZkylightColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${member?.emoji.orEmpty()} ${member?.name.orEmpty()}")
                                            if (event.location.isNotBlank()) {
                                                append(" • ${event.location}")
                                            }
                                        },
                                        fontSize = 11.sp,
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

@Composable
private fun WeekGridView(
    anchorDate: LocalDate,
    events: List<CalendarEvent>,
    memberById: Map<String, FamilyMember>,
    onSlotClick: (LocalDate, Int) -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    val weekStart = remember(anchorDate) {
        anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    }
    val days = remember(weekStart) { (0..6).map { weekStart.plusDays(it.toLong()) } }
    val today = remember { LocalDate.now() }

    // Pre-index all-day events + timed events by (date -> startHour) ONCE O(N) instead of O(119 * N) per frame
    val allDayByDate = remember(events) {
        events.filter { it.isAllDay }.groupBy { it.date }
    }
    val hasAnyAllDayInWeek = remember(allDayByDate, days) {
        days.any { allDayByDate[it].orEmpty().isNotEmpty() }
    }
    val startIndex = remember(events) {
        events.filterNot { it.isAllDay }.groupBy { it.date }.mapValues { (_, list) -> list.groupBy { it.startHour } }
    }
    val continuationIndex = remember(events) {
        val map = mutableMapOf<LocalDate, MutableMap<Int, CalendarEvent>>()
        events.filterNot { it.isAllDay }.forEach { ev ->
            if (ev.endHour > ev.startHour + 1) {
                val dateMap = map.getOrPut(ev.date) { mutableMapOf() }
                for (h in (ev.startHour + 1) until ev.endHour) {
                    dateMap.putIfAbsent(h, ev)
                }
            }
        }
        map
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Day column headers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ZkylightColors.SurfaceMuted)
                .padding(vertical = 10.dp)
        ) {
            Box(modifier = Modifier.width(68.dp))
            days.forEach { day ->
                val isToday = day == today
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isToday) ZkylightColors.Primary else ZkylightColors.TextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isToday) ZkylightColors.Primary else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isToday) Color.White else ZkylightColors.TextPrimary
                        )
                    }
                }
            }
        }

        // All-Day Row (Orthodox feasts, holidays, and all-day Google Calendar events)
        if (hasAnyAllDayInWeek) {
            HorizontalDivider(color = ZkylightColors.Border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ZkylightColors.SurfaceMuted.copy(alpha = 0.55f))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.width(68.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ALL DAY",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZkylightColors.TextSecondary
                    )
                }
                days.forEach { day ->
                    val dayAllDay = allDayByDate[day].orEmpty()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        dayAllDay.take(2).forEach { ev ->
                            val color = if (ev.id.startsWith("orthocal_julian_")) {
                                Color(0xFFB45309)
                            } else {
                                Color(memberById[ev.memberId]?.colorHex ?: 0xFF00897B)
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEventClick(ev) },
                                shape = RoundedCornerShape(6.dp),
                                color = color
                            ) {
                                Text(
                                    text = ev.title,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = ZkylightColors.Border)

        // Virtualized LazyColumn instead of eager Column.verticalScroll (instant tab switching!)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(
                items = HOURS_LIST,
                key = { hour -> hour },
                contentType = { "week_hour_row" }
            ) { hour ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(68.dp)
                            .fillMaxHeight()
                            .padding(end = 8.dp, top = 4.dp),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        Text(
                            text = formatHourMinute(hour, 0),
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }

                    days.forEach { day ->
                        val slotEvents = startIndex[day]?.get(hour).orEmpty()
                        val cont = if (slotEvents.isEmpty()) continuationIndex[day]?.get(hour) else null

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .border(0.5.dp, ZkylightColors.Border)
                                .background(
                                    if (day == today) ZkylightColors.PrimarySoft.copy(alpha = 0.22f)
                                    else Color.Transparent
                                )
                                .clickable { onSlotClick(day, hour) }
                                .padding(2.dp)
                        ) {
                            if (slotEvents.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    slotEvents.take(2).forEach { event ->
                                        val member = memberById[event.memberId]
                                        val color = Color(member?.colorHex ?: 0xFF00897B)
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onEventClick(event) },
                                            shape = RoundedCornerShape(6.dp),
                                            color = color
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)) {
                                                Text(
                                                    text = event.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${formatHourMinute(event.startHour, event.startMinute)}–${formatHourMinute(event.endHour, event.endMinute)}",
                                                    fontSize = 10.sp,
                                                    color = Color.White.copy(alpha = 0.9f),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (cont != null) {
                                val member = memberById[cont.memberId]
                                val color = Color(member?.colorHex ?: 0xFF00897B)
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(color.copy(alpha = 0.22f))
                                        .clickable { onEventClick(cont) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "↳ ${cont.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = color,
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

@Composable
private fun MonthGridView(
    anchorDate: LocalDate,
    events: List<CalendarEvent>,
    memberById: Map<String, FamilyMember>,
    onDayClick: (LocalDate) -> Unit,
    onOpenDayGrid: (LocalDate) -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    val yearMonth = remember(anchorDate) { YearMonth.from(anchorDate) }
    val firstOfMonth = remember(yearMonth) { yearMonth.atDay(1) }
    val gridStart = remember(firstOfMonth) {
        firstOfMonth.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    }
    val cells = remember(gridStart) { (0 until 42).map { gridStart.plusDays(it.toLong()) } }
    val today = remember { LocalDate.now() }
    val dayHeaders = remember { listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT") }
    val eventsByDate = remember(events) {
        events.groupBy { it.date }.mapValues { (_, list) ->
            list.sortedBy { it.startHour * 60 + it.startMinute }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ZkylightColors.SurfaceMuted)
                .padding(vertical = 8.dp)
        ) {
            dayHeaders.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = ZkylightColors.TextSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        HorizontalDivider(color = ZkylightColors.Border)

        Column(modifier = Modifier.fillMaxSize()) {
            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    week.forEach { day ->
                        val inCurrentMonth = day.month == yearMonth.month
                        val isToday = day == today
                        val dayEvents = eventsByDate[day].orEmpty()

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .border(0.5.dp, ZkylightColors.Border)
                                .background(
                                    when {
                                        isToday -> ZkylightColors.PrimarySoft.copy(alpha = 0.35f)
                                        !inCurrentMonth -> ZkylightColors.SurfaceMuted.copy(alpha = 0.45f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { onDayClick(day) }
                                .padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(if (isToday) ZkylightColors.Primary else Color.Transparent)
                                        .clickable { onOpenDayGrid(day) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            isToday -> Color.White
                                            inCurrentMonth -> ZkylightColors.TextPrimary
                                            else -> ZkylightColors.TextSecondary.copy(alpha = 0.55f)
                                        },
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add event",
                                    tint = ZkylightColors.TextSecondary.copy(alpha = 0.45f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            dayEvents.take(3).forEach { event ->
                                val color = if (event.id.startsWith("orthocal_julian_")) {
                                    Color(0xFFB45309)
                                } else {
                                    Color(memberById[event.memberId]?.colorHex ?: 0xFF00897B)
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEventClick(event) },
                                    shape = RoundedCornerShape(4.dp),
                                    color = color
                                ) {
                                    Text(
                                        text = if (event.isAllDay) event.title else "${formatHourMinute(event.startHour, event.startMinute)} ${event.title}",
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        fontSize = 10.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (dayEvents.size > 3) {
                                Text(
                                    text = "+${dayEvents.size - 3} more",
                                    fontSize = 10.sp,
                                    color = ZkylightColors.TextSecondary,
                                    modifier = Modifier.clickable { onOpenDayGrid(day) }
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
private fun DayGridView(
    date: LocalDate,
    events: List<CalendarEvent>,
    memberById: Map<String, FamilyMember>,
    onSlotClick: (Int) -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    val allDayEvents = remember(events) { events.filter { it.isAllDay } }
    val eventsByHour = remember(events) { events.filterNot { it.isAllDay }.groupBy { it.startHour } }
    val dateLabel = remember(date) { date.format(DateTimeFormatter.ofPattern("MMM d")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (allDayEvents.isNotEmpty()) {
            item(key = "day_all_day_header", contentType = "day_all_day") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allDayEvents.forEach { event ->
                        val color = if (event.id.startsWith("orthocal_julian_")) {
                            Color(0xFFB45309)
                        } else {
                            Color(memberById[event.memberId]?.colorHex ?: 0xFF00897B)
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEventClick(event) },
                            shape = RoundedCornerShape(10.dp),
                            color = color
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = buildString {
                                            append("All Day")
                                            if (event.location.isNotBlank()) append(" • ${event.location}")
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = "All day",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        items(
            items = HOURS_LIST,
            key = { it },
            contentType = { "day_hour_row" }
        ) { hour ->
            val hourEvents = eventsByHour[hour].orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, ZkylightColors.Border, RoundedCornerShape(10.dp))
                    .clickable { onSlotClick(hour) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatHourMinute(hour, 0),
                    modifier = Modifier.width(84.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = ZkylightColors.TextSecondary
                )
                if (hourEvents.isEmpty()) {
                    Text(
                        text = "Tap to schedule at ${formatHourMinute(hour, 0)} on $dateLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary.copy(alpha = 0.55f)
                    )
                } else {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        hourEvents.forEach { event ->
                            val member = memberById[event.memberId]
                            val color = Color(member?.colorHex ?: 0xFF00897B)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEventClick(event) },
                                shape = RoundedCornerShape(10.dp),
                                color = color
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "${member?.emoji.orEmpty()} ${event.title}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White
                                        )
                                        Text(
                                            text = buildString {
                                                append("${formatHourMinute(event.startHour, event.startMinute)} – ${formatHourMinute(event.endHour, event.endMinute)}")
                                                if (event.location.isNotBlank()) append(" • ${event.location}")
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                    }
                                    Icon(
                                        imageVector = if (event.syncStatus == SyncStatus.SYNCED) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                                        contentDescription = "Sync status",
                                        tint = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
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

@Composable
private fun EventEditorDialog(
    draft: EventDialogDraft,
    members: List<FamilyMember>,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember(draft) { mutableStateOf(draft.title) }
    var selectedMemberId by remember(draft) { mutableStateOf(draft.memberId) }
    var date by remember(draft) { mutableStateOf(draft.date) }
    var startHour by remember(draft) { mutableIntStateOf(draft.startHour) }
    var startMinute by remember(draft) { mutableIntStateOf(draft.startMinute) }
    var durationMinutes by remember(draft) {
        val diff = ((draft.endHour * 60 + draft.endMinute) - (draft.startHour * 60 + draft.startMinute))
            .coerceAtLeast(30)
        mutableIntStateOf(diff)
    }
    var location by remember(draft) { mutableStateOf(draft.location) }

    val totalEnd = (startHour * 60 + startMinute + durationMinutes).coerceAtMost(23 * 60 + 45)
    val computedEndHour = totalEnd / 60
    val computedEndMinute = totalEnd % 60
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (draft.existingId == null) "New Calendar Event" else "Edit Calendar Event")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pre-filled slot summary chip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZkylightColors.PrimarySoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = date.format(dateFmt),
                                style = MaterialTheme.typography.titleMedium,
                                color = ZkylightColors.Primary
                            )
                            Text(
                                text = "${formatHourMinute(startHour, startMinute)} – ${formatHourMinute(computedEndHour, computedEndMinute)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZkylightColors.TextPrimary
                            )
                        }
                        Row {
                            IconButton(onClick = { date = date.minusDays(1) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                            }
                            IconButton(onClick = { date = date.plusDays(1) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event Title") },
                    placeholder = { Text("e.g., Piano recital, Family dinner...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick time adjustment
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Start:", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        onClick = { startHour = (startHour - 1).coerceAtLeast(5) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("-1h") }
                    Text(
                        text = formatHourMinute(startHour, startMinute),
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = { startHour = (startHour + 1).coerceAtMost(22) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("+1h") }
                    OutlinedButton(
                        onClick = { startMinute = if (startMinute == 0) 30 else 0 },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text(if (startMinute == 0) ":00" else ":30") }
                }

                // Duration quick chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Length:", style = MaterialTheme.typography.labelLarge)
                    listOf(30 to "30m", 60 to "1h", 90 to "1.5h", 120 to "2h").forEach { (mins, label) ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = { durationMinutes = mins },
                            label = { Text(label) }
                        )
                    }
                }

                // Family member selector
                Text("Calendar / Family Member", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    members.forEach { member ->
                        val selected = selectedMemberId == member.id
                        val chipColor = Color(member.colorHex)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedMemberId = member.id },
                            color = if (selected) chipColor else ZkylightColors.SurfaceMuted,
                            border = if (selected) null else BorderStroke(1.dp, ZkylightColors.Border),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${member.emoji} ${member.name}",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                color = if (selected) Color.White else ZkylightColors.TextPrimary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location (optional)") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    singleLine = true,
                    enabled = !draft.isReadOnly,
                    modifier = Modifier.fillMaxWidth()
                )
                if (draft.isReadOnly) {
                    Text(
                        text = "This event is synced from a read-only iCal (.ics) feed. Connect a Google Account in Settings → Google Calendar for 2-way editing.",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZkylightColors.TextSecondary
                    )
                }
            }
        },
        confirmButton = {
            if (!draft.isReadOnly) {
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        val event = CalendarEvent(
                            id = draft.existingId ?: java.util.UUID.randomUUID().toString(),
                            title = title.trim(),
                            memberId = selectedMemberId,
                            date = date,
                            startHour = startHour,
                            startMinute = startMinute,
                            endHour = computedEndHour,
                            endMinute = computedEndMinute,
                            location = location.trim(),
                            externalId = draft.externalId,
                            googleAccountId = draft.googleAccountId,
                            googleCalendarId = draft.googleCalendarId,
                            isReadOnly = false
                        )
                        onSave(event)
                    }
                ) {
                    Text(if (draft.existingId == null) "Save & Sync" else "Update Event")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDelete != null && !draft.isReadOnly) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = ZkylightColors.Danger)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(if (draft.isReadOnly) "Close" else "Cancel")
                }
            }
        }
    )
}
