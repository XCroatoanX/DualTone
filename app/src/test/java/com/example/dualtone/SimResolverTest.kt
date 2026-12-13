package com.example.dualtone

import com.example.dualtone.data.RingtoneSelection
import com.example.dualtone.data.SetupStatus
import com.example.dualtone.telecom.SimResolver
import com.example.dualtone.telecom.SubscriptionDescriptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimResolverTest {

    private val sim1 = SubscriptionDescriptor(
        subscriptionId = 1,
        slotIndex = 0,
        displayName = "Personal",
        carrierName = "Google Fi",
        iccId = "8901260000000000001",
        isEmbedded = false,
    )

    private val sim2 = SubscriptionDescriptor(
        subscriptionId = 4,
        slotIndex = 1,
        displayName = "Work",
        carrierName = "T-Mobile",
        iccId = "8901260000000000002",
        isEmbedded = true,
    )

    @Test
    fun buildSimSlots_alwaysReturnsTwoSlotsWithSelections() {
        val custom1 = RingtoneSelection.Custom("content://media/1", "Chime")
        val slots = SimResolver.buildSimSlotsFromDescriptors(
            descriptors = listOf(sim2),
            selections = mapOf(
                0 to custom1,
                1 to RingtoneSelection.Silent,
            ),
        )

        assertEquals(2, slots.size)
        assertFalse(slots[0].isActive)
        assertEquals("SIM 1", slots[0].displayName)
        assertEquals(custom1, slots[0].selection)

        assertTrue(slots[1].isActive)
        assertEquals("Work", slots[1].displayName)
        assertEquals("T-Mobile", slots[1].carrierName)
        assertTrue(slots[1].isEmbedded)
        assertEquals(RingtoneSelection.Silent, slots[1].selection)
    }

    @Test
    fun matchHandleId_matchesSubscriptionIdAndIccId() {
        val descriptors = listOf(sim1, sim2)

        assertEquals(0, SimResolver.matchHandleIdToSlotIndex("1", descriptors))
        assertEquals(1, SimResolver.matchHandleIdToSlotIndex("4", descriptors))
        assertEquals(1, SimResolver.matchHandleIdToSlotIndex("8901260000000000002", descriptors))
        assertEquals(0, SimResolver.matchHandleIdToSlotIndex("icc:8901260000000000001", descriptors))
        assertNull(SimResolver.matchHandleIdToSlotIndex("unknown", descriptors))
        assertNull(SimResolver.matchHandleIdToSlotIndex(null, descriptors))
    }

    @Test
    fun setupStatus_requiresContactsPermissionForReadiness() {
        // Without READ_CONTACTS Android does not deliver calls from saved contacts to the
        // screening service, so the app is not actually ready even though other setup is done.
        val missingContacts = SetupStatus(
            hasCallScreeningRole = true,
            canWriteSettings = true,
            hasPhonePermission = true,
            hasContactsPermission = false,
        )
        assertFalse(missingContacts.isCoreReady)
        assertFalse(missingContacts.isFullyReady)

        val full = missingContacts.copy(hasContactsPermission = true)
        assertTrue(full.isCoreReady)
        assertTrue(full.isFullyReady)

        val missingRole = full.copy(hasCallScreeningRole = false)
        assertFalse(missingRole.isCoreReady)
        assertFalse(missingRole.isFullyReady)
    }

    @Test
    fun slotForSubscriptionId_matchesActiveSubscription() {
        val descriptors = listOf(sim1, sim2)

        assertEquals(0, SimResolver.slotForSubscriptionId(1, descriptors))
        assertEquals(1, SimResolver.slotForSubscriptionId(4, descriptors))
        assertNull(SimResolver.slotForSubscriptionId(999, descriptors))
    }
}
