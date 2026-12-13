package com.music.spotui.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage

/**
 * The objects of the Cicada look: a record, a cassette, a floppy. Each one is drawn on
 * a Canvas, so it scales from a 48 dp thumbnail to the player's disc without an image.
 */
enum class CicadaObjectKind { VINYL, CASSETTE, FLOPPY, ARTIST }

/** The object for an index, so a row of tiles mixes the three kinds the same way every time. */
fun cicadaObjectFor(index: Int): CicadaObjectKind =
    when ((index % 3 + 3) % 3) {
        0 -> CicadaObjectKind.VINYL
        1 -> CicadaObjectKind.CASSETTE
        else -> CicadaObjectKind.FLOPPY
    }

/** One object, filling [modifier]'s box. [accent] is the sleeve or shell colour. */
@Composable
fun CicadaObjectArt(
    kind: CicadaObjectKind,
    modifier: Modifier = Modifier,
    accent: Color = Cicada.Paper,
    rotation: Float = 0f,
) {
    Canvas(modifier = modifier) {
        val side = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        when (kind) {
            CicadaObjectKind.VINYL -> {
                rotate(rotation, Offset(cx, cy)) {
                    val r = side * 0.46f
                    drawCircle(Cicada.Bg, radius = r, center = Offset(cx, cy))
                    // The grooves: hairlines only, so the disc reads as a record at any size.
                    for (i in 1..6) {
                        drawCircle(
                            color = Cicada.LineHi,
                            radius = r * (0.36f + 0.11f * i),
                            center = Offset(cx, cy),
                            style = Stroke(width = side * 0.004f),
                        )
                    }
                    drawCircle(accent, radius = r * 0.30f, center = Offset(cx, cy))
                    // The label's own ring, and the spindle hole.
                    drawCircle(Cicada.Bg.copy(alpha = 0.35f), radius = r * 0.30f, center = Offset(cx, cy), style = Stroke(width = side * 0.006f))
                    drawCircle(Cicada.Bg, radius = r * 0.045f, center = Offset(cx, cy))
                    // A notch on the outer groove: the one mark that shows the record turning.
                    drawLine(
                        color = Cicada.Paper,
                        start = Offset(cx + r * 0.82f, cy),
                        end = Offset(cx + r * 0.97f, cy),
                        strokeWidth = side * 0.012f,
                    )
                }
            }
            CicadaObjectKind.CASSETTE -> {
                val w = side * 0.92f
                val h = w * 0.64f
                val left = cx - w / 2f
                val top = cy - h / 2f
                drawRect(accent, Offset(left, top), Size(w, h))
                drawRect(Cicada.Bg, Offset(left, top), Size(w, h), style = Stroke(width = side * 0.012f))
                // The paper label across the middle.
                drawRect(
                    Cicada.Bg.copy(alpha = 0.85f),
                    Offset(left + w * 0.07f, top + h * 0.12f),
                    Size(w * 0.86f, h * 0.40f),
                )
                drawLine(Cicada.Paper, Offset(left + w * 0.14f, top + h * 0.24f), Offset(left + w * 0.70f, top + h * 0.24f), side * 0.02f)
                drawLine(Cicada.Muted, Offset(left + w * 0.14f, top + h * 0.36f), Offset(left + w * 0.52f, top + h * 0.36f), side * 0.016f)
                // The two reels and the tape between them.
                val reelR = h * 0.19f
                val reelY = top + h * 0.72f
                for (rx in listOf(left + w * 0.30f, left + w * 0.70f)) {
                    drawCircle(Cicada.Bg, radius = reelR, center = Offset(rx, reelY))
                    drawCircle(Cicada.Paper, radius = reelR * 0.55f, center = Offset(rx, reelY), style = Stroke(width = side * 0.01f))
                    for (i in 0 until 6) {
                        val a = Math.toRadians((i * 60).toDouble())
                        drawLine(
                            Cicada.Paper,
                            Offset(rx, reelY),
                            Offset(rx + (reelR * 0.5f * kotlin.math.cos(a)).toFloat(), reelY + (reelR * 0.5f * kotlin.math.sin(a)).toFloat()),
                            side * 0.008f,
                        )
                    }
                }
                drawLine(Cicada.Bg, Offset(left + w * 0.36f, reelY), Offset(left + w * 0.64f, reelY), side * 0.014f)
            }
            CicadaObjectKind.ARTIST -> {
                // An artist is a card with a face on it: a head and shoulders in the label colour.
                val w = side * 0.68f
                val h = w * 1.18f
                val left = cx - w / 2f
                val top = cy - h / 2f
                drawRect(accent, Offset(left, top), Size(w, h))
                drawRect(Cicada.Bg, Offset(left, top), Size(w, h), style = Stroke(width = side * 0.012f))
                drawCircle(Cicada.Bg.copy(alpha = 0.8f), radius = w * 0.18f, center = Offset(cx, top + h * 0.34f))
                drawOval(
                    Cicada.Bg.copy(alpha = 0.8f),
                    topLeft = Offset(left + w * 0.18f, top + h * 0.58f),
                    size = Size(w * 0.64f, h * 0.32f),
                )
                drawLine(Cicada.Paper, Offset(left + w * 0.18f, top + h * 0.90f), Offset(left + w * 0.52f, top + h * 0.90f), side * 0.02f)
            }
            CicadaObjectKind.FLOPPY -> {
                val w = side * 0.80f
                val left = cx - w / 2f
                val top = cy - w / 2f
                drawRect(accent, Offset(left, top), Size(w, w))
                drawRect(Cicada.Bg, Offset(left, top), Size(w, w), style = Stroke(width = side * 0.012f))
                // The metal shutter at the top, and the paper label under it.
                drawRect(Cicada.LineHi, Offset(left + w * 0.28f, top), Size(w * 0.44f, w * 0.26f))
                drawRect(Cicada.Bg, Offset(left + w * 0.34f, top + w * 0.06f), Size(w * 0.12f, w * 0.14f))
                drawRect(
                    Cicada.Bg.copy(alpha = 0.85f),
                    Offset(left + w * 0.10f, top + w * 0.34f),
                    Size(w * 0.80f, w * 0.54f),
                )
                drawLine(Cicada.Paper, Offset(left + w * 0.18f, top + w * 0.46f), Offset(left + w * 0.72f, top + w * 0.46f), side * 0.018f)
                drawLine(Cicada.Muted, Offset(left + w * 0.18f, top + w * 0.58f), Offset(left + w * 0.58f, top + w * 0.58f), side * 0.012f)
                drawLine(Cicada.Muted, Offset(left + w * 0.18f, top + w * 0.68f), Offset(left + w * 0.66f, top + w * 0.68f), side * 0.012f)
            }
        }
    }
}

