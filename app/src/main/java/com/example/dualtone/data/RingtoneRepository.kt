package com.example.dualtone.data

import android.content.Context
import android.content.SharedPreferences
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import android.telecom.PhoneAccountHandle
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists per-SIM ringtone selections and coordinates safe switching of the system ringtone
 * while preserving the user's baseline default ringtone.
 */
class RingtoneRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _selections = MutableStateFlow(loadAllSelections())
    val selections: StateFlow<Map<Int, RingtoneSelection>> = _selections.asStateFlow()

    private val _lastRoutedSummary = MutableStateFlow(prefs.getString(KEY_LAST_ROUTED, null))
    val lastRoutedSummary: StateFlow<String?> = _lastRoutedSummary.asStateFlow()

    fun getSelection(slotIndex: Int): RingtoneSelection {
        return readSelectionFromPrefs(slotIndex)
    }

    fun saveSelection(slotIndex: Int, selection: RingtoneSelection) {
        prefs.edit {
            putBoolean(keyConfigured(slotIndex), true)
            when (selection) {
                RingtoneSelection.SystemDefault -> {
                    putString(keyMode(slotIndex), MODE_DEFAULT)
                    remove(keyUri(slotIndex))
                    remove(keyTitle(slotIndex))
                }

                RingtoneSelection.Silent -> {
                    putString(keyMode(slotIndex), MODE_SILENT)
                    remove(keyUri(slotIndex))
                    remove(keyTitle(slotIndex))
                }

                is RingtoneSelection.Custom -> {
                    putString(keyMode(slotIndex), MODE_CUSTOM)
                    putString(keyUri(slotIndex), selection.uriString)
                    putString(keyTitle(slotIndex), selection.title)
                }
            }
        }
        _selections.value = loadAllSelections()
    }

    /**
     * Resolves a human-readable ringtone title using [RingtoneManager], with a safe fallback.
     */
    fun resolveRingtoneTitle(uri: Uri): String {
        return try {
            val ringtone = RingtoneManager.getRingtone(appContext, uri)
            ringtone?.getTitle(appContext)?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment
                ?: "Custom ringtone"
        } catch (_: Exception) {
            uri.lastPathSegment ?: "Custom ringtone"
        }
    }

    fun getBaselineDefaultRingtoneTitle(): String? {
        val uri = getBaselineOrCurrentSystemRingtoneUri() ?: return null
        return resolveRingtoneTitle(uri)
    }

    /**
     * Applies the configured ringtone for the given SIM slot right before Telecom starts ringing.
     *
     * For [RingtoneSelection.Custom] the system default ringtone is temporarily replaced so that
     * Telecom's ringer itself plays the SIM ringtone. [restoreBaselineRingtoneIfOverridden] must be
     * called once the call has ended.
     *
     * @return true if Telecom should silence the call (when the user chose Silent for this SIM).
     */
    fun applyRingtoneForIncomingCall(slotIndex: Int): Boolean {
        return when (val selection = getSelection(slotIndex)) {
            RingtoneSelection.Silent -> {
                restoreBaselineRingtoneIfOverridden()
                true
            }

            RingtoneSelection.SystemDefault -> {
                restoreBaselineRingtoneIfOverridden()
                false
            }

            is RingtoneSelection.Custom -> {
                applyCustomSystemRingtone(selection.uriString.toUri())
                false
            }
        }
    }

    /**
     * Mirrors the selection into the per-[PhoneAccountHandle] ringtone setting that Android 17
     * uses for incoming calls (and that the system Settings app exposes as "SIM ringtone").
     *
     * Writing the setting directly instead of going through
     * `RingtoneManager.setRingtoneUri` guarantees that devices without per-account support only
     * ignore an unused setting instead of overwriting the global system ringtone. Slots the user
     * never configured are left untouched.
     */
    fun applyPerAccountSelection(handle: PhoneAccountHandle, slotIndex: Int) {
        if (!Settings.System.canWrite(appContext)) return
        if (!isSlotConfigured(slotIndex)) return

        val value = (getSelection(slotIndex) as? RingtoneSelection.Custom)?.uriString
        try {
            Settings.System.putString(appContext.contentResolver, perAccountSettingKey(handle), value)
        } catch (_: Exception) {
            // Ignored: fall back to the per-call system ringtone swap.
        }
    }

    /**
     * Returns true when Telecom will already play the configured custom ringtone for this SIM,
     * i.e. the per-account ringtone is in effect and no global swap is needed.
     */
    fun isPerAccountSelectionActive(handle: PhoneAccountHandle, slotIndex: Int): Boolean {
        val selection = getSelection(slotIndex) as? RingtoneSelection.Custom ?: return false
        return try {
            ringtoneUrisMatch(
                actual = RingtoneManager.getRingtoneUriForPhoneAccountHandle(appContext, handle)
                    ?.toString(),
                expected = selection.uriString,
            )
        } catch (_: Exception) {
            false
        }
    }

    fun isSlotConfigured(slotIndex: Int): Boolean {
        return when (prefs.getString(keyMode(slotIndex), null)) {
            // Existing installs predate the flag, so infer it from the stored selection.
            MODE_SILENT, MODE_CUSTOM -> true
            else -> prefs.getBoolean(keyConfigured(slotIndex), false)
        }
    }

    private fun perAccountSettingKey(handle: PhoneAccountHandle): String {
        // Mirrors RingtoneManager.RINGTONE_DELIMITER_FOR_PHONE_ACCOUNT_HANDLE ("_id_") in AOSP.
        return "${Settings.System.RINGTONE}_id_${handle.id}"
    }

    fun recordRoutedCall(summary: String) {
        prefs.edit {
            putString(KEY_LAST_ROUTED, summary)
        }
        _lastRoutedSummary.value = summary
    }

    private fun applyCustomSystemRingtone(targetUri: Uri): Boolean {
        return Settings.System.canWrite(appContext) && try {
            val currentUri = RingtoneManager.getActualDefaultRingtoneUri(
                appContext,
                RingtoneManager.TYPE_RINGTONE,
            )
            val lastApplied = prefs.getString(KEY_LAST_APPLIED_URI, null)

            // Snapshot user's manual system ringtone if it wasn't set by DualTone.
            if (currentUri?.toString() != lastApplied) {
                prefs.edit {
                    putString(KEY_BASELINE_URI, currentUri?.toString().orEmpty())
                }
            }

            if (currentUri != targetUri) {
                RingtoneManager.setActualDefaultRingtoneUri(
                    appContext,
                    RingtoneManager.TYPE_RINGTONE,
                    targetUri,
                )
            }
            prefs.edit {
                putString(KEY_LAST_APPLIED_URI, targetUri.toString())
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Restores the ringtone the user had before DualTone temporarily applied a per-SIM one.
     * Safe to call at any time; it only acts while our override is still the active ringtone.
     */
    fun restoreBaselineRingtoneIfOverridden() {
        if (!Settings.System.canWrite(appContext)) return

        try {
            val lastApplied = prefs.getString(KEY_LAST_APPLIED_URI, null) ?: return
            val currentUri = RingtoneManager.getActualDefaultRingtoneUri(
                appContext,
                RingtoneManager.TYPE_RINGTONE,
            )
            // Only restore if the current system ringtone is still our temporary SIM override.
            if (currentUri?.toString() == lastApplied && prefs.contains(KEY_BASELINE_URI)) {
                val baselineUriString = prefs.getString(KEY_BASELINE_URI, null)
                val baselineUri = baselineUriString?.takeIf { it.isNotBlank() }?.toUri()
                RingtoneManager.setActualDefaultRingtoneUri(
                    appContext,
                    RingtoneManager.TYPE_RINGTONE,
                    baselineUri,
                )
            }
            prefs.edit {
                remove(KEY_LAST_APPLIED_URI)
            }
        } catch (_: Exception) {
            // Ignored: the system ringtone will simply keep the last applied value.
        }
    }

    private fun getBaselineOrCurrentSystemRingtoneUri(): Uri? {
        val lastApplied = prefs.getString(KEY_LAST_APPLIED_URI, null)
        val currentUri = RingtoneManager.getActualDefaultRingtoneUri(
            appContext,
            RingtoneManager.TYPE_RINGTONE,
        )
        if (currentUri?.toString() != lastApplied) {
            return currentUri
        }
        val baselineUri = prefs.getString(KEY_BASELINE_URI, null)
            ?.takeIf { it.isNotBlank() }
            ?.toUri()
        return baselineUri ?: currentUri
    }

    private fun loadAllSelections(): Map<Int, RingtoneSelection> {
        return mapOf(
            0 to readSelectionFromPrefs(0),
            1 to readSelectionFromPrefs(1),
        )
    }

    private fun readSelectionFromPrefs(slotIndex: Int): RingtoneSelection {
        return when (prefs.getString(keyMode(slotIndex), MODE_DEFAULT)) {
            MODE_SILENT -> RingtoneSelection.Silent
            MODE_CUSTOM -> {
                val uri = prefs.getString(keyUri(slotIndex), null)
                val title = prefs.getString(keyTitle(slotIndex), null)
                if (uri.isNullOrBlank()) {
                    RingtoneSelection.SystemDefault
                } else {
                    RingtoneSelection.Custom(
                        uriString = uri,
                        title = title?.takeIf { it.isNotBlank() } ?: "Custom ringtone",
                    )
                }
            }

            else -> RingtoneSelection.SystemDefault
        }
    }

    private fun keyMode(slotIndex: Int) = "slot_${slotIndex}_mode"
    private fun keyUri(slotIndex: Int) = "slot_${slotIndex}_uri"
    private fun keyTitle(slotIndex: Int) = "slot_${slotIndex}_title"
    private fun keyConfigured(slotIndex: Int) = "slot_${slotIndex}_configured"

    companion object {
        private const val PREFS_NAME = "dualtone_prefs"
        private const val MODE_DEFAULT = "default"
        private const val MODE_SILENT = "silent"
        private const val MODE_CUSTOM = "custom"
        private const val KEY_BASELINE_URI = "baseline_ringtone_uri"
        private const val KEY_LAST_APPLIED_URI = "last_applied_uri"
        private const val KEY_LAST_ROUTED = "last_routed_summary"

        /**
         * Compares ringtone URIs while ignoring the optional user id that
         * `RingtoneManager` adds when storing per-account values.
         */
        internal fun ringtoneUrisMatch(actual: String?, expected: String?): Boolean {
            if (actual.isNullOrBlank() || expected.isNullOrBlank()) return false
            if (actual == expected) return true
            return try {
                val a = actual.toUri()
                val b = expected.toUri()
                a.scheme == b.scheme &&
                    a.host == b.host &&
                    a.path == b.path &&
                    a.query == b.query
            } catch (_: Exception) {
                false
            }
        }

        @Volatile
        private var instance: RingtoneRepository? = null

        fun getInstance(context: Context): RingtoneRepository {
            return instance ?: synchronized(this) {
                instance ?: RingtoneRepository(context).also { instance = it }
            }
        }
    }
}
