package app.beam.core.transfers

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** What the notification for waiting offer [id] says: who sends what, and how much. */
internal data class OfferNote(val id: Long, val sender: String?, val title: String, val bytes: Long)

/** Where offer notifications go. */
internal interface OfferNotifier {
    fun show(note: OfferNote)

    fun remove(id: Long)

    /** Takes away every offer notification, such as those an earlier run of Beam left. */
    fun removeAll()
}

/**
 * Asks about waiting offers in notifications while no Beam screen shows (a screen asks
 * itself). Each offer gets one notification, taken away once the offer is answered or
 * withdrawn, or when a screen shows; offers still waiting when it hides get theirs again.
 */
internal class OfferPrompts(private val notifier: OfferNotifier) {
    private val shown = mutableSetOf<Long>()

    /** Follows [offers] and [onScreen] until cancelled, then takes its notifications away. */
    suspend fun run(offers: Flow<List<OfferNote>>, onScreen: Flow<Boolean>) {
        notifier.removeAll()
        try {
            combine(offers, onScreen) { all, showing -> if (showing) emptyList() else all }
                .collect(::showOnly)
        } finally {
            shown.forEach(notifier::remove)
            shown.clear()
        }
    }

    private fun showOnly(wanted: List<OfferNote>) {
        val ids = wanted.map { it.id }.toSet()
        shown.filterNot { it in ids }.forEach(notifier::remove)
        wanted.filterNot { it.id in shown }.forEach(notifier::show)
        shown.retainAll(ids)
        shown += ids
    }
}
