package app.beam.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beam.ui.theme.BeamDurations
import app.beam.ui.theme.BeamTheme

/** How the beam looks: no link, looking for a trusted computer, or linked. */
enum class BeamState { OFF, SEARCHING, LINKED }

/**
 * The beam between this phone and a computer (docs/design.md): a lit line with a travelling
 * pulse when linked, laser dashes marching out while searching, and a grey dashed line when
 * there is nothing to reach. Read out as [description].
 */
@Composable
fun BeamStrip(
    state: BeamState,
    phone: String,
    phoneNote: String,
    computer: String,
    computerNote: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Node(BeamIcons.Phone, dashed = false)
            Line(state, Modifier.weight(1f).height(24.dp))
            Node(BeamIcons.Laptop, dashed = state != BeamState.LINKED)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Device(phone, phoneNote, BeamTheme.colors.label, Modifier.weight(1f), TextAlign.Start)
            Device(
                computer,
                computerNote,
                if (state == BeamState.OFF) BeamTheme.colors.label else BeamTheme.colors.laserText,
                Modifier.weight(1f),
                TextAlign.End
            )
        }
    }
}

@Composable
private fun Line(state: BeamState, modifier: Modifier) {
    val colors = BeamTheme.colors
    val moving = !BeamTheme.still
    val transition = rememberInfiniteTransition(label = "beam")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BeamDurations.PULSE, easing = LinearEasing)),
        label = "pulse"
    )
    val march by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(MARCH_MS, easing = LinearEasing)),
        label = "march"
    )
    Canvas(modifier) {
        val y = size.height / 2
        if (state != BeamState.LINKED) {
            val dash = 8.dp.toPx()
            val searching = state == BeamState.SEARCHING
            drawLine(
                if (searching) colors.laser else colors.border,
                Offset(6.dp.toPx(), y),
                Offset(size.width - 6.dp.toPx(), y),
                strokeWidth = (if (searching) 2f else 1.5f).dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(dash, dash),
                    // Dashes march from the phone towards the computer it is looking for.
                    if (searching && moving) -march * dash * 2 else 0f
                )
            )
            return@Canvas
        }
        drawRect(
            colors.laser.copy(alpha = 0.14f),
            Offset(0f, y - 6.dp.toPx()),
            Size(size.width, 12.dp.toPx())
        )
        drawRect(colors.laser, Offset(0f, y - 1.dp.toPx()), Size(size.width, 2.dp.toPx()))
        if (moving) {
            val bead = 48.dp.toPx()
            val x = -bead + (size.width + bead) * pulse
            drawRoundRect(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, colors.laser, colors.bead),
                    x,
                    x + bead
                ),
                Offset(x, y - 2.5.dp.toPx()),
                Size(bead, 5.dp.toPx()),
                CornerRadius(3.dp.toPx())
            )
        }
    }
}

@Composable
private fun Node(icon: ImageVector, dashed: Boolean) {
    val colors = BeamTheme.colors
    Box(
        Modifier.size(48.dp).background(colors.paper, CircleShape).then(
            if (dashed) Modifier else Modifier.border(1.dp, colors.hairline, CircleShape)
        ),
        contentAlignment = Alignment.Center
    ) {
        if (dashed) {
            Canvas(Modifier.size(48.dp)) {
                drawCircle(
                    colors.borderStrong,
                    style = Stroke(
                        1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                )
            }
        }
        Icon(
            icon,
            contentDescription = null,
            tint = if (dashed) colors.muted else colors.ink,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** A device's name, with a short mono note under it. */
@Composable
private fun Device(
    name: String,
    note: String,
    noteColor: Color,
    modifier: Modifier,
    align: TextAlign
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = align,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            note.uppercase(),
            style = BeamTheme.type.label,
            color = noteColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = align,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** One dash and gap passing a point: marching, not racing. */
private const val MARCH_MS = 500
