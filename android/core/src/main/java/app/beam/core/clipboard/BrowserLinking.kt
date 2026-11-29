package app.beam.core.clipboard

import app.beam.core.BrowserPairing
import app.beam.core.Engine
import app.beam.core.PairedDevice
import app.beam.core.network.PhoneAddresses
import app.beam.core.trust.DeviceKind
import app.beam.core.trust.TrustedDevice
import app.beam.core.trust.TrustedDevices

/**
 * Links this phone's clipboard with the browser whose pairing code was scanned. The browser
 * can't accept connections, so the phone serves and tells it where to connect: [start] posts
 * a sealed offer in the code's room on the [signaling] service, [PendingLink.connect] waits
 * for the browser to pair, and once the person has checked the verification code,
 * [PendingLink.trust] keeps the browser as a trusted device and opens the clipboard link.
 */
class BrowserLinking(
    private val engine: Engine,
    private val links: ClipLinks,
    private val trusted: TrustedDevices,
    /** The signaling service: `wss://…`, or `ws://…` for a local one. */
    private val signaling: String,
    private val addresses: () -> List<String> = PhoneAddresses::find
) {
    /**
     * Starts serving for the browser showing [code] and tells it where to connect.
     *
     * @throws app.beam.core.BeamException.Protocol if it isn't a Beam code, or the phone has
     * no address on a network the browser could share.
     * @throws app.beam.core.BeamException.Network if the signaling service can't be reached
     * or turned the phone away.
     */
    suspend fun start(code: String): PendingLink {
        val pairing = engine.pairWithBrowser(code)
        return try {
            pairing.announce(signaling, addresses())
            PendingLink(pairing, links, trusted)
        } catch (e: Exception) {
            pairing.stop()
            pairing.close()
            throw e
        }
    }
}

/** A browser that paired and waits for the person to compare [verificationCode]. */
data class BrowserToCheck(
    /** The name the browser gave, such as "Chrome on macOS". */
    val name: String,
    /** Six digits the browser shows too; if they match, nobody sat in between. */
    val verificationCode: String
)

/**
 * A browser link in the making: [connect], then [trust] once the codes match, or [close] to
 * give up (also when they don't match).
 */
class PendingLink internal constructor(
    private val pairing: BrowserPairing,
    private val links: ClipLinks,
    private val trusted: TrustedDevices
) : AutoCloseable {
    @Volatile
    private var browser: PairedDevice? = null

    @Volatile
    private var done = false

    /**
     * Waits for the browser to connect and pair, introducing this phone as [phoneName].
     * Browsers holding another code are ignored. Nothing is trusted yet.
     */
    suspend fun connect(phoneName: String): BrowserToCheck {
        val paired = pairing.waitForBrowser(phoneName)
        browser = paired
        return BrowserToCheck(paired.name, paired.verificationCode)
    }

    /**
     * The codes match: keeps the browser as a trusted device called [name] (what the person
     * calls it, which only this phone sees) and links its clipboard.
     *
     * @throws IllegalStateException if no browser has connected yet.
     */
    suspend fun trust(name: String): LinkedDevice {
        val paired = checkNotNull(browser) { "no browser has connected yet" }
        val now = System.currentTimeMillis()
        trusted.add(TrustedDevice.from(paired.copy(name = name), now, DeviceKind.BROWSER))
        val link = pairing.link()
        done = true
        pairing.close() // the link keeps the server it needs
        return links.add(name, link)
    }

    /** Stops: the codes didn't match, or the person gave up. Once linked, it does nothing. */
    override fun close() {
        if (done) return
        done = true
        pairing.stop()
        pairing.close()
    }
}
