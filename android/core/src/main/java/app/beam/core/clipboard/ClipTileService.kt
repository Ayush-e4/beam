package app.beam.core.clipboard

import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import androidx.annotation.RequiresApi
import app.beam.core.R
import app.beam.core.app.Beam
import app.beam.core.app.BeamParts
import java.io.IOException
import java.util.concurrent.Executor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The "Send clipboard" Quick Settings tile: one tap from anywhere sends what is copied to the
 * linked devices, through [ClipFocusActivity]. It shows as on while a device is linked. With
 * none, a tap looks for the trusted browsers for two minutes without opening Beam (#117), or
 * opens Beam to pair one if there are none.
 */
class ClipTileService : TileService() {
    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        val watching = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = watching
        watching.launch {
            val looking = meetingsWaiting()
            combine(ClipLinks.get(this@ClipTileService).linked, looking, TileLook::of)
                .collect(::show)
        }
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (ClipLinks.get(this).linked.value.isNotEmpty()) {
            whenUnlocked { open(ClipFocusActivity.intent(this)) }
            return
        }
        val watching = scope ?: return
        whenUnlocked {
            watching.launch {
                if (!lookForBrowsers()) {
                    packageManager.getLaunchIntentForPackage(packageName)?.let(::open)
                }
            }
        }
    }

    private fun whenUnlocked(action: () -> Unit) {
        if (isLocked) unlockAndRun { action() } else action()
    }

    /** Looks for the trusted browsers for a while; false if there are none to look for. */
    private suspend fun lookForBrowsers(): Boolean {
        val parts = startedBeam() ?: return false
        val meetings = parts.meetings ?: return false
        val any = withContext(Dispatchers.IO) {
            try {
                parts.trusted.browsers().isNotEmpty()
            } catch (e: IOException) {
                Log.w(TAG, "trusted devices unreadable", e)
                false
            }
        }
        if (any) meetings.holdFor(LOOK_FOR_MS)
        return any
    }

    /** Whether the phone is looking for its trusted browsers now. */
    private suspend fun meetingsWaiting(): StateFlow<Boolean> =
        startedBeam()?.meetings?.waiting ?: MutableStateFlow(false)

    private suspend fun startedBeam(): BeamParts? = try {
        Beam.get(this).parts()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Beam didn't start", e)
        null
    }

    private fun open(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") // only way before 14
            startActivityAndCollapse(intent)
        }
    }

    private fun show(look: TileLook) {
        val tile = qsTile ?: return
        tile.state = if (look.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.beam_send_clipboard)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = look.subtitle ?: getString(
                if (look.looking) R.string.beam_tile_looking else R.string.beam_tile_not_linked
            )
        }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_beam_notification)
        tile.updateTile()
    }

    companion object {
        private const val TAG = "BeamTile"

        /** How long a tap looks for the trusted browsers when Beam isn't open. */
        private const val LOOK_FOR_MS = 120_000L

        /**
         * Asks people to add the tile to Quick Settings (Android 13+; before, they add it by
         * editing Quick Settings). [onResult] gets a `StatusBarManager.TILE_ADD_REQUEST_*`.
         */
        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        fun requestAdd(context: Context, executor: Executor, onResult: (Int) -> Unit) {
            context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                ComponentName(context, ClipTileService::class.java),
                context.getString(R.string.beam_send_clipboard),
                Icon.createWithResource(context, R.drawable.ic_beam_notification),
                executor
            ) { result -> onResult(result) }
        }
    }
}

/**
 * How the tile looks for the linked [devices]: on with their names, or off, saying whether
 * the phone is [looking] for its trusted browsers.
 */
internal data class TileLook(
    val active: Boolean,
    val subtitle: String?,
    val looking: Boolean = false
) {
    companion object {
        fun of(devices: List<LinkedDevice>, looking: Boolean = false): TileLook =
            when (devices.size) {
                0 -> TileLook(active = false, subtitle = null, looking = looking)
                1 -> TileLook(active = true, subtitle = devices.single().name)
                else -> TileLook(
                    active = true,
                    subtitle = "${devices.first().name} +${devices.size - 1}"
                )
            }
    }
}
