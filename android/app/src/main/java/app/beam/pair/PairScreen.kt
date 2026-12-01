package app.beam.pair

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beam.pair.scan.ScanScreen
import app.beam.pair.show.ShowCodeScreen
import app.beam.pair.verify.VerifyScreen
import app.beam.ui.theme.BeamDurations
import app.beam.ui.theme.BeamTheme

/**
 * Pairing a computer or another phone, from scanning (or showing) a code to trusting it.
 * [onDone] when it is paired (with the name the person gave it) or they leave.
 */
@Composable
fun PairScreen(
    flow: PairFlow,
    onRetryStart: () -> Unit,
    onDone: (paired: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val step by flow.step.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(step) {
        (step as? PairStep.Paired)?.let { onDone(it.name) }
    }
    BackHandler {
        if (step is PairStep.Checking || step is PairStep.Showing) flow.restart() else onDone(null)
    }
    val fade = if (BeamTheme.still) 0 else BeamDurations.NORMAL
    AnimatedContent(
        targetState = step,
        contentKey = { it.screen },
        transitionSpec = { fadeIn(tween(fade)) togetherWith fadeOut(tween(fade)) },
        label = "pair",
        modifier = modifier
    ) { shown ->
        when (shown) {
            // Paired: the app leaves for home at once; keep the camera off meanwhile.
            is PairStep.Paired -> Box(Modifier.fillMaxSize().background(BeamTheme.colors.paper))
            PairStep.Scanning, PairStep.Connecting -> ScanScreen(
                locking = shown == PairStep.Connecting,
                onCode = flow::scanned,
                onShowCode = flow::showCode,
                onBack = { onDone(null) }
            )
            is PairStep.Showing -> ShowCodeScreen(code = shown.code, onBack = flow::restart)
            is PairStep.Checking -> VerifyScreen(
                computer = shown.device,
                code = shown.code,
                phone = shown.phone,
                trusting = shown.trusting,
                onTrust = flow::trust,
                onMismatch = flow::reject,
                onCancel = flow::restart
            )
            is PairStep.Failed -> ProblemScreen(
                problem = shown.problem,
                onAction = {
                    when (shown.problem) {
                        PairProblem.UNAVAILABLE -> onDone(null)
                        PairProblem.NO_WIFI -> context.startActivity(wifiSettings())
                        PairProblem.NOT_STARTED -> {
                            onRetryStart()
                            flow.restart()
                        }
                        else -> flow.restart()
                    }
                },
                onScanAgain = flow::restart,
                onBack = { onDone(null) }
            )
        }
    }
}

/** The screens pairing moves between; scanning and locking on share one. */
private enum class Screen { SCAN, SHOW, VERIFY, PROBLEM, DONE }

private val PairStep.screen: Screen
    get() = when (this) {
        PairStep.Scanning, PairStep.Connecting -> Screen.SCAN
        is PairStep.Showing -> Screen.SHOW
        is PairStep.Paired -> Screen.DONE
        is PairStep.Checking -> Screen.VERIFY
        is PairStep.Failed -> Screen.PROBLEM
    }

/** Android's Wi-Fi panel over the app where there is one, else Wi-Fi settings. */
private fun wifiSettings(): Intent = Intent(
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Settings.Panel.ACTION_WIFI
    } else {
        Settings.ACTION_WIFI_SETTINGS
    }
)
