package app.beam.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    @Test
    fun theInboxShowsAsItsFolderAndTheOneItIsIn() {
        assertEquals("Download/Beam", shortPath(File("/storage/emulated/0/Download/Beam")))
        assertEquals("Beam", shortPath(File("/Beam")))
    }

    @Test
    fun aNameIsWorthSavingOnlyWhenItChangesAndIsntBlank() {
        assertTrue(canSave("Ayush's phone", "Galaxy S21 FE"))
        assertFalse(canSave("Galaxy S21 FE", "Galaxy S21 FE"))
        assertFalse(canSave("  Galaxy S21 FE ", "Galaxy S21 FE"))
        assertFalse(canSave("   ", "Galaxy S21 FE"))
    }
}
