package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AlarmEntity
import com.example.data.local.AppPreferences
import com.example.data.local.NoteEntity
import com.example.data.repository.WakeMotionRepository
import com.example.domain.model.AlarmCategory
import com.example.domain.model.RecurrenceType
import com.example.domain.model.ReminderPriority
import com.example.domain.model.ReminderSortOption
import com.example.domain.model.ReminderType
import com.example.ui.components.AutoScrollSelectionRow
import com.example.ui.components.BentoCard
import com.example.ui.components.DotMatrixText
import com.example.ui.components.NothingSelectionChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.AnimatedNothingDialog
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.sharedElementContainer
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ReminderSection(val title: String) {
    NEXT_ALARM("NEXT ALARM"),
    SNOOZED("SNOOZED"),
    OVERDUE("OVERDUE"),
    TODAY("TODAY"),
    TOMORROW("TOMORROW"),
    UPCOMING("UPCOMING"),
    RECURRING("RECURRING"),
    COMPLETED("COMPLETED"),
    DISABLED("DISABLED")
}

@Composable
fun AlarmsListScreen(
    alarms: List<AlarmEntity>,
    notes: List<NoteEntity>,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onAddAlarm: () -> Unit,
    onEditAlarm: (Long) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onCompleteAlarm: (AlarmEntity) -> Unit,
    onReschedulePlus1h: (AlarmEntity) -> Unit,
    onDuplicateAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onCreateQuickTimer: (Int, String) -> Unit,
    onOpenHistory: () -> Unit,
    activeRingingAlarmId: Long? = null
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(ReminderSortOption.TIME) }
    var categoryFilter by remember { mutableStateOf<AlarmCategory?>(null) }
    var typeFilter by remember { mutableStateOf<ReminderType?>(null) }
    var calendarMode by remember { mutableStateOf(false) }
    var selectedCalendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }
    var showQuickTimerDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = searchExpanded) {
        searchExpanded = false
        searchQuery = ""
    }

    val notesById = remember(notes) { notes.associateBy { it.id } }
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val todayDate = LocalDate.now(zone)
    val tomorrowDate = todayDate.plusDays(1)

    val filteredSorted = remember(alarms, searchQuery, sortOption, categoryFilter, typeFilter) {
        val base = alarms.filter { alarm ->
            val matchCat = categoryFilter == null || alarm.category == categoryFilter
            val matchType = typeFilter == null || alarm.reminderType == typeFilter
            val note = alarm.noteId?.let { notesById[it] }
            val matchQuery = searchQuery.isBlank() ||
                alarm.label.contains(searchQuery, ignoreCase = true) ||
                alarm.description.contains(searchQuery, ignoreCase = true) ||
                alarm.category.label.contains(searchQuery, ignoreCase = true) ||
                (note != null && !note.isLocked && note.title.contains(searchQuery, ignoreCase = true))
            matchCat && matchType && matchQuery
        }
        when (sortOption) {
            ReminderSortOption.TIME -> base.sortedBy { WakeMotionRepository.computeNextTriggerMillis(it, now) ?: Long.MAX_VALUE }
            ReminderSortOption.PRIORITY -> base.sortedByDescending { it.priority.ordinal }
            ReminderSortOption.TITLE -> base.sortedBy { it.label.lowercase() }
            ReminderSortOption.CREATED -> base.sortedByDescending { it.createdAtMillis }
        }
    }

    val nextAlarmId = remember(filteredSorted) {
        filteredSorted.mapNotNull { a ->
            WakeMotionRepository.computeNextTriggerMillis(a, now)?.let { a.id to it }
        }.minByOrNull { it.second }?.first
    }

    val groupedSections = remember(filteredSorted, nextAlarmId) {
        val map = linkedMapOf<ReminderSection, MutableList<AlarmEntity>>()
        ReminderSection.entries.forEach { map[it] = mutableListOf() }

        filteredSorted.forEach { alarm ->
            val nextTrigger = WakeMotionRepository.computeNextTriggerMillis(alarm, now)
            val triggerDate = nextTrigger?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            val section = when {
                alarm.id == nextAlarmId -> ReminderSection.NEXT_ALARM
                alarm.isCompleted -> ReminderSection.COMPLETED
                !alarm.isEnabled -> ReminderSection.DISABLED
                alarm.snoozedUntilMillis != null && alarm.snoozedUntilMillis > now -> ReminderSection.SNOOZED
                nextTrigger == null && !alarm.isCompleted && alarm.isEnabled -> ReminderSection.OVERDUE
                triggerDate == todayDate -> ReminderSection.TODAY
                triggerDate == tomorrowDate -> ReminderSection.TOMORROW
                alarm.isRepeating() -> ReminderSection.RECURRING
                else -> ReminderSection.UPCOMING
            }
            map[section]?.add(alarm)
        }
        map.filterValues { it.isNotEmpty() }
    }

    var overflowExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.background)
            ) {
                HorizontalDivider(color = palette.borderSubtle)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showQuickTimerDialog = true },
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = palette.cardSecondary,
                                contentColor = palette.textPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(0.42f)
                                .heightIn(min = 50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = palette.accentRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Timer",
                                color = palette.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onAddAlarm,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.heroDarkCard,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(0.58f)
                                .heightIn(min = 50.dp)
                                .testTag("alarms_list_add_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = palette.accentRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "New Alarm",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            ) {
                // Morphing Header: Responsive Top Bar <-> Dedicated Search Field
                AnimatedContent(
                    targetState = searchExpanded,
                    transitionSpec = motion.subtleContentTransform(),
                    label = "reminders_header_search"
                ) { isSearching ->
                    if (isSearching) {
                        val searchFocusRequester = remember { FocusRequester() }
                        LaunchedEffect(Unit) {
                            runCatching { searchFocusRequester.requestFocus() }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    searchExpanded = false
                                    searchQuery = ""
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Close Search",
                                    tint = palette.textPrimary
                                )
                            }
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                placeholder = {
                                    Text(
                                        "Search alarms, categories...",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { }),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(searchFocusRequester)
                            )
                        }
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            val showAllActionsInline = maxWidth >= 380.dp
                            val showCalendarInline = maxWidth >= 336.dp
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("alarms_back_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = palette.textPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    DotMatrixText(
                                        text = "REMINDERS.",
                                        dotSize = 2.8.dp,
                                        dotSpacing = 1.2.dp,
                                        charSpacing = 3.dp,
                                        color = palette.textPrimary,
                                        accentLastDotColor = palette.accentRed,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IconButton(onClick = { searchExpanded = true }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "Search Reminders",
                                            tint = palette.textPrimary
                                        )
                                    }
                                    if (showCalendarInline) {
                                        IconButton(onClick = { calendarMode = !calendarMode }) {
                                            Icon(
                                                imageVector = if (calendarMode) Icons.Rounded.ViewList else Icons.Rounded.CalendarMonth,
                                                contentDescription = if (calendarMode) "List View" else "Calendar View",
                                                tint = if (calendarMode) palette.accentRed else palette.textPrimary
                                            )
                                        }
                                    }
                                    if (showAllActionsInline) {
                                        IconButton(onClick = onOpenHistory) {
                                            Icon(
                                                Icons.Rounded.History,
                                                contentDescription = "Alarm History",
                                                tint = palette.textPrimary
                                            )
                                        }
                                    } else {
                                        Box {
                                            IconButton(onClick = { overflowExpanded = true }) {
                                                Icon(
                                                    Icons.Rounded.MoreVert,
                                                    contentDescription = "More reminder actions",
                                                    tint = palette.textPrimary
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = overflowExpanded,
                                                onDismissRequest = { overflowExpanded = false },
                                                containerColor = palette.cardElevated
                                            ) {
                                                if (!showCalendarInline) {
                                                    DropdownMenuItem(
                                                        text = { Text(if (calendarMode) "List View" else "Calendar View", color = palette.textPrimary) },
                                                        leadingIcon = {
                                                            Icon(
                                                                if (calendarMode) Icons.Rounded.ViewList else Icons.Rounded.CalendarMonth,
                                                                contentDescription = null,
                                                                tint = palette.textPrimary
                                                            )
                                                        },
                                                        onClick = {
                                                            overflowExpanded = false
                                                            calendarMode = !calendarMode
                                                        }
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = { Text("Alarm History", color = palette.textPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Rounded.History, contentDescription = null, tint = palette.textPrimary)
                                                    },
                                                    onClick = {
                                                        overflowExpanded = false
                                                        onOpenHistory()
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Scrollable Sort & Filter chips with auto-scroll to active filter
                val filterChips = remember {
                    buildList<Pair<String, Any>> {
                        ReminderSortOption.entries.forEach { add("sort_${it.name}" to it) }
                        AlarmCategory.entries.forEach { add("cat_${it.name}" to it) }
                        ReminderType.entries.forEach { add("type_${it.name}" to it) }
                    }
                }
                val selectedFilterIndex = remember(sortOption, categoryFilter, typeFilter) {
                    when {
                        typeFilter != null -> filterChips.indexOfFirst { it.second == typeFilter }
                        categoryFilter != null -> filterChips.indexOfFirst { it.second == categoryFilter }
                        else -> filterChips.indexOfFirst { it.second == sortOption }
                    }.coerceAtLeast(0)
                }
                AutoScrollSelectionRow(
                    items = filterChips,
                    selectedIndex = selectedFilterIndex,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    key = { _, pair -> pair.first }
                ) { _, (_, value) ->
                    when (value) {
                        is ReminderSortOption -> {
                            NothingSelectionChip(
                                selected = sortOption == value,
                                onClick = { sortOption = value },
                                label = "Sort: ${value.label}"
                            )
                        }
                        is AlarmCategory -> {
                            NothingSelectionChip(
                                selected = categoryFilter == value,
                                onClick = { categoryFilter = if (categoryFilter == value) null else value },
                                label = value.label,
                                useAccentWhenSelected = true
                            )
                        }
                        is ReminderType -> {
                            NothingSelectionChip(
                                selected = typeFilter == value,
                                onClick = { typeFilter = if (typeFilter == value) null else value },
                                label = value.label,
                                useAccentWhenSelected = true
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                AnimatedContent(
                    targetState = calendarMode,
                    transitionSpec = motion.subtleContentTransform(),
                    modifier = Modifier.weight(1f),
                    label = "reminders_view_switch"
                ) { isCal ->
                    if (isCal) {
                        CalendarRemindersView(
                            month = selectedCalendarMonth,
                            selectedDate = selectedCalendarDate,
                            alarms = filteredSorted,
                            notesById = notesById,
                            preferences = preferences,
                            onMonthChange = { selectedCalendarMonth = it },
                            onSelectDate = { selectedCalendarDate = it },
                            onEditAlarm = onEditAlarm,
                            onToggleAlarm = onToggleAlarm,
                            onCompleteAlarm = onCompleteAlarm,
                            onReschedulePlus1h = onReschedulePlus1h,
                            onDuplicateAlarm = onDuplicateAlarm,
                            onDeleteAlarm = onDeleteAlarm,
                            activeRingingAlarmId = activeRingingAlarmId
                        )
                    } else if (filteredSorted.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AlarmAdd,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Text("No reminders found", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                                Text(
                                    "Create an activity alarm, scheduled reminder, or quick countdown timer.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            groupedSections.forEach { (section, itemsInSec) ->
                                item(key = "sec_${section.name}") {
                                    Text(
                                        text = "${section.title} (${itemsInSec.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (section == ReminderSection.OVERDUE || section == ReminderSection.NEXT_ALARM) palette.accentRed else palette.textSecondary,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                    )
                                }
                                items(itemsInSec, key = { it.id }) { alarm ->
                                    val linkedNote = alarm.noteId?.let { notesById[it] }
                                    AlarmListItemCard(
                                        alarm = alarm,
                                        linkedNote = linkedNote,
                                        use24Hour = preferences.use24HourClock,
                                        reducedMotion = preferences.reducedMotion,
                                        isRingingLocked = alarm.id > 0L && alarm.id == activeRingingAlarmId,
                                        onClick = { onEditAlarm(alarm.id) },
                                        onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                                        onComplete = { onCompleteAlarm(alarm) },
                                        onReschedule1h = { onReschedulePlus1h(alarm) },
                                        onDuplicate = { onDuplicateAlarm(alarm) },
                                        onDelete = { onDeleteAlarm(alarm) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickTimerDialog) {
        QuickCountdownDialog(
            onCreate = { seconds, title ->
                onCreateQuickTimer(seconds, title)
                showQuickTimerDialog = false
            },
            onDismiss = { showQuickTimerDialog = false }
        )
    }
}

@Composable
private fun CalendarRemindersView(
    month: YearMonth,
    selectedDate: LocalDate,
    alarms: List<AlarmEntity>,
    notesById: Map<Long, NoteEntity>,
    preferences: AppPreferences,
    onMonthChange: (YearMonth) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEditAlarm: (Long) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onCompleteAlarm: (AlarmEntity) -> Unit,
    onReschedulePlus1h: (AlarmEntity) -> Unit,
    onDuplicateAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    activeRingingAlarmId: Long? = null
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()

    val scheduledByDate = remember(alarms, month) {
        val map = mutableMapOf<LocalDate, MutableList<AlarmEntity>>()
        alarms.forEach { alarm ->
            val next = WakeMotionRepository.computeNextTriggerMillis(alarm, now)
            val date = next?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
                ?: alarm.specificDateEpochDay?.let { LocalDate.ofEpochDay(it) }
            if (date != null) {
                map.getOrPut(date) { mutableListOf() }.add(alarm)
            }
        }
        map
    }

    val selectedDayAlarms = scheduledByDate[selectedDate].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "calendar_card") {
            BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = palette.textPrimary)
                        }
                        Text(
                            month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = palette.textPrimary)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }

                    AnimatedContent(
                        targetState = month,
                        transitionSpec = {
                            if (!motion.isAnimated) {
                                androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                            } else {
                                val dir = if (targetState >= initialState) 1 else -1
                                (fadeIn(tween(motion.cardInteractionMs)) + slideInHorizontally(tween(motion.cardInteractionMs)) { dir * it / 5 }) togetherWith
                                    (fadeOut(tween(motion.buttonFeedbackMs)) + slideOutHorizontally(tween(motion.buttonFeedbackMs)) { -dir * it / 5 })
                            }
                        },
                        label = "cal_month_grid"
                    ) { activeMonth ->
                        val daysInMonth = activeMonth.lengthOfMonth()
                        val firstDayOffset = activeMonth.atDay(1).dayOfWeek.value % 7
                        val totalCells = firstDayOffset + daysInMonth
                        val rows = (totalCells + 6) / 7
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (r in 0 until rows) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                    for (c in 0 until 7) {
                                        val cellIdx = r * 7 + c
                                        val dayNum = cellIdx - firstDayOffset + 1
                                        if (dayNum in 1..daysInMonth) {
                                            val date = activeMonth.atDay(dayNum)
                                            val isSelected = date == selectedDate
                                            val hasEvents = scheduledByDate[date]?.isNotEmpty() == true
                                            val dayScale by animateFloatAsState(
                                                targetValue = if (isSelected && motion.isAnimated && !motion.reducedMotion) 1.06f else 1f,
                                                animationSpec = motion.snappySpring(),
                                                label = "day_scale_$dayNum"
                                            )
                                            val dayBg by animateColorAsState(
                                                targetValue = if (isSelected) palette.heroDarkCard else Color.Transparent,
                                                animationSpec = motion.uiTween(motion.filterChipMs),
                                                label = "day_bg_$dayNum"
                                            )
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .scale(dayScale)
                                                    .clip(CircleShape)
                                                    .background(dayBg)
                                                    .clickable { onSelectDate(date) },
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    "$dayNum",
                                                    color = if (isSelected) Color.White else palette.textPrimary,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                if (hasEvents) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(palette.accentRed)
                                                    )
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "selected_date_label") {
            Text(
                text = "Scheduled for ${selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentRed
            )
        }

        if (selectedDayAlarms.isEmpty()) {
            item(key = "cal_empty") {
                Text(
                    "No alarms or reminders scheduled on this date.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        } else {
            items(selectedDayAlarms, key = { it.id }) { alarm ->
                AlarmListItemCard(
                    alarm = alarm,
                    linkedNote = alarm.noteId?.let { notesById[it] },
                    use24Hour = preferences.use24HourClock,
                    reducedMotion = preferences.reducedMotion,
                    isRingingLocked = alarm.id > 0L && alarm.id == activeRingingAlarmId,
                    onClick = { onEditAlarm(alarm.id) },
                    onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                    onComplete = { onCompleteAlarm(alarm) },
                    onReschedule1h = { onReschedulePlus1h(alarm) },
                    onDuplicate = { onDuplicateAlarm(alarm) },
                    onDelete = { onDeleteAlarm(alarm) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun AlarmListItemCard(
    alarm: AlarmEntity,
    linkedNote: NoteEntity?,
    use24Hour: Boolean,
    reducedMotion: Boolean,
    isRingingLocked: Boolean = false,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onComplete: () -> Unit,
    onReschedule1h: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val nextTrigger = WakeMotionRepository.computeNextTriggerMillis(alarm)
    val repeatSummary = formatRepeatSummary(alarm)
    var actionsExpanded by remember(alarm.id) { mutableStateOf(false) }

    val activeOpacity by animateFloatAsState(
        targetValue = if (alarm.isEnabled && !alarm.isCompleted) 1f else 0.72f,
        animationSpec = motion.uiTween(motion.toggleMs),
        label = "alarm_opacity_${alarm.id}"
    )

    BentoCard(
        onClick = onClick,
        onLongClick = { actionsExpanded = !actionsExpanded },
        containerColor = palette.cardSecondary,
        reducedMotion = reducedMotion,
        modifier = modifier
            .fillMaxWidth()
            .alpha(activeOpacity)
            .sharedElementContainer("alarm_card_${alarm.id}")
            .testTag("alarm_item_card_${alarm.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = formatAlarmTime(alarm.hour, alarm.minute, use24Hour),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (alarm.isEnabled && !alarm.isCompleted) palette.textPrimary else palette.textSecondary
                        )
                        if (!use24Hour) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = formatAmPmSuffix(alarm.hour),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                    }
                    Text(
                        text = "${alarm.label} · $repeatSummary",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    if (alarm.snoozedUntilMillis != null && alarm.snoozedUntilMillis > System.currentTimeMillis()) {
                        Text(
                            text = "Snoozed · rings ${WakeMotionRepository.formatRemainingTime(alarm.snoozedUntilMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warningAmber
                        )
                    } else if (nextTrigger != null) {
                        Text(
                            text = "Triggers ${WakeMotionRepository.formatRemainingTime(nextTrigger)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentRed
                        )
                    } else if (alarm.isCompleted) {
                        Text("Completed", style = MaterialTheme.typography.labelSmall, color = palette.successGreen)
                    }
                }

                Switch(
                    checked = alarm.isEnabled && !alarm.isCompleted,
                    enabled = !isRingingLocked,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accentRed),
                    modifier = Modifier.testTag("alarm_toggle_${alarm.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isRingingLocked) {
                        StatusPill("RINGING · LOCKED", palette.accentRed, palette.accentRedSoft)
                    }
                    StatusPill(alarm.reminderType.label, palette.textPrimary, palette.background)
                    StatusPill(alarm.category.label, palette.textSecondary, palette.background)
                    if (alarm.priority == ReminderPriority.HIGH || alarm.priority == ReminderPriority.URGENT) {
                        StatusPill(alarm.priority.label, palette.accentRed, palette.accentRedSoft)
                    }
                    if (linkedNote != null) {
                        StatusPill(
                            text = if (linkedNote.isLocked) "Private Note" else linkedNote.title,
                            textColor = palette.textPrimary,
                            backgroundColor = palette.background
                        )
                    }
                }
                IconButton(
                    onClick = { actionsExpanded = !actionsExpanded },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Rounded.MoreHoriz,
                        contentDescription = "Quick actions",
                        tint = if (actionsExpanded) palette.accentRed else palette.textSecondary
                    )
                }
            }

            AnimatedVisibility(
                visible = actionsExpanded,
                enter = fadeIn(motion.uiTween(motion.menuExpandMs)) + expandVertically(motion.uiTween(motion.menuExpandMs)),
                exit = fadeOut(motion.uiTween(motion.buttonFeedbackMs)) + shrinkVertically(motion.uiTween(motion.buttonFeedbackMs))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!alarm.isCompleted) {
                        IconButton(enabled = !isRingingLocked, onClick = onComplete) {
                            Icon(Icons.Rounded.CheckCircleOutline, contentDescription = "Mark Completed", tint = palette.successGreen, modifier = Modifier.size(20.dp))
                        }
                        IconButton(enabled = !isRingingLocked, onClick = onReschedule1h) {
                            Icon(Icons.Rounded.Schedule, contentDescription = "Reschedule +1h", tint = palette.textSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.testTag("duplicate_alarm_${alarm.id}")) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = palette.textSecondary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(enabled = !isRingingLocked, onClick = onDelete, modifier = Modifier.testTag("delete_alarm_${alarm.id}")) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.accentRed, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCountdownDialog(
    onCreate: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWakePalette.current
    var minutes by remember { mutableIntStateOf(5) }
    var title by remember { mutableStateOf("Quick Timer") }

    AnimatedNothingDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Quick Countdown Timer", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Timer Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val durations = remember { listOf(1, 3, 5, 10, 15, 30, 45) }
            AutoScrollSelectionRow(
                items = durations,
                selectedIndex = durations.indexOf(minutes).coerceAtLeast(0),
                key = { _, m -> m }
            ) { _, m ->
                NothingSelectionChip(
                    selected = minutes == m,
                    onClick = { minutes = m },
                    label = "${m}m",
                    unselectedColor = palette.cardSecondary
                )
            }
            Text("Alarm fires in $minutes minute${if (minutes == 1) "" else "s"}", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onCreate(minutes * 60, title.ifBlank { "Countdown Timer" }) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                ) {
                    Text("Start Timer", color = Color.White)
                }
            }
        }
    }
}

fun formatRepeatSummary(alarm: AlarmEntity): String {
    if (alarm.reminderType == ReminderType.COUNTDOWN && alarm.countdownSeconds > 0) {
        return "Countdown (${alarm.countdownSeconds / 60}m)"
    }
    if (alarm.recurrenceType == RecurrenceType.WEEKLY_DAYS && alarm.repeatDaysMask != 0) {
        val labels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        return labels.filterIndexed { idx, _ -> (alarm.repeatDaysMask and (1 shl idx)) != 0 }.joinToString(", ")
    }
    if (alarm.recurrenceType == RecurrenceType.INTERVAL_MINUTES ||
        alarm.recurrenceType == RecurrenceType.INTERVAL_HOURS ||
        alarm.recurrenceType == RecurrenceType.INTERVAL_DAYS
    ) {
        return "Every ${alarm.repeatIntervalValue} ${alarm.recurrenceType.name.substringAfter("INTERVAL_").lowercase()}"
    }
    if (alarm.recurrenceType != RecurrenceType.ONCE) {
        return alarm.recurrenceType.label
    }
    alarm.specificDateEpochDay?.let { epoch ->
        return LocalDate.ofEpochDay(epoch).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    }
    return if (alarm.repeatDaysMask == 0) "One-time" else "Repeating"
}
