package com.example.myapplication.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Kullanıcının seçebileceği vurgu renkleri: (ad, açık tema rengi, koyu tema rengi) */
val Accents = listOf(
    Triple("Mavi", Color(0xFF3B6EF5), Color(0xFF9DB6FF)),
    Triple("Mor", Color(0xFF7C5CFA), Color(0xFFC3B3FF)),
    Triple("Yeşil", Color(0xFF16A06B), Color(0xFF7BDDB0)),
    Triple("Turkuaz", Color(0xFF0E9AB0), Color(0xFF7FD6E6)),
    Triple("Pembe", Color(0xFFDB3F7A), Color(0xFFFFA8C8)),
    Triple("Grafit", Color(0xFF4B5563), Color(0xFFD1D5DB))
)

/** accent == Accents.size ise kullanıcının seçtiği özel renk kullanılır. */
fun accentColors(accent: Int, custom: Color): Pair<Color, Color> =
    if (accent in Accents.indices) Accents[accent].second to Accents[accent].third
    else custom to lerp(custom, Color.White, 0.35f)

/** mode: 1 açık, 2 koyu, 3 AMOLED */
fun buildScheme(mode: Int, accent: Int, custom: Color): ColorScheme {
    val a = accentColors(accent, custom)
    return if (mode == 1) {
        val p = a.first
        lightColorScheme(
            primary = p,
            onPrimary = if (p.luminance() > 0.55f) Color.Black else Color.White,
            primaryContainer = lerp(p, Color.White, 0.86f),
            onPrimaryContainer = lerp(p, Color.Black, 0.55f),
            secondary = Color(0xFF5D6370),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE8EBF0),
            onSecondaryContainer = Color(0xFF22262E),
            tertiary = p,
            background = Color(0xFFF5F6F8),
            onBackground = Color(0xFF15171B),
            surface = Color(0xFFF5F6F8),
            onSurface = Color(0xFF15171B),
            surfaceVariant = Color(0xFFE6E8EC),
            onSurfaceVariant = Color(0xFF5C616B),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFAFAFB),
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color(0xFFF0F1F4),
            surfaceContainerHighest = Color(0xFFE9EBEF),
            outline = Color(0xFFC3C7CF),
            outlineVariant = Color(0xFFE1E4E9),
            error = Color(0xFFD93A3A)
        )
    } else {
        val amoled = mode == 3
        val p = a.second
        val bg = if (amoled) Color.Black else Color(0xFF111215)
        darkColorScheme(
            primary = p,
            onPrimary = if (p.luminance() > 0.3f) Color(0xFF0B0C10) else Color.White,
            primaryContainer = lerp(p, bg, 0.72f),
            onPrimaryContainer = lerp(p, Color.White, 0.5f),
            secondary = Color(0xFFA9AEB8),
            onSecondary = Color(0xFF111215),
            secondaryContainer = if (amoled) Color(0xFF1A1A1D) else Color(0xFF2A2C31),
            onSecondaryContainer = Color(0xFFE3E5EA),
            tertiary = p,
            background = bg,
            onBackground = Color(0xFFE8E9ED),
            surface = bg,
            onSurface = Color(0xFFE8E9ED),
            surfaceVariant = if (amoled) Color(0xFF1A1A1D) else Color(0xFF2A2C31),
            onSurfaceVariant = Color(0xFF9EA3AD),
            surfaceContainerLowest = bg,
            surfaceContainerLow = if (amoled) Color(0xFF070708) else Color(0xFF16171A),
            surfaceContainer = if (amoled) Color(0xFF0E0E10) else Color(0xFF1B1C20),
            surfaceContainerHigh = if (amoled) Color(0xFF151517) else Color(0xFF232428),
            surfaceContainerHighest = if (amoled) Color(0xFF1C1C1F) else Color(0xFF2B2C31),
            outline = if (amoled) Color(0xFF3A3B40) else Color(0xFF4A4D55),
            outlineVariant = if (amoled) Color(0xFF1F1F23) else Color(0xFF32343A),
            error = Color(0xFFFF8A80)
        )
    }
}

@Composable
fun KampusTheme(mode: Int, accent: Int, custom: Color, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = buildScheme(mode, accent, custom),
        typography = Typography,
        content = content
    )
}
