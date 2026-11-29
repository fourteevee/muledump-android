package io.github.fourteevee.muledump.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFF5FA8E8),
    onPrimary = Color(0xFF00213B),
    primaryContainer = Color(0xFF1E4A70),
    onPrimaryContainer = Color(0xFFD1E4FF),
    secondary = Color(0xFFE8B04A),
    onSecondary = Color(0xFF3F2E00),
    secondaryContainer = Color(0xFF5B4300),
    onSecondaryContainer = Color(0xFFFFDEA6),
    background = Color(0xFF1E1E1E),
    onBackground = Color(0xFFE4E2E6),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFE4E2E6),
    surfaceVariant = Color(0xFF3A3A3D),
    onSurfaceVariant = Color(0xFFC6C5CA),
    surfaceContainerLowest = Color(0xFF151515),
    surfaceContainerLow = Color(0xFF222224),
    surfaceContainer = Color(0xFF27272A),
    surfaceContainerHigh = Color(0xFF2F2F33),
    surfaceContainerHighest = Color(0xFF38383C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** Always dark, like Muledump. */
@Composable
fun MuledumpTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}

object ItemColors {
    val slot = Color(0xFF545454)
    val slotEmpty = Color(0xFF3A3A3A)
    val untiered = Color(0xFF5B3F73)
    val setTiered = Color(0xFF7A5226)
    val tierText = Color(0xFFFFFFFF)
    val utText = Color(0xFFD5A6FF)
    val stText = Color(0xFFFFB55E)

    /** by number of enchantments: Uncommon, Rare, Legendary, Divine */
    val rarity = listOf(
        Color.Unspecified,
        Color(0xFF7FFF3F),
        Color(0xFF3287FF),
        Color(0xFFC34CFF),
        Color(0xFFFFDD31),
    )
    val rarityNames = listOf("", "Uncommon", "Rare", "Legendary", "Divine")
}
