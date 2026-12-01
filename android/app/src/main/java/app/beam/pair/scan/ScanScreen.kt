package app.beam.pair.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.pair.beamCodeIn
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.BeamTopBar
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme
import kotlinx.coroutines.delay

/**
 * Step 1 of pairing: point the camera at the code in a computer's browser or on another phone.
 * [locking] once a Beam code was read and the phone is reaching the device. [onShowCode] when
 * the person would rather show this phone's code to the other phone.
 */
@Composable
fun ScanScreen(
    locking: Boolean,
    onCode: (String) -> Unit,
    onShowCode: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var torch by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val keep: (Int) -> Unit = { CameraMemory.keep(context, it) }
    val cameras = rememberSaveable(saver = CameraChoice.saver(keep)) {
        CameraChoice(start = CameraMemory.last(context), onSwitched = keep)
    }
    var notBeam by rememberSaveable { mutableStateOf(false) }
    var explaining by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val viewfinderLabel = stringResource(R.string.scan_viewfinder)
    LaunchedEffect(locking) {
        if (locking) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    LaunchedEffect(notBeam) {
        if (notBeam) {
            delay(NOT_BEAM_MS)
            notBeam = false
        }
    }

    Column(modifier.fillMaxSize().background(BeamTheme.colors.paper)) {
        BeamTopBar(
            title = stringResource(R.string.pair_title),
            navIcon = BeamIcons.Back,
            navLabel = stringResource(R.string.action_back),
            onNav = onBack,
            step = stringResource(R.string.pair_step, 1, 2)
        )
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Eyebrow(stringResource(R.string.scan_eyebrow), color = BeamTheme.colors.laserText)
            Text(
                stringResource(R.string.scan_headline),
                style = MaterialTheme.typography.displayLarge
            )
            Text(
                stringResource(R.string.scan_body),
                style = MaterialTheme.typography.bodyLarge,
                color = BeamTheme.colors.text2
            )
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(ViewfinderGround)
                .semantics { contentDescription = viewfinderLabel }
        ) {
            CameraGate {
                CodeViewfinder(
                    camera = cameras.index,
                    patient = cameras.switched,
                    reading = !locking,
                    torch = torch,
                    onText = { text ->
                        val code = beamCodeIn(text)
                        if (code != null) onCode(code) else notBeam = true
                    },
                    onCamera = cameras::update
                )
                if (locking) LockScrim()
                ScanTarget(
                    locked = locking,
                    modifier = Modifier.size(232.dp).align(Alignment.Center)
                )
                ScanStatus(
                    text = stringResource(
                        when {
                            locking -> R.string.scan_status_locking
                            cameras.note == CameraNote.NO_CAMERA -> R.string.scan_status_no_camera
                            cameras.note == CameraNote.NO_PICTURE -> R.string.scan_status_no_picture
                            cameras.note == CameraNote.TRYING_ANOTHER -> R.string.scan_status_trying
                            notBeam -> R.string.scan_status_not_beam
                            else -> R.string.scan_status_looking
                        }
                    ),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp)
                )
                if (cameras.count > 1) {
                    SwitchCameraButton(
                        label = stringResource(R.string.scan_switch_camera),
                        onClick = cameras::switch,
                        modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
                    )
                }
                if (cameras.hasTorch) {
                    TorchButton(
                        on = torch,
                        label = stringResource(R.string.scan_torch),
                        onToggle = { torch = it },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
                    )
                }
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    BeamIcons.Lock,
                    contentDescription = null,
                    tint = BeamTheme.colors.muted,
                    modifier = Modifier.padding(top = 2.dp).size(16.dp)
                )
                Text(
                    stringResource(R.string.scan_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = BeamTheme.colors.muted
                )
            }
            BeamTextButton(
                text = stringResource(R.string.scan_show_code),
                onClick = onShowCode,
                enabled = !locking,
                modifier = Modifier.padding(top = 2.dp)
            )
            BeamTextButton(
                text = stringResource(R.string.scan_how),
                onClick = { explaining = true }
            )
        }
    }
    if (explaining) HowPairingWorks(onDismiss = { explaining = false })
}

/** How long "Not a Beam code" stays up after reading another kind of QR code. */
private const val NOT_BEAM_MS = 2_500L
