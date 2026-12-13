package com.example.dualtone.data

/**
 * Represents the user's configured ringtone choice for a specific SIM slot.
 */
sealed interface RingtoneSelection {
    /** Use/restore the phone's baseline system default ringtone. */
    data object SystemDefault : RingtoneSelection

    /** Explicitly silence incoming calls on this SIM. */
    data object Silent : RingtoneSelection

    /** Play a specific ringtone selected via the native Android ringtone picker. */
    data class Custom(
        val uriString: String,
        val title: String,
    ) : RingtoneSelection
}

/**
 * UI & domain model for a SIM slot (SIM 1 = slotIndex 0, SIM 2 = slotIndex 1).
 */
data class SimSlotInfo(
    val slotIndex: Int,
    val subscriptionId: Int?,
    val displayName: String,
    val carrierName: String?,
    val isEmbedded: Boolean,
    val isActive: Boolean,
    val selection: RingtoneSelection,
)

/**
 * Tracks all permissions and system roles required for DualTone to route per-SIM ringtones.
 */
data class SetupStatus(
    val hasCallScreeningRole: Boolean,
    val canWriteSettings: Boolean,
    val hasPhonePermission: Boolean,
    val hasContactsPermission: Boolean,
) {
    /**
     * Android only delivers calls from saved contacts to a CallScreeningService when the app
     * holds READ_CONTACTS, so that permission is required for per-SIM routing to work for every
     * call, not just calls from unknown numbers.
     */
    val isCoreReady: Boolean
        get() = hasCallScreeningRole &&
            canWriteSettings &&
            hasPhonePermission &&
            hasContactsPermission

    val isFullyReady: Boolean
        get() = isCoreReady
}
