package app.beam.core.app

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the name chosen in Beam is kept. */
interface NameStore {
    /** The name chosen, or null if none was. */
    fun read(): String?

    /** Keeps [name], or forgets the chosen one for null. */
    fun write(name: String?)
}

/**
 * The name this phone goes by: the one chosen in Beam's settings, or else Android's own name
 * for it ([systemName]). Devices see it when they pair with this phone, and in its hello.
 */
class PhoneNames(private val store: NameStore, private val systemName: () -> String) {
    private val chosenName = MutableStateFlow(store.read()?.let(::clean))
    private val current = MutableStateFlow(chosenName.value ?: systemName())

    /** The name chosen in Beam, or null while the phone goes by Android's name. */
    val chosen: StateFlow<String?> = chosenName.asStateFlow()

    /** The name the phone goes by now. */
    val name: StateFlow<String> = current.asStateFlow()

    /** Android's own name for this phone, which [name] falls back to. */
    val system: String get() = systemName()

    /**
     * Makes [name] (cleaned up) this phone's name and keeps it; null, or a blank name, goes
     * back to Android's name.
     */
    @Synchronized
    fun choose(name: String?) {
        val clean = name?.let(::clean)
        store.write(clean)
        chosenName.value = clean
        current.value = clean ?: systemName()
    }

    companion object {
        /** The longest name, in characters: it has to fit a row in another device's list. */
        const val MAX_CHARS = 40

        private val SPACES = Regex("""\s+""")

        /** [name] without control characters or extra spaces, cut to [MAX_CHARS]; null if blank. */
        fun clean(name: String): String? = name.filterNot(Char::isISOControl)
            .replace(SPACES, " ")
            .trim()
            .take(MAX_CHARS)
            .trimEnd()
            .ifEmpty { null }

        @Volatile
        private var instance: PhoneNames? = null

        /** This process's phone names, kept in Beam's preferences. */
        fun get(context: Context): PhoneNames = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(context: Context): PhoneNames {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val store = object : NameStore {
                override fun read(): String? = prefs.getString(KEY, null)

                override fun write(name: String?) {
                    prefs.edit { if (name == null) remove(KEY) else putString(KEY, name) }
                }
            }
            return PhoneNames(store) { systemPhoneName(context) }
        }

        private const val PREFS = "beam.settings"
        private const val KEY = "phone_name"
    }
}
