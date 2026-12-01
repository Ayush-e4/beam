package app.beam.pair

/** Where pairing with a computer or another phone has got to. */
sealed interface PairStep {
    /** Looking for a code through the camera. */
    data object Scanning : PairStep

    /** A code was read: telling the computer where to connect, then waiting for it. */
    data object Connecting : PairStep

    /** Showing this phone's [code] (null while it is being made) for another phone to scan. */
    data class Showing(val code: String?) : PairStep

    /**
     * The device called [device] paired (another [phone], or a computer): the person compares
     * [code] with the one on its screen. [trusting] while the yes is being saved.
     */
    data class Checking(
        val device: String,
        val code: String,
        val phone: Boolean = false,
        val trusting: Boolean = false
    ) : PairStep

    /** Trusted and linked under the name [name]. */
    data class Paired(val name: String) : PairStep

    data class Failed(val problem: PairProblem) : PairStep
}

/** Why pairing stopped, each with its own advice on screen. */
enum class PairProblem {
    /** This build has no pairing service to meet computers through. */
    UNAVAILABLE,

    /** Beam itself couldn't start (keys, storage or engine). */
    NOT_STARTED,

    /** This phone has no Wi-Fi (or other local network) address a computer could reach. */
    NO_WIFI,

    /** The code is damaged, or from a Beam that speaks another version. */
    BAD_CODE,

    /** The pairing service couldn't be reached or turned the code away (it may have expired). */
    SERVICE,

    /** The computer never connected. */
    UNREACHABLE,

    /** The person said the codes don't match. */
    MISMATCH,

    /** Saving the computer as trusted failed. */
    STORAGE,

    /** Anything else; logged. */
    UNEXPECTED
}

/** A failure the pairing steps have already explained as a [problem]. */
class PairFailure(val problem: PairProblem, cause: Throwable? = null) :
    Exception(problem.name, cause)
