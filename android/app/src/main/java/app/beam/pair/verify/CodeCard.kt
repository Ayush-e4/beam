package app.beam.pair.verify

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/** The six digits to compare, big, in groups of three, inside laser corners. */
@Composable
fun CodeCard(code: String, modifier: Modifier = Modifier) {
    val colors = BeamTheme.colors
    val groups = codeGroups(code)
    val spoken =
        stringResource(
            R.string.verify_code_spoken,
            groups.joinToString(", ") {
                it.toList().joinToString(" ")
            }
        )
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.sunken)
            .border(1.dp, colors.hairline, shape)
            .clearAndSetSemantics { contentDescription = spoken }
    ) {
        Canvas(Modifier.matchParentSize()) {
            val gap = 20.dp.toPx()
            var y = gap / 2
            while (y < size.height) {
                var x = gap / 2
                while (x < size.width) {
                    drawCircle(colors.border, radius = 1.dp.toPx(), center = Offset(x, y))
                    x += gap
                }
                y += gap
            }
            val inset = 12.dp.toPx()
            val arm = 18.dp.toPx()
            val width = 2.dp.toPx()
            for ((cx, cy) in listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f)) {
                val left = inset + cx * (size.width - inset * 2 - arm)
                val top = inset + cy * (size.height - inset * 2 - arm)
                clipRect(left, top, left + arm, top + arm) {
                    drawRoundRect(
                        color = colors.laser,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(7.dp.toPx()),
                        style = Stroke(width)
                    )
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Eyebrow(stringResource(R.string.verify_code_label))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                groups.forEach { Text(it, style = BeamTheme.type.code, color = colors.ink) }
            }
        }
    }
}

/** "073 828" or "073828" as `["073", "828"]`: digits only, in threes. */
fun codeGroups(code: String): List<String> = code.filter(Char::isDigit).chunked(3)