/**
 * A cover in Cicada dress: the item's own object on a palette ground, with the item's real
 * artwork printed on the object's label. Songs are records, albums cassettes, playlists
 * floppies and artists portrait cards.
 */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun CicadaCover(
    kind: CicadaObjectKind,
    seed: Int,
    modifier: Modifier = Modifier,
    /** The artwork URL (or any Glide model) printed on the label; null keeps the drawn label. */
    image: Any? = null,
) {
    val palm = Cicada.Palette[(seed and 0x7fffffff) % Cicada.Palette.size]
    BoxWithConstraints(
        modifier = modifier.background(palm),
        contentAlignment = Alignment.Center,
    ) {
        val side = if (maxWidth < maxHeight) maxWidth else maxHeight
        // The object's own box, as CicadaObjectArt sizes it.
        val art = side * if (kind == CicadaObjectKind.VINYL) 0.94f else 0.76f
        Box(modifier = Modifier.size(art), contentAlignment = Alignment.Center) {
            // The drawn label stays under the picture: while the artwork loads, the object
            // still reads as a record, a cassette or a floppy.
            CicadaObjectArt(kind = kind, modifier = Modifier.fillMaxSize(), accent = Cicada.Paper)
            val shown = image != null && !(image is String && image.isBlank())
            if (shown) when (kind) {
                // The disc's round label.
                CicadaObjectKind.VINYL -> CicadaLabelImage(image, Modifier.size(art * 0.276f).clip(CircleShape))
                // The cassette's paper window: 0.86 x 0.40 of the shell, a little above the middle.
                CicadaObjectKind.CASSETTE -> CicadaLabelImage(
                    image,
                    Modifier.offset(y = -art * 0.1059f).size(width = art * 0.7912f, height = art * 0.2355f),
                )
                // The floppy's paper label, under the shutter.
                CicadaObjectKind.FLOPPY -> CicadaLabelImage(
                    image,
                    Modifier.offset(y = art * 0.088f).size(width = art * 0.64f, height = art * 0.432f),
                )
                // The artist's whole portrait card.
                CicadaObjectKind.ARTIST -> CicadaLabelImage(
                    image,
                    Modifier.size(width = art * 0.68f, height = art * 0.8024f),
                )
            }
        }
    }
}

/** The artwork printed on a label: cropped to fill it, the way a sleeve photo is cut. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun CicadaLabelImage(model: Any?, modifier: Modifier) {
    GlideImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

/**
 * The player's disc: a record that turns while the song plays. It stops where it is when the
 * song pauses, the way a turntable does.
 */
@Composable
fun CicadaSpinningVinyl(
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val spin = rememberInfiniteTransition(label = "cicadaVinyl")
    val angle = spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cicadaVinylAngle",
    )
    CicadaObjectArt(
        kind = CicadaObjectKind.VINYL,
        modifier = modifier,
        accent = Cicada.Paper,
        rotation = if (playing) angle.value else 0f,
    )
}
