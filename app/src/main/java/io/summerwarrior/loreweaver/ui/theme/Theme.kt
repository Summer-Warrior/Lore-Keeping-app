package io.summerwarrior.loreweaver.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LoreWeaverColorScheme = darkColorScheme(
    primary = AstrolabeGold,
    onPrimary = ObsidianNight,
    primaryContainer = AstrolabeGoldDim,
    onPrimaryContainer = ParchmentWhite,
    secondary = ArcaneViolet,
    onSecondary = ParchmentWhite,
    secondaryContainer = ArcaneVioletDim,
    onSecondaryContainer = ParchmentWhite,
    tertiary = MeridianCyan,
    onTertiary = ObsidianNight,
    tertiaryContainer = MeridianCyanDim,
    onTertiaryContainer = ParchmentWhite,
    background = ObsidianNight,
    onBackground = ParchmentWhite,
    surface = DeepTwilightSurface,
    onSurface = ParchmentWhite,
    surfaceVariant = ElevatedCodexCard,
    onSurfaceVariant = MutedStarlight,
    outline = GlassBorderSubtle,
    error = CrimsonRift,
    onError = ObsidianNight
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LoreWeaverColorScheme,
        typography = Typography,
        content = content
    )
}
