package com.example.dualtone.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.example.dualtone.data.RingtoneRepository

/**
 * Restores the user's original system ringtone after a call that used a temporary per-SIM
 * override has ended.
 */
class PhoneStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            RingtoneRepository.getInstance(context).restoreBaselineRingtoneIfOverridden()
        }
    }
}
