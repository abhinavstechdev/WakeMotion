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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.AppPinLockGate
import com.example.data.local.AlarmEntity
import com.example.data.local.AppPreferences
import com.example.data.local.NoteEntity
import com.example.domain.model.AlarmCategory
import com.example.domain.model.ChecklistItem
import com.example.domain.model.NoteSurfaceTint
import com.example.ui.components.AutoScrollSelectionRow
import com.example.ui.components.BentoCard
import com.example.ui.components.DotMatrixText
import com.example.ui.components.ExpandableCreationFab
import com.example.ui.components.FabMenuAction
import com.example.ui.components.NothingSelectionChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.AnimatedNothingDialog
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.NothingDotLoader
import com.example.ui.theme.WakeMotionPalette
import com.example.ui.theme.motionClickable
import com.example.ui.theme.sharedElementContainer
import com.example.ui.theme.sharedElementItem
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.roundToInt

private enum class NotesScopeTab(val label: String) {
    ALL("Notes"),
    PINNED("Pinned"),
    FOLDERS("Folders"),
    TAGS("Tags"),
    ARCHIVE("Archive"),
    TRASH("Trash")
}

@Composable
private fun noteTintBackgroundColor(tint: NoteSurfaceTint, palette: WakeMotionPalette): Color {
    val isDark = palette.isDark
    return when (tint) {
        NoteSurfaceTint.DEFAULT -> palette.cardSecondary
        NoteSurfaceTint.SLATE -> if (isDark) Color(0xFF1A1F28) else Color(0xFFE6EAF0)
        NoteSurfaceTint.WARM -> if (isDark) Color(0xFF24201A) else Color(0xFFF0EBE2)
        NoteSurfaceTint.CRIMSON -> if (isDark) Color(0xFF281617) else Color(0xFFF6E7E6)
        NoteSurfaceTint.AMOLED -> if (isDark) Color(0xFF0A0A0C) else Color(0xFFE2E2E6)
    }
}

