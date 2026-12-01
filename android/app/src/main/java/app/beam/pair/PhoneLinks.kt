package app.beam.pair

import app.beam.core.BeamException
import app.beam.core.pairing.PhonePairing
import app.beam.core.pairing.PhoneToCheck
import app.beam.core.pairing.ShownCode

/** The phone showing [code], scanned by this one. */
internal class ScannedPhone(private val phones: PhonePairing, private val code: String) :
    PendingDevice {
    private var paired: PhoneToCheck? = null

    override val isPhone = true

    override suspend fun connect(phoneName: String): DeviceToCheck {
        val phone = try {
            phones.scan(code, phoneName)
        } catch (e: BeamException.Protocol) {
            throw PairFailure(PairProblem.BAD_CODE, e)
        } catch (e: BeamException) {
            throw PairFailure(PairProblem.UNREACHABLE, e)
        }
        paired = phone
        return DeviceToCheck(phone.name, phone.verificationCode)
    }

    override suspend fun trust(name: String) = trustPaired(paired, name)

    override fun close() = Unit // nothing stays open once scanned
}

/** This phone's code on screen, until a phone scans it or it is closed. */
internal class ShownPhone(private val shown: ShownCode) : ShownDevice {
    private var paired: PhoneToCheck? = null

    override val code: String get() = shown.code

    override val isPhone = true

    override suspend fun connect(phoneName: String): DeviceToCheck {
        val phone = try {
            shown.waitForPhone(phoneName)
        } catch (e: BeamException) {
            throw PairFailure(PairProblem.UNEXPECTED, e)
        }
        paired = phone
        return DeviceToCheck(phone.name, phone.verificationCode)
    }

    override suspend fun trust(name: String) = trustPaired(paired, name)

    override fun close() = shown.close()
}

private suspend fun trustPaired(paired: PhoneToCheck?, name: String) {
    val phone = paired ?: throw PairFailure(PairProblem.UNEXPECTED)
    saving { phone.trust(name) }
}
