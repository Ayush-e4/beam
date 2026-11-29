package app.beam.pair.scan

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.beam.R
import app.beam.ui.components.BeamIcons
import app.beam.ui.theme.BeamTheme

/**
 * Shows [content] once Beam may use the camera. Asks the first time (the person just chose to
 * scan), and otherwise explains why it's needed, with a way to allow it: the request again,
 * or Android's settings once Android stops asking.
 */
@Composable
fun CameraGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun granted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    var allowed by remember { mutableStateOf(granted()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        // Android stops showing the request after repeated refusals; settings is the way then.
        blocked = !it && activity?.shouldShowRequestPermissionRationale(CAMERA) == false
    }
    LaunchedEffect(Unit) {
        if (!allowed && !asked) {
            asked = true
            request.launch(CAMERA)
        }
    }
    LifecycleResumeEffect(Unit) {
        allowed = granted() // back from settings
        onPauseOrDispose {}
    }

    if (allowed) {
        content()
    } else if (asked) {
        CameraNeeded(onAllow = {
            if (blocked) {
                context.startActivity(
                    appSettings(context.packageName)
                )
            } else {
                request.launch(CAMERA)
            }
        })
    }
}

@Composable
private fun CameraNeeded(onAllow: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(BeamIcons.CameraOff, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Text(
            stringResource(R.string.scan_camera_title),
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.scan_camera_body),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f),
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onAllow,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = BeamTheme.colors.onLaser
            ),
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Text(
                stringResource(R.string.scan_camera_allow),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private fun appSettings(packageName: String) = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.fromParts("package", packageName, null)
).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private const val CAMERA = Manifest.permission.CAMERA
