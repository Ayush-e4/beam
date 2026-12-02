package app.beam.onboarding

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * The first-run flow on this [phone]: a few pages, then [onDone] with how the person left.
 * Whatever they answer on the local network request, the flow moves on; Home asks again
 * later if Beam still can't use the network.
 */
@Composable
fun WelcomeRoute(phone: String, onDone: (WelcomeExit) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf(WelcomePage.WHAT) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val allowed = ContextCompat.checkSelfPermission(context, LOCAL_NETWORK) ==
        PackageManager.PERMISSION_GRANTED
    val next = { page.next?.let { page = it } ?: Unit }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        next()
    }
    WelcomeScreen(
        page = page,
        phone = phone,
        askLocalNetwork = !asked && asksForLocalNetwork(Build.VERSION.SDK_INT, allowed),
        onNext = next,
        onBack = { page.previous?.let { page = it } },
        onAllow = {
            asked = true
            ask.launch(LOCAL_NETWORK)
        },
        onExit = onDone,
        modifier = modifier
    )
}
