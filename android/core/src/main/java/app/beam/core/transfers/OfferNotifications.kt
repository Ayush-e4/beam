package app.beam.core.transfers

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import androidx.core.net.toUri
import app.beam.core.R
import java.util.UUID

/** The offer's notification text: what it is called, and who sends it. */
internal fun PendingOffer.note(context: Context) =
    OfferNote(id, sender, summary.title(context), summary.totalBytes.toLong())

/**
 * One notification per waiting offer, with Decline and Accept ([OfferActionReceiver] answers),
 * on a channel that pops up: someone waits for the answer.
 */
internal class OfferNotifications(private val context: Context) : OfferNotifier {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override fun show(note: OfferNote) {
        createChannel()
        val title = note.sender?.let { context.getString(R.string.beam_offer_from, it, note.title) }
            ?: context.getString(R.string.beam_offer_from_unknown, note.title)
        val size = Formatter.formatShortFileSize(context, note.bytes)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_beam_notification)
            .setCategory(Notification.CATEGORY_EVENT)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.beam_offer_text, size))
            .setContentIntent(openApp())
            .addAction(action(note.id, OfferActionReceiver.ACTION_DECLINE, R.string.beam_decline))
            .addAction(action(note.id, OfferActionReceiver.ACTION_ACCEPT, R.string.beam_accept))
            .build()
        manager.notify(TAG, note.id.toInt(), notification)
    }

    override fun remove(id: Long) = manager.cancel(TAG, id.toInt())

    override fun removeAll() {
        manager.activeNotifications.filter { it.tag == TAG }.forEach { manager.cancel(TAG, it.id) }
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL,
            context.getString(R.string.beam_channel_offers),
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = context.getString(R.string.beam_channel_offers_description) }
        manager.createNotificationChannel(channel)
    }

    /** An answer button; the intent names this run of Beam, so a stale one answers nothing. */
    private fun action(id: Long, answer: String, label: Int): Notification.Action {
        val intent = Intent(context, OfferActionReceiver::class.java)
            .setAction(answer)
            .setData("beam-offer://$PROCESS/$id".toUri()) // one PendingIntent per offer
            .putExtra(OfferActionReceiver.EXTRA_ID, id)
            .putExtra(OfferActionReceiver.EXTRA_PROCESS, PROCESS)
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Action.Builder(null, context.getString(label), pending).build()
    }

    /** Tapping the notification opens the app, which asks on screen. */
    private fun openApp(): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->
            PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE)
        }

    companion object {
        const val CHANNEL = "beam.offers"
        private const val TAG = "beam.offer"

        /** Names this run of Beam: offer IDs start again in the next one. */
        val PROCESS: String = UUID.randomUUID().toString()
    }
}
