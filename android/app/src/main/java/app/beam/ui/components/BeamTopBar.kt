package app.beam.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beam.ui.theme.BeamTheme

/** A screen's title row: a back or close button, the title, and where it is in a flow. */
@Composable
fun BeamTopBar(
    title: String,
    navIcon: ImageVector,
    navLabel: String,
    onNav: () -> Unit,
    modifier: Modifier = Modifier,
    step: String? = null
) {
    Row(
        modifier = modifier.height(56.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onNav) {
            Icon(navIcon, contentDescription = navLabel, modifier = Modifier.size(20.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() }
        )
        if (step != null) {
            Text(
                text = step,
                style = BeamTheme.type.label,
                color = BeamTheme.colors.label,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
    }
}

/** An uppercase mono label above a headline or a value. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = BeamTheme.colors.label) {
    Text(text = text.uppercase(), style = BeamTheme.type.label, color = color, modifier = modifier)
}
