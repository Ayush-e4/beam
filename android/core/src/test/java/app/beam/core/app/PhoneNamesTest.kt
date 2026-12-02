package app.beam.core.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneNamesTest {
    private class MemoryStore(var saved: String? = null) : NameStore {
        override fun read(): String? = saved

        override fun write(name: String?) {
            saved = name
        }
    }

    @Test
    fun `without a chosen name the phone goes by Android's`() {
        val names = PhoneNames(MemoryStore()) { "Galaxy S21 FE" }
        assertEquals("Galaxy S21 FE", names.name.value)
        assertNull(names.chosen.value)
    }

    @Test
    fun `a chosen name wins, is kept, and is there next time`() {
        val store = MemoryStore()
        val names = PhoneNames(store) { "Galaxy S21 FE" }
        names.choose("  Ayush's   phone ")
        assertEquals("Ayush's phone", names.name.value)
        assertEquals("Ayush's phone", names.chosen.value)
        assertEquals("Ayush's phone", store.saved)
        assertEquals("Ayush's phone", PhoneNames(store) { "Galaxy S21 FE" }.name.value)
    }

    @Test
    fun `a blank name or null goes back to Android's`() {
        val store = MemoryStore("Old name")
        val names = PhoneNames(store) { "Pixel 9" }
        assertEquals("Old name", names.name.value)
        names.choose("   ")
        assertEquals("Pixel 9", names.name.value)
        assertNull(store.saved)
        names.choose("Mine")
        names.choose(null)
        assertEquals("Pixel 9", names.name.value)
        assertNull(names.chosen.value)
    }

    @Test
    fun `names lose control characters and are cut to fit`() {
        assertEquals("Pixel9", PhoneNames.clean("Pixel\n9\u0007"))
        assertEquals(PhoneNames.MAX_CHARS, PhoneNames.clean("x".repeat(100))?.length)
        assertEquals("a b", PhoneNames.clean("a" + " ".repeat(PhoneNames.MAX_CHARS) + "b"))
        assertEquals("x".repeat(PhoneNames.MAX_CHARS - 1), PhoneNames.clean("x".repeat(39) + " y"))
        assertNull(PhoneNames.clean("\t \n"))
    }
}
