package nz.co.redice.azansilenttime.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AzanBlue = Color(0xFF0F4C75)
private val AzanSky = Color(0xFF3282B8)
private val AzanNavy = Color(0xFF1B262C)
private val AzanMist = Color(0xFFF5F1EA)
private val AzanPaper = Color(0xFFFFFCF7)
private val AzanPaleBlue = Color(0xFFDCEAF3)
private val AzanDarkSurface = Color(0xFF17242B)
private val AzanGold = Color(0xFF8A6418)

private val LightColors = lightColorScheme(
    primary = AzanBlue,
    onPrimary = Color(0xFFF9FCFF),
    primaryContainer = AzanPaleBlue,
    onPrimaryContainer = Color(0xFF092D44),
    secondary = AzanSky,
    onSecondary = Color(0xFFF9FCFF),
    secondaryContainer = Color(0xFFDCEEF8),
    onSecondaryContainer = Color(0xFF12394F),
    tertiary = AzanGold,
    background = AzanMist,
    onBackground = AzanNavy,
    surface = AzanPaper,
    onSurface = AzanNavy,
    surfaceVariant = Color(0xFFE7E3DD),
    onSurfaceVariant = Color(0xFF43515A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF91C9EC),
    onPrimary = Color(0xFF00344F),
    primaryContainer = Color(0xFF174E6D),
    onPrimaryContainer = Color(0xFFC9E9FC),
    secondary = Color(0xFF83C9EE),
    onSecondary = Color(0xFF00354D),
    secondaryContainer = Color(0xFF154B65),
    onSecondaryContainer = Color(0xFFC4E9FB),
    tertiary = Color(0xFFE5C06B),
    background = Color(0xFF101A20),
    onBackground = Color(0xFFE1E9EE),
    surface = AzanDarkSurface,
    onSurface = Color(0xFFE1E9EE),
    surfaceVariant = Color(0xFF36464F),
    onSurfaceVariant = Color(0xFFBEC9CF),
)

@Composable
fun AzanSilentTimeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MaterialTheme.typography,
        content = content,
    )
}
