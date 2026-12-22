package ru.university.studentplanner.navigation

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

fun NavHostController.openPlannerTab(route: String) {
    val start = graph.findStartDestination()
    if (route == start.route) {
        // Главная уже лежит в стеке. Не восстанавливаем ветку, сохранённую под её id.
        popBackStack(start.id, inclusive = false)
    } else {
        navigate(route) {
            popUpTo(start.id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}
