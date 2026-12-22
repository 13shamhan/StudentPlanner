package ru.university.studentplanner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class StatusColors(val completed: Color, val pending: Color, val overdue: Color)

@Composable
fun statusColors(): StatusColors =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        StatusColors(Color(0xFF8EDBA2), Color(0xFFFFB86C), Color(0xFFFFB4AB))
    } else {
        StatusColors(Color(0xFF246536), Color(0xFF874B00), Color(0xFFB3261E))
    }
