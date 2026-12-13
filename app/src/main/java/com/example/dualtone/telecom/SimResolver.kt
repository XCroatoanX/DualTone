package com.example.dualtone.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.dualtone.data.RingtoneSelection
import com.example.dualtone.data.SimSlotInfo

/**
 * Lightweight descriptor of an active SIM subscription used for pure, unit-testable slot matching.
 */
data class SubscriptionDescriptor(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String?,
    val iccId: String?,
    val isEmbedded: Boolean,
)

/**
 * Result of resolving an incoming call's [PhoneAccountHandle] to a SIM slot.
 */
data class ResolvedSim(
    val slotIndex: Int,
    val subscriptionId: Int?,
    val label: String,
)

object SimResolver {

    const val SIM_SLOT_COUNT = 2
    private const val EMERGENCY_PHONE_ACCOUNT_ID = "E"

    fun hasPhonePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun readActiveSubscriptions(context: Context): List<SubscriptionDescriptor> {
        if (!hasPhonePermission(context)) return emptyList()

        val subscriptionManager =
            context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()

        return try {
            subscriptionManager.activeSubscriptionInfoList
                .orEmpty()
                .map { info -> info.toDescriptor() }
                .sortedBy { it.slotIndex }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    fun buildSimSlots(
        context: Context,
        selections: Map<Int, RingtoneSelection>,
    ): List<SimSlotInfo> {
        val descriptors = readActiveSubscriptions(context)
        return buildSimSlotsFromDescriptors(descriptors, selections)
    }

    /**
     * Builds the fixed 2-slot list (SIM 1 & SIM 2) from active subscription descriptors.
     * Always yields slots 0 and 1 so the user can configure both even if one slot is empty.
     */
    /**
     * Maps active subscription descriptors to SIM slot indices (0 for SIM 1, 1 for SIM 2).
     * Ensures consistent slot indexing even if Android OS assigns duplicate or non-standard
     * slot indices to eSIMs or DSDS configurations.
     */
    fun mapDescriptorsToSlots(descriptors: List<SubscriptionDescriptor>): Map<Int, SubscriptionDescriptor> {
        if (descriptors.isEmpty()) return emptyMap()

        val result = mutableMapOf<Int, SubscriptionDescriptor>()
        val remaining = descriptors.toMutableList()

        // 1. Assign exact slotIndex matches (0 and 1) if unique
        val slot0Match = remaining.firstOrNull { it.slotIndex == 0 }
        if (slot0Match != null) {
            result[0] = slot0Match
            remaining.remove(slot0Match)
        }

        val slot1Match = remaining.firstOrNull { it.slotIndex == 1 }
        if (slot1Match != null) {
            result[1] = slot1Match
            remaining.remove(slot1Match)
        }

        // 2. Fill unassigned slots with remaining active descriptors in order
        for (slotIndex in 0 until SIM_SLOT_COUNT) {
            if (!result.containsKey(slotIndex) && remaining.isNotEmpty()) {
                result[slotIndex] = remaining.removeAt(0)
            }
        }

        return result
    }

    /**
     * Builds the fixed 2-slot list (SIM 1 & SIM 2) from active subscription descriptors.
     * Always yields slots 0 and 1 so the user can configure both even if one slot is empty.
     */
    fun buildSimSlotsFromDescriptors(
        descriptors: List<SubscriptionDescriptor>,
        selections: Map<Int, RingtoneSelection>,
    ): List<SimSlotInfo> {
        val slotMap = mapDescriptorsToSlots(descriptors)
        return (0 until SIM_SLOT_COUNT).map { slotIndex ->
            val match = slotMap[slotIndex]

            SimSlotInfo(
                slotIndex = slotIndex,
                subscriptionId = match?.subscriptionId,
                displayName = match?.displayName?.takeIf { it.isNotBlank() }
                    ?: "SIM ${slotIndex + 1}",
                carrierName = match?.carrierName?.takeIf { it.isNotBlank() },
                isEmbedded = match?.isEmbedded == true,
                isActive = match != null,
                selection = selections[slotIndex] ?: RingtoneSelection.SystemDefault,
            )
        }
    }

    /**
     * Finds the [PhoneAccountHandle] that Telephony uses for the given SIM slot.
     *
     * Android 17 stores per-SIM ringtones under the SIM's [PhoneAccountHandle] (see
     * `RingtoneManager.getRingtoneUriForPhoneAccountHandle`), so we need the same handle to write
     * the right setting.
     */
    @SuppressLint("MissingPermission")
    fun resolvePhoneAccountHandleForSlot(context: Context, slotIndex: Int): PhoneAccountHandle? {
        if (!hasPhonePermission(context)) return null
        val descriptors = readActiveSubscriptions(context)
        if (descriptors.isEmpty()) return null
        val descriptor = mapDescriptorsToSlots(descriptors)[slotIndex] ?: return null

        val telecomManager = context.getSystemService(TelecomManager::class.java) ?: return null
        val accounts = try {
            telecomManager.callCapablePhoneAccounts
        } catch (_: SecurityException) {
            emptyList()
        }
        if (accounts.isEmpty()) return null

        // Restrict to real SIM accounts so e.g. a SIP account can never be matched by id.
        val simAccounts = accounts.filter { handle ->
            val account = try {
                telecomManager.getPhoneAccount(handle)
            } catch (_: Exception) {
                null
            }
            handle.id != EMERGENCY_PHONE_ACCOUNT_ID &&
                account?.hasCapabilities(PhoneAccount.CAPABILITY_SIM_SUBSCRIPTION) == true
        }.ifEmpty { accounts }

        // AOSP registers SIM accounts with the subscription id as the account id.
        simAccounts.firstOrNull { it.id == descriptor.subscriptionId.toString() }?.let { return it }

        // Fall back to asking telephony which subscription each account belongs to.
        val telephonyManager = context.getSystemService(TelephonyManager::class.java)
        if (telephonyManager != null) {
            for (handle in simAccounts) {
                val subId = try {
                    telephonyManager.getSubscriptionId(handle)
                } catch (_: Exception) {
                    SubscriptionManager.INVALID_SUBSCRIPTION_ID
                }
                if (subId == descriptor.subscriptionId) return handle
            }
        }

        // Some implementations use the ICCID as the account id instead.
        val iccId = descriptor.iccId
        if (!iccId.isNullOrBlank()) {
            simAccounts.firstOrNull { it.id.equals(iccId, ignoreCase = true) }?.let { return it }
        }

        return null
    }

    /**
     * Resolves an incoming call to a SIM slot (0 or 1), if identifiable.
     *
     * Note: the account handle in Call.Details is not guaranteed to be populated for call
     * screening (the platform only documents a subset of the details), which is why we fall back
     * to checking which subscription is currently in the RINGING state.
     */
    @SuppressLint("MissingPermission")
    fun resolveIncomingCallSim(
        context: Context,
        accountHandle: PhoneAccountHandle?,
    ): ResolvedSim? {
        val descriptors = readActiveSubscriptions(context)
        if (descriptors.isEmpty()) return null
        val slotMap = mapDescriptorsToSlots(descriptors)

        if (accountHandle != null) {
            // Strategy 1: Public TelephonyManager API mapping PhoneAccountHandle -> subscriptionId.
            if (hasPhonePermission(context)) {
                val telephonyManager = context.getSystemService(TelephonyManager::class.java)
                val subTelephony = try {
                    telephonyManager?.createForPhoneAccountHandle(accountHandle)
                } catch (_: SecurityException) {
                    null
                }
                val subId = subTelephony?.subscriptionId ?: SubscriptionManager.INVALID_SUBSCRIPTION_ID
                if (SubscriptionManager.isValidSubscriptionId(subId)) {
                    val matchedSlot = slotForSubscriptionId(subId, descriptors, slotMap)
                    if (matchedSlot != null) {
                        return resolvedSimFor(matchedSlot, subId, descriptors, slotMap)
                    }
                }
            }

            // Strategy 2: Match PhoneAccountHandle.id against subscriptionId or ICCID.
            val idMatchedSlot = matchHandleIdToSlotIndex(accountHandle.id, descriptors, slotMap)
            if (idMatchedSlot != null) {
                return resolvedSimFor(idMatchedSlot, null, descriptors, slotMap)
            }
        }

        // Strategy 3: Ask telephony which subscription is currently ringing. This works even when
        // the platform does not supply an account handle to the screening service.
        resolveRingingSubscription(context, descriptors)?.let { return it }

        if (accountHandle != null && hasPhonePermission(context)) {
            // Strategy 4: Match index in TelecomManager.callCapablePhoneAccounts.
            val telecomManager = context.getSystemService(TelecomManager::class.java)
            val accounts = try {
                telecomManager?.callCapablePhoneAccounts.orEmpty()
            } catch (_: SecurityException) {
                emptyList()
            }
            val accountIndex = accounts.indexOf(accountHandle)
            if (accountIndex in 0 until SIM_SLOT_COUNT && slotMap.containsKey(accountIndex)) {
                return resolvedSimFor(accountIndex, null, descriptors, slotMap)
            }
        }

        return null
    }

    @SuppressLint("MissingPermission")
    private fun resolveRingingSubscription(
        context: Context,
        descriptors: List<SubscriptionDescriptor>,
    ): ResolvedSim? {
        if (!hasPhonePermission(context)) return null
        val telephonyManager = context.getSystemService(TelephonyManager::class.java) ?: return null

        val ringing = descriptors.filter { descriptor ->
            try {
                telephonyManager.createForSubscriptionId(descriptor.subscriptionId)
                    .callStateForSubscription == TelephonyManager.CALL_STATE_RINGING
            } catch (_: Exception) {
                false
            }
        }

        // Only trust the result when exactly one subscription is ringing.
        if (ringing.size != 1) return null
        val descriptor = ringing.first()
        val slotMap = mapDescriptorsToSlots(descriptors)
        val slotIndex = slotForSubscriptionId(descriptor.subscriptionId, descriptors, slotMap)
            ?: return null
        return resolvedSimFor(slotIndex, descriptor.subscriptionId, descriptors, slotMap)
    }

    internal fun slotForSubscriptionId(
        subscriptionId: Int,
        descriptors: List<SubscriptionDescriptor>,
        slotMap: Map<Int, SubscriptionDescriptor> = mapDescriptorsToSlots(descriptors),
    ): Int? {
        return slotMap.entries.firstOrNull { it.value.subscriptionId == subscriptionId }?.key
    }

    private fun resolvedSimFor(
        slotIndex: Int,
        subscriptionId: Int?,
        descriptors: List<SubscriptionDescriptor>,
        slotMap: Map<Int, SubscriptionDescriptor>,
    ): ResolvedSim {
        val descriptor = slotMap[slotIndex]
            ?: descriptors.firstOrNull { it.subscriptionId == subscriptionId }
        return ResolvedSim(
            slotIndex = slotIndex,
            subscriptionId = subscriptionId ?: descriptor?.subscriptionId,
            label = descriptor?.displayName?.takeIf { it.isNotBlank() } ?: "SIM ${slotIndex + 1}",
        )
    }

    internal fun matchHandleIdToSlotIndex(
        handleId: String?,
        descriptors: List<SubscriptionDescriptor>,
        slotMap: Map<Int, SubscriptionDescriptor> = mapDescriptorsToSlots(descriptors),
    ): Int? {
        if (handleId.isNullOrBlank() || descriptors.isEmpty()) return null
        val trimmed = handleId.trim()

        val bySubId = slotMap.entries.firstOrNull { it.value.subscriptionId.toString() == trimmed }
        if (bySubId != null) {
            return bySubId.key
        }

        val byIccId = slotMap.entries.firstOrNull { [_, descriptor] ->
            !descriptor.iccId.isNullOrBlank() &&
                (trimmed.equals(descriptor.iccId, ignoreCase = true) ||
                    trimmed.contains(descriptor.iccId, ignoreCase = true))
        }
        if (byIccId != null) {
            return byIccId.key
        }

        return null
    }

    private fun SubscriptionInfo.toDescriptor(): SubscriptionDescriptor {
        return SubscriptionDescriptor(
            subscriptionId = subscriptionId,
            slotIndex = simSlotIndex,
            displayName = displayName?.toString().orEmpty(),
            carrierName = carrierName?.toString(),
            iccId = iccId,
            isEmbedded = isEmbedded,
        )
    }
}
