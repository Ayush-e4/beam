package app.beam.core.app

import app.beam.core.BeamException
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException

/** Why Beam couldn't start, in terms the app can explain and act on. */
enum class StartupProblem {
    /** Android Keystore refused to make or use the key that protects this phone's identity. */
    KEYSTORE,

    /** The identity or the app's lists couldn't be read or written: storage may be full. */
    STORAGE,

    /** The engine couldn't start. */
    ENGINE,

    /** Anything else: a bug. */
    UNEXPECTED;

    companion object {
        /** The problem behind [cause], a failure from building Beam. */
        fun of(cause: Exception): StartupProblem = when (cause) {
            is GeneralSecurityException, is ProviderException -> KEYSTORE
            is IOException, is BeamException.Storage -> STORAGE
            is BeamException -> ENGINE
            else -> UNEXPECTED
        }
    }
}
