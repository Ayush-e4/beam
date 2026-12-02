package app.beam.onboarding

import androidx.annotation.StringRes
import app.beam.R
import app.beam.ui.components.BeamState

/** The welcome screens, in order: what Beam does, how it stays private, then pairing. */
enum class WelcomePage(
    @StringRes val eyebrow: Int,
    @StringRes val headline: Int,
    @StringRes val body: Int,
    /** How the beam looks on this page. */
    val beam: BeamState
) {
    WHAT(
        R.string.welcome_what_eyebrow,
        R.string.welcome_what_headline,
        R.string.welcome_what_body,
        BeamState.LINKED
    ),
    PRIVATE(
        R.string.welcome_private_eyebrow,
        R.string.welcome_private_headline,
        R.string.welcome_private_body,
        BeamState.LINKED
    ),
    PAIR(
        R.string.welcome_pair_eyebrow,
        R.string.welcome_pair_headline,
        R.string.welcome_pair_body,
        BeamState.SEARCHING
    );

    /** The page after this one, or null on the last. */
    val next: WelcomePage? get() = entries.getOrNull(ordinal + 1)

    /** The page before this one, or null on the first. */
    val previous: WelcomePage? get() = entries.getOrNull(ordinal - 1)

    /** Shown as "2 / 3". */
    val number: Int get() = ordinal + 1

    companion object {
        val count: Int get() = entries.size
    }
}

/** How the person left the welcome screens. */
enum class WelcomeExit {
    /** "Pair a device": straight to pairing. */
    PAIR,

    /** Skipped, or "Later": home. */
    HOME
}

/**
 * What the private page offers: Android 17 asks before an app may use the local network, so
 * there the page asks for it (with "Not now") while Beam isn't allowed yet.
 */
fun asksForLocalNetwork(sdk: Int, allowed: Boolean): Boolean = sdk >= ANDROID_17 && !allowed

/** Android 17's local network permission. */
const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

private const val ANDROID_17 = 37
