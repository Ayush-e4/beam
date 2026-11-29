package app.beam.pair

/** Every Beam pairing code starts with this (`INVITE_PREFIX` in beam-core's invite.rs). */
private const val PREFIX = "BEAM1:"

/** The Beam pairing code in a scanned QR code's [text], or null if it holds something else. */
fun beamCodeIn(text: String?): String? = text?.trim()?.takeIf {
    it.length > PREFIX.length && it.startsWith(PREFIX)
}
