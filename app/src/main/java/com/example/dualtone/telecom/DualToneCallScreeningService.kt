package com.example.dualtone.telecom

import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.dualtone.data.RingtoneRepository
import com.example.dualtone.data.RingtoneSelection
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Intercepts incoming calls and makes sure the assigned per-SIM ringtone is used.
 *
 * On Android 17 the ringer resolves its sound per [android.telecom.PhoneAccountHandle], so
 * [PerSimRingtoneApplier] keeps those settings up to date. Older/OEM implementations that ignore
 * them are covered by temporarily swapping the global ringtone
 * ([RingtoneRepository.applyRingtoneForIncomingCall]); [PhoneStateReceiver] restores it afterwards.
 *
 * The ringtone is deliberately not played by this service: a [CallScreeningService] is unbound as
 * soon as [respondToCall] returns, so a ringtone started here would be stopped almost immediately.
 */
class DualToneCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val repository = RingtoneRepository.getInstance(applicationContext)
        // Re-assert DualTone's per-SIM ringtones in case the system Settings app changed them.
        PerSimRingtoneApplier.sync(applicationContext)

        val resolvedSim = SimResolver.resolveIncomingCallSim(
            context = applicationContext,
            accountHandle = callDetails.accountHandle,
        )

        val timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

        if (resolvedSim == null) {
            // We cannot tell which SIM is ringing, so let Telecom use the normal system ringtone.
            repository.restoreBaselineRingtoneIfOverridden()
            repository.recordRoutedCall("Unknown SIM • System default ($timeStr)")
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val selectionLabel = when (val selection = repository.getSelection(resolvedSim.slotIndex)) {
            RingtoneSelection.SystemDefault -> "System default"
            RingtoneSelection.Silent -> "Silent"
            is RingtoneSelection.Custom -> selection.title
        }
        repository.recordRoutedCall("${resolvedSim.label} • $selectionLabel ($timeStr)")

        val handle = SimResolver.resolvePhoneAccountHandleForSlot(
            applicationContext,
            resolvedSim.slotIndex,
        )
        val perAccountActive = handle != null &&
            repository.isPerAccountSelectionActive(handle, resolvedSim.slotIndex)

        // When Telecom already uses the per-SIM setting we must not touch the global ringtone.
        // Otherwise the returned value is true only for Silent.
        val silenceCall = !perAccountActive && repository.applyRingtoneForIncomingCall(resolvedSim.slotIndex)

        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSilenceCall(silenceCall)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()

        respondToCall(callDetails, response)
    }
}
