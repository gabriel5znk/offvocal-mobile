package com.znk.offvocal.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.i18n.LocaleHelper
import com.znk.offvocal.ui.components.FolderSelectorDialog
import com.znk.offvocal.ui.localizedLabel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: KaraokePreferences,
    modelStatus: ModelStatus,
    allTracks: List<Track>,
    onLanguageChange: (AppLanguage) -> Unit,
    onPickSystemFolder: () -> Unit,
    onRemoveSelectedFolder: (String) -> Unit,
    onPreferAiChange: (Boolean) -> Unit,
    onPresetChange: (LatencyPreset) -> Unit,
    onMinDurationChange: (Int) -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: () -> Unit
) {
    var showFolderDialog by remember { mutableStateOf(false) }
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

        // AI model section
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

        // Latency preset section
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.settings_buffer_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            LatencyPreset.ordered.forEach { preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPresetChange(preset) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = preferences.latencyPreset == preset,
                        onClick = { onPresetChange(preset) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = preset.localizedLabel(), style = MaterialTheme.typography.bodyLarge)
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
}
