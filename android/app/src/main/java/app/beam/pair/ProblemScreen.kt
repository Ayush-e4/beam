package app.beam.pair

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.BeamTopBar
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/** What a problem says, and the one thing to do about it. */
private data class Advice(
    @StringRes val label: Int,
    @StringRes val title: Int,
    @StringRes val body: Int,
    @StringRes val action: Int,
    /** A dashed beam: something stands between the two devices. */
    val gap: Boolean
)

private fun adviceFor(problem: PairProblem): Advice = when (problem) {
    PairProblem.UNAVAILABLE -> Advice(
        R.string.problem_unavailable_label,
        R.string.problem_unavailable_title,
        R.string.problem_unavailable_body,
        R.string.action_back,
        gap = false
    )
    PairProblem.NOT_STARTED -> Advice(
        R.string.problem_not_started_label,
        R.string.problem_not_started_title,
        R.string.problem_not_started_body,
        R.string.action_try_again,
        gap = false
    )
    PairProblem.NO_WIFI -> Advice(
        R.string.problem_no_wifi_label,
        R.string.problem_no_wifi_title,
        R.string.problem_no_wifi_body,
        R.string.problem_no_wifi_action,
        gap = false
    )
    PairProblem.BAD_CODE -> Advice(
        R.string.problem_bad_code_label,
        R.string.problem_bad_code_title,
        R.string.problem_bad_code_body,
        R.string.action_scan_again,
        gap = true
    )
    PairProblem.SERVICE -> Advice(
        R.string.problem_service_label,
        R.string.problem_service_title,
        R.string.problem_service_body,
        R.string.action_scan_again,
        gap = true
    )
    PairProblem.UNREACHABLE -> Advice(
        R.string.problem_unreachable_label,
        R.string.problem_unreachable_title,
        R.string.problem_unreachable_body,
        R.string.action_scan_again,
        gap = true
    )
    PairProblem.MISMATCH -> Advice(
        R.string.problem_mismatch_label,
        R.string.problem_mismatch_title,
        R.string.problem_mismatch_body,
        R.string.action_scan_again,
        gap = true
    )
    PairProblem.STORAGE -> Advice(
        R.string.problem_storage_label,
        R.string.problem_storage_title,
        R.string.problem_storage_body,
        R.string.action_scan_again,
        gap = false
    )
    PairProblem.UNEXPECTED -> Advice(
        R.string.problem_unexpected_label,
        R.string.problem_unexpected_title,
        R.string.problem_unexpected_body,
        R.string.action_scan_again,
        gap = true
    )
}

/**
 * Pairing stopped: what happened and what to do, in a card like the design's states board.
 * [onAction] does the card's one action; [onScanAgain] is offered too when it isn't that.
 */
@Composable
fun ProblemScreen(
    problem: PairProblem,
    onAction: () -> Unit,
    onScanAgain: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val advice = adviceFor(problem)
    val colors = BeamTheme.colors
    Column(modifier.fillMaxSize().background(colors.ground)) {
        BeamTopBar(
            title = stringResource(R.string.pair_title),
            navIcon = BeamIcons.Back,
            navLabel = stringResource(R.string.action_back),
            onNav = onBack
        )
        Column(
            Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .background(colors.paper, RoundedCornerShape(18.dp))
                .border(1.dp, colors.hairline, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrokenBeam(gap = advice.gap)
            Eyebrow(stringResource(advice.label))
            Text(
                stringResource(advice.title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                stringResource(advice.body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BeamButton(stringResource(advice.action), onClick = onAction)
                if (advice.action != R.string.action_scan_again && problem.canScanAgain) {
                    BeamTextButton(
                        stringResource(R.string.action_scan_again),
                        onClick = onScanAgain
                    )
                }
            }
        }
    }
}

/** Whether scanning again can help; it can't when pairing isn't in this build at all. */
private val PairProblem.canScanAgain: Boolean get() = this != PairProblem.UNAVAILABLE

/** Two grey nodes with no beam between them, or a dashed one when something is in the way. */
@Composable
private fun BrokenBeam(gap: Boolean) {
    val colors = BeamTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val node = Modifier.size(28.dp).border(1.dp, colors.border, CircleShape)
        Canvas(node) {}
        Canvas(Modifier.weight(1f).height(2.dp)) {
            drawLine(
                color = if (gap) colors.borderStrong else colors.border,
                start = Offset(0f, size.height / 2),
                end = Offset(size.width, size.height / 2),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = if (gap) PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) else null
            )
        }
        Canvas(node) {}
    }
}
