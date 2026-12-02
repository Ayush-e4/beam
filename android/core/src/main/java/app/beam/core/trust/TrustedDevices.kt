package app.beam.core.trust

import android.content.Context
import android.util.Log
import app.beam.core.PeerIntroduction
import app.beam.core.TrustedKeys
import app.beam.core.storage.writeAtomically
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The devices this phone trusts, kept in [file] with this phone's discovery generation. Reads
 * come from memory; every change is written atomically, so a crash never leaves a
 * half-written list. Unreadable files throw rather than silently forgetting every trusted
 * device. Pass it to `Engine.listen` so each offer says whether it comes from a trusted
 * device, and trusted devices can say their new name and discovery key.
 */
class TrustedDevices(
    private val file: File,
    /** Told when the engine asked and the list couldn't be read or written. */
    private val onUnreadable: (IOException) -> Unit = { e ->
        Log.e(TAG, "trusted devices unreadable; treating the sender as unknown", e)
    }
) : TrustedKeys {
    private var list: TrustedList? = null
    private val saved = MutableStateFlow(0L)

    /** Counts the changes saved so far: collect it to read [all] again after each. */
    val changes: StateFlow<Long> = saved.asStateFlow()

    /** Every trusted device, most recently paired first. */
    @Synchronized
    @Throws(IOException::class)
    fun all(): List<TrustedDevice> = loaded().devices.sortedByDescending { it.pairedAtMillis }

    /** The trusted browsers, which this phone meets in their signaling rooms. */
    @Synchronized
    @Throws(IOException::class)
    fun browsers(): List<TrustedDevice> = all().filter { it.kind == DeviceKind.BROWSER }

    /** The trusted device with [publicKey], if any: the check before accepting a transfer. */
    @Synchronized
    @Throws(IOException::class)
    fun find(publicKey: ByteArray): TrustedDevice? =
        loaded().devices.firstOrNull { it.publicKey.contentEquals(publicKey) }

    /**
     * This phone's discovery generation: 0, and one more each time a trusted phone is
     * removed. Give it to `Engine.setDiscoveryGeneration`.
     */
    @Synchronized
    @Throws(IOException::class)
    fun generation(): Int = loaded().generation

    /**
     * The trusted phones that can't recognise this phone yet: they have an older discovery
     * key. Tell them the new one (`Engine.refreshPeer`), then [refreshed].
     */
    @Synchronized
    @Throws(IOException::class)
    fun behind(): List<TrustedDevice> = loaded().let { now ->
        now.devices.filter { it.kind == DeviceKind.PHONE && it.knowsGeneration < now.generation }
    }

    /**
     * For the engine: whether [publicKey] belongs to a trusted device. If the list can't be
     * read, the sender is treated as unknown, so the person is asked rather than trusting it.
     */
    override fun isTrusted(publicKey: ByteArray): Boolean = try {
        find(publicKey) != null
    } catch (e: IOException) {
        onUnreadable(e)
        false
    }

    /**
     * For the engine: the trusted device with [publicKey] reconnected to say its [name] and
     * [discoveryKey] now. Keeps them; false if it isn't trusted or the list can't be saved.
     */
    @Synchronized
    override fun refreshDevice(
        publicKey: ByteArray,
        name: String,
        discoveryKey: ByteArray
    ): Boolean = try {
        val device = find(publicKey)
        device?.let { update(it.copy(name = name, discoveryKey = discoveryKey)) }
        device != null
    } catch (e: IOException) {
        onUnreadable(e)
        false
    }

    /**
     * [device] now knows this phone's key for [generation] (`Engine.refreshPeer` returned),
     * and answered with its own [introduction]. Nothing changes if it was removed meanwhile.
     */
    @Synchronized
    @Throws(IOException::class)
    fun refreshed(device: TrustedDevice, generation: Int, introduction: PeerIntroduction) {
        val now = loaded().devices.firstOrNull { it.deviceId == device.deviceId } ?: return
        update(
            now.copy(
                name = introduction.name,
                discoveryKey = introduction.discoveryKey,
                knowsGeneration = maxOf(now.knowsGeneration, generation)
            )
        )
    }

    /**
     * Adds [device], replacing an earlier record of the same device (re-pairing). Pairing
     * gave it this phone's current discovery key.
     */
    @Synchronized
    @Throws(IOException::class)
    fun add(device: TrustedDevice) {
        val now = loaded()
        val known = device.copy(knowsGeneration = now.generation)
        save(now.copy(devices = now.devices.filterNot { it.deviceId == device.deviceId } + known))
    }

    /**
     * Stops trusting the device with [deviceId]; returns whether it was trusted. Removing a
     * phone also moves this phone to the next discovery generation, so the removed phone can
     * no longer recognise it nearby; the phones kept learn the new key from [behind].
     */
    @Synchronized
    @Throws(IOException::class)
    fun remove(deviceId: String): Boolean {
        val now = loaded()
        val gone = now.devices.firstOrNull { it.deviceId == deviceId } ?: return false
        val generation = now.generation + if (gone.kind == DeviceKind.PHONE) 1 else 0
        save(TrustedList(generation, now.devices - gone))
        return true
    }

    private fun update(device: TrustedDevice) {
        val now = loaded()
        val devices = now.devices.map { if (it.deviceId == device.deviceId) device else it }
        if (devices != now.devices) save(now.copy(devices = devices))
    }

    private fun loaded(): TrustedList = list ?: read().also { list = it }

    private fun read(): TrustedList = if (file.exists()) {
        TrustedDevicesFormat.decode(file.readBytes())
    } else {
        TrustedList(0, emptyList())
    }

    private fun save(updated: TrustedList) {
        writeAtomically(file, TrustedDevicesFormat.encode(updated))
        list = updated
        saved.value += 1
    }

    companion object {
        private const val TAG = "BeamTrust"

        /** The app's trusted devices. Not backed up: the identity they trust isn't either. */
        fun forApp(context: Context) =
            TrustedDevices(File(context.noBackupFilesDir, "trusted-devices.bin"))
    }
}
