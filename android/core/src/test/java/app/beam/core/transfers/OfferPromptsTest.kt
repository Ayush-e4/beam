package app.beam.core.transfers

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Offers ask in notifications only while no Beam screen shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class OfferPromptsTest {
    private class Notes : OfferNotifier {
        val showing = mutableListOf<Long>()
        val events = mutableListOf<String>()

        override fun show(note: OfferNote) {
            showing += note.id
            events += "show ${note.id}"
        }

        override fun remove(id: Long) {
            showing -= id
            events += "remove $id"
        }

        override fun removeAll() {
            showing.clear()
            events += "remove all"
        }
    }

    private val one = OfferNote(1, "Chrome on MacBook", "photo.jpg", 2_000)
    private val two = OfferNote(2, null, "3 files", 9_000)

    private fun CoroutineScope.prompts(
        notes: Notes,
        offers: MutableStateFlow<List<OfferNote>>,
        onScreen: MutableStateFlow<Boolean>
    ) = launch { OfferPrompts(notes).run(offers, onScreen) }

    @Test
    fun notifiesEachOfferOnceWhileOffScreenAndRemovesItWhenAnswered() = runTest(
        UnconfinedTestDispatcher()
    ) {
        val notes = Notes()
        val offers = MutableStateFlow(listOf(one))
        val job = prompts(notes, offers, MutableStateFlow(false))
        offers.value = listOf(one, two)
        assertEquals(listOf(1L, 2L), notes.showing)
        offers.value = listOf(two)
        assertEquals(listOf(2L), notes.showing)
        assertEquals(listOf("remove all", "show 1", "show 2", "remove 1"), notes.events)
        job.cancel()
    }

    @Test
    fun aScreenAsksInsteadAndWaitingOffersNotifyAgainWhenItHides() = runTest(
        UnconfinedTestDispatcher()
    ) {
        val notes = Notes()
        val offers = MutableStateFlow(listOf(one))
        val onScreen = MutableStateFlow(true)
        val job = prompts(notes, offers, onScreen)
        offers.value = listOf(one, two)
        assertEquals(emptyList<Long>(), notes.showing)
        onScreen.value = false
        assertEquals(listOf(1L, 2L), notes.showing)
        onScreen.value = true
        assertEquals(emptyList<Long>(), notes.showing)
        job.cancel()
    }

    @Test
    fun stoppingTakesItsNotificationsAway() = runTest(UnconfinedTestDispatcher()) {
        val notes = Notes()
        val job = prompts(notes, MutableStateFlow(listOf(one, two)), MutableStateFlow(false))
        job.cancel()
        assertEquals(emptyList<Long>(), notes.showing)
    }

    @Test
    fun clearsWhatAnEarlierRunLeftBeforeNotifying() = runTest(UnconfinedTestDispatcher()) {
        val notes = Notes().apply { showing += 7 }
        val job = prompts(notes, MutableStateFlow(listOf(one)), MutableStateFlow(false))
        assertEquals(listOf(1L), notes.showing)
        job.cancel()
    }
}
