package com.music.spotui.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * "Share as image": a 1080x1920 story card in the Cicada look (cream ground, a black record
 * with the cover on its label, the title in heavy type, the wordmark) written to cache/shared/
 * and handed out through the FileProvider, so Instagram / WhatsApp stories can pick it up.
 */
object ShareCard {
    private const val W = 1080
    private const val H = 1920

    /** Renders and shares the card; does nothing if the image cannot be produced. */
    suspend fun share(context: Context, title: String, artist: String, coverUri: String, chooserTitle: String) {
        val file = withContext(Dispatchers.IO) {
            runCatching {
                val cover = loadCover(context, coverUri)
                val card = render(title, artist, cover)
                val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                File(dir, "cicada_card.png").also { f ->
                    f.outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }.getOrNull()
        } ?: return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, chooserTitle).apply {
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun loadCover(context: Context, uri: String): Bitmap? {
        if (uri.isBlank()) return null
        val bmp = runCatching {
            Glide.with(context.applicationContext).asBitmap().load(app.myspoti.host.android.Covers.large(uri)).submit(1000, 1000).get()
        }.getOrNull() ?: return null
        return if (bmp.config == Bitmap.Config.HARDWARE) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp
    }

    private fun render(title: String, artist: String, cover: Bitmap?): Bitmap {
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val paper = Color.rgb(232, 229, 219)
        val ink = Color.rgb(9, 10, 10)
        val accent = Color.rgb(255, 76, 37)

        // The cream ground, with the thin edge the theme uses on every slab.
        c.drawColor(paper)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = Color.argb(60, 9, 10, 10)
        c.drawRect(36f, 36f, W - 36f, H - 36f, paint)
        paint.style = Paint.Style.FILL

        // Masthead.
        val mark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink; textSize = 56f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.04f
        }
        c.drawText("CICADA", 96f, 170f, mark)
        val eyebrow = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 9, 10, 10); textSize = 30f; letterSpacing = 0.18f
        }
        c.drawText("AUDIO OBJECT SYSTEM", 96f, 216f, eyebrow)

        // The record: black disc, grooves, the cover as its label.
        val cx = W / 2f
        val cy = 940f
        val r = 360f
        paint.color = ink
        c.drawCircle(cx, cy, r, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(46, 232, 229, 219)
        for (i in 0 until 7) c.drawCircle(cx, cy, r * (0.44f + 0.075f * i), paint)
        paint.style = Paint.Style.FILL

        // The label: the artwork, cut round.
        val label = 250f
        if (cover != null) {
            c.save()
            val clip = android.graphics.Path().apply { addCircle(cx, cy, label, android.graphics.Path.Direction.CW) }
            c.clipPath(clip)
            c.drawBitmap(cover, null, RectF(cx - label, cy - label, cx + label, cy + label), paint)
            c.restore()
        } else {
            paint.color = paper
            c.drawCircle(cx, cy, label, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.argb(70, 9, 10, 10)
        c.drawCircle(cx, cy, label, paint)
        paint.style = Paint.Style.FILL
        paint.color = ink
        c.drawCircle(cx, cy, 12f, paint)

        // The mark that shows a record turned.
        paint.color = paper
        c.drawRect(cx + r * 0.8f, cy - 10f, cx + r * 0.95f, cy + 10f, paint)

        // Title (up to two lines) and artist, over the paper.
        val textW = W - 192
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink; textSize = 76f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, textW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build()
        c.save(); c.translate(96f, 1400f); titleLayout.draw(c); c.restore()

        paint.color = accent
        c.drawRect(96f, 1400f + titleLayout.height + 34f, 176f, 1400f + titleLayout.height + 42f, paint)

        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 9, 10, 10); textSize = 44f; letterSpacing = 0.06f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistLayout = StaticLayout.Builder.obtain(artist, 0, artist.length, artistPaint, textW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(1).setEllipsize(TextUtils.TruncateAt.END).build()
        c.save(); c.translate(96f, 1400f + titleLayout.height + 76f); artistLayout.draw(c); c.restore()

        // Foot: where the card came from.
        val foot = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, 9, 10, 10); textSize = 30f; letterSpacing = 0.16f
        }
        c.drawText("CICADA / AUDIO OBJECT SYSTEM / 03", 96f, H - 110f, foot)
        return out
    }
}
