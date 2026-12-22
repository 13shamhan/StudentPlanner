package ru.university.studentplanner.navigation

import android.net.Uri
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ru.university.studentplanner.notifications.PlannerNotifications
import ru.university.studentplanner.viewmodel.SettingsViewModel
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import ru.university.studentplanner.R
import ru.university.studentplanner.model.*
import ru.university.studentplanner.ui.components.rememberPlannerDate
import ru.university.studentplanner.ui.screens.*
import ru.university.studentplanner.viewmodel.PlannerViewModel
import ru.university.studentplanner.viewmodel.StudyTasksViewModel

private enum class Destination(
    val route: String,
    @param:StringRes @get:StringRes val title: Int,
    @param:DrawableRes @get:DrawableRes val icon: Int
) {
    HOME("home", R.string.home, R.drawable.ic_home),
    SCHEDULE("schedule", R.string.schedule, R.drawable.ic_calendar),
    TASKS("tasks", R.string.tasks, R.drawable.ic_tasks),
    STATISTICS("statistics", R.string.statistics, R.drawable.ic_statistics),
    SETTINGS("settings", R.string.settings, R.drawable.ic_settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentPlannerApp(
    plannerViewModel: PlannerViewModel = viewModel(),
    tasksViewModel: StudyTasksViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
    notificationRequest: String? = null,
    onNotificationHandled: (String) -> Unit = {}
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val current = Destination.entries.firstOrNull { it.route == route } ?: Destination.HOME
    val selectedDay by plannerViewModel.selectedDay.collectAsStateWithLifecycle()
    val schedule by plannerViewModel.schedule.collectAsStateWithLifecycle()
    val tasks by tasksViewModel.state.collectAsStateWithLifecycle()
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    val filterName by tasksViewModel.filter.collectAsStateWithLifecycle()
    val filter = TaskFilter.entries.firstOrNull { it.name == filterName } ?: TaskFilter.ALL
    val today = rememberPlannerDate()
    val summary = tasks.tasks.taskSummary(today, schedule.lessons.forDay(today.dayOfWeek).size)
    val isLessonForm = route == "lesson/{lessonId}"
    val isTaskForm = route == "study-task/{taskId}"
    val isForm = isLessonForm || isTaskForm
    val formBusy = if (isTaskForm) tasks.busy else schedule.busy
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pendingPermissionAction by rememberSaveable { mutableStateOf<String?>(null) }
    fun performNotificationAction(action: String) {
        if (action == "enable") settingsViewModel.update { it.copy(remindersEnabled = true) }
        else settingsViewModel.testNotification()
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (granted && PlannerNotifications.allowed(context)) {
            if (action != null) performNotificationAction(action)
        } else if (granted) settingsViewModel.blockedBySystem()
        else settingsViewModel.permissionDenied()
        settingsViewModel.refreshSystemState()
    }
    fun requestNotification(action: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingPermissionAction = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!PlannerNotifications.allowed(context)) settingsViewModel.blockedBySystem()
        else performNotificationAction(action)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { settingsViewModel.refreshSystemState() }

    fun openTab(destination: Destination) { navController.openPlannerTab(destination.route) }

    LaunchedEffect(notificationRequest) {
        if (notificationRequest != null) {
            tasksViewModel.selectFilter(TaskFilter.ACTIVE)
            navController.navigate(Destination.TASKS.route) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
            onNotificationHandled(notificationRequest)
        }
    }
    LaunchedEffect(schedule.savedDay, isLessonForm) {
        if (isLessonForm && schedule.savedDay != null) {
            navController.popBackStack()
            plannerViewModel.clearSaveResult()
        }
    }
    LaunchedEffect(tasks.saved, isTaskForm) {
        if (isTaskForm && tasks.saved) {
            navController.popBackStack()
            tasksViewModel.clearSaveResult()
        }
    }
    LaunchedEffect(tasks.messageId, tasks.message) {
        tasks.message?.let {
            snackbar.showSnackbar(it, duration = SnackbarDuration.Short)
            tasksViewModel.clearMessage(tasks.messageId)
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(when {
                        isTaskForm -> "Учебное задание"
                        isLessonForm -> "Занятие"
                        current == Destination.HOME -> stringResource(R.string.app_name)
                        else -> stringResource(current.title)
                    })
                },
                navigationIcon = {
                    if (current == Destination.SETTINGS || isForm) {
                        IconButton(onClick = { navController.popBackStack() }, enabled = !formBusy && !settings.busy) {
                            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    if (current == Destination.HOME && !isForm) {
                        IconButton(onClick = {
                            navController.navigate(Destination.SETTINGS.route) { launchSingleTop = true }
                        }) {
                            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (current != Destination.SETTINGS && !isForm) {
                NavigationBar {
                    Destination.entries.filter { it != Destination.SETTINGS }.forEach { destination ->
                        NavigationBarItem(
                            selected = current == destination, onClick = { openTab(destination) },
                            icon = { Icon(painterResource(destination.icon), null) },
                            label = { Text(stringResource(destination.title)) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = Destination.HOME.route, modifier = Modifier.padding(padding)) {
            composable(Destination.HOME.route) {
                HomeScreen(summary, schedule, tasks, today,
                    onAllTasks = {
                        tasksViewModel.selectFilter(TaskFilter.ALL)
                        openTab(Destination.TASKS)
                    },
                    onTodaySchedule = {
                        plannerViewModel.selectDay(today.dayOfWeek)
                        openTab(Destination.SCHEDULE)
                    }
                )
            }
            composable(Destination.SCHEDULE.route) {
                ScheduleScreen(selectedDay, schedule, plannerViewModel::selectDay,
                    onAdd = {
                        plannerViewModel.clearSaveResult()
                        navController.navigate("lesson/new") { launchSingleTop = true }
                    },
                    onEdit = { id ->
                        plannerViewModel.clearSaveResult()
                        navController.navigate("lesson/$id") { launchSingleTop = true }
                    },
                    onDelete = plannerViewModel::delete)
            }
            composable("lesson/{lessonId}") { formEntry ->
                val id = formEntry.arguments?.getString("lessonId")
                LessonFormScreen(
                    initial = schedule.lessons.firstOrNull { it.id == id },
                    initialDay = selectedDay, editing = id != "new", state = schedule,
                    onSave = plannerViewModel::save, onCancel = { navController.popBackStack() },
                    onDismissResult = plannerViewModel::clearSaveResult
                )
            }
            composable(Destination.TASKS.route) {
                TasksScreen(tasks, filter, today, tasksViewModel::selectFilter,
                    onAdd = {
                        tasksViewModel.clearSaveResult()
                        navController.navigate("study-task/new") { launchSingleTop = true }
                    },
                    onEdit = { id ->
                        tasksViewModel.clearSaveResult()
                        navController.navigate("study-task/${Uri.encode(id)}") { launchSingleTop = true }
                    },
                    onCompleted = tasksViewModel::setCompleted, onDelete = tasksViewModel::delete)
            }
            composable("study-task/{taskId}") { formEntry ->
                val id = formEntry.arguments?.getString("taskId")
                StudyTaskFormScreen(
                    initial = tasks.tasks.firstOrNull { it.id == id }, editing = id != "new",
                    subjects = schedule.lessons.map { it.subject }.distinct().sorted(), state = tasks,
                    onSave = tasksViewModel::save, onCancel = { navController.popBackStack() }
                )
            }
            composable(Destination.STATISTICS.route) { StatisticsScreen(summary, tasks, today) }
            composable(Destination.SETTINGS.route) {
                SettingsScreen(
                    settings, canClear = !schedule.loading && !schedule.busy && !tasks.loading && !tasks.busy,
                    onUpdate = settingsViewModel::update,
                    onEnable = { requestNotification("enable") },
                    onTest = { requestNotification("test") },
                    onSystemSettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            })
                        }.onFailure { settingsViewModel.blockedBySystem() }
                    },
                    onClear = { settingsViewModel.clearData(it, plannerViewModel::clearData, tasksViewModel::clearData) }
                )
            }
        }
    }
}




