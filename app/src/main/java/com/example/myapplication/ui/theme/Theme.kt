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
        // Koyu tema: hafif mavi-gri, vurgu rengine çok az boyanmış katmanlar; kartlar zeminden net ayrılır
        fun tint(c: Long, k: Float) = lerp(Color(c), p, k)
        val bg = if (amoled) Color.Black else tint(0xFF0F1115, 0.025f)
        darkColorScheme(
            primary = p,
            onPrimary = if (p.luminance() > 0.3f) Color(0xFF0B0C10) else Color.White,
            primaryContainer = if (amoled) lerp(p, bg, 0.74f) else lerp(p, Color(0xFF1C2028), 0.68f),
            onPrimaryContainer = lerp(p, Color.White, 0.55f),
            secondary = Color(0xFFB0B6C1),
            onSecondary = Color(0xFF111215),
            secondaryContainer = if (amoled) Color(0xFF1A1A1D) else tint(0xFF272B33, 0.06f),
            onSecondaryContainer = Color(0xFFE6E8ED),
            tertiary = p,
            background = bg,
            onBackground = Color(0xFFECEEF2),
            surface = bg,
            onSurface = Color(0xFFECEEF2),
            surfaceVariant = if (amoled) Color(0xFF1A1A1D) else tint(0xFF2A2E36, 0.05f),
            onSurfaceVariant = if (amoled) Color(0xFF9EA3AD) else Color(0xFFAAB0BB),
            surfaceContainerLowest = bg,
            surfaceContainerLow = if (amoled) Color(0xFF070708) else tint(0xFF15181D, 0.03f),
            surfaceContainer = if (amoled) Color(0xFF0E0E10) else tint(0xFF1B1F25, 0.045f),
            surfaceContainerHigh = if (amoled) Color(0xFF151517) else tint(0xFF242830, 0.055f),
            surfaceContainerHighest = if (amoled) Color(0xFF1C1C1F) else tint(0xFF2D323B, 0.065f),
            outline = if (amoled) Color(0xFF3A3B40) else Color(0xFF4C525E),
            outlineVariant = if (amoled) Color(0xFF1F1F23) else Color(0xFF2E333C),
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
