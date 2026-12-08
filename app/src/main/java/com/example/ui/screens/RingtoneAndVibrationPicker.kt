package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarm.AlarmAudioEngine
import com.example.alarm.RingtonePreviewController
import com.example.alarm.SystemAudioChoice
import com.example.data.local.AppPreferences
import com.example.data.local.CustomRingtoneEntity
import com.example.domain.model.BuiltInRingtone
import com.example.domain.model.RingtoneCategory
import com.example.domain.model.RingtoneSourceType
import com.example.domain.model.VibrationPattern
import com.example.ui.components.AutoScrollSelectionRow
import com.example.ui.components.MotionWaveVisualizer
import com.example.ui.components.NothingSelectionChip
import com.example.ui.theme.AnimatedNothingDialog
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.motionClickable
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun RingtoneAndVibrationDialog(
    initialSourceType: RingtoneSourceType,
    initialBuiltInId: String,
    initialCustomId: Long?,
    initialVolumePercent: Int,
    initialVibrationPattern: VibrationPattern,
    initialCustomPulseMs: Int,
    initialCustomPauseMs: Int,
    initialVibrationIntensity: Float,
    customRingtones: List<CustomRingtoneEntity>,
    preferences: AppPreferences,
    previewController: RingtonePreviewController,
    onImportAudioUri: (Uri, (CustomRingtoneEntity) -> Unit) -> Unit,
    onImportSystemSound: (String, String, (CustomRingtoneEntity) -> Unit) -> Unit,
    onSaveCustomRingtone: (CustomRingtoneEntity) -> Unit,
    onDeleteCustomRingtone: (CustomRingtoneEntity) -> Unit,
    onToggleFavoriteBuiltIn: (String) -> Unit,
    onApplySelection: (
        sourceType: RingtoneSourceType,
        builtInId: String,
        customId: Long?,
        vibrationPattern: VibrationPattern,
        customPulseMs: Int,
        customPauseMs: Int,
        vibrationIntensity: Float
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val previewState by previewController.state.collectAsStateWithLifecycle()
    val audioTester = remember(context) { AlarmAudioEngine(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedBuiltInFilter by remember { mutableStateOf<String>("ALL") }

    var sourceType by remember { mutableStateOf(initialSourceType) }
    var builtInId by remember { mutableStateOf(initialBuiltInId) }
    var customId by remember { mutableStateOf(initialCustomId) }
    var vibrationPattern by remember { mutableStateOf(initialVibrationPattern) }
    var customPulseMs by remember { mutableIntStateOf(initialCustomPulseMs) }
    var customPauseMs by remember { mutableIntStateOf(initialCustomPauseMs) }
    var vibeIntensity by remember { mutableFloatStateOf(initialVibrationIntensity) }

    var editingCustomSound by remember { mutableStateOf<CustomRingtoneEntity?>(null) }
    val systemSounds: List<SystemAudioChoice> = remember { previewController.querySystemSounds() }
    val favoritesSet = remember(preferences.favoriteBuiltInRingtoneIds) { preferences.favoriteBuiltInSet() }
    val recentList = remember(preferences.recentRingtoneIds) { preferences.recentRingtoneList() }

    // Active-only audio waveform sample loop (runs ONLY while previewState.isPlaying is true)
    var wavePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(previewState.isPlaying, motion.isAnimated, motion.reducedMotion) {
        if (!previewState.isPlaying) return@LaunchedEffect
        while (true) {
            delay(85L)
            wavePhase += 0.38f
        }
    }
    val waveSamples = remember(wavePhase, previewState.isPlaying, previewState.progress) {
        if (!previewState.isPlaying) List(32) { 0.1f }
        else List(32) { i ->
            val mod = abs(sin((wavePhase + i * 0.42f).toDouble())).toFloat()
            (0.18f + mod * 0.78f).coerceIn(0.1f, 1f)
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportAudioUri(uri) { saved ->
                sourceType = RingtoneSourceType.CUSTOM_STORAGE
                customId = saved.id
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            previewController.stop()
            audioTester.stopVibrationOnly()
        }
    }

    AnimatedNothingDialog(
        onDismissRequest = onDismiss,
        usePlatformDefaultWidth = false,
        maxWidth = 580.dp,
        containerColor = palette.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.88f)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sound & Vibration", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            onApplySelection(
                                sourceType, builtInId, customId,
                                vibrationPattern, customPulseMs, customPauseMs, vibeIntensity
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                    ) {
                        Text("Apply", color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            val tabLabels = remember { listOf("30 Built-In", "Custom / Sys", "Vibration") }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.cardSecondary,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        val pillBg by animateColorAsState(
                            targetValue = if (active) palette.heroDarkCard else Color.Transparent,
                            animationSpec = motion.uiTween(motion.filterChipMs),
                            label = "ringtone_tab_bg_$idx"
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (active) Color.White else palette.textSecondary,
                            animationSpec = motion.uiTween(motion.filterChipMs),
                            label = "ringtone_tab_fg_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedTab = idx }
                                .then(
                                    if (active) Modifier else Modifier
                                )
                                .let { mod ->
                                    if (pillBg != Color.Transparent) {
                                        mod.clip(RoundedCornerShape(14.dp))
                                    } else mod
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = pillBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = pillFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Animated Active Playback Progress + Live Waveform Bar
            AnimatedVisibility(
                visible = previewState.isPlaying || previewState.errorMessage != null,
                enter = fadeIn(motion.uiTween(motion.menuExpandMs)) + expandVertically(motion.uiTween(motion.menuExpandMs)),
                exit = fadeOut(motion.uiTween(motion.buttonFeedbackMs)) + shrinkVertically(motion.uiTween(motion.buttonFeedbackMs))
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardSecondary,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (previewState.errorMessage != null) {
                            Text(previewState.errorMessage!!, style = MaterialTheme.typography.bodyMedium, color = palette.accentRed)
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Preview ${formatDurationMs(previewState.currentPositionMs)} / ${formatDurationMs(previewState.durationMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary
                                )
                                TextButton(onClick = { previewController.stop() }) {
                                    Text("Stop", color = palette.accentRed)
                                }
                            }
                            if (motion.isAnimated && !motion.reducedMotion) {
                                MotionWaveVisualizer(
                                    samples = waveSamples,
                                    activeColor = palette.accentRed,
                                    trackColor = palette.borderSubtle,
                                    modifier = Modifier.fillMaxWidth().height(22.dp)
                                )
                            }
                            Slider(
                                value = previewState.progress,
                                onValueChange = { previewController.seekToFraction(it) },
                                colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = motion.subtleContentTransform(),
                modifier = Modifier.weight(1f),
                label = "ringtone_picker_tabs"
            ) { tab ->
                when (tab) {
                    0 -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                placeholder = { Text("Search 30 built-in tones...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val filterOptions = remember {
                                listOf("ALL" to "All (30)", "FAV" to "Favorites", "RECENT" to "Recent") +
                                    RingtoneCategory.entries.map { it.name to it.label }
                            }
                            AutoScrollSelectionRow(
                                items = filterOptions,
                                selectedIndex = filterOptions.indexOfFirst { it.first == selectedBuiltInFilter }.coerceAtLeast(0),
                                key = { _, pair -> pair.first }
                            ) { _, (key, label) ->
                                NothingSelectionChip(
                                    selected = selectedBuiltInFilter == key,
                                    onClick = { selectedBuiltInFilter = key },
                                    label = label,
                                    unselectedColor = palette.cardSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))

                            val filteredTones = remember(searchQuery, selectedBuiltInFilter, favoritesSet, recentList) {
                                BuiltInRingtone.entries.filter { tone ->
                                    val matchesFilter = when (selectedBuiltInFilter) {
                                        "ALL" -> true
                                        "FAV" -> favoritesSet.contains(tone.id)
                                        "RECENT" -> recentList.contains("builtin:${tone.id}")
                                        else -> tone.category.name == selectedBuiltInFilter
                                    }
                                    val matchesQuery = searchQuery.isBlank() ||
                                        tone.title.contains(searchQuery, ignoreCase = true) ||
                                        tone.category.label.contains(searchQuery, ignoreCase = true)
                                    matchesFilter && matchesQuery
                                }
                            }

                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item(key = "random_ringtone") {
                                    val isRandom = sourceType == RingtoneSourceType.RANDOM_BUILT_IN
                                    val bg by animateColorAsState(
                                        if (isRandom) palette.heroDarkCard else palette.cardSecondary,
                                        motion.uiTween(motion.cardInteractionMs),
                                        label = "rnd_bg"
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = bg,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .motionClickable(performHaptic = true) { sourceType = RingtoneSourceType.RANDOM_BUILT_IN }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.Shuffle,
                                                contentDescription = null,
                                                tint = if (isRandom) palette.accentRed else palette.textPrimary
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Random Built-In Ringtone",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (isRandom) Color.White else palette.textPrimary
                                                )
                                                Text(
                                                    "Rotates automatically across all 30 offline tones",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isRandom) Color(0xFFC8C8D0) else palette.textSecondary
                                                )
                                            }
                                            if (isRandom) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.accentRed)
                                            }
                                        }
                                    }
                                }

                                items(filteredTones, key = { it.id }) { tone ->
                                    val isSelected = sourceType == RingtoneSourceType.BUILT_IN && builtInId == tone.id
                                    val isPlayingThis = previewState.activeKey == "builtin:${tone.id}" && previewState.isPlaying
                                    val isFav = favoritesSet.contains(tone.id)
                                    val rowBg by animateColorAsState(
                                        if (isSelected) palette.heroDarkCard else palette.cardSecondary,
                                        motion.uiTween(motion.cardInteractionMs),
                                        label = "tone_bg_${tone.id}"
                                    )
                                    val favScale by animateFloatAsState(
                                        if (isFav && motion.isAnimated && !motion.reducedMotion) 1.18f else 1f,
                                        motion.snappySpring(),
                                        label = "fav_scale_${tone.id}"
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = rowBg,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem()
                                            .motionClickable(performHaptic = true) {
                                                sourceType = RingtoneSourceType.BUILT_IN
                                                builtInId = tone.id
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = { previewController.toggleBuiltIn(tone, initialVolumePercent) }) {
                                                Icon(
                                                    imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Preview ${tone.title}",
                                                    tint = palette.accentRed
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = tone.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (isSelected) Color.White else palette.textPrimary
                                                )
                                                Text(
                                                    text = tone.category.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isSelected) Color(0xFFB8B8C2) else palette.textSecondary
                                                )
                                            }
                                            IconButton(onClick = {
                                                if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleFavoriteBuiltIn(tone.id)
                                            }) {
                                                Icon(
                                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                    contentDescription = "Favorite",
                                                    tint = if (isFav) palette.warningAmber else palette.textSecondary,
                                                    modifier = Modifier.scale(favScale)
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.accentRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "import_audio") {
                                Button(
                                    onClick = { openDocLauncher.launch(arrayOf("audio/*")) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.heroDarkCard),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                                ) {
                                    Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = palette.accentRed)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Import Audio (MP3, WAV, M4A, OGG)",
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (customRingtones.isNotEmpty()) {
                                item(key = "imported_header") {
                                    Text("Imported Custom Sounds", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                }
                                items(customRingtones, key = { it.id }) { sound ->
                                    val accessible = remember(sound.uriString) { previewController.isUriAccessible(sound.uriString) }
                                    val isSelected = (sourceType == RingtoneSourceType.CUSTOM_STORAGE || sourceType == RingtoneSourceType.SYSTEM_RINGTONE) && customId == sound.id
                                    val playingKey = "custom:${sound.id}"
                                    val isPlaying = previewState.activeKey == playingKey && previewState.isPlaying
                                    val bg by animateColorAsState(
                                        if (isSelected) palette.heroDarkCard else palette.cardSecondary,
                                        motion.uiTween(motion.cardInteractionMs),
                                        label = "custom_bg_${sound.id}"
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = bg,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem()
                                            .motionClickable(performHaptic = true) {
                                                sourceType = sound.sourceType
                                                customId = sound.id
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(onClick = {
                                                    previewController.toggleUri(
                                                        key = playingKey,
                                                        uriString = sound.uriString,
                                                        volumePercent = initialVolumePercent,
                                                        trimStartMs = sound.trimStartMs,
                                                        trimEndMs = sound.trimEndMs,
                                                        loop = sound.loopPlayback
                                                    )
                                                }) {
                                                    Icon(
                                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = "Preview",
                                                        tint = palette.accentRed
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        sound.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = if (isSelected) Color.White else palette.textPrimary
                                                    )
                                                    val trimLabel = if (sound.trimStartMs > 0L || (sound.trimEndMs > 0L && sound.trimEndMs < sound.durationMs)) {
                                                        "Trim ${formatDurationMs(sound.trimStartMs)}-${formatDurationMs(sound.trimEndMs)}"
                                                    } else {
                                                        "Duration ${formatDurationMs(sound.durationMs)}"
                                                    }
                                                    Text(
                                                        trimLabel,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = if (isSelected) Color(0xFFB8B8C2) else palette.textSecondary
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    onSaveCustomRingtone(sound.copy(isFavorite = !sound.isFavorite))
                                                }) {
                                                    Icon(
                                                        imageVector = if (sound.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                        contentDescription = "Favorite",
                                                        tint = if (sound.isFavorite) palette.warningAmber else palette.textSecondary
                                                    )
                                                }
                                                IconButton(onClick = { editingCustomSound = sound }) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Rename & Trim", tint = palette.textSecondary)
                                                }
                                                IconButton(onClick = { onDeleteCustomRingtone(sound) }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = palette.accentRed)
                                                }
                                            }
                                            if (!accessible) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
                                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = palette.warningAmber, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        "File unavailable; built-in fallback will be used.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.warningAmber
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "sys_header") {
                                Text("Device System Sounds", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            }
                            if (systemSounds.isEmpty()) {
                                item(key = "sys_empty") {
                                    Text("No system ringtones discovered on this device.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                }
                            } else {
                                items(systemSounds, key = { it.uriString }) { sys ->
                                    val isPlaying = previewState.activeKey == "sys:${sys.uriString}" && previewState.isPlaying
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.cardSecondary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .motionClickable(performHaptic = true) {
                                                onImportSystemSound(sys.title, sys.uriString) { saved ->
                                                    sourceType = RingtoneSourceType.SYSTEM_RINGTONE
                                                    customId = saved.id
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = {
                                                previewController.toggleUri("sys:${sys.uriString}", sys.uriString, initialVolumePercent)
                                            }) {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Preview",
                                                    tint = palette.accentRed
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(sys.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                                Text(sys.typeLabel, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                            }
                                            Text("Select", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "vibe_intensity_card") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = palette.cardSecondary,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            "Vibration Intensity: ${(vibeIntensity * 100).toInt()}%",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary
                                        )
                                        Slider(
                                            value = vibeIntensity,
                                            onValueChange = { vibeIntensity = it },
                                            valueRange = 0.2f..1f,
                                            colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    audioTester.startVibration(vibrationPattern, customPulseMs, customPauseMs, vibeIntensity, repeat = false)
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.Vibration, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Preview Vibe")
                                            }
                                            OutlinedButton(
                                                onClick = { audioTester.stopVibrationOnly() },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Stop")
                                            }
                                        }
                                    }
                                }
                            }

                            items(VibrationPattern.entries, key = { it.name }) { pat ->
                                val selected = vibrationPattern == pat
                                val rowBg by animateColorAsState(
                                    if (selected) palette.heroDarkCard else palette.cardSecondary,
                                    motion.uiTween(motion.cardInteractionMs),
                                    label = "vibe_bg_${pat.name}"
                                )
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = rowBg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .motionClickable(performHaptic = true) {
                                            vibrationPattern = pat
                                            audioTester.startVibration(pat, customPulseMs, customPauseMs, vibeIntensity, repeat = false)
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                pat.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (selected) Color.White else palette.textPrimary
                                            )
                                            if (selected) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.accentRed)
                                            }
                                        }
                                        AnimatedVisibility(
                                            visible = selected && pat == VibrationPattern.CUSTOM,
                                            enter = fadeIn(motion.uiTween(motion.menuExpandMs)) + expandVertically(motion.uiTween(motion.menuExpandMs)),
                                            exit = fadeOut(motion.uiTween(motion.buttonFeedbackMs)) + shrinkVertically(motion.uiTween(motion.buttonFeedbackMs))
                                        ) {
                                            Column {
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Text("Pulse duration: ${customPulseMs}ms", color = Color(0xFFD0D0D8), style = MaterialTheme.typography.bodyMedium)
                                                Slider(
                                                    value = customPulseMs.toFloat(),
                                                    onValueChange = { customPulseMs = it.toInt() },
                                                    valueRange = 80f..1200f,
                                                    colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
                                                )
                                                Text("Pause duration: ${customPauseMs}ms", color = Color(0xFFD0D0D8), style = MaterialTheme.typography.bodyMedium)
                                                Slider(
                                                    value = customPauseMs.toFloat(),
                                                    onValueChange = { customPauseMs = it.toInt() },
                                                    valueRange = 80f..1200f,
                                                    colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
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

    editingCustomSound?.let { target ->
        CustomRingtoneEditDialog(
            ringtone = target,
            onSave = { updated ->
                onSaveCustomRingtone(updated)
                editingCustomSound = null
            },
            onDismiss = { editingCustomSound = null }
        )
    }
}

@Composable
private fun CustomRingtoneEditDialog(
    ringtone: CustomRingtoneEntity,
    onSave: (CustomRingtoneEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWakePalette.current
    var name by remember(ringtone) { mutableStateOf(ringtone.name) }
    var loop by remember(ringtone) { mutableStateOf(ringtone.loopPlayback) }
    val maxDur = ringtone.durationMs.coerceAtLeast(1000L).toFloat()
    var trimStart by remember(ringtone) { mutableFloatStateOf(ringtone.trimStartMs.toFloat().coerceIn(0f, maxDur)) }
    var trimEnd by remember(ringtone) {
        mutableFloatStateOf(
            if (ringtone.trimEndMs > ringtone.trimStartMs) ringtone.trimEndMs.toFloat().coerceAtMost(maxDur)
            else maxDur
        )
    }

    AnimatedNothingDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Edit Custom Sound", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Ringtone Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Loop Playback", color = palette.textPrimary)
                Switch(
                    checked = loop,
                    onCheckedChange = { loop = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accentRed)
                )
            }
            Text("Start position: ${formatDurationMs(trimStart.toLong())}", color = palette.textSecondary)
            Slider(
                value = trimStart,
                onValueChange = {
                    trimStart = it
                    if (trimEnd <= trimStart + 500f) trimEnd = (trimStart + 500f).coerceAtMost(maxDur)
                },
                valueRange = 0f..(maxDur - 500f).coerceAtLeast(1f)
            )
            Text("End position: ${formatDurationMs(trimEnd.toLong())}", color = palette.textSecondary)
            Slider(
                value = trimEnd,
                onValueChange = { trimEnd = it.coerceAtLeast(trimStart + 500f) },
                valueRange = 0f..maxDur
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            ringtone.copy(
                                name = name.ifBlank { ringtone.name },
                                loopPlayback = loop,
                                trimStartMs = trimStart.toLong(),
                                trimEndMs = trimEnd.toLong()
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                ) {
                    Text("Save", color = Color.White)
                }
            }
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.getDefault(), "%d:%02d", mins, secs)
}
