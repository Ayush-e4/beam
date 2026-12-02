package app.beam.clipboard

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.ClipKind
import app.beam.core.clipboard.LinkedDevice
import app.beam.core.clipboard.RecentClip
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTextButton
import app.beam.ui.theme.BeamTheme

/** A linked device, with the button that ends its link. */
@Composable
internal fun LinkedRow(device: LinkedDevice, onDisconnect: (LinkedDevice) -> Unit) {
    val colors = BeamTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            BeamIcons.Laptop,
            contentDescription = null,
            tint = colors.laserText,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(device.name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.clipboard_linked_both_ways),
                style = MaterialTheme.typography.bodySmall,
                color = colors.laserText
            )
        }
        val described = stringResource(R.string.clipboard_disconnect_from, device.name)
        BeamTextButton(
            text = stringResource(R.string.clipboard_disconnect),
            onClick = { onDisconnect(device) },
            modifier = Modifier.semantics { contentDescription = described }
        )
    }
}

/** Something a linked device copied: who, when, and what, unless it is kept out of sight. */
@Composable
internal fun ArrivalRow(clip: RecentClip, nowMillis: Long) {
    val colors = BeamTheme.colors
    val time = DateUtils.getRelativeTimeSpanString(
        clip.atMillis,
        nowMillis,
        DateUtils.MINUTE_IN_MILLIS
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            stringResource(R.string.clipboard_from, clip.device, time),
            style = BeamTheme.type.readout,
            color = colors.muted
        )
        val preview = clip.preview
        Text(
            text = preview ?: stringResource(placeholderFor(clip)),
            style = MaterialTheme.typography.bodyMedium,
            color = if (preview != null) colors.ink else colors.text2,
            maxLines = PREVIEW_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** What an arrival without a preview shows instead. */
@StringRes
internal fun placeholderFor(clip: RecentClip): Int = when {
    clip.kind == ClipKind.IMAGE -> R.string.clipboard_image
    clip.kind == ClipKind.CODE -> R.string.clipboard_hidden_code
    clip.sensitive -> R.string.clipboard_hidden
    else -> R.string.clipboard_empty_text
}

private const val PREVIEW_LINES = 3
