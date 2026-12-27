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
import androidx.compose.ui.unit.dp
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.ui.components.FolderSelectorDialog
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: KaraokePreferences,
    modelStatus: ModelStatus,
    allTracks: List<Track>,
    onPickSystemFolder: () -> Unit,
    onRemoveSelectedFolder: (String) -> Unit,
    onPreferAiChange: (Boolean) -> Unit,
    onPresetChange: (LatencyPreset) -> Unit,
    onMinDurationChange: (Int) -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: () -> Unit
) {
    var showFolderDialog by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = "Ajustes",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // AI model section
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Modelo de separación vocal", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Spleeter 2-stems FP16 se descarga desde Hugging Face con verificación SHA-256. No se guardan pistas separadas en disco.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (modelStatus) {
                is ModelStatus.NotDownloaded -> {
                    Text(
                        text = "Estado: no descargado (~38 MB requeridos).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onDownloadModel, shape = MaterialTheme.shapes.medium) {
                        Text("Descargar modelo")
                    }
                }
                is ModelStatus.Downloading -> {
                    val pct = (modelStatus.progress * 100).toInt()
                    Text(
                        text = "Descargando ${modelStatus.fileName} ($pct%)",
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
                        text = "Verificando SHA-256 de ${modelStatus.fileName}...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is ModelStatus.Ready -> {
                    val mb = modelStatus.sizeBytes / (1024.0 * 1024.0)
                    Text(
                        text = "Estado: instalado y verificado (${"%.1f".format(mb)} MB en almacenamiento interno).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = onDeleteModel, shape = MaterialTheme.shapes.medium) {
                        Text("Eliminar modelo")
                    }
                }
                is ModelStatus.Error -> {
                    Text(
                        text = "Error: ${modelStatus.message}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onDownloadModel, shape = MaterialTheme.shapes.medium) {
                        Text("Reintentar descarga")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Usar motor IA cuando esté disponible", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "Si se desactiva, se usa siempre el separador estéreo Mid/Side.",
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
            Text(text = "Buffer en RAM predeterminado", style = MaterialTheme.typography.titleMedium)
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
                    Text(text = preset.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Library filter section
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "Carpetas y biblioteca", style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (preferences.selectedFolderPaths.isEmpty()) {
                    "Ninguna carpeta seleccionada."
                } else {
                    "${preferences.selectedFolderPaths.size} carpeta(s) seleccionada(s)."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { showFolderDialog = true }, shape = MaterialTheme.shapes.medium) {
                Text("Elegir carpetas de música")
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Duración mínima de pista",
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
