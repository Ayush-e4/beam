package app.beam.ui

import app.beam.core.app.BeamParts
import app.beam.core.app.StartupProblem
import app.beam.core.app.StartupState
import app.beam.core.identity.IdentityOrigin

/** What the home screen says about Beam starting. */
sealed interface EngineStatus {
    data object Starting : EngineStatus

    /** Ready as the device [deviceId]; [replaced] if its old identity was lost. */
    data class Ready(val deviceId: String, val replaced: Boolean) : EngineStatus

    data class Failed(val problem: StartupProblem) : EngineStatus
}

/** The status to show for this state of Beam's startup. */
fun StartupState<BeamParts>.toEngineStatus(): EngineStatus = when (this) {
    StartupState.Starting -> EngineStatus.Starting
    is StartupState.Ready -> EngineStatus.Ready(
        value.identity.identity.deviceId(),
        replaced = value.identity.origin == IdentityOrigin.REPLACED
    )
    is StartupState.Failed -> EngineStatus.Failed(StartupProblem.of(cause))
}
