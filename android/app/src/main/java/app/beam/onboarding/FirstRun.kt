package app.beam.onboarding

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** Whether the person has been through the welcome screens, kept across launches. */
class FirstRun(private val prefs: SharedPreferences) {
    /** True once they finished or skipped the welcome screens. */
    val seen: Boolean get() = prefs.getBoolean(SEEN, false)

    /** The welcome screens are done; they don't show again. */
    fun markSeen() = prefs.edit { putBoolean(SEEN, true) }

    companion object {
        private const val FILE = "beam.first_run"
        private const val SEEN = "seen"

        fun get(context: Context) =
            FirstRun(context.getSharedPreferences(FILE, Context.MODE_PRIVATE))
    }
}
