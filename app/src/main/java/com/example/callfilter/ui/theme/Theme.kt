package com.example.callfilter.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val FallbackDarkColorScheme = darkColorScheme(
    primary = SeedPrimaryDark,
    onPrimary = SeedOnPrimaryDark,
    primaryContainer = SeedPrimaryContainerDark,
    onPrimaryContainer = SeedOnPrimaryContainerDark,
    secondary = SeedSecondaryDark,
    onSecondary = SeedOnSecondaryDark,
    secondaryContainer = SeedSecondaryContainerDark,
    onSecondaryContainer = SeedOnSecondaryContainerDark,
    tertiary = SeedTertiaryDark,
    onTertiary = SeedOnTertiaryDark,
    tertiaryContainer = SeedTertiaryContainerDark,
    onTertiaryContainer = SeedOnTertiaryContainerDark,
)

private val FallbackLightColorScheme = lightColorScheme(
    primary = SeedPrimaryLight,
    onPrimary = SeedOnPrimaryLight,
    primaryContainer = SeedPrimaryContainerLight,
    onPrimaryContainer = SeedOnPrimaryContainerLight,
    secondary = SeedSecondaryLight,
    onSecondary = SeedOnSecondaryLight,
    secondaryContainer = SeedSecondaryContainerLight,
    onSecondaryContainer = SeedOnSecondaryContainerLight,
    tertiary = SeedTertiaryLight,
    onTertiary = SeedOnTertiaryLight,
    tertiaryContainer = SeedTertiaryContainerLight,
    onTertiaryContainer = SeedOnTertiaryContainerLight,
)

@Composable
fun CallFilterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FallbackDarkColorScheme
        else -> FallbackLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
