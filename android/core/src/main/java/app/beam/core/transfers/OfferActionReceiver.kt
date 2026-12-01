package app.beam.core.transfers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.beam.core.app.Beam
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Answers an offer from its notification's Accept or Decline button. */
class OfferActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val notifications = OfferNotifications(app)
        val id = intent.getLongExtra(EXTRA_ID, NO_ID)
        if (id == NO_ID) return
        if (intent.getStringExtra(EXTRA_PROCESS) != OfferNotifications.PROCESS) {
            // Left by an earlier run of Beam: that offer ended with it.
            notifications.remove(id)
            return
        }
        val pending = goAsync()
        scope.launch {
            try {
                answer(Beam.get(app).parts().receiving, intent.action, id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "could not answer the offer", e)
            } finally {
                notifications.remove(id)
                pending.finish()
            }
        }
    }

    private suspend fun answer(receiving: Receiving, action: String?, id: Long) {
        val answered = when (action) {
            ACTION_ACCEPT -> receiving.accept(id) != null
            ACTION_DECLINE -> receiving.decline(id)
            else -> return
        }
        if (!answered) Log.i(TAG, "the offer was no longer waiting")
    }

    internal companion object {
        const val ACTION_ACCEPT = "app.beam.core.offer.ACCEPT"
        const val ACTION_DECLINE = "app.beam.core.offer.DECLINE"
        const val EXTRA_ID = "id"
        const val EXTRA_PROCESS = "process"
        private const val NO_ID = -1L
        private const val TAG = "BeamOffers"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
