package ru.university.studentplanner.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

// Команда принадлежит Activity и удаляется после успешной навигации.
class NotificationNavigationRequest(restored: String? = null) {
    private val mutablePending = MutableStateFlow(restored)
    val pending = mutablePending.asStateFlow()

    fun receive() { mutablePending.value = UUID.randomUUID().toString() }

    fun acknowledge(id: String) {
        // Подтверждение старой команды не должно удалить новое нажатие.
        mutablePending.compareAndSet(id, null)
    }
}
