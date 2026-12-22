package ru.university.studentplanner.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = Color(0xFF171C62),
    secondary = Color(0xFF5D5D78),
    background = LightBackground,
    surface = LightBackground
)

private val DarkColors = darkColorScheme(
    primary = LightIndigo,
    onPrimary = Color(0xFF20266E),
    primaryContainer = DarkIndigoContainer,
    onPrimaryContainer = IndigoContainer,
    secondary = Color(0xFFC6C4DE),
    background = DarkBackground,
    surface = DarkBackground
)

@Composable
fun StudentPlannerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp)
        ),
        content = content
    )
}
