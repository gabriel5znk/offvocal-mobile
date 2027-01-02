package com.znk.offvocal.ui.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.znk.offvocal.OffVocalApp
import com.znk.offvocal.R
import com.znk.offvocal.data.library.loadTrackArtworkBitmap
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.WidgetThemeStyle
import com.znk.offvocal.i18n.LocaleHelper
import com.znk.offvocal.ui.components.AlbumArtThumb
import com.znk.offvocal.ui.theme.OffVocalTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Native Android AppWidget configuration activity (triggered when adding the widget
 * or tapping "Settings" on long-press over the home screen). Renders over the user's
 * real wallpaper with a live preview of the widget at the top.
 */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        // Default to CANCELED if the user backs out before confirming
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        val app = application as OffVocalApp

        setContent {
            val prefs by app.preferencesRepository.preferences.collectAsState(initial = KaraokePreferences())
            val playbackState by app.playbackController.state.collectAsState()
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localizedContext = remember(prefs.language, baseConfig) {
                LocaleHelper.applyLanguage(baseContext, prefs.language)
            }
            val localizedConfig = remember(localizedContext) {
                Configuration(localizedContext.resources.configuration)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig
            ) {
                OffVocalTheme {
                    WidgetConfigScreen(
                        initialPrefs = prefs,
                        currentTrack = playbackState.currentTrack,
                        onSave = { style, opacityPct, pillCorners, showCover, showKaraoke, showFavorite ->
                            val prefsRepo = app.preferencesRepository
                            prefsRepo.setWidgetThemeStyle(style)
                            prefsRepo.setWidgetOpacityPercent(opacityPct)
                            prefsRepo.setWidgetPillCorners(pillCorners)
                            prefsRepo.setWidgetShowCover(showCover)
                            prefsRepo.setWidgetShowKaraoke(showKaraoke)
                            prefsRepo.setWidgetShowFavorite(showFavorite)
                            OffVocalWidgetProvider.requestUpdate(this@WidgetConfigActivity)
                            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                setResult(
                                    Activity.RESULT_OK,
                                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                )
                            }
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    initialPrefs: KaraokePreferences,
    currentTrack: Track?,
    onSave: suspend (WidgetThemeStyle, Int, Boolean, Boolean, Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()

    var loadedInitial by remember { mutableStateOf(false) }
    var themeStyle by remember { mutableStateOf(initialPrefs.widgetThemeStyle) }
    var transparencyPct by remember { mutableIntStateOf((100 - initialPrefs.widgetOpacityPercent).coerceIn(0, 100)) }
    var pillCorners by remember { mutableStateOf(initialPrefs.widgetPillCorners) }
    var showCover by remember { mutableStateOf(initialPrefs.widgetShowCover) }
    var showKaraoke by remember { mutableStateOf(initialPrefs.widgetShowKaraoke) }
    var showFavorite by remember { mutableStateOf(initialPrefs.widgetShowFavorite) }

    LaunchedEffect(initialPrefs) {
        if (!loadedInitial) {
            themeStyle = initialPrefs.widgetThemeStyle
            transparencyPct = (100 - initialPrefs.widgetOpacityPercent).coerceIn(0, 100)
            pillCorners = initialPrefs.widgetPillCorners
            showCover = initialPrefs.widgetShowCover
            showKaraoke = initialPrefs.widgetShowKaraoke
            showFavorite = initialPrefs.widgetShowFavorite
            loadedInitial = true
        }
    }

    // Extract actual dominant color from current track art for accurate live Adaptive preview
    var adaptiveRgb by remember(currentTrack?.id) { mutableIntStateOf(AndroidColor.parseColor("#4C3C31")) }
    LaunchedEffect(currentTrack?.id) {
        if (currentTrack != null) {
            val rgb = withContext(Dispatchers.IO) {
                val bmp: Bitmap? = loadTrackArtworkBitmap(context, currentTrack.artRequest, 128)
                bmp?.let { OffVocalWidgetProvider.extractDominantColor(it) }
            }
            if (rgb != null) adaptiveRgb = rgb
        }
    }

    val opacityPct = (100 - transparencyPct).coerceIn(0, 100)
    val baseRgb = when (themeStyle) {
        WidgetThemeStyle.LIGHT -> AndroidColor.parseColor("#F1F4F7")
        WidgetThemeStyle.DARK -> AndroidColor.parseColor("#10141A")
        WidgetThemeStyle.SYSTEM -> if (systemDark) AndroidColor.parseColor("#10141A") else AndroidColor.parseColor("#F1F4F7")
        WidgetThemeStyle.ADAPTIVE -> adaptiveRgb
    }
    val useDarkFg = opacityPct >= 45 && OffVocalWidgetProvider.relativeLuminance(baseRgb) > 0.48
    val primaryFg = if (useDarkFg) Color(0xFF181614) else Color(0xFFF4F7FA)
    val secondaryFg = if (useDarkFg) Color(0xB32A2420) else Color(0xC2E6EDF3)
    val widgetBgColor = Color(baseRgb).copy(alpha = opacityPct / 100f)
    val widgetShape = RoundedCornerShape(if (pillCorners) 28.dp else 14.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0x55000000),
                    0.22f to Color(0xB8090B0E),
                    0.45f to Color(0xE80A0B0D),
                    1.0f to Color(0xF50A0B0D)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .padding(bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live slim 96dp widget preview floating over the user's actual wallpaper
            Spacer(modifier = Modifier.height(6.dp))
            val accentColor = Color(0xFF2E9E8F)
            val playFillColor = (if (useDarkFg) Color(0xFF1D1A18) else accentColor)
                .copy(alpha = (opacityPct / 100f) * 0.92f)
            val playIconColor = when {
                opacityPct < 35 -> primaryFg
                useDarkFg -> Color.White
                else -> Color(0xFF0A0B0D)
            }
            val previewShape = RoundedCornerShape(if (pillCorners) 22.dp else 12.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(previewShape)
                    .background(widgetBgColor)
                    .border(
                        width = 1.dp,
                        color = if (useDarkFg) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.18f),
                        shape = previewShape
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showCover) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF232932)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (currentTrack != null) {
                                AlbumArtThumb(artRequest = currentTrack.artRequest, sizeDp = 42)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack?.title ?: stringResource(R.string.app_name),
                            style = MaterialTheme.typography.bodyMedium,
                            color = primaryFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTrack?.let { "${it.artist} · ${it.album}" }
                                ?: stringResource(R.string.service_ready_to_play),
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (showFavorite) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = primaryFg,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    if (showKaraoke) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.MicOff,
                            contentDescription = null,
                            tint = primaryFg,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = null,
                        tint = primaryFg,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(20.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(playFillColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = playIconColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(20.dp))
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = null,
                        tint = primaryFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Theme radio options (Musicolet-parity)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.settings_widget_style),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                val themeOptions = listOf(
                    WidgetThemeStyle.LIGHT to R.string.settings_widget_style_light,
                    WidgetThemeStyle.DARK to R.string.settings_widget_style_dark,
                    WidgetThemeStyle.SYSTEM to R.string.settings_widget_style_system,
                    WidgetThemeStyle.ADAPTIVE to R.string.settings_widget_style_adaptive
                )
                themeOptions.forEach { (style, labelRes) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { themeStyle = style }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = themeStyle == style,
                            onClick = { themeStyle = style }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                    }
                }
            }

            // Transparency slider (0% opaque -> 100% fully transparent)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.settings_widget_transparency),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$transparencyPct%",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.width(48.dp)
                    )
                    Slider(
                        value = transparencyPct.toFloat(),
                        onValueChange = { transparencyPct = ((it / 5f).roundToInt() * 5).coerceIn(0, 100) },
                        valueRange = 0f..100f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Corner shape selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_widget_shape),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        true to R.string.settings_widget_shape_pill,
                        false to R.string.settings_widget_shape_rounded
                    ).forEach { (isPill, labelRes) ->
                        val selected = pillCorners == isPill
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else Color(0xFF1A1E24)
                                )
                                .clickable { pillCorners = isPill }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

            // Visibility checkboxes (Musicolet-style clean checklist)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                WidgetCheckboxRow(
                    label = stringResource(R.string.settings_widget_show_cover),
                    checked = showCover,
                    onCheckedChange = { showCover = it }
                )
                WidgetCheckboxRow(
                    label = stringResource(R.string.settings_widget_show_karaoke),
                    checked = showKaraoke,
                    onCheckedChange = { showKaraoke = it }
                )
                WidgetCheckboxRow(
                    label = stringResource(R.string.settings_widget_show_favorite),
                    checked = showFavorite,
                    onCheckedChange = { showFavorite = it }
                )
            }
        }

        FloatingActionButton(
            onClick = {
                scope.launch {
                    onSave(themeStyle, opacityPct, pillCorners, showCover, showKaraoke, showFavorite)
                }
            },
            shape = CircleShape,
            containerColor = Color.White,
            contentColor = Color(0xFF0A0B0D),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.action_save)
            )
        }
    }
}

@Composable
private fun WidgetCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White
        )
    }
}
