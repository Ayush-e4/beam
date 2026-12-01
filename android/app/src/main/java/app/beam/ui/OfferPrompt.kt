package app.beam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamButtonKind
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme
import app.beam.util.formatBytes

/** An offer waiting for an answer: [title] ("photo.jpg", "3 files") from [sender], if known. */
data class OfferCard(val id: Long, val sender: String?, val title: String, val bytes: Long)

/**
 * Asks whether to save [offer], over whatever screen shows. [waitingAfter] counts the offers
 * behind it, asked about next.
 */
@Composable
fun OfferPrompt(
    offer: OfferCard,
    waitingAfter: Int,
    onAccept: (Long) -> Unit,
    onDecline: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BeamTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val pane = stringResource(R.string.offer_pane)
    Column(
        modifier
            .padding(16.dp)
            .fillMaxWidth()
            .background(colors.paper, shape)
            .border(1.dp, colors.borderStrong, shape)
            .padding(16.dp)
            .semantics {
                paneTitle = pane
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Eyebrow(stringResource(R.string.offer_eyebrow), color = colors.laserText)
        Text(
            offer.sender?.let { stringResource(R.string.offer_from, it, offer.title) }
                ?: stringResource(R.string.offer_from_unknown, offer.title),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            stringResource(R.string.offer_where, formatBytes(offer.bytes)),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text2
        )
        if (waitingAfter > 0) {
            Text(
                pluralStringResource(R.plurals.offer_more, waitingAfter, waitingAfter),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BeamButton(
                stringResource(R.string.offer_decline),
                onClick = { onDecline(offer.id) },
                kind = BeamButtonKind.Ghost,
                modifier = Modifier.weight(1f)
            )
            BeamButton(
                stringResource(R.string.offer_accept),
                onClick = { onAccept(offer.id) },
                kind = BeamButtonKind.Laser,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OfferPromptPreview() {
    BeamTheme {
        OfferPrompt(
            OfferCard(1, "Chrome on MacBook", "Holiday", 48_000_000),
            waitingAfter = 1,
            onAccept = {},
            onDecline = {}
        )
    }
}