@Composable
fun NotesListScreen(
    notes: List<NoteEntity>,
    alarms: List<AlarmEntity>,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onCreateNote: (Boolean) -> Unit,
    onCreateReminder: () -> Unit,
    onEditNote: (Long) -> Unit,
    onTogglePin: (NoteEntity) -> Unit,
    onToggleArchive: (NoteEntity) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    onRestoreNote: (NoteEntity) -> Unit,
    onBatchArchive: (List<NoteEntity>) -> Unit,
    onBatchTrash: (List<NoteEntity>) -> Unit,
    onBatchMoveFolder: (List<NoteEntity>, String) -> Unit,
    onBatchAddTag: (List<NoteEntity>, String) -> Unit,
    onToggleGridMode: (Boolean) -> Unit,
    onRecordSearch: (String) -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current

    var query by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var selectedScope by remember { mutableStateOf(NotesScopeTab.ALL) }
    var selectedCategory by remember { mutableStateOf<AlarmCategory?>(null) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var fabExpanded by remember { mutableStateOf(false) }

    val selectedIds = remember { mutableStateListOf<Long>() }
    val inSelectionMode = selectedIds.isNotEmpty()

    var showBatchFolderDialog by remember { mutableStateOf(false) }
    var showBatchTagDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = inSelectionMode || searchExpanded || fabExpanded) {
        when {
            fabExpanded -> fabExpanded = false
            inSelectionMode -> selectedIds.clear()
            searchExpanded -> {
                searchExpanded = false
                query = ""
            }
        }
    }

    val allFolders = remember(notes) {
        notes.filter { !it.isTrashed && it.folderName.isNotBlank() }
            .map { it.folderName }
            .distinct()
            .sorted()
    }
    val allTags = remember(notes) {
        notes.filter { !it.isTrashed }
            .flatMap { it.tagsList() }
            .distinct()
            .sorted()
    }
    val recentSearches = remember(preferences.recentSearchesCsv) {
        preferences.recentSearchesCsv.split("|").map { it.trim() }.filter { it.isNotBlank() }
    }

    val filteredNotes = remember(
        notes, query, selectedScope, selectedCategory, selectedFolder, selectedTag
    ) {
        notes.filter { note ->
            val matchScope = when (selectedScope) {
                NotesScopeTab.ALL -> !note.isArchived && !note.isTrashed
                NotesScopeTab.PINNED -> !note.isArchived && !note.isTrashed && note.isPinned
                NotesScopeTab.FOLDERS -> !note.isTrashed && (selectedFolder == null || note.folderName.equals(selectedFolder, ignoreCase = true))
                NotesScopeTab.TAGS -> !note.isTrashed && (selectedTag == null || note.tagsList().any { it.equals(selectedTag, ignoreCase = true) })
                NotesScopeTab.ARCHIVE -> note.isArchived && !note.isTrashed
                NotesScopeTab.TRASH -> note.isTrashed
            }
            val matchCategory = selectedCategory == null || note.category == selectedCategory
            val matchQuery = query.isBlank() ||
                note.title.contains(query, ignoreCase = true) ||
                note.folderName.contains(query, ignoreCase = true) ||
                note.tagsList().any { it.contains(query, ignoreCase = true) } ||
                (!note.isLocked && note.body.contains(query, ignoreCase = true))
            matchScope && matchCategory && matchQuery
        }.sortedWith(compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAtMillis })
    }

    val selectedNoteObjects = remember(notes, selectedIds.toList()) {
        notes.filter { it.id in selectedIds }
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        floatingActionButton = {
            if (!inSelectionMode) {
                ExpandableCreationFab(
                    expanded = fabExpanded,
                    onToggleExpanded = { fabExpanded = !fabExpanded },
                    actions = listOf(
                        FabMenuAction(
                            label = "Text Note",
                            icon = Icons.AutoMirrored.Rounded.NoteAdd,
                            testTag = "notes_fab_text_note",
                            onClick = {
                                fabExpanded = false
                                onCreateNote(false)
                            }
                        ),
                        FabMenuAction(
                            label = "Checklist",
                            icon = Icons.Rounded.Checklist,
                            testTag = "notes_fab_checklist",
                            onClick = {
                                fabExpanded = false
                                onCreateNote(true)
                            }
                        ),
                        FabMenuAction(
                            label = "Reminder / Alarm",
                            icon = Icons.Rounded.AlarmAdd,
                            testTag = "notes_fab_reminder",
                            onClick = {
                                fabExpanded = false
                                onCreateReminder()
                            }
                        )
                    )
                )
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
                // Header switching smoothly between Normal Top Bar and Batch Selection Bar
                AnimatedContent(
                    targetState = inSelectionMode,
                    transitionSpec = motion.subtleContentTransform(),
                    label = "notes_top_bar"
                ) { selecting ->
                    if (selecting) {
                        Surface(
                            color = palette.heroDarkCard,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { selectedIds.clear() }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = Color.White)
                                }
                                Text(
                                    text = "${selectedIds.size} selected",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    if (selectedIds.size == filteredNotes.size) selectedIds.clear()
                                    else {
                                        selectedIds.clear()
                                        selectedIds.addAll(filteredNotes.map { it.id })
                                    }
                                }) {
                                    Icon(Icons.Rounded.SelectAll, contentDescription = "Select all", tint = Color.White)
                                }
                                IconButton(onClick = { showBatchFolderDialog = true }) {
                                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Move to folder", tint = Color.White)
                                }
                                IconButton(onClick = { showBatchTagDialog = true }) {
                                    Icon(Icons.Rounded.Label, contentDescription = "Add tag", tint = Color.White)
                                }
                                IconButton(onClick = {
                                    onBatchArchive(selectedNoteObjects)
                                    selectedIds.clear()
                                }) {
                                    Icon(Icons.Rounded.Archive, contentDescription = "Archive", tint = Color.White)
                                }
                                IconButton(onClick = {
                                    onBatchTrash(selectedNoteObjects)
                                    selectedIds.clear()
                                }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.accentRed)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("notes_back_button")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                DotMatrixText(
                                    text = "NOTES.",
                                    dotSize = 3.2.dp,
                                    dotSpacing = 1.4.dp,
                                    charSpacing = 4.dp,
                                    color = palette.textPrimary,
                                    accentLastDotColor = palette.accentRed
                                )
                            }
                            IconButton(
                                onClick = {
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) query = ""
                                },
                                modifier = Modifier.testTag("notes_search_toggle")
                            ) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = "Search notes",
                                    tint = if (searchExpanded) palette.accentRed else palette.textPrimary
                                )
                            }
                            IconButton(
                                onClick = { onToggleGridMode(!preferences.noteGridView) },
                                modifier = Modifier.testTag("notes_layout_toggle")
                            ) {
                                Icon(
                                    imageVector = if (preferences.noteGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = if (preferences.noteGridView) "Switch to List view" else "Switch to Grid view",
                                    tint = palette.textPrimary
                                )
                            }
                        }
                    }
                }

                // Expandable Search Field + Recent Searches
                AnimatedVisibility(
                    visible = searchExpanded,
                    enter = fadeIn(motion.uiTween(motion.menuExpandMs)) + expandVertically(motion.uiTween(motion.menuExpandMs)),
                    exit = fadeOut(motion.uiTween(motion.buttonFeedbackMs)) + shrinkVertically(motion.uiTween(motion.buttonFeedbackMs))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            placeholder = { Text("Search titles, tags, folders...") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { if (query.isNotBlank()) onRecordSearch(query) }
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("notes_search_input")
                        )

                        if (recentSearches.isNotEmpty() && query.isBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Recent:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                recentSearches.forEach { past ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = palette.cardSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { query = past }
                                    ) {
                                        Text(
                                            text = past,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Scope Tabs (Notes, Pinned, Folders, Tags, Archive, Trash)
                AutoScrollSelectionRow(
                    items = NotesScopeTab.entries,
                    selectedIndex = NotesScopeTab.entries.indexOf(selectedScope).coerceAtLeast(0),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    key = { _, tab -> tab.name }
                ) { _, tab ->
                    val selected = selectedScope == tab
                    val pillBg by animateColorAsState(
                        if (selected) palette.heroDarkCard else palette.cardSecondary,
                        motion.uiTween(motion.filterChipMs),
                        label = "scope_bg_${tab.name}"
                    )
                    val pillFg by animateColorAsState(
                        if (selected) Color.White else palette.textPrimary,
                        motion.uiTween(motion.filterChipMs),
                        label = "scope_fg_${tab.name}"
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = pillBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .motionClickable(performHaptic = true) {
                                selectedScope = tab
                                if (tab != NotesScopeTab.FOLDERS) selectedFolder = null
                                if (tab != NotesScopeTab.TAGS) selectedTag = null
                            }
                            .testTag("notes_scope_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = tab.label,
                            color = pillFg,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                // Conditional Folder / Tag sub-filter strip
                AnimatedVisibility(visible = selectedScope == NotesScopeTab.FOLDERS && allFolders.isNotEmpty()) {
                    val folderOptions = remember(allFolders) { listOf<String?>(null) + allFolders }
                    AutoScrollSelectionRow(
                        items = folderOptions,
                        selectedIndex = folderOptions.indexOf(selectedFolder).coerceAtLeast(0),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        key = { _, f -> f ?: "__all__" }
                    ) { _, folder ->
                        NothingSelectionChip(
                            selected = selectedFolder == folder,
                            onClick = {
                                selectedFolder = if (folder == null) null else if (selectedFolder == folder) null else folder
                            },
                            label = folder ?: "All Folders",
                            leadingIcon = if (folder != null) Icons.Rounded.FolderOpen else null,
                            unselectedColor = palette.cardSecondary
                        )
                    }
                }

                AnimatedVisibility(visible = selectedScope == NotesScopeTab.TAGS && allTags.isNotEmpty()) {
                    val tagOptions = remember(allTags) { listOf<String?>(null) + allTags }
                    AutoScrollSelectionRow(
                        items = tagOptions,
                        selectedIndex = tagOptions.indexOf(selectedTag).coerceAtLeast(0),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        key = { _, t -> t ?: "__all__" }
                    ) { _, tag ->
                        NothingSelectionChip(
                            selected = selectedTag == tag,
                            onClick = {
                                selectedTag = if (tag == null) null else if (selectedTag == tag) null else tag
                            },
                            label = if (tag == null) "All Tags" else "#$tag",
                            leadingIcon = if (tag != null) Icons.Rounded.Label else null,
                            unselectedColor = palette.cardSecondary
                        )
                    }
                }

                // Category filter chips
                val noteCategoryOptions = remember { listOf<AlarmCategory?>(null) + AlarmCategory.entries }
                AutoScrollSelectionRow(
                    items = noteCategoryOptions,
                    selectedIndex = noteCategoryOptions.indexOf(selectedCategory).coerceAtLeast(0),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    key = { _, cat -> cat?.name ?: "__all__" }
                ) { _, cat ->
                    NothingSelectionChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = if (cat == null) null else if (selectedCategory == cat) null else cat
                        },
                        label = cat?.label ?: "All (${filteredNotes.size})",
                        unselectedColor = palette.cardSecondary
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (filteredNotes.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedScope == NotesScopeTab.TRASH) Icons.Rounded.DeleteOutline else Icons.AutoMirrored.Rounded.NoteAdd,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(52.dp)
                            )
                            Text(
                                text = when (selectedScope) {
                                    NotesScopeTab.TRASH -> "Trash is empty"
                                    NotesScopeTab.ARCHIVE -> "No archived notes"
                                    NotesScopeTab.PINNED -> "No pinned notes"
                                    else -> "No notes match"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                            Text(
                                "Use + to create notes or checklists, or long-press any card for batch actions.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = preferences.noteGridView,
                        transitionSpec = motion.subtleContentTransform(),
                        modifier = Modifier.fillMaxSize(),
                        label = "notes_layout_mode"
                    ) { isGrid ->
                        if (isGrid) {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 92.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalItemSpacing = 12.dp
                            ) {
                                itemsIndexed(filteredNotes, key = { _, n -> n.id }) { _, note ->
                                    NoteSummaryCard(
                                        note = note,
                                        linkedCount = alarms.count { it.noteId == note.id },
                                        selected = note.id in selectedIds,
                                        reducedMotion = preferences.reducedMotion,
                                        isCompactGrid = true,
                                        onClick = {
                                            if (inSelectionMode) {
                                                if (note.id in selectedIds) selectedIds.remove(note.id) else selectedIds.add(note.id)
                                            } else {
                                                if (query.isNotBlank()) onRecordSearch(query)
                                                onEditNote(note.id)
                                            }
                                        },
                                        onLongClick = {
                                            if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (note.id in selectedIds) selectedIds.remove(note.id) else selectedIds.add(note.id)
                                        },
                                        onTogglePin = { onTogglePin(note) },
                                        onToggleArchive = { onToggleArchive(note) },
                                        onDelete = { onDeleteNote(note) },
                                        onRestore = { onRestoreNote(note) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredNotes, key = { it.id }) { note ->
                                    NoteSummaryCard(
                                        note = note,
                                        linkedCount = alarms.count { it.noteId == note.id },
                                        selected = note.id in selectedIds,
                                        reducedMotion = preferences.reducedMotion,
                                        isCompactGrid = false,
                                        onClick = {
                                            if (inSelectionMode) {
                                                if (note.id in selectedIds) selectedIds.remove(note.id) else selectedIds.add(note.id)
                                            } else {
                                                if (query.isNotBlank()) onRecordSearch(query)
                                                onEditNote(note.id)
                                            }
                                        },
                                        onLongClick = {
                                            if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (note.id in selectedIds) selectedIds.remove(note.id) else selectedIds.add(note.id)
                                        },
                                        onTogglePin = { onTogglePin(note) },
                                        onToggleArchive = { onToggleArchive(note) },
                                        onDelete = { onDeleteNote(note) },
                                        onRestore = { onRestoreNote(note) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dim scrim when FAB expanded
            AnimatedVisibility(
                visible = fabExpanded && !inSelectionMode,
                enter = fadeIn(motion.uiTween(motion.menuExpandMs)),
                exit = fadeOut(motion.uiTween(motion.buttonFeedbackMs))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.34f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { fabExpanded = false }
                        )
                )
            }
        }
    }

    if (showBatchFolderDialog) {
        BatchTextPromptDialog(
            title = "Move ${selectedNoteObjects.size} Note(s) to Folder",
            placeholder = "Folder name (e.g. Morning, Work)",
            suggestions = allFolders,
            confirmLabel = "Move",
            onDismiss = { showBatchFolderDialog = false },
            onConfirm = { folder ->
                onBatchMoveFolder(selectedNoteObjects, folder)
                selectedIds.clear()
                showBatchFolderDialog = false
            }
        )
    }

    if (showBatchTagDialog) {
        BatchTextPromptDialog(
            title = "Add Tag to ${selectedNoteObjects.size} Note(s)",
            placeholder = "Tag name (without #)",
            suggestions = allTags,
            confirmLabel = "Apply Tag",
            onDismiss = { showBatchTagDialog = false },
            onConfirm = { tag ->
                onBatchAddTag(selectedNoteObjects, tag.removePrefix("#"))
                selectedIds.clear()
                showBatchTagDialog = false
            }
        )
    }
}

@Composable
private fun NoteSummaryCard(
    note: NoteEntity,
    linkedCount: Int,
    selected: Boolean,
    reducedMotion: Boolean,
    isCompactGrid: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val cardBg = noteTintBackgroundColor(note.surfaceTint, palette)
    val pinAngle by animateFloatAsState(
        targetValue = if (note.isPinned) 0f else 40f,
        animationSpec = motion.snappySpring(),
        label = "pin_rot_${note.id}"
    )

    BentoCard(
        onClick = onClick,
        onLongClick = onLongClick,
        containerColor = cardBg,
        border = if (selected) BorderStroke(2.dp, palette.accentRed) else null,
        reducedMotion = reducedMotion,
        modifier = modifier
            .fillMaxWidth()
            .sharedElementContainer("note_card_${note.id}")
            .testTag("note_card_${note.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (note.isLocked) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Private Note", tint = palette.accentRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                } else if (note.isChecklist) {
                    Icon(Icons.Rounded.Checklist, contentDescription = "Checklist", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = if (isCompactGrid) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .sharedElementItem("note_title_${note.id}")
                )
                if (!note.isTrashed && !isCompactGrid) {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (note.isPinned) "Unpin" else "Pin",
                            tint = if (note.isPinned) palette.accentRed else palette.textSecondary,
                            modifier = Modifier
                                .size(17.dp)
                                .rotate(pinAngle)
                        )
                    }
                    IconButton(onClick = onToggleArchive, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = if (note.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                            contentDescription = if (note.isArchived) "Unarchive" else "Archive",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                if (note.isTrashed) {
                    IconButton(onClick = onRestore, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = palette.successGreen, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (note.isTrashed) Icons.Rounded.DeleteForever else Icons.Rounded.DeleteOutline,
                        contentDescription = if (note.isTrashed) "Delete Permanently" else "Move to Trash",
                        tint = palette.accentRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Locked private note bodies NEVER leak on summary cards or transitions
            if (note.isLocked) {
                Text(
                    text = "Private content hidden & PIN-protected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 2
                )
            } else if (note.isChecklist) {
                val items = note.checklistItems()
                val done = items.count { it.isChecked }
                val ratio = if (items.isEmpty()) 0f else done.toFloat() / items.size.toFloat()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "$done of ${items.size} tasks completed",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    if (items.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = palette.accentRed,
                            trackColor = palette.borderSubtle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            } else if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = if (isCompactGrid) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                if (note.isPinned && isCompactGrid) {
                    StatusPill("Pinned", palette.accentRed, palette.accentRedSoft)
                }
                StatusPill(note.category.label, palette.textPrimary, palette.background)
                if (note.folderName.isNotBlank()) {
                    StatusPill(note.folderName, palette.textSecondary, palette.background)
                }
                note.tagsList().take(2).forEach { tag ->
                    StatusPill("#$tag", palette.textSecondary, palette.background)
                }
                if (linkedCount > 0) {
                    StatusPill(
                        "$linkedCount alarm${if (linkedCount > 1) "s" else ""}",
                        palette.accentRed,
                        palette.accentRedSoft
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchTextPromptDialog(
    title: String,
    placeholder: String,
    suggestions: List<String>,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = LocalWakePalette.current
    var text by remember { mutableStateOf("") }

    AnimatedNothingDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (suggestions.isNotEmpty()) {
                AutoScrollSelectionRow(
                    items = suggestions,
                    selectedIndex = suggestions.indexOfFirst { it.equals(text, ignoreCase = true) }.coerceAtLeast(0),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    key = { _, s -> s }
                ) { _, s ->
                    NothingSelectionChip(
                        selected = text.equals(s, ignoreCase = true),
                        onClick = { text = s },
                        label = s,
                        unselectedColor = palette.cardSecondary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                ) {
                    Text(confirmLabel, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun NoteEditorScreen(
    noteId: Long,
    existingNote: NoteEntity?,
    initialChecklist: Boolean,
    linkedAlarms: List<AlarmEntity>,
    availableFolders: List<String>,
    appLockPin: String,
    use24Hour: Boolean,
    onBack: () -> Unit,
    onSaveNote: (NoteEntity, Boolean) -> Unit,
    onAddReminderForNote: (Long) -> Unit,
    onEditAlarm: (Long) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current

    var unlockedInEditor by remember(existingNote?.id) {
        mutableStateOf(!(existingNote?.isLocked == true && appLockPin.isNotBlank()))
    }

    if (existingNote?.isLocked == true && appLockPin.isNotBlank() && !unlockedInEditor) {
        Box(modifier = Modifier.fillMaxSize()) {
            AppPinLockGate(
                expectedPin = appLockPin,
                title = "Unlock Private Note",
                onUnlocked = { unlockedInEditor = true }
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp)
                    .align(Alignment.TopStart)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
            }
        }
        return
    }

    var title by remember(existingNote) { mutableStateOf(existingNote?.title ?: "") }
    var body by remember(existingNote) { mutableStateOf(existingNote?.body ?: "") }
    val undoStack = remember(existingNote?.id) { mutableStateListOf<String>() }
    val redoStack = remember(existingNote?.id) { mutableStateListOf<String>() }

    var category by remember(existingNote) { mutableStateOf(existingNote?.category ?: AlarmCategory.GENERAL) }
    var isLocked by remember(existingNote) { mutableStateOf(existingNote?.isLocked ?: false) }
    var isChecklist by remember(existingNote, initialChecklist) {
        mutableStateOf(existingNote?.isChecklist ?: initialChecklist)
    }
    var isPinned by remember(existingNote) { mutableStateOf(existingNote?.isPinned ?: false) }
    var folderName by remember(existingNote) { mutableStateOf(existingNote?.folderName ?: "") }
    var surfaceTint by remember(existingNote) { mutableStateOf(existingNote?.surfaceTint ?: NoteSurfaceTint.DEFAULT) }
    val tags = remember(existingNote) {
        mutableStateListOf<String>().apply {
            existingNote?.tagsList()?.let { addAll(it) }
        }
    }

    val checklistItems = remember(existingNote) {
        mutableStateListOf<ChecklistItem>().apply {
            existingNote?.checklistItems()?.let { addAll(it) }
        }
    }
    var newChecklistInput by remember { mutableStateOf("") }
    var newTagInput by remember { mutableStateOf("") }
    var completedCollapsed by remember { mutableStateOf(false) }
    var isSavingIndicator by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }

    val animEditorBg by animateColorAsState(
        targetValue = if (surfaceTint == NoteSurfaceTint.DEFAULT) palette.background else noteTintBackgroundColor(surfaceTint, palette),
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "editor_bg_tint"
    )
    val pinAngle by animateFloatAsState(
        targetValue = if (isPinned) 0f else 40f,
        animationSpec = motion.snappySpring(),
        label = "editor_pin_rot"
    )

    LaunchedEffect(isSavingIndicator) {
        if (isSavingIndicator) {
            delay(500L)
            isSavingIndicator = false
        }
    }

    fun updateBodyWithUndo(newValue: String) {
        if (newValue != body) {
            undoStack.add(body)
            if (undoStack.size > 25) undoStack.removeAt(0)
            redoStack.clear()
            body = newValue
        }
    }

    fun buildCurrentEntity(): NoteEntity = NoteEntity(
        id = existingNote?.id ?: 0L,
        title = title.ifBlank { if (isChecklist) "Untitled Checklist" else "Untitled Note" },
        body = body,
        category = category,
        isLocked = isLocked,
        isChecklist = isChecklist,
        checklistJson = Json.encodeToString(checklistItems.toList()),
        isPinned = isPinned,
        isArchived = existingNote?.isArchived ?: false,
        isTrashed = existingNote?.isTrashed ?: false,
        folderName = folderName.trim(),
        tagsCsv = tags.joinToString(","),
        surfaceTint = surfaceTint,
        updatedAtMillis = System.currentTimeMillis(),
        createdAtMillis = existingNote?.createdAtMillis ?: System.currentTimeMillis()
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (noteId > 0L) Modifier.sharedElementContainer("note_card_$noteId") else Modifier)
            .background(animEditorBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("note_editor_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (existingNote == null) "New Note" else "Edit Note",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    AnimatedVisibility(visible = isSavingIndicator) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NothingDotLoader(active = true, dotSize = 5.dp)
                            Text("Saving...", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }
                }
                IconButton(onClick = {
                    if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isPinned = !isPinned
                }) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (isPinned) "Unpin note" else "Pin note",
                        tint = if (isPinned) palette.accentRed else palette.textSecondary,
                        modifier = Modifier.rotate(pinAngle)
                    )
                }
                Button(
                    onClick = {
                        isSavingIndicator = true
                        onSaveNote(buildCurrentEntity(), true)
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                    modifier = Modifier.testTag("save_note_button")
                ) {
                    Text("Save", color = Color.White)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "title") {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Note title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (noteId > 0L) Modifier.sharedElementItem("note_title_$noteId") else Modifier)
                            .testTag("note_title_input")
                    )
                }

                // Surface tint + Folder + Category
                item(key = "organization") {
                    BentoCard(containerColor = palette.cardSecondary.copy(alpha = 0.88f), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Folder", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                OutlinedButton(
                                    onClick = { showFolderDialog = true },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(folderName.ifBlank { "Assign Folder" })
                                }
                            }

                            Text("Surface Tint", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = NoteSurfaceTint.entries,
                                selectedIndex = NoteSurfaceTint.entries.indexOf(surfaceTint).coerceAtLeast(0),
                                key = { _, t -> t.name }
                            ) { _, tint ->
                                val selected = surfaceTint == tint
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = noteTintBackgroundColor(tint, palette),
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) palette.accentRed else palette.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .motionClickable(performHaptic = true) { surfaceTint = tint }
                                ) {
                                    Text(
                                        text = tint.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }

                            Text("Tags", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                tags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = palette.background,
                                        border = BorderStroke(1.dp, palette.borderSubtle),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { tags.remove(tag) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text("#$tag", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove tag", modifier = Modifier.size(13.dp), tint = palette.textSecondary)
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newTagInput,
                                    onValueChange = { newTagInput = it },
                                    placeholder = { Text("Add tag...") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            val clean = newTagInput.trim().removePrefix("#")
                                            if (clean.isNotBlank() && clean !in tags) tags.add(clean)
                                            newTagInput = ""
                                        }
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val clean = newTagInput.trim().removePrefix("#")
                                        if (clean.isNotBlank() && clean !in tags) tags.add(clean)
                                        newTagInput = ""
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.heroDarkCard),
                                    modifier = Modifier.heightIn(min = 50.dp)
                                ) {
                                    Text("+ Tag", color = Color.White, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                item(key = "category") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Category", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        AutoScrollSelectionRow(
                            items = AlarmCategory.entries,
                            selectedIndex = AlarmCategory.entries.indexOf(category).coerceAtLeast(0),
                            key = { _, c -> c.name }
                        ) { _, cat ->
                            NothingSelectionChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = cat.label,
                                unselectedColor = palette.cardSecondary
                            )
                        }
                    }
                }

                item(key = "privacy_and_mode") {
                    BentoCard(containerColor = palette.cardSecondary.copy(alpha = 0.88f), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    tint = if (isLocked) palette.accentRed else palette.textPrimary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Private / Locked Note", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text(
                                        "Hides note title & contents on lock screen, notifications, history, and cards.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                }
                                Switch(
                                    checked = isLocked,
                                    onCheckedChange = { isLocked = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accentRed)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Checklist, contentDescription = null, tint = palette.textPrimary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Checklist Mode", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text(
                                        "Track interactive tasks, drag to reorder, and attach Checklist Reminders.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                }
                                Switch(
                                    checked = isChecklist,
                                    onCheckedChange = { isChecklist = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accentRed)
                                )
                            }
                        }
                    }
                }

                // Body or Interactive Checklist with rich animations
                item(key = "content_section") {
                    AnimatedContent(
                        targetState = isChecklist,
                        transitionSpec = motion.subtleContentTransform(),
                        label = "editor_mode_switch"
                    ) { checklistActive ->
                        if (checklistActive) {
                            val totalCount = checklistItems.size
                            val doneCount = checklistItems.count { it.isChecked }
                            val progressTarget = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount.toFloat()
                            val animProgress by animateFloatAsState(
                                targetValue = progressTarget,
                                animationSpec = motion.uiTween(motion.cardInteractionMs),
                                label = "checklist_progress"
                            )

                            val uncheckedList = checklistItems.filter { !it.isChecked }
                            val checkedList = checklistItems.filter { it.isChecked }

                            BentoCard(containerColor = palette.cardSecondary.copy(alpha = 0.88f), modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Checklist Items", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                        Text("$doneCount / $totalCount", style = MaterialTheme.typography.labelLarge, color = palette.accentRed)
                                    }

                                    LinearProgressIndicator(
                                        progress = { animProgress },
                                        color = palette.accentRed,
                                        trackColor = palette.borderSubtle,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = newChecklistInput,
                                            onValueChange = { newChecklistInput = it },
                                            placeholder = { Text("Add checklist item...") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                            keyboardActions = KeyboardActions(
                                                onDone = {
                                                    if (newChecklistInput.isNotBlank()) {
                                                        checklistItems.add(
                                                            ChecklistItem(
                                                                id = UUID.randomUUID().toString(),
                                                                text = newChecklistInput.trim(),
                                                                isChecked = false
                                                            )
                                                        )
                                                        newChecklistInput = ""
                                                    }
                                                }
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                if (newChecklistInput.isNotBlank()) {
                                                    checklistItems.add(
                                                        ChecklistItem(
                                                            id = UUID.randomUUID().toString(),
                                                            text = newChecklistInput.trim(),
                                                            isChecked = false
                                                        )
                                                    )
                                                    newChecklistInput = ""
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                                            modifier = Modifier.heightIn(min = 52.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Add item", tint = Color.White)
                                        }
                                    }

                                    if (checklistItems.isEmpty()) {
                                        Text(
                                            "No items added yet.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary
                                        )
                                    } else {
                                        // Active items with smooth checkbox, strikethrough & finger-following drag reorder
                                        uncheckedList.forEach { item ->
                                            val globalIdx = checklistItems.indexOfFirst { it.id == item.id }
                                            if (globalIdx >= 0) {
                                                AnimatedChecklistRow(
                                                    item = item,
                                                    onCheckedChange = { checked ->
                                                        if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        checklistItems[globalIdx] = item.copy(isChecked = checked)
                                                    },
                                                    onMoveDelta = { steps ->
                                                        val target = (globalIdx + steps).coerceIn(0, checklistItems.lastIndex)
                                                        if (target != globalIdx) {
                                                            val moved = checklistItems.removeAt(globalIdx)
                                                            checklistItems.add(target, moved)
                                                        }
                                                    },
                                                    onRemove = { checklistItems.removeAt(globalIdx) }
                                                )
                                            }
                                        }

                                        if (checkedList.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = palette.background.copy(alpha = 0.7f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { completedCollapsed = !completedCollapsed }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        "Completed (${checkedList.size})",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = palette.textSecondary
                                                    )
                                                    Icon(
                                                        imageVector = if (completedCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                                        contentDescription = "Toggle completed tasks",
                                                        tint = palette.textSecondary
                                                    )
                                                }
                                            }

                                            AnimatedVisibility(
                                                visible = !completedCollapsed,
                                                enter = fadeIn(motion.uiTween(motion.menuExpandMs)) + expandVertically(motion.uiTween(motion.menuExpandMs)),
                                                exit = fadeOut(motion.uiTween(motion.buttonFeedbackMs)) + shrinkVertically(motion.uiTween(motion.buttonFeedbackMs))
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    checkedList.forEach { item ->
                                                        val globalIdx = checklistItems.indexOfFirst { it.id == item.id }
                                                        if (globalIdx >= 0) {
                                                            AnimatedChecklistRow(
                                                                item = item,
                                                                onCheckedChange = { checked ->
                                                                    checklistItems[globalIdx] = item.copy(isChecked = checked)
                                                                },
                                                                onMoveDelta = { steps ->
                                                                    val target = (globalIdx + steps).coerceIn(0, checklistItems.lastIndex)
                                                                    if (target != globalIdx) {
                                                                        val moved = checklistItems.removeAt(globalIdx)
                                                                        checklistItems.add(target, moved)
                                                                    }
                                                                },
                                                                onRemove = { checklistItems.removeAt(globalIdx) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Animated Formatting & Undo/Redo Toolbar
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = palette.cardSecondary.copy(alpha = 0.9f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        IconButton(
                                            enabled = undoStack.isNotEmpty(),
                                            onClick = {
                                                if (undoStack.isNotEmpty()) {
                                                    redoStack.add(body)
                                                    body = undoStack.removeAt(undoStack.lastIndex)
                                                }
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                                        }
                                        IconButton(
                                            enabled = redoStack.isNotEmpty(),
                                            onClick = {
                                                if (redoStack.isNotEmpty()) {
                                                    undoStack.add(body)
                                                    body = redoStack.removeAt(redoStack.lastIndex)
                                                }
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = palette.background,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .motionClickable(performHaptic = true) {
                                                    val prefix = if (body.isEmpty() || body.endsWith("\n")) "• " else "\n• "
                                                    updateBodyWithUndo(body + prefix)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text("Bullet", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = palette.background,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .motionClickable(performHaptic = true) {
                                                    val prefix = if (body.isEmpty() || body.endsWith("\n")) "[ ] " else "\n[ ] "
                                                    updateBodyWithUndo(body + prefix)
                                                }
                                        ) {
                                            Text(
                                                text = "[ ] Task",
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = palette.background,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .motionClickable(performHaptic = true) {
                                                    val prefix = if (body.isEmpty() || body.endsWith("\n")) "## " else "\n## "
                                                    updateBodyWithUndo(body + prefix)
                                                }
                                        ) {
                                            Text(
                                                text = "Heading",
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = body,
                                    onValueChange = { updateBodyWithUndo(it) },
                                    label = { Text("Note content") },
                                    minLines = 6,
                                    maxLines = 14,
                                    modifier = Modifier.fillMaxWidth().testTag("note_body_input")
                                )
                            }
                        }
                    }
                }

                // Multiple Reminders & Alarms attached to this Note
                item(key = "attached_reminders") {
                    BentoCard(containerColor = palette.cardSecondary.copy(alpha = 0.88f), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Attached Reminders (${linkedAlarms.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                TextButton(onClick = {
                                    val currentId = existingNote?.id ?: 0L
                                    if (currentId > 0L) {
                                        onSaveNote(buildCurrentEntity(), false)
                                        onAddReminderForNote(currentId)
                                    } else {
                                        onSaveNote(buildCurrentEntity(), false)
                                    }
                                }) {
                                    Icon(Icons.Rounded.AlarmAdd, contentDescription = null, tint = palette.accentRed)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (existingNote == null) "Save & Add" else "Add Reminder", color = palette.accentRed)
                                }
                            }

                            if (linkedAlarms.isEmpty()) {
                                Text(
                                    "Attach one or multiple alarms/reminders to trigger for this note.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            } else {
                                linkedAlarms.forEach { alarm ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.background,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .motionClickable(performHaptic = true) { onEditAlarm(alarm.id) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "${formatAlarmTime(alarm.hour, alarm.minute, use24Hour)} · ${alarm.label}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = palette.textPrimary
                                                )
                                                Text(
                                                    "${alarm.reminderType.label} · ${alarm.recurrenceType.label}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.textSecondary
                                                )
                                            }
                                            Switch(
                                                checked = alarm.isEnabled,
                                                onCheckedChange = { onToggleAlarm(alarm, it) },
                                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accentRed)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showFolderDialog) {
        BatchTextPromptDialog(
            title = "Assign Folder",
            placeholder = "Folder name",
            suggestions = availableFolders,
            confirmLabel = "Save",
            onDismiss = { showFolderDialog = false },
            onConfirm = { f ->
                folderName = f
                showFolderDialog = false
            }
        )
    }
}

@Composable
private fun AnimatedChecklistRow(
    item: ChecklistItem,
    onCheckedChange: (Boolean) -> Unit,
    onMoveDelta: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 48.dp.toPx() }

    var dragOffsetY by remember(item.id) { mutableFloatStateOf(0f) }
    var isDragging by remember(item.id) { mutableStateOf(false) }

    val checkProgress by animateFloatAsState(
        targetValue = if (item.isChecked) 1f else 0f,
        animationSpec = motion.uiTween(motion.checkboxMs),
        label = "check_prog_${item.id}"
    )
    val textColor by animateColorAsState(
        targetValue = if (item.isChecked) palette.textSecondary else palette.textPrimary,
        animationSpec = motion.uiTween(motion.checkboxMs),
        label = "check_color_${item.id}"
    )
    val boxFill by animateColorAsState(
        targetValue = if (item.isChecked) palette.accentRed else Color.Transparent,
        animationSpec = motion.uiTween(motion.checkboxMs),
        label = "check_fill_${item.id}"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                scaleX = if (isDragging && motion.isAnimated) 1.02f else 1f
                scaleY = if (isDragging && motion.isAnimated) 1.02f else 1f
            }
            .clip(RoundedCornerShape(12.dp))
            .background(if (isDragging) palette.cardElevated else Color.Transparent)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Custom Nothing OS Animated Checkbox + Path-drawn Checkmark
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable { onCheckedChange(!item.isChecked) },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(boxFill)
                    .border(
                        width = 1.6.dp,
                        color = if (item.isChecked) palette.accentRed else palette.textSecondary,
                        shape = RoundedCornerShape(6.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (checkProgress > 0.05f) {
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val p1 = Offset(size.width * 0.16f, size.height * 0.52f)
                        val p2 = Offset(size.width * 0.42f, size.height * 0.78f)
                        val p3 = Offset(size.width * 0.84f, size.height * 0.24f)
                        val path = Path().apply {
                            moveTo(p1.x, p1.y)
                            val firstLeg = (checkProgress * 2f).coerceIn(0f, 1f)
                            lineTo(
                                p1.x + (p2.x - p1.x) * firstLeg,
                                p1.y + (p2.y - p1.y) * firstLeg
                            )
                            if (checkProgress > 0.5f) {
                                val secondLeg = ((checkProgress - 0.5f) * 2f).coerceIn(0f, 1f)
                                lineTo(
                                    p2.x + (p3.x - p2.x) * secondLeg,
                                    p2.y + (p3.y - p2.y) * secondLeg
                                )
                            }
                        }
                        drawPath(
                            path = path,
                            color = Color.White,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }

        // Text with smooth animated strikethrough draw
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            Text(
                text = item.text,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                modifier = Modifier.drawWithContent {
                    drawContent()
                    if (checkProgress > 0.02f) {
                        val y = size.height / 2f
                        drawLine(
                            color = textColor,
                            start = Offset(0f, y),
                            end = Offset(size.width * checkProgress, y),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            )
        }

        // Finger-following drag reorder handle
        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = "Reorder checklist item",
            tint = palette.textSecondary,
            modifier = Modifier
                .size(34.dp)
                .padding(6.dp)
                .pointerInputDrag(
                    enabled = true,
                    rowHeightPx = rowHeightPx,
                    onStart = { isDragging = true },
                    onDrag = { dy ->
                        dragOffsetY += dy
                        if (dragOffsetY > rowHeightPx * 0.75f) {
                            onMoveDelta(1)
                            dragOffsetY -= rowHeightPx
                        } else if (dragOffsetY < -rowHeightPx * 0.75f) {
                            onMoveDelta(-1)
                            dragOffsetY += rowHeightPx
                        }
                    },
                    onEnd = {
                        isDragging = false
                        dragOffsetY = 0f
                    }
                )
        )

        IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Remove item", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

private fun Modifier.pointerInputDrag(
    enabled: Boolean,
    rowHeightPx: Float,
    onStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onEnd: () -> Unit
): Modifier = if (!enabled) this else this.pointerInput(rowHeightPx) {
    detectVerticalDragGestures(
        onDragStart = { onStart() },
        onDragEnd = { onEnd() },
        onDragCancel = { onEnd() },
        onVerticalDrag = { change, dragAmount ->
            change.consume()
            onDrag(dragAmount)
        }
    )
}
