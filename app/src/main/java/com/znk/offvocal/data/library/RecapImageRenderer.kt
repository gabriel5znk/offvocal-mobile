package com.znk.offvocal.data.library

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.znk.offvocal.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Pure Android Canvas renderer for clean, shareable Monthly and Annual Recap PNG images (1080x1350).
 * Zero external image libraries, sober OLED editorial layout matching OffVocal's visual system.
 */
object RecapImageRenderer {

    suspend fun renderRecapBitmap(
        context: Context,
        recap: ListeningRecap,
        kickerLabel: String,
        periodTitle: String,
        topTrackArt: Bitmap?,
        topTrackCovers: List<Bitmap?> = emptyList()
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = 1080
        val height = 1520
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgColor = Color.parseColor("#0A0B0D")
        val panelColor = Color.parseColor("#13171D")
        val borderColor = Color.parseColor("#252C36")
        val accentColor = Color.parseColor("#2E9E8F")
        val textPrimary = Color.parseColor("#F1F5F8")
        val textSecondary = Color.parseColor("#9BA6B2")
        val barTrackColor = Color.parseColor("#202630")

        canvas.drawColor(bgColor)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = borderColor
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val marginX = 64f
        val contentWidth = width - marginX * 2f

        // Top subtle teal accent rule (2px)
        fillPaint.color = accentColor
        canvas.drawRect(marginX, 62f, marginX + 120f, 68f, fillPaint)

        // Header kicker & period title
        textPaint.color = accentColor
        textPaint.textSize = 26f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.letterSpacing = 0.08f
        canvas.drawText(kickerLabel.uppercase(), marginX, 114f, textPaint)

        textPaint.color = textPrimary
        textPaint.textSize = 62f
        textPaint.letterSpacing = -0.02f
        canvas.drawText(periodTitle, marginX, 184f, textPaint)

        // Hero summary panel
        val heroTop = 224f
        val heroBottom = 436f
        val heroRect = RectF(marginX, heroTop, width - marginX, heroBottom)
        fillPaint.color = panelColor
        canvas.drawRoundRect(heroRect, 20f, 20f, fillPaint)
        canvas.drawRoundRect(heroRect, 20f, 20f, strokePaint)

        // Optional #1 cover art on right side of hero panel
        val textLimitX = if (topTrackArt != null) {
            val artSize = 156f
            val artRight = width - marginX - 28f
            val artLeft = artRight - artSize
            val artTop = heroTop + (heroBottom - heroTop - artSize) / 2f
            val dst = RectF(artLeft, artTop, artRight, artTop + artSize)
            val src = centerCropRect(topTrackArt.width, topTrackArt.height)
            canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(dst, 14f, 14f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            canvas.drawBitmap(topTrackArt, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            artLeft - 24f
        } else {
            width - marginX - 32f
        }

        val heroTextX = marginX + 32f
        textPaint.letterSpacing = 0f
        textPaint.color = textSecondary
        textPaint.textSize = 24f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText(context.getString(R.string.stats_total_listening_time), heroTextX, heroTop + 56f, textPaint)

        textPaint.color = accentColor
        textPaint.textSize = 64f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText(formatDurationLabel(recap.totalListenedMs), heroTextX, heroTop + 128f, textPaint)

        val playsStr = context.resources.getQuantityString(R.plurals.stats_play_count, recap.totalPlays, recap.totalPlays)
        val songsStr = context.resources.getQuantityString(R.plurals.song_count, recap.uniqueTracks, recap.uniqueTracks)
        val artistsStr = context.resources.getQuantityString(R.plurals.stats_artist_count, recap.uniqueArtists, recap.uniqueArtists)
        textPaint.color = textPrimary
        textPaint.textSize = 25f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText(
            ellipsize("$playsStr  ·  $songsStr  ·  $artistsStr", textPaint, textLimitX - heroTextX),
            heroTextX,
            heroTop + 174f,
            textPaint
        )

        var y = heroBottom + 48f

        // Top 5 Tracks section with per-track album cover thumbnails
        textPaint.color = textPrimary
        textPaint.textSize = 32f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText(context.getString(R.string.stats_top_tracks), marginX, y, textPaint)
        y += 22f

        val tracksToShow = recap.topTracks.take(5)
        val trackRowH = 88f
        val tracksPanelHeight = (tracksToShow.size.coerceAtLeast(1) * trackRowH) + 28f
        val tracksRect = RectF(marginX, y, width - marginX, y + tracksPanelHeight)
        fillPaint.color = panelColor
        canvas.drawRoundRect(tracksRect, 18f, 18f, fillPaint)
        canvas.drawRoundRect(tracksRect, 18f, 18f, strokePaint)

        val thumbSize = 62f
        val thumbLeft = marginX + 68f
        val textLeft = thumbLeft + thumbSize + 20f
        var rowTop = y + 14f
        tracksToShow.forEachIndexed { idx, track ->
            val rowCenterY = rowTop + trackRowH / 2f

            textPaint.textSize = 28f
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.color = if (idx == 0) accentColor else textSecondary
            canvas.drawText("${idx + 1}", marginX + 26f, rowCenterY + 10f, textPaint)

            // Rounded cover art thumbnail for each top song
            val thumbTop = rowCenterY - thumbSize / 2f
            val thumbRect = RectF(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize)
            val coverBmp = topTrackCovers.getOrNull(idx) ?: if (idx == 0) topTrackArt else null
            if (coverBmp != null) {
                val src = centerCropRect(coverBmp.width, coverBmp.height)
                canvas.save()
                val clipPath = android.graphics.Path().apply {
                    addRoundRect(thumbRect, 10f, 10f, android.graphics.Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
                canvas.drawBitmap(coverBmp, src, thumbRect, Paint(Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                fillPaint.color = barTrackColor
                canvas.drawRoundRect(thumbRect, 10f, 10f, fillPaint)
                canvas.drawRoundRect(thumbRect, 10f, 10f, strokePaint)
            }

            val countText = context.resources.getQuantityString(R.plurals.stats_play_count_short, track.playCount, track.playCount)
            textPaint.textSize = 24f
            textPaint.color = textSecondary
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            val countWidth = textPaint.measureText(countText)
            val countX = width - marginX - 28f - countWidth
            canvas.drawText(countText, countX, rowCenterY + 6f, textPaint)

            val maxTitleW = (countX - textLeft - 20f).coerceAtLeast(160f)
            textPaint.textSize = 27f
            textPaint.color = textPrimary
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            canvas.drawText(ellipsize(track.title, textPaint, maxTitleW), textLeft, rowCenterY - 4f, textPaint)

            textPaint.textSize = 22f
            textPaint.color = textSecondary
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            canvas.drawText(ellipsize(track.artist, textPaint, maxTitleW), textLeft, rowCenterY + 24f, textPaint)

            rowTop += trackRowH
        }

        y = tracksRect.bottom + 46f

        // Top 5 Artists section with proportional bars
        textPaint.color = textPrimary
        textPaint.textSize = 32f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText(context.getString(R.string.stats_top_artists), marginX, y, textPaint)
        y += 22f

        val artistsToShow = recap.topArtists.take(5)
        val artistsPanelHeight = (artistsToShow.size.coerceAtLeast(1) * 66f) + 28f
        val artistsRect = RectF(marginX, y, width - marginX, y + artistsPanelHeight)
        fillPaint.color = panelColor
        canvas.drawRoundRect(artistsRect, 18f, 18f, fillPaint)
        canvas.drawRoundRect(artistsRect, 18f, 18f, strokePaint)

        val maxArtistMs = artistsToShow.maxOfOrNull { it.totalListenedMs }?.coerceAtLeast(1L) ?: 1L
        var aY = y + 46f
        artistsToShow.forEachIndexed { idx, artist ->
            val timeText = formatDurationLabel(artist.totalListenedMs)
            textPaint.textSize = 23f
            textPaint.color = textSecondary
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            val timeW = textPaint.measureText(timeText)
            val timeX = width - marginX - 28f - timeW
            canvas.drawText(timeText, timeX, aY, textPaint)

            textPaint.textSize = 26f
            textPaint.color = if (idx == 0) accentColor else textSecondary
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            canvas.drawText("${idx + 1}", marginX + 28f, aY, textPaint)

            val maxNameW = (timeX - (marginX + 78f) - 20f).coerceAtLeast(160f)
            textPaint.color = textPrimary
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            canvas.drawText(ellipsize(artist.artist, textPaint, maxNameW), marginX + 78f, aY, textPaint)

            val barLeft = marginX + 78f
            val barRight = width - marginX - 28f
            val barTop = aY + 12f
            val barBottom = barTop + 8f
            fillPaint.color = barTrackColor
            canvas.drawRoundRect(RectF(barLeft, barTop, barRight, barBottom), 4f, 4f, fillPaint)

            val frac = (artist.totalListenedMs.toFloat() / maxArtistMs.toFloat()).coerceIn(0.06f, 1f)
            fillPaint.color = accentColor
            canvas.drawRoundRect(
                RectF(barLeft, barTop, barLeft + (barRight - barLeft) * frac, barBottom),
                4f,
                4f,
                fillPaint
            )

            aY += 66f
        }

        // Footer positioned safely below the artists panel (never overlaps)
        val footerBaseY = maxOf(artistsRect.bottom + 76f, height - 44f)
        if (recap.karaokeListenedMs >= 60_000L) {
            textPaint.textSize = 23f
            textPaint.color = accentColor
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            canvas.drawText(
                context.getString(R.string.stats_karaoke_time, formatDurationLabel(recap.karaokeListenedMs)),
                marginX,
                footerBaseY - 34f,
                textPaint
            )
        }
        textPaint.textSize = 22f
        textPaint.color = textSecondary
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText(context.getString(R.string.stats_recap_footer), marginX, footerBaseY, textPaint)

        bmp
    }

    suspend fun saveRecapToGallery(context: Context, bitmap: Bitmap, fileSlug: String): Boolean =
        withContext(Dispatchers.IO) {
            val safeName = fileSlug.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val fileName = "OffVocal_Recap_${safeName}_${System.currentTimeMillis() % 100_000}.png"
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/OffVocal")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: return@runCatching false
                    val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                    true
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "OffVocal"
                    )
                    if (!dir.exists()) dir.mkdirs()
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
                    true
                }
            }.getOrDefault(false)
        }

    suspend fun shareRecapImage(
        context: Context,
        bitmap: Bitmap,
        fileSlug: String,
        chooserTitle: String
    ): Boolean = withContext(Dispatchers.IO) {
        val safeName = fileSlug.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = runCatching {
            val dir = File(context.cacheDir, "recaps").apply { mkdirs() }
            val f = File(dir, "OffVocal_Recap_$safeName.png")
            FileOutputStream(f).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            f
        }.getOrNull() ?: return@withContext false

        withContext(Dispatchers.Main) {
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri(chooserTitle, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val activity = context.unwrapActivity()
                if (activity != null) {
                    activity.startActivity(chooser)
                } else {
                    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(chooser)
                }
                true
            }.getOrDefault(false)
        }
    }

    private fun Context.unwrapActivity(): Activity? {
        var cur: Context? = this
        while (cur is ContextWrapper) {
            if (cur is Activity) return cur
            cur = cur.baseContext
        }
        return null
    }

    private fun centerCropRect(w: Int, h: Int): Rect {
        val side = minOf(w, h)
        val left = (w - side) / 2
        val top = (h - side) / 2
        return Rect(left, top, left + side, top + side)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }

    private fun formatDurationLabel(ms: Long): String {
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
}
