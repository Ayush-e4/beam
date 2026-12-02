package app.beam.share

import app.beam.core.app.StartupState

/** Whether the share sheet can list devices yet. */
enum class SheetStartup {
    /** Beam is starting: the list isn't known yet, so it isn't empty either. */
    STARTING,
    READY,

    /** Beam couldn't start: nothing can be sent until it does. */
    FAILED
}

/**
 * What the share sheet shows while Beam is in [this] state, once the devices are [listed]
 * (until then, an empty list would wrongly say none are paired).
 */
fun StartupState<*>.sheetStartup(listed: Boolean): SheetStartup = when (this) {
    StartupState.Starting -> SheetStartup.STARTING
    is StartupState.Ready -> if (listed) SheetStartup.READY else SheetStartup.STARTING
    is StartupState.Failed -> SheetStartup.FAILED
}
