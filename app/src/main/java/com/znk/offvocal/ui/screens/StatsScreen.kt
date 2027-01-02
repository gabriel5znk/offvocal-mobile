package com.znk.offvocal.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.znk.offvocal.R
import com.znk.offvocal.data.db.PlayHistoryEntity
import com.znk.offvocal.data.library.RecapImageRenderer
import com.znk.offvocal.data.library.StatsAggregator
import com.znk.offvocal.data.library.StatsPeriod
import com.znk.offvocal.data.library.loadTrackArtworkBitmap
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.TrackArtRequest
import com.znk.offvocal.ui.components.AlbumArtThumb
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StatsScreen(
    history: List<PlayHistoryEntity>,
    allTracks: List<Track>,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()

    var selectedPeriod by remember { mutableStateOf(StatsPeriod.BY_MONTH) }
    val availableMonths = remember(history) { StatsAggregator.availableYearMonths(history) }
    val availableYears = remember(history) { StatsAggregator.availableYears(history) }
    var monthIdx by remember(availableMonths) { mutableIntStateOf(0) }
    var yearIdx by remember(availableYears) { mutableIntStateOf(0) }

    val selectedMonth = availableMonths.getOrNull(monthIdx.coerceIn(0, availableMonths.lastIndex.coerceAtLeast(0)))
    val selectedYear = availableYears.getOrNull(yearIdx.coerceIn(0, availableYears.lastIndex.coerceAtLeast(0)))

    val trackMap = remember(allTracks) { allTracks.associateBy { it.id } }
    val recap = remember(history, selectedPeriod, selectedMonth, selectedYear) {
        StatsAggregator.computeRecap(
            history = history,
            period = selectedPeriod,
            selectedMonth = selectedMonth,
            selectedYear = selectedYear
        )
    }

    val monthLabel = remember(selectedMonth, locale) {
        if (selectedMonth == null) ""
        else {
            val rawMonth = selectedMonth.month.getDisplayName(TextStyle.FULL, locale)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            "$rawMonth ${selectedMonth.year}"
        }
    }

    val canGenerateImage = (selectedPeriod == StatsPeriod.BY_MONTH || selectedPeriod == StatsPeriod.BY_YEAR) &&
        recap.totalPlays > 0

    val monthlyKicker = stringResource(R.string.stats_recap_kicker_monthly)
    val annualKicker = stringResource(R.string.stats_recap_kicker_annual)
    val imageSavedMsg = stringResource(R.string.stats_image_saved)
    val imageFailedMsg = stringResource(R.string.stats_image_failed)
    val shareRecapTitle = stringResource(R.string.stats_share_recap_image)

    var previewState by remember { mutableStateOf<Triple<Bitmap, String, String>?>(null) }

    fun openRecapPreview() {
        val kicker = if (selectedPeriod == StatsPeriod.BY_MONTH) monthlyKicker else annualKicker
        val title = if (selectedPeriod == StatsPeriod.BY_MONTH) monthLabel else "${selectedYear ?: ""}"
        val slug = if (selectedPeriod == StatsPeriod.BY_MONTH) {
            selectedMonth?.toString() ?: "month"
        } else {
            "${selectedYear ?: "year"}"
        }
        scope.launch {
            val topCovers = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                recap.topTracks.take(5).map { top ->
                    val live = trackMap[top.mediaStoreId]
                        ?: allTracks.firstOrNull {
                            it.title.equals(top.title, ignoreCase = true) &&
                                it.artist.equals(top.artist, ignoreCase = true)
                        }
                        ?: allTracks.firstOrNull { it.title.equals(top.title, ignoreCase = true) }
                    if (live != null) loadTrackArtworkBitmap(context, live.artRequest, 240) else null
                }
            }
            val bitmap = RecapImageRenderer.renderRecapBitmap(
                context = context,
                recap = recap,
                kickerLabel = kicker,
                periodTitle = title,
                topTrackArt = topCovers.firstOrNull(),
                topTrackCovers = topCovers
            )
            previewState = Triple(bitmap, title, slug)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
                Text(
                    text = stringResource(R.string.stats_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
            }

            // Period selector (7d / Month / Year / All)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatsPeriod.entries.forEach { period ->
                    val selected = selectedPeriod == period
                    val label = when (period) {
                        StatsPeriod.LAST_7_DAYS -> stringResource(R.string.stats_period_7d)
                        StatsPeriod.BY_MONTH -> stringResource(R.string.stats_period_month)
                        StatsPeriod.BY_YEAR -> stringResource(R.string.stats_period_year_tab)
                        StatsPeriod.ALL_TIME -> stringResource(R.string.stats_period_all)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .clickable { selectedPeriod = period }
                            .padding(vertical = 9.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Month or Year navigator when BY_MONTH / BY_YEAR is active
            if (selectedPeriod == StatsPeriod.BY_MONTH && selectedMonth != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (monthIdx < availableMonths.lastIndex) monthIdx++ },
                        enabled = monthIdx < availableMonths.lastIndex
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = stringResource(R.string.action_previous))
                    }
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    IconButton(
                        onClick = { if (monthIdx > 0) monthIdx-- },
                        enabled = monthIdx > 0
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = stringResource(R.string.action_next))
                    }
                }
            } else if (selectedPeriod == StatsPeriod.BY_YEAR && selectedYear != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (yearIdx < availableYears.lastIndex) yearIdx++ },
                        enabled = yearIdx < availableYears.lastIndex
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = stringResource(R.string.action_previous))
                    }
                    Text(
                        text = selectedYear.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    IconButton(
                        onClick = { if (yearIdx > 0) yearIdx-- },
                        enabled = yearIdx > 0
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = stringResource(R.string.action_next))
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Text(
                        text = stringResource(R.string.stats_total_listening_time),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatListeningTime(recap.totalListenedMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val playsLabel = pluralStringResource(R.plurals.stats_play_count, recap.totalPlays, recap.totalPlays)
                    val songsLabel = pluralStringResource(R.plurals.song_count, recap.uniqueTracks, recap.uniqueTracks)
                    val artistsLabel = pluralStringResource(R.plurals.stats_artist_count, recap.uniqueArtists, recap.uniqueArtists)
                    Text(
                        text = "$playsLabel  ·  $songsLabel  ·  $artistsLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (recap.karaokeListenedMs >= 60_000L) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.stats_karaoke_time,
                                formatListeningTime(recap.karaokeListenedMs)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Preview Recap Image first before deciding to download or share
                    if (canGenerateImage) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { openRecapPreview() },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.stats_preview_recap_image))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportJson,
                            enabled = history.isNotEmpty(),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.stats_export_json))
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            enabled = history.isNotEmpty(),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.stats_export_csv))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (recap.totalPlays == 0) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = stringResource(R.string.stats_empty_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.stats_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    SectionTitle(stringResource(R.string.stats_top_tracks))
                    recap.topTracks.forEachIndexed { idx, item ->
                        val live = trackMap[item.mediaStoreId]
                        val artReq = live?.artRequest ?: TrackArtRequest(trackUri = "")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (idx < 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(26.dp)
                            )
                            AlbumArtThumb(artRequest = artReq, sizeDp = 42)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = pluralStringResource(R.plurals.stats_play_count_short, item.playCount, item.playCount),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatListeningTime(item.totalListenedMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < recap.topTracks.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 96.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SectionTitle(stringResource(R.string.stats_top_artists))
                    val maxArtistMs = recap.topArtists.maxOfOrNull { it.totalListenedMs }?.coerceAtLeast(1L) ?: 1L
                    recap.topArtists.forEachIndexed { idx, artist ->
                        val frac = (artist.totalListenedMs.toFloat() / maxArtistMs.toFloat()).coerceIn(0.05f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (idx < 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(26.dp)
                                )
                                Text(
                                    text = artist.artist,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${formatListeningTime(artist.totalListenedMs)} · ${artist.playCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 26.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .height(4.dp)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }

                    if (recap.topAlbums.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SectionTitle(stringResource(R.string.stats_top_albums))
                        recap.topAlbums.forEachIndexed { idx, album ->
                            val live = trackMap[album.sampleMediaStoreId]
                            val artReq = live?.artRequest ?: TrackArtRequest(trackUri = "")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (idx < 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(26.dp)
                                )
                                AlbumArtThumb(artRequest = artReq, sizeDp = 42)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = album.album,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = album.artist,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = pluralStringResource(R.plurals.stats_play_count_short, album.playCount, album.playCount),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Fullscreen Recap Image Preview Overlay (uses parent window insets so buttons never clip)
    previewState?.let { (bmp, title, slug) ->
        androidx.activity.compose.BackHandler { previewState = null }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xF7000000)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { previewState = null }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Color.White
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                val ok = RecapImageRenderer.saveRecapToGallery(context, bmp, slug)
                                Toast.makeText(
                                    context,
                                    if (ok) imageSavedMsg else imageFailedMsg,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_download))
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val ok = RecapImageRenderer.shareRecapImage(context, bmp, slug, shareRecapTitle)
                                if (!ok) Toast.makeText(context, imageFailedMsg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_share))
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
    )
}

private fun formatListeningTime(ms: Long): String {
    val totalMin = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMin / 60L
    val mins = totalMin % 60L
    return when {
        hours > 0L -> "$hours h $mins min"
        totalMin > 0L -> "$totalMin min"
        ms > 0L -> "${(ms / 1000L).coerceAtLeast(1L)} s"
        else -> "0 min"
    }
}
