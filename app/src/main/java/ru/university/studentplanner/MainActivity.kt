package ru.university.studentplanner

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import java.util.Locale
import ru.university.studentplanner.navigation.NotificationNavigationRequest
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import ru.university.studentplanner.navigation.StudentPlannerApp
import ru.university.studentplanner.notifications.PlannerNotifications
import ru.university.studentplanner.ui.theme.StudentPlannerTheme
import ru.university.studentplanner.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {
    private var notificationRequest = NotificationNavigationRequest()

    override fun attachBaseContext(newBase: Context) {
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag("ru"))
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationRequest = NotificationNavigationRequest(savedInstanceState?.getString("pending_notification"))
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel()
            val settings by settingsViewModel.state.collectAsStateWithLifecycle()
            val request by notificationRequest.pending.collectAsStateWithLifecycle()
            val dark = settings.settings.theme.isDark(isSystemInDarkTheme())
            SideEffect {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            StudentPlannerTheme(darkTheme = dark) {
                StudentPlannerApp(settingsViewModel = settingsViewModel, notificationRequest = request,
                    onNotificationHandled = notificationRequest::acknowledge)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("pending_notification", notificationRequest.pending.value)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent?.action == PlannerNotifications.OPEN_ACTIVE_TASKS) {
            notificationRequest.receive()
            // После поворота не повторяем уже обработанный переход.
            intent.action = null
        }
    }
}


