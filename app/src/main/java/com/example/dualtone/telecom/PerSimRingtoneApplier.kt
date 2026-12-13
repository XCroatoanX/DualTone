package com.example.dualtone.telecom

import android.content.Context
import com.example.dualtone.data.RingtoneRepository

/**
 * Keeps the platform's per-SIM ringtone settings in sync with DualTone's selections.
 *
 * Android 17 lets Telecom pick a ringtone per [android.telecom.PhoneAccountHandle] (this is what
 * the system Settings app exposes as "SIM ringtone"). Writing those settings up front means the
 * correct ringtone is used even if the call screening service never runs, and it avoids racing
 * the ringer right before a call.
 */
object PerSimRingtoneApplier {

    /**
     * Applies every configured slot to its SIM's [android.telecom.PhoneAccountHandle].
     *
     * @return the slots whose per-account ringtone could be applied.
     */
    fun sync(context: Context): Set<Int> {
        val appContext = context.applicationContext
        val repository = RingtoneRepository.getInstance(appContext)
        val applied = mutableSetOf<Int>()

        // Recover from a missed call-end broadcast before applying the current selections.
        repository.restoreBaselineRingtoneIfOverridden()

        for (slotIndex in 0 until SimResolver.SIM_SLOT_COUNT) {
            if (!repository.isSlotConfigured(slotIndex)) continue
            val handle = SimResolver.resolvePhoneAccountHandleForSlot(appContext, slotIndex)
                ?: continue
            repository.applyPerAccountSelection(handle, slotIndex)
            applied += slotIndex
        }

        return applied
    }
}
