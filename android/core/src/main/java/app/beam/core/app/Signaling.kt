package app.beam.core.app

import app.beam.core.BuildConfig

/**
 * The signaling service phones and browsers meet through (`signal/`): `wss://…`, or `ws://…`
 * for a local one. Builds without one can't pair with or reach browsers.
 */
object Signaling {
    const val URL: String = BuildConfig.SIGNAL_URL

    val available: Boolean get() = URL.isNotBlank()
}
