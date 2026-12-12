package com.music.spotui.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * CICADA UI PRIMITIVES.
 *
 * The pieces every Cicada screen is built from: a monospace eyebrow above a
 * tight display heading, one-pixel bordered slabs with a hard offset shadow,
 * segmented tabs where the chosen one is cream paper, and the vinyl record
 * that stands for a song.
 */

/** A monospace, uppercase, letterspaced label: the Cicada voice for metadata. */
@Composable
fun CicadaEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = AppMuted,
    size: Int = 10,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color,
        fontFamily = AppMono,
        fontSize = size.sp,
        lineHeight = (size + 3).sp,
        letterSpacing = (size * 0.13f).sp,
        fontWeight = FontWeight.Normal,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A display heading: Space Grotesk bold, tight tracking, uppercase. */
@Composable
fun CicadaHeading(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = AppText,
    size: Int = 34,
    maxLines: Int = 2,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color,
        fontFamily = AppSans,
        fontSize = size.sp,
        lineHeight = (size * 0.95f).sp,
        letterSpacing = (-size * 0.06f).sp,
        fontWeight = FontWeight.Bold,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The hard offset shadow: a solid black slab 3dp down-right, no blur. */
fun Modifier.cicadaShadow(
    offset: Dp = 3.dp,
    radius: Dp = 6.dp,
): Modifier = drawBehind {
    val o = offset.toPx()
    val r = radius.toPx()
    drawRoundRect(
        color = Cicada.Shadow,
        topLeft = Offset(o, o),
        size = Size(size.width, size.height),
        cornerRadius = CornerRadius(r, r),
    )
}

/** A bordered Cicada slab: card background, one-pixel border, hard shadow. */
fun Modifier.cicadaSlab(
    radius: Dp = 6.dp,
    fill: Color = Cicada.ButtonBg,
    border: Color = Cicada.ButtonBorder,
    shadow: Dp = 3.dp,
): Modifier = this
    .then(if (shadow > 0.dp) Modifier.cicadaShadow(shadow, radius) else Modifier)
    .clip(RoundedCornerShape(radius))
    .background(fill)
    .border(1.dp, border, RoundedCornerShape(radius))

/**
 * The segmented tabs of the library and the player: one row of equal cells,
 * hairline separated, the chosen one inverted to cream paper.
 */
@Composable
fun CicadaTabs(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .cicadaSlab(radius = 6.dp, fill = Cicada.TabBg, border = Cicada.ButtonBorder, shadow = 3.dp)
            .height(34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, label ->
            val on = index == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .height(34.dp)
                    .then(if (on) Modifier.background(Cicada.Paper) else Modifier)
                    .then(
                        if (index > 0 && !on && index - 1 != selected) {
                            Modifier.border(1.dp, Cicada.Line, RoundedCornerShape(0.dp))
                        } else Modifier,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(index) },
            ) {
                Text(
                    text = label.uppercase(),
                    color = if (on) Cicada.OnPaper else AppMuted,
                    fontFamily = AppMono,
                    fontSize = 10.sp,
                    letterSpacing = 1.1.sp,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A filter chip: the chosen one is cream paper, the others dark slabs. */
@Composable
fun CicadaChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(38.dp)
            .cicadaSlab(
                radius = 4.dp,
                fill = if (selected) Cicada.Paper else Cicada.ChipBg,
                border = if (selected) Cicada.Paper else Cicada.ChipBorder,
                shadow = 2.dp,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = label.uppercase(),
            color = if (selected) Cicada.OnPaper else AppText,
            fontFamily = AppMono,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * The record rings behind a song's cover: five hairline grooves on the page,
 * the artwork sitting at their centre like a label on a vinyl.
 */
@Composable
fun CicadaVinylRings(
    modifier: Modifier = Modifier,
    color: Color = Cicada.Line,
) {
    Canvas(modifier = modifier) {
        val max = size.minDimension / 2f
        val step = max / 5.4f
        for (i in 1..5) {
            drawCircle(
                color = color,
                radius = step * i,
                style = Stroke(width = 1.2f),
            )
        }
    }
}

/** The brand line at the top of a page: CICADA over the system's own name. */
@Composable
fun CicadaBrand(
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        androidx.compose.foundation.layout.Column {
            Text(
                text = "CICADA",
                color = AppText,
                fontFamily = AppSans,
                fontSize = 26.sp,
                lineHeight = 28.sp,
                letterSpacing = (-1.2).sp,
                fontWeight = FontWeight.Bold,
            )
            CicadaEyebrow(text = "AUDIO OBJECT SYSTEM / 03", color = AppMuted, size = 9)
        }
        trailing?.invoke()
    }
}

/** A small square icon button in Cicada dress. */
@Composable
fun CicadaIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    fill: Color = Cicada.ButtonBg,
    border: Color = Cicada.ButtonBorder,
    content: @Composable () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .cicadaSlab(radius = 6.dp, fill = fill, border = border, shadow = 2.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) { content() }
}
