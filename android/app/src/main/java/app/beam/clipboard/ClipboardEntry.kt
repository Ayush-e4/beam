package app.beam.clipboard

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.BeamIcons
import app.beam.ui.theme.BeamTheme

/** Home's way into the clipboard screen, saying which devices are [linked] (their names). */
@Composable
fun ClipboardEntry(linked: List<String>, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = BeamTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape)
            .border(1.dp, colors.hairline, shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val on = linked.isNotEmpty()
        Icon(
            BeamIcons.Clipboard,
            contentDescription = null,
            tint = if (on) colors.laserText else colors.muted,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.clipboard_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                linkedLine(linked),
                style = MaterialTheme.typography.bodySmall,
                color = if (on) colors.laserText else colors.muted
            )
        }
        Icon(
            BeamIcons.ArrowRight,
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun linkedLine(linked: List<String>): String = when (linked.size) {
    0 -> stringResource(R.string.clipboard_entry_off)
    1 -> stringResource(R.string.clipboard_entry_one, linked.single())
    else -> pluralStringResource(
        R.plurals.clipboard_entry_more,
        linked.size - 1,
        linked.first(),
        linked.size - 1
    )
}

@Preview(showBackground = true)
@Composable
private fun ClipboardEntryPreview() {
    BeamTheme {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ClipboardEntry(listOf("Chrome on MacBook"), onOpen = {})
            ClipboardEntry(emptyList(), onOpen = {})
        }
    }
}
