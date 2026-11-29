package app.beam.pair.scan

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beam.ui.components.BeamIcons
import app.beam.ui.theme.BeamTheme

/** The target the code goes in: laser corners that breathe while looking, still once locked. */
@Composable
fun ScanTarget(locked: Boolean, modifier: Modifier = Modifier) {
    val laser = BeamTheme.colors.laser
    val moving = !locked && !BeamTheme.still
    val transition = rememberInfiniteTransition(label = "scan")
    val breath by transition.animateFloat(
        initialValue = 1.04f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BREATH_MS), RepeatMode.Reverse),
        label = "breath"
    )
    val sweep by transition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.94f,
        animationSpec = infiniteRepeatable(
            tween(SWEEP_MS, easing = LinearEasing),
            RepeatMode.Reverse
        ),
        label = "sweep"
    )
    Canvas(modifier.scale(if (moving) breath else 1f)) {
        drawCorners(laser)
        if (moving) drawScanLine(laser, sweep)
    }
}

private fun DrawScope.drawCorners(color: Color) {
    val arm = 26.dp.toPx()
    val width = 2.5.dp.toPx()
    // One rounded square around the target, shown only near its four corners.
    for ((x, y) in listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f)) {
        val left = x * (size.width - arm)
        val top = y * (size.height - arm)
        clipRect(left, top, left + arm, top + arm) {
            drawRoundRect(
                color = color,
                topLeft = Offset(width / 2, width / 2),
                size = Size(size.width - width, size.height - width),
                cornerRadius = CornerRadius(9.dp.toPx()),
                style = Stroke(width)
            )
        }
    }
}

private fun DrawScope.drawScanLine(color: Color, at: Float) {
    val inset = 14.dp.toPx()
    val y = size.height * at
    val glow = 10.dp.toPx()
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, color.copy(alpha = 0.35f), Color.Transparent),
            startY = y - glow,
            endY = y + glow
        ),
        topLeft = Offset(inset, y - glow),
        size = Size(size.width - inset * 2, glow * 2)
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, y - 1.dp.toPx()),
        size = Size(size.width - inset * 2, 2.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx())
    )
}

/** The status pill over the picture, read out when it changes. */
@Composable
fun ScanStatus(text: String, modifier: Modifier = Modifier) {
    val still = BeamTheme.still
    val transition = rememberInfiniteTransition(label = "status")
    val glow by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BREATH_MS), RepeatMode.Reverse),
        label = "dot"
    )
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(OverlayInk)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(7.dp)) {
            drawCircle(OverlayLaser.copy(alpha = if (still) 1f else glow))
        }
        Text(text.uppercase(), style = BeamTheme.type.label, color = Color.White)
    }
}

/** A round on/off button for the torch, drawn over the picture. */
@Composable
fun TorchButton(on: Boolean, label: String, onToggle: (Boolean) -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (on) Color.White else OverlayInk)
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .toggleable(value = on, role = Role.Switch, onValueChange = onToggle)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            BeamIcons.Torch,
            contentDescription = null,
            tint = if (on) OverlayInkSolid else Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** A round button over the picture that moves to the phone's next back camera. */
@Composable
fun SwitchCameraButton(label: String, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(OverlayInk)
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            BeamIcons.SwitchCamera,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** The dark ground behind the picture, before the camera starts and around it. */
val ViewfinderGround = Brush.radialGradient(
    listOf(Color(0xFF3A3E47), Color(0xFF1E2026), Color(0xFF121317))
)

/** Fills the viewfinder with a dim layer while it locks on. */
@Composable
fun LockScrim() {
    Box(Modifier.fillMaxSize().background(OverlayInkSolid.copy(alpha = 0.35f)))
}

private val OverlayInkSolid = Color(0xFF0C0D10)
private val OverlayInk = OverlayInkSolid.copy(alpha = 0.55f)
private val OverlayLaser = Color(0xFFFF4A1C)
private const val BREATH_MS = 1100
private const val SWEEP_MS = 2200
