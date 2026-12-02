package app.beam.hotspot

import androidx.annotation.StringRes
import app.beam.R
import app.beam.core.network.HotspotOff
import app.beam.core.network.HotspotProblem
import app.beam.core.network.HotspotState

/** What the hotspot card's button does. */
enum class HotspotAction { OPEN, CLOSE, NONE }

/**
 * How the hotspot card looks in a [HotspotState]: its [title] and [body], the [button] label
 * and what it does, and whether the body is a problem ([problem]).
 */
data class HotspotLook(
    @StringRes val title: Int,
    @StringRes val body: Int,
    @StringRes val button: Int,
    val action: HotspotAction,
    val problem: Boolean = false
) {
    companion object {
        fun of(state: HotspotState): HotspotLook = when (state) {
            is HotspotState.Off -> off(state.why)
            HotspotState.Opening -> HotspotLook(
                R.string.hotspot_title,
                R.string.hotspot_body,
                R.string.hotspot_opening,
                HotspotAction.NONE
            )
            is HotspotState.On -> HotspotLook(
                R.string.hotspot_on_title,
                R.string.hotspot_on_body,
                R.string.hotspot_close,
                HotspotAction.CLOSE
            )
            is HotspotState.Failed -> HotspotLook(
                R.string.hotspot_failed_title,
                bodyFor(state.problem),
                R.string.action_try_again,
                HotspotAction.OPEN,
                problem = true
            )
        }

        private fun off(why: HotspotOff?): HotspotLook {
            val body = when (why) {
                HotspotOff.IDLE -> R.string.hotspot_closed_idle
                HotspotOff.STOPPED_BY_ANDROID -> R.string.hotspot_closed_by_android
                HotspotOff.CLOSED, null -> R.string.hotspot_body
            }
            return HotspotLook(
                R.string.hotspot_title,
                body,
                R.string.hotspot_open,
                HotspotAction.OPEN
            )
        }

        @StringRes
        private fun bodyFor(problem: HotspotProblem): Int = when (problem) {
            HotspotProblem.NEEDS_PERMISSION -> R.string.hotspot_problem_permission
            HotspotProblem.LOCATION_OFF -> R.string.hotspot_problem_location
            HotspotProblem.NO_CHANNEL -> R.string.hotspot_problem_channel
            HotspotProblem.INCOMPATIBLE_MODE -> R.string.hotspot_problem_busy
            HotspotProblem.NOT_ALLOWED -> R.string.hotspot_problem_not_allowed
            HotspotProblem.FAILED -> R.string.hotspot_problem_failed
        }
    }
}
