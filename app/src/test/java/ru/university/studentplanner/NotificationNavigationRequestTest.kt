package ru.university.studentplanner

import org.junit.Assert.*
import org.junit.Test
import ru.university.studentplanner.navigation.NotificationNavigationRequest

class NotificationNavigationRequestTest {
    @Test fun normalLaunchHasNoCommand() {
        assertNull(NotificationNavigationRequest().pending.value)
    }

    @Test fun acknowledgementConsumesCommand() {
        val request = NotificationNavigationRequest()
        request.receive()
        val id = requireNotNull(request.pending.value)
        request.acknowledge(id)
        assertNull(request.pending.value)
        request.acknowledge(id)
        assertNull(request.pending.value)
    }

    @Test fun nextClickCreatesNewCommandAndOldAcknowledgementCannotRemoveIt() {
        val request = NotificationNavigationRequest()
        request.receive()
        val first = requireNotNull(request.pending.value)
        request.receive()
        val second = requireNotNull(request.pending.value)
        assertNotEquals(first, second)
        request.acknowledge(first)
        assertEquals(second, request.pending.value)
        request.acknowledge(second)
        assertNull(request.pending.value)
    }

    @Test fun unhandledCommandSurvivesActivityStateRestoration() {
        val original = NotificationNavigationRequest()
        original.receive()
        val restored = NotificationNavigationRequest(original.pending.value)
        assertEquals(original.pending.value, restored.pending.value)
        restored.acknowledge(requireNotNull(restored.pending.value))
        assertNull(restored.pending.value)
    }

    @Test fun consumedCommandDoesNotReturnAfterRecreationAndNewClickStillWorks() {
        val original = NotificationNavigationRequest()
        original.receive()
        original.acknowledge(requireNotNull(original.pending.value))
        val restored = NotificationNavigationRequest(original.pending.value)
        assertNull(restored.pending.value)
        restored.receive()
        assertNotNull(restored.pending.value)
    }
}
