package com.znk.offvocal.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.znk.offvocal.MainActivity
import com.znk.offvocal.OffVocalApp
import com.znk.offvocal.R
import com.znk.offvocal.audio.service.PlaybackService
import com.znk.offvocal.data.library.loadTrackArtworkBitmap
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.WidgetThemeStyle
import com.znk.offvocal.i18n.LocaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Adaptive, customizable home-screen playback widget:
 * - True 4x1 compact capsule/bar (with play/pause cleanly overlaid on cover art like Musicolet)
 * - Clean 4x2+ expanded layout with zero clipped text
 * - Dynamic album-adaptive color, dark OLED, or light surface
 * - Configurable transparency (0%-100%), corner shape (capsule vs rounded), and Karaoke button visibility
 */
class OffVocalWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateWidgetsAsync(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun requestUpdate(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, OffVocalWidgetProvider::class.java))
            if (ids.isEmpty()) return
            updateWidgetsAsync(appCtx, manager, ids)
        }

        private fun updateWidgetsAsync(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val app = context.applicationContext as? OffVocalApp ?: return
            widgetScope.launch {
                val state = app.playbackController.state.value
                val prefs = runCatching { app.preferencesRepository.preferences.first() }
                    .getOrDefault(KaraokePreferences())
                val localizedCtx = LocaleHelper.applyLanguage(app, prefs.language)
                val track = state.currentTrack
                val artBitmap: Bitmap? = if (track != null) {
                    loadTrackArtworkBitmap(app, track.artRequest, 240)
                } else {
                    null
                }
                val karaokeOn = prefs.mode != SeparationMode.FULL_MIX
                val isFavorite = if (track != null) {
                    runCatching { app.database.libraryMetaDao().isFavorite(track.id) }.getOrDefault(false)
                } else {
                    false
                }

                for (widgetId in appWidgetIds) {
                    val options = manager.getAppWidgetOptions(widgetId)
                    val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 50)
                    val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                    val expanded = minHeightDp >= 100
                    val views = buildViews(
                        context = app,
                        localizedCtx = localizedCtx,
                        prefs = prefs,
                        expanded = expanded,
                        widthDp = minWidthDp.coerceIn(140, 420),
                        heightDp = minHeightDp.coerceIn(48, 220),
                        title = track?.title ?: localizedCtx.getString(R.string.app_name),
                        subtitle = track?.let {
                            if (expanded) "${it.artist} · ${it.album}" else it.artist
                        } ?: localizedCtx.getString(R.string.service_ready_to_play),
                        isPlaying = state.isPlaying,
                        karaokeOn = karaokeOn,
                        isFavorite = isFavorite,
                        artBitmap = artBitmap
                    )
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }

        private fun buildViews(
            context: Context,
            localizedCtx: Context,
            prefs: KaraokePreferences,
            expanded: Boolean,
            widthDp: Int,
            heightDp: Int,
            title: String,
            subtitle: String,
            isPlaying: Boolean,
            karaokeOn: Boolean,
            isFavorite: Boolean,
            artBitmap: Bitmap?
        ): RemoteViews {
            val layoutId = if (expanded) R.layout.widget_playback_expanded else R.layout.widget_playback_compact
            val rv = RemoteViews(context.packageName, layoutId)

            val isSystemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val baseRgb = when (prefs.widgetThemeStyle) {
                WidgetThemeStyle.ADAPTIVE -> {
                    if (artBitmap != null) extractDominantColor(artBitmap) else Color.parseColor("#182026")
                }
                WidgetThemeStyle.DARK -> Color.parseColor("#10141A")
                WidgetThemeStyle.LIGHT -> Color.parseColor("#F1F4F7")
                WidgetThemeStyle.SYSTEM -> {
                    if (isSystemDark) Color.parseColor("#10141A") else Color.parseColor("#F1F4F7")
                }
            }

            // Pick crisp high-contrast foreground color based on surface luminance (transparent defaults to light text)
            val useDarkForeground = prefs.widgetOpacityPercent >= 45 && relativeLuminance(baseRgb) > 0.48
            val primaryFg = if (useDarkForeground) Color.parseColor("#181614") else Color.parseColor("#F4F7FA")
            val secondaryFg = if (useDarkForeground) Color.parseColor("#B32A2420") else Color.parseColor("#C2E6EDF3")
            val accentColor = Color.parseColor("#2E9E8F")

            val bgWidthPx = (widthDp * 2).coerceIn(320, 840)
            val bgHeightPx = if (expanded) 192 else 112
            val cornerRadiusPx = if (prefs.widgetPillCorners) {
                if (expanded) 44f else (bgHeightPx / 2f)
            } else {
                24f
            }
            val bgBitmap = renderBackgroundBitmap(
                widthPx = bgWidthPx,
                heightPx = bgHeightPx,
                baseRgb = baseRgb,
                opacityPercent = prefs.widgetOpacityPercent,
                cornerRadiusPx = cornerRadiusPx,
                useDarkBorder = useDarkForeground
            )
            rv.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

            rv.setTextViewText(R.id.widget_title, title)
            rv.setTextColor(R.id.widget_title, primaryFg)
            rv.setTextViewText(R.id.widget_subtitle, subtitle)
            rv.setTextColor(R.id.widget_subtitle, secondaryFg)

            val prevBmp = renderTintedVector(context, R.drawable.ic_widget_prev, primaryFg, 64)
            val nextBmp = renderTintedVector(context, R.drawable.ic_widget_next, primaryFg, 64)
            if (prevBmp != null) rv.setImageViewBitmap(R.id.widget_btn_prev, prevBmp)
            if (nextBmp != null) rv.setImageViewBitmap(R.id.widget_btn_next, nextBmp)

            if (prefs.widgetShowFavorite) {
                rv.setViewVisibility(R.id.widget_btn_favorite, View.VISIBLE)
                val favIconRes = if (isFavorite) R.drawable.ic_widget_fav_on else R.drawable.ic_widget_fav_off
                val favTint = if (isFavorite) accentColor else primaryFg
                val favBmp = renderTintedVector(context, favIconRes, favTint, 64)
                if (favBmp != null) rv.setImageViewBitmap(R.id.widget_btn_favorite, favBmp)
            } else {
                rv.setViewVisibility(R.id.widget_btn_favorite, View.GONE)
            }

            if (prefs.widgetShowKaraoke) {
                rv.setViewVisibility(R.id.widget_btn_karaoke, View.VISIBLE)
                val karaokeIconRes = if (karaokeOn) R.drawable.ic_karaoke_on else R.drawable.ic_karaoke_off
                val karaokeTint = if (karaokeOn) accentColor else primaryFg
                val karaokeBmp = renderKaraokeBadgeBitmap(
                    context = context,
                    iconRes = karaokeIconRes,
                    tint = karaokeTint,
                    active = karaokeOn,
                    accent = accentColor,
                    opacityPercent = prefs.widgetOpacityPercent,
                    sizePx = 72
                )
                rv.setImageViewBitmap(R.id.widget_btn_karaoke, karaokeBmp)
            } else {
                rv.setViewVisibility(R.id.widget_btn_karaoke, View.GONE)
            }

            if (expanded) {
                if (prefs.widgetShowCover) {
                    rv.setViewVisibility(R.id.widget_art, View.VISIBLE)
                    val artRounded = renderRoundedCover(
                        context = context,
                        src = artBitmap,
                        sizePx = 120,
                        cornerPx = 18f,
                        overlayPlayPause = false,
                        isPlaying = isPlaying,
                        fallbackBg = Color.parseColor("#232932"),
                        fallbackIconTint = Color.parseColor("#A4B0BD")
                    )
                    rv.setImageViewBitmap(R.id.widget_art, artRounded)
                } else {
                    rv.setViewVisibility(R.id.widget_art, View.GONE)
                }

                val playCircleBmp = renderPlayButtonBitmap(
                    context = context,
                    isPlaying = isPlaying,
                    accentColor = if (useDarkForeground) Color.parseColor("#1D1A18") else accentColor,
                    iconColor = if (prefs.widgetOpacityPercent < 35) primaryFg else if (useDarkForeground) Color.WHITE else Color.parseColor("#0A0B0D"),
                    opacityPercent = prefs.widgetOpacityPercent,
                    sizePx = 96
                )
                rv.setImageViewBitmap(R.id.widget_btn_play, playCircleBmp)
            } else {
                if (prefs.widgetShowCover) {
                    // Compact 4x1: sleek cover art with crisp Play/Pause overlay (Musicolet style)
                    val coverWithPlay = renderRoundedCover(
                        context = context,
                        src = artBitmap,
                        sizePx = 128,
                        cornerPx = 18f,
                        overlayPlayPause = true,
                        isPlaying = isPlaying,
                        fallbackBg = if (useDarkForeground) Color.parseColor("#33181614") else Color.parseColor("#33FFFFFF"),
                        fallbackIconTint = primaryFg
                    )
                    rv.setImageViewBitmap(R.id.widget_btn_play, coverWithPlay)
                } else {
                    val iconRes = if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                    val playBmp = renderTintedVector(context, iconRes, primaryFg, 80)
                    if (playBmp != null) rv.setImageViewBitmap(R.id.widget_btn_play, playBmp)
                }
            }

            val openIntent = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            rv.setOnClickPendingIntent(R.id.widget_text_area, openIntent)
            if (expanded) {
                rv.setOnClickPendingIntent(R.id.widget_art, openIntent)
            }

            rv.setOnClickPendingIntent(
                R.id.widget_btn_prev,
                servicePendingIntent(context, PlaybackService.ACTION_PREV, 101)
            )
            rv.setOnClickPendingIntent(
                R.id.widget_btn_play,
                servicePendingIntent(context, PlaybackService.ACTION_PLAY_PAUSE, 102)
            )
            rv.setOnClickPendingIntent(
                R.id.widget_btn_next,
                servicePendingIntent(context, PlaybackService.ACTION_NEXT, 103)
            )
            rv.setOnClickPendingIntent(
                R.id.widget_btn_karaoke,
                servicePendingIntent(context, PlaybackService.ACTION_TOGGLE_KARAOKE, 104)
            )
            rv.setOnClickPendingIntent(
                R.id.widget_btn_favorite,
                servicePendingIntent(context, PlaybackService.ACTION_TOGGLE_FAVORITE, 105)
            )
            return rv
        }

        private fun renderBackgroundBitmap(
            widthPx: Int,
            heightPx: Int,
            baseRgb: Int,
            opacityPercent: Int,
            cornerRadiusPx: Float,
            useDarkBorder: Boolean
        ): Bitmap {
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val alpha = ((opacityPercent.coerceIn(0, 100) / 100f) * 255f).toInt()
            if (alpha <= 0) return bmp

            val fillColor = Color.argb(alpha, Color.red(baseRgb), Color.green(baseRgb), Color.blue(baseRgb))
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
            val rect = RectF(1f, 1f, widthPx - 1f, heightPx - 1f)
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)

            val borderAlpha = min(alpha, if (useDarkBorder) 48 else 64)
            val borderColor = if (useDarkBorder) {
                Color.argb(borderAlpha, 0, 0, 0)
            } else {
                Color.argb(borderAlpha, 255, 255, 255)
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = borderColor
            }
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, strokePaint)
            return bmp
        }

        private fun renderRoundedCover(
            context: Context,
            src: Bitmap?,
            sizePx: Int,
            cornerPx: Float,
            overlayPlayPause: Boolean,
            isPlaying: Boolean,
            fallbackBg: Int,
            fallbackIconTint: Int
        ): Bitmap {
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
            val clipPath = Path().apply { addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)

            if (src != null) {
                val side = min(src.width, src.height)
                val sx = (src.width - side) / 2
                val sy = (src.height - side) / 2
                canvas.drawBitmap(src, Rect(sx, sy, sx + side, sy + side), rect, Paint(Paint.FILTER_BITMAP_FLAG))
            } else {
                canvas.drawColor(fallbackBg)
            }

            if (overlayPlayPause) {
                // Subtle center scrim so Play/Pause icon is always crisp over any album cover
                val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(if (src != null) 115 else 0, 0, 0, 0)
                }
                canvas.drawRect(rect, scrimPaint)
                val iconRes = if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                val iconColor = if (src != null) Color.WHITE else fallbackIconTint
                val iconSize = (sizePx * 0.56f).toInt()
                val iconBmp = renderTintedVector(context, iconRes, iconColor, iconSize)
                if (iconBmp != null) {
                    val left = (sizePx - iconSize) / 2f
                    canvas.drawBitmap(iconBmp, left, left, Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }

            canvas.restore()
            return out
        }

        private fun renderPlayButtonBitmap(
            context: Context,
            isPlaying: Boolean,
            accentColor: Int,
            iconColor: Int,
            opacityPercent: Int,
            sizePx: Int
        ): Bitmap {
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bgAlpha = ((opacityPercent.coerceIn(0, 100) / 100f) * 235f).toInt()
            if (bgAlpha > 0) {
                val fill = Color.argb(bgAlpha, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
                val rect = RectF(2f, 2f, sizePx - 2f, sizePx - 2f)
                canvas.drawRoundRect(rect, sizePx * 0.3f, sizePx * 0.3f, paint)
            }
            val iconRes = if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            val iconSize = (sizePx * 0.56f).toInt()
            val iconBmp = renderTintedVector(context, iconRes, iconColor, iconSize)
            if (iconBmp != null) {
                val offset = (sizePx - iconSize) / 2f
                canvas.drawBitmap(iconBmp, offset, offset, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            return bmp
        }

        private fun renderKaraokeBadgeBitmap(
            context: Context,
            iconRes: Int,
            tint: Int,
            active: Boolean,
            accent: Int,
            opacityPercent: Int,
            sizePx: Int
        ): Bitmap {
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val scale = opacityPercent.coerceIn(0, 100) / 100f
            if (active && scale > 0.05f) {
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((56 * scale).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent))
                }
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                    color = Color.argb((220 * scale).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent))
                }
                val r = RectF(3f, 3f, sizePx - 3f, sizePx - 3f)
                canvas.drawRoundRect(r, 18f, 18f, bg)
                canvas.drawRoundRect(r, 18f, 18f, stroke)
            }
            val iconSize = (sizePx * 0.62f).toInt()
            val iconBmp = renderTintedVector(context, iconRes, tint, iconSize)
            if (iconBmp != null) {
                val offset = (sizePx - iconSize) / 2f
                canvas.drawBitmap(iconBmp, offset, offset, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            return bmp
        }

        private fun renderTintedVector(context: Context, resId: Int, tintColor: Int, sizePx: Int): Bitmap? {
            val drawable = ContextCompat.getDrawable(context, resId)?.mutate() ?: return null
            drawable.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            return bmp
        }

        /**
         * Fast saturation-weighted dominant color extractor from album art (zero Palette dependency).
         */
        fun extractDominantColor(src: Bitmap): Int {
            val small = Bitmap.createScaledBitmap(src, 16, 16, true)
            var sumR = 0.0
            var sumG = 0.0
            var sumB = 0.0
            var weightSum = 0.0
            val hsv = FloatArray(3)
            for (y in 0 until small.height) {
                for (x in 0 until small.width) {
                    val px = small.getPixel(x, y)
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    Color.RGBToHSV(r, g, b, hsv)
                    // Favor rich mid-tones over pure black/white margins
                    val satWeight = 0.35 + hsv[1] * 2.2
                    val valWeight = if (hsv[2] in 0.12f..0.92f) 1.0 else 0.25
                    val w = satWeight * valWeight
                    sumR += r * w
                    sumG += g * w
                    sumB += b * w
                    weightSum += w
                }
            }
            if (small !== src) small.recycle()
            if (weightSum <= 0.0) return Color.parseColor("#182026")
            return Color.rgb(
                (sumR / weightSum).toInt().coerceIn(0, 255),
                (sumG / weightSum).toInt().coerceIn(0, 255),
                (sumB / weightSum).toInt().coerceIn(0, 255)
            )
        }

        fun relativeLuminance(color: Int): Double {
            val r = Color.red(color) / 255.0
            val g = Color.green(color) / 255.0
            val b = Color.blue(color) / 255.0
            return 0.2126 * r + 0.7152 * g + 0.0722 * b
        }

        private fun servicePendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, PlaybackService::class.java).apply { this.action = action }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            } else {
                PendingIntent.getService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            }
        }
    }
}
