package ru.university.studentplanner

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import ru.university.studentplanner.notifications.PlannerNotifications

// Выполнять только на выделенном тестовом устройстве. Автоматически не запускались.
class NotificationNavigationRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun clickNotification() {
        compose.activityRule.scenario.onActivity {
            it.startActivity(Intent(it, MainActivity::class.java)
                .setAction(PlannerNotifications.OPEN_ACTIVE_TASKS)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        compose.waitForIdle()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Активные").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Активные").assertIsSelected()
    }

    private fun assertNormalTabs() {
        compose.onNodeWithText("Расписание").performClick()
        compose.onNodeWithText("Главная").performClick()
        compose.onNodeWithText("Student Planner").assertIsDisplayed()
    }

    @Test fun notificationThenScheduleThenHomeAndRepeatedNotification() {
        compose.onNodeWithContentDescription("Настройки").performClick()
        clickNotification()
        assertNormalTabs()
        clickNotification()
        assertNormalTabs()
    }

    @Test fun handledNotificationDoesNotReplayAfterActivityRecreation() {
        clickNotification()
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Активные").fetchSemanticsNodes().isNotEmpty()
        }
        assertNormalTabs()
        clickNotification()
        assertNormalTabs()
    }
}

