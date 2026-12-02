package app.beam.transfers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beam.core.transfers.Transfers

/** [TransfersScreen] for this app's transfers and history. */
@Composable
fun TransfersRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val transfers = remember { Transfers.get(context) }
    val all by transfers.registry.transfers.collectAsStateWithLifecycle()
    val history by remember { transfers.history.entries() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    TransfersScreen(
        running = all.filter { it.isRunning },
        history = history,
        nowMillis = System.currentTimeMillis(),
        onCancel = transfers.registry::cancel,
        onClearHistory = { transfers.history.clearIn(scope) },
        onOpenDownloads = { openDownloads(context) },
        onBack = onBack,
        failed = all.failed(),
        onDismissFailed = transfers.registry::clearFinished
    )
}
