package com.znk.offvocal.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.domain.model.PlaybackState
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.i18n.LocaleHelper
import com.znk.offvocal.ui.components.FolderSelectorDialog
import com.znk.offvocal.ui.localizedDescription
import com.znk.offvocal.ui.localizedLabel
import com.znk.offvocal.ui.localizedText
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: KaraokePreferences,
    modelStatus: ModelStatus,
    playbackStateFlow: StateFlow<PlaybackState>,
    allTracks: List<Track>,
    historyCount: Int,
    onOpenStats: () -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onExportFullBackup: () -> Unit,
    onImportFullBackup: () -> Unit,
    onImportM3u: () -> Unit,
    onClearHistory: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onAutoCreateQueuesChange: (Boolean) -> Unit,
    onShowNotifKaraokeChange: (Boolean) -> Unit,
    onMultiArtistChange: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onVolumeNormalizationChange: (Boolean) -> Unit,
    onOpenWidgetSettings: () -> Unit,
    onPickSystemFolder: () -> Unit,
    onRemoveSelectedFolder: (String) -> Unit,
    onPreferAiChange: (Boolean) -> Unit,
    onPresetChange: (LatencyPreset) -> Unit,
    onMinDurationChange: (Int) -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: () -> Unit
) {
    var showFolderDialog by remember { mutableStateOf(false) }
    var showTechDetails by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    val detectedSystemTag = remember {
        LocaleHelper.resolveEffectiveLanguageTag(
            AppLanguage.SYSTEM,
            LocaleHelper.getSystemLocale().toLanguageTag()
        )
    }
    val detectedSystemName = if (detectedSystemTag == "es") {
        stringResource(R.string.settings_language_spanish)
    } else {
        stringResource(R.string.settings_language_english)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Queues & playback section (Musicolet auto-queues, notification button, multi-artist, crossfade, normalization)
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = stringResource(R.string.settings_queues_title),
                style = MaterialTheme.typography.titleMedium
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_auto_queues_title),
                description = stringResource(R.string.settings_auto_queues_desc),
                checked = preferences.autoCreateQueues,
                onCheckedChange = onAutoCreateQueuesChange
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_notif_karaoke_title),
                description = stringResource(R.string.settings_notif_karaoke_desc),
                checked = preferences.showNotificationKaraokeButton,
                onCheckedChange = onShowNotifKaraokeChange
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_multi_artist_title),
                description = stringResource(R.string.settings_multi_artist_desc),
                checked = preferences.multiArtistEnabled,
                onCheckedChange = onMultiArtistChange
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_volume_norm_title),
                description = stringResource(R.string.settings_volume_norm_desc),
                checked = preferences.volumeNormalization,
                onCheckedChange = onVolumeNormalizationChange
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_crossfade_title),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = stringResource(R.string.settings_crossfade_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 2, 4, 6).forEach { sec ->
                        val selected = preferences.crossfadeSec == sec
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer
                                )
                                .clickable { onCrossfadeChange(sec) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (sec == 0) stringResource(R.string.settings_crossfade_off) else "${sec} s",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Home screen widget shortcut (opens the native wallpaper-backed WidgetConfigActivity)
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_widget_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.settings_widget_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onOpenWidgetSettings,
                shape = MaterialTheme.shapes.medium
            ) {
                Text(stringResource(R.string.settings_widget_configure_btn))
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // AI vocal separation section
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.settings_model_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_model_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (modelStatus) {
                is ModelStatus.NotDownloaded -> {
                    Text(
                        text = stringResource(R.string.settings_model_not_downloaded),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onDownloadModel, shape = MaterialTheme.shapes.medium) {
                        Text(stringResource(R.string.settings_model_download))
                    }
                }
                is ModelStatus.Downloading -> {
                    val pct = (modelStatus.progress * 100).toInt()
                    Text(
                        text = stringResource(R.string.settings_model_downloading, modelStatus.fileName, pct),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { modelStatus.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is ModelStatus.Verifying -> {
                    Text(
                        text = stringResource(R.string.settings_model_verifying, modelStatus.fileName),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is ModelStatus.Ready -> {
                    val mb = modelStatus.sizeBytes / (1024.0 * 1024.0)
                    Text(
                        text = stringResource(R.string.settings_model_ready, mb),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = onDeleteModel, shape = MaterialTheme.shapes.medium) {
                        Text(stringResource(R.string.settings_model_delete))
                    }
                }
                is ModelStatus.Error -> {
                    Text(
                        text = stringResource(R.string.settings_model_error, modelStatus.message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onDownloadModel, shape = MaterialTheme.shapes.medium) {
                        Text(stringResource(R.string.settings_model_retry))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_prefer_ai_title),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = stringResource(R.string.settings_prefer_ai_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(checked = preferences.preferAiModel, onCheckedChange = onPreferAiChange)
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Plain-language playback stability preset (replaces technical "RAM buffer")
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.settings_buffer_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_buffer_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            LatencyPreset.ordered.forEach { preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPresetChange(preset) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = preferences.latencyPreset == preset,
                        onClick = { onPresetChange(preset) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.localizedLabel(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = preset.localizedDescription(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Library filter section
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_library_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = if (preferences.selectedFolderPaths.isEmpty()) {
                    stringResource(R.string.settings_no_folders)
                } else {
                    val count = preferences.selectedFolderPaths.size
                    pluralStringResource(R.plurals.selected_folder_count, count, count)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { showFolderDialog = true }, shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.library_choose_music_folders))
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_min_duration),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${preferences.minDurationSec} s",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = preferences.minDurationSec.toFloat(),
                onValueChange = { onMinDurationChange(it.roundToInt()) },
                valueRange = 0f..90f
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Language section
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.settings_language_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_language_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            val languageOptions = listOf(
                AppLanguage.SYSTEM to stringResource(R.string.settings_language_system, detectedSystemName),
                AppLanguage.ENGLISH to stringResource(R.string.settings_language_english),
                AppLanguage.SPANISH to stringResource(R.string.settings_language_spanish)
            )
            languageOptions.forEach { (option, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLanguageChange(option) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = preferences.language == option,
                        onClick = { onLanguageChange(option) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Listening history, stats & data export section
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_history_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.settings_history_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pluralStringResource(R.plurals.stats_recorded_count, historyCount, historyCount),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Button(onClick = onOpenStats, shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.settings_open_stats))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportJson,
                    enabled = historyCount > 0,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.stats_export_json))
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    enabled = historyCount > 0,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.stats_export_csv))
                }
            }
            if (historyCount > 0) {
                TextButton(onClick = { showClearHistoryConfirm = true }) {
                    Text(
                        text = stringResource(R.string.settings_clear_history),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Backup & restore section (playlists M3U + full JSON backup)
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_backup_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.settings_backup_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExportFullBackup,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.settings_backup_export))
                }
                OutlinedButton(
                    onClick = onImportFullBackup,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.settings_backup_restore))
                }
            }
            OutlinedButton(
                onClick = onImportM3u,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.playlists_import_m3u))
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Optional collapsed technical details for troubleshooting (kept out of PlayerScreen)
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showTechDetails = !showTechDetails }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_tech_info_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showTechDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showTechDetails) {
                TechnicalDetailsBox(playbackStateFlow = playbackStateFlow)
            }
        }
    }

    if (showFolderDialog) {
        FolderSelectorDialog(
            selectedPaths = preferences.selectedFolderPaths,
            allTracks = allTracks,
            onPickSystemFolder = {
                showFolderDialog = false
                onPickSystemFolder()
            },
            onRemoveFolder = onRemoveSelectedFolder,
            onDismiss = { showFolderDialog = false }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text(stringResource(R.string.settings_clear_history_title)) },
            text = { Text(stringResource(R.string.settings_clear_history_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryConfirm = false
                        onClearHistory()
                    }
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TechnicalDetailsBox(playbackStateFlow: StateFlow<PlaybackState>) {
    val state by playbackStateFlow.collectAsState()
    val diag = state.diagnostics
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TechRow(stringResource(R.string.player_diag_engine), diag.backend.localizedLabel())
        TechRow(stringResource(R.string.player_diag_preset), diag.activePreset.localizedLabel())
        TechRow(stringResource(R.string.player_diag_buffer), "${diag.bufferFillMs} / ${diag.bufferCapacityMs} ms")
        TechRow(stringResource(R.string.player_diag_rtf), if (diag.measuredRtf > 0f) "%.2f".format(diag.measuredRtf) else "-")
        TechRow(stringResource(R.string.player_diag_underruns), diag.underrunCount.toString())
        diag.fallbackReason?.let { reason ->
            TechRow(stringResource(R.string.player_diag_fallback_reason), reason.localizedText())
        }
    }
}

@Composable
private fun TechRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(126.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
