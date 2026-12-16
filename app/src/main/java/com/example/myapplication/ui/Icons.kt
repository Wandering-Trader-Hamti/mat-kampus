package com.example.myapplication.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Uygulamanın kendi sade çizgi ikonları (24x24 ızgarada çizilir). */
enum class Ic {
    HOME, GRID, FOOD, CALENDAR, SETTINGS, MENU,
    SOUP, PLATE, LEAF, SALAD, DESSERT, CUP, BREAD,
    EXAM, HOMEWORK, BELL, CLOCK, FLAME, PIN, STAR, CHEVRON_L, CHEVRON_R, PLUS, REFRESH,
    HEART, HEART_FILL, PALETTE, BOOK, MEGAPHONE, TAG, IMAGE, INSTA, CLIPBOARD, TRASH, BACK, EXTERNAL,
    SUN, MOON, CLOUD, PARTLY, PARTLY_NIGHT, DRIZZLE, RAIN, HEAVY_RAIN, SHOWER, SLEET, SNOW, SNOWFLAKE,
    STORM, FOG, WIND, DROP, THERMO, FLAG, SEARCH, SORT, MAIL, FILTER, CART, CHECK, WALLET
}

@Composable
fun AppIcon(
    ic: Ic,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = LocalContentColor.current,
    accent: Color? = null
) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, s, pivot = Offset.Zero) {
            drawIc(ic, tint, accent ?: tint)
        }
    }
}

private val SunGold = Color(0xFFF5B400)

/** c: ana çizgi rengi, c2: vurgu (güneş, yağmur damlası, kar tanesi, şimşek) */
private fun DrawScope.drawIc(ic: Ic, c: Color, c2: Color) {
    val st = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, col: Color = c) =
        drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = 1.8f, cap = StrokeCap.Round)
    fun path(col: Color = c, block: Path.() -> Unit) = drawPath(Path().apply(block), col, style = st)
    fun circle(x: Float, y: Float, r: Float, fill: Boolean = false, col: Color = c) =
        drawCircle(col, r, Offset(x, y), style = if (fill) Fill else st)
    fun rrect(l: Float, t: Float, r: Float, b: Float, rad: Float) =
        drawRoundRect(c, Offset(l, t), Size(r - l, b - t), androidx.compose.ui.geometry.CornerRadius(rad, rad), style = st)
    fun cloud(dx: Float = 0f, dy: Float = 0f) = path {
        moveTo(7f + dx, 18f + dy)
        lineTo(17f + dx, 18f + dy)
        arcTo(Rect(13.5f + dx, 11f + dy, 20.5f + dx, 18f + dy), 90f, -180f, false)
        arcTo(Rect(7f + dx, 6f + dy, 17f + dx, 16f + dy), 0f, -180f, false)
        arcTo(Rect(3.5f + dx, 11f + dy, 10.5f + dx, 18f + dy), 270f, -180f, false)
        close()
    }
    fun sunRays(cx: Float, cy: Float, r1: Float, r2: Float, col: Color = c) {
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            line(
                cx + r1 * cos(a).toFloat(), cy + r1 * sin(a).toFloat(),
                cx + r2 * cos(a).toFloat(), cy + r2 * sin(a).toFloat(), col
            )
        }
    }
    fun flake(cx: Float, cy: Float, r: Float, col: Color) {
        for (i in 0 until 3) {
            val a = Math.toRadians(90.0 + i * 60.0)
            val dx = (r * cos(a)).toFloat()
            val dy = (r * sin(a)).toFloat()
            line(cx - dx, cy - dy, cx + dx, cy + dy, col)
        }
        if (r >= 6f) {
            for (i in 0 until 6) {
                val a = Math.toRadians(90.0 + i * 60.0)
                val bx = cx + (r * 0.6f * cos(a)).toFloat()
                val by = cy + (r * 0.6f * sin(a)).toFloat()
                for (sgn in listOf(-1, 1)) {
                    val b = a + sgn * Math.toRadians(45.0)
                    line(bx, by, bx + (r * 0.33f * cos(b)).toFloat(), by + (r * 0.33f * sin(b)).toFloat(), col)
                }
            }
        }
    }
    fun moon(cx: Float, cy: Float, k: Float, col: Color) = path(col) {
        moveTo(cx + 7f * k, cy + 2.5f * k)
        quadraticTo(cx + 5f * k, cy + 7.5f * k, cx - 0.5f * k, cy + 7.5f * k)
        quadraticTo(cx - 7.5f * k, cy + 7f * k, cx - 7.5f * k, cy)
        quadraticTo(cx - 7.5f * k, cy - 5.5f * k, cx - 2f * k, cy - 7.5f * k)
        quadraticTo(cx - 4f * k, cy - 1f * k, cx + 0.5f * k, cy + 2f * k)
        quadraticTo(cx + 3.5f * k, cy + 4f * k, cx + 7f * k, cy + 2.5f * k)
        close()
    }

    when (ic) {
        Ic.HOME -> {
            path { moveTo(3.5f, 11f); lineTo(12f, 4f); lineTo(20.5f, 11f) }
            path { moveTo(6f, 9.5f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 9.5f) }
            path { moveTo(10f, 20f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 20f) }
        }
        Ic.GRID -> {
            rrect(4f, 4f, 20f, 20f, 3f)
            line(9.4f, 4f, 9.4f, 20f); line(14.6f, 4f, 14.6f, 20f)
            line(4f, 9.4f, 20f, 9.4f); line(4f, 14.6f, 20f, 14.6f)
        }
        Ic.FOOD -> {
            line(8f, 3.5f, 8f, 20.5f)
            path { moveTo(5.5f, 3.5f); lineTo(5.5f, 8f); quadraticTo(5.5f, 10.5f, 8f, 10.5f); quadraticTo(10.5f, 10.5f, 10.5f, 8f); lineTo(10.5f, 3.5f) }
            path { moveTo(17f, 20.5f); lineTo(17f, 3.5f); quadraticTo(13.5f, 6f, 13.5f, 12f); lineTo(17f, 12f) }
        }
        Ic.CALENDAR -> {
            rrect(4f, 5.5f, 20f, 20f, 3f)
            line(4f, 10f, 20f, 10f)
            line(8.5f, 3.5f, 8.5f, 7f); line(15.5f, 3.5f, 15.5f, 7f)
            circle(12f, 15f, 1.2f, fill = true)
        }
        Ic.SETTINGS -> {
            circle(12f, 12f, 3f)
            circle(12f, 12f, 6.5f)
            sunRays(12f, 12f, 6.5f, 9f)
        }
        Ic.MENU -> { line(4f, 7f, 20f, 7f); line(4f, 12f, 20f, 12f); line(4f, 17f, 20f, 17f) }
        Ic.SOUP -> {
            path { moveTo(3.5f, 11.5f); lineTo(20.5f, 11.5f); arcTo(Rect(3.5f, 3f, 20.5f, 20f), 0f, 180f, false); close() }
            path { moveTo(9f, 8.5f); quadraticTo(8f, 6.5f, 9f, 4.5f) }
            path { moveTo(13f, 8.5f); quadraticTo(12f, 6.5f, 13f, 4.5f) }
        }
        Ic.PLATE -> { circle(12f, 12f, 8.5f); circle(12f, 12f, 4.5f) }
        Ic.LEAF -> {
            path { moveTo(5f, 19f); quadraticTo(4f, 6f, 19f, 5f); quadraticTo(19f, 18f, 5f, 19f); close() }
            path { moveTo(5f, 19f); lineTo(13f, 11f) }
        }
        Ic.SALAD -> {
            path { moveTo(3.5f, 12f); lineTo(20.5f, 12f); arcTo(Rect(3.5f, 3.5f, 20.5f, 20.5f), 0f, 180f, false); close() }
            circle(9f, 8.5f, 2.2f); circle(14.5f, 8f, 2.6f)
        }
        Ic.DESSERT -> {
            rrect(4.5f, 12f, 19.5f, 20f, 2f)
            path { moveTo(4.5f, 15f); quadraticTo(8.25f, 17f, 12f, 15f); quadraticTo(15.75f, 13f, 19.5f, 15f) }
            line(12f, 12f, 12f, 8f)
            circle(12f, 5.8f, 1.3f, fill = true)
        }
        Ic.CUP -> {
            path { moveTo(4.5f, 8f); lineTo(16.5f, 8f); lineTo(16.5f, 15f); quadraticTo(16.5f, 19.5f, 12f, 19.5f); lineTo(9f, 19.5f); quadraticTo(4.5f, 19.5f, 4.5f, 15f); close() }
            path { moveTo(16.5f, 10f); lineTo(18f, 10f); quadraticTo(20.5f, 10f, 20.5f, 12.5f); quadraticTo(20.5f, 15f, 18f, 15f); lineTo(16.5f, 15f) }
            path { moveTo(8.5f, 5.5f); quadraticTo(8f, 4.5f, 8.5f, 3.5f) }
            path { moveTo(12.5f, 5.5f); quadraticTo(12f, 4.5f, 12.5f, 3.5f) }
        }
        Ic.BREAD -> {
            path { moveTo(5f, 19f); lineTo(5f, 11f); quadraticTo(3f, 10f, 3.5f, 8f); quadraticTo(4.5f, 5f, 12f, 5f); quadraticTo(19.5f, 5f, 20.5f, 8f); quadraticTo(21f, 10f, 19f, 11f); lineTo(19f, 19f); close() }
        }
        Ic.EXAM -> {
            rrect(5f, 3.5f, 19f, 20.5f, 2.5f)
            line(8.5f, 8f, 15.5f, 8f); line(8.5f, 11.5f, 13f, 11.5f)
            path { moveTo(9f, 16f); lineTo(11f, 18f); lineTo(15f, 14f) }
        }
        Ic.HOMEWORK -> {
            path { moveTo(14f, 3.5f); lineTo(7f, 3.5f); quadraticTo(5f, 3.5f, 5f, 5.5f); lineTo(5f, 18.5f); quadraticTo(5f, 20.5f, 7f, 20.5f); lineTo(17f, 20.5f); quadraticTo(19f, 20.5f, 19f, 18.5f); lineTo(19f, 8.5f); close() }
            path { moveTo(14f, 3.5f); lineTo(14f, 8.5f); lineTo(19f, 8.5f) }
            line(8.5f, 13f, 15.5f, 13f); line(8.5f, 16.5f, 13f, 16.5f)
        }
        Ic.BELL -> {
            path { moveTo(6f, 16.5f); lineTo(6f, 11f); quadraticTo(6f, 5f, 12f, 5f); quadraticTo(18f, 5f, 18f, 11f); lineTo(18f, 16.5f); lineTo(19.5f, 18f); lineTo(4.5f, 18f); close() }
            path { moveTo(10f, 20.5f); quadraticTo(12f, 22f, 14f, 20.5f) }
            line(12f, 3f, 12f, 5f)
        }
        Ic.CLOCK -> {
            circle(12f, 12f, 8.5f)
            path { moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f) }
        }
        Ic.FLAME -> {
            path { moveTo(12f, 21f); quadraticTo(5.5f, 20.5f, 5.5f, 14.5f); quadraticTo(5.5f, 10f, 10f, 3.5f); quadraticTo(11f, 8f, 13.5f, 9f); quadraticTo(15f, 7f, 15f, 5.5f); quadraticTo(18.5f, 9.5f, 18.5f, 14.5f); quadraticTo(18.5f, 20.5f, 12f, 21f); close() }
        }
        Ic.PIN -> {
            path { moveTo(12f, 21f); quadraticTo(5f, 14f, 5f, 9.5f); quadraticTo(5f, 3f, 12f, 3f); quadraticTo(19f, 3f, 19f, 9.5f); quadraticTo(19f, 14f, 12f, 21f); close() }
            circle(12f, 9.5f, 2.5f)
        }
        Ic.STAR -> {
            val p = Path()
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) 9.5f else 4f
                val a = Math.toRadians(-90.0 + i * 36.0)
                val x = 12f + r * cos(a).toFloat()
                val y = 12.5f + r * sin(a).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, c, style = Fill)
        }
        Ic.CHEVRON_L -> path { moveTo(14.5f, 6f); lineTo(8.5f, 12f); lineTo(14.5f, 18f) }
        Ic.CHEVRON_R -> path { moveTo(9.5f, 6f); lineTo(15.5f, 12f); lineTo(9.5f, 18f) }
        Ic.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
        Ic.REFRESH -> {
            path { arcTo(Rect(4.5f, 4.5f, 19.5f, 19.5f), -60f, 300f, true) }
            path { moveTo(16.2f, 3.5f); lineTo(16f, 7.6f); lineTo(20f, 7.4f) }
        }
        Ic.HEART, Ic.HEART_FILL -> {
            val p = Path().apply {
                moveTo(12f, 20f)
                cubicTo(5f, 15.5f, 3f, 12f, 3f, 8.8f)
                cubicTo(3f, 6f, 5.2f, 4f, 7.7f, 4f)
                cubicTo(9.5f, 4f, 11f, 5f, 12f, 6.6f)
                cubicTo(13f, 5f, 14.5f, 4f, 16.3f, 4f)
                cubicTo(18.8f, 4f, 21f, 6f, 21f, 8.8f)
                cubicTo(21f, 12f, 19f, 15.5f, 12f, 20f)
                close()
            }
            drawPath(p, c, style = if (ic == Ic.HEART_FILL) Fill else st)
        }
        Ic.PALETTE -> {
            path { moveTo(12f, 3.5f); quadraticTo(3.5f, 3.5f, 3.5f, 12f); quadraticTo(3.5f, 20.5f, 12f, 20.5f); quadraticTo(14f, 20.5f, 13.5f, 18.5f); quadraticTo(13f, 16f, 15.5f, 16f); lineTo(17f, 16f); quadraticTo(20.5f, 16f, 20.5f, 12f); quadraticTo(20.5f, 3.5f, 12f, 3.5f); close() }
            circle(8f, 11f, 1.2f, fill = true); circle(11f, 7.5f, 1.2f, fill = true); circle(15.5f, 8.5f, 1.2f, fill = true)
        }
        Ic.SUN -> { circle(12f, 12f, 4f, col = c2); sunRays(12f, 12f, 6.5f, 9f, c2) }
        Ic.MOON -> moon(12f, 12f, 1f, c2)
        Ic.CLOUD -> cloud()
        Ic.PARTLY -> {
            circle(8f, 8f, 3f, col = c2)
            line(8f, 2.5f, 8f, 3.5f, c2); line(2.5f, 8f, 3.5f, 8f, c2); line(4.1f, 4.1f, 4.8f, 4.8f, c2); line(11.9f, 4.1f, 11.2f, 4.8f, c2)
            cloud(1.5f, 2f)
        }
        Ic.PARTLY_NIGHT -> { moon(8f, 8f, 0.55f, c2); cloud(1.5f, 2f) }
        Ic.DRIZZLE -> {
            cloud(0f, -3f)
            circle(8f, 19.5f, 0.9f, fill = true, col = c2); circle(12f, 21f, 0.9f, fill = true, col = c2); circle(16f, 19.5f, 0.9f, fill = true, col = c2)
        }
        Ic.RAIN -> {
            cloud(0f, -3f)
            line(8f, 18f, 7f, 21f, c2); line(12f, 18f, 11f, 21f, c2); line(16f, 18f, 15f, 21f, c2)
        }
        Ic.HEAVY_RAIN -> {
            cloud(0f, -4f)
            line(6.5f, 17f, 5f, 21.5f, c2); line(10f, 17f, 8.5f, 21.5f, c2); line(13.5f, 17f, 12f, 21.5f, c2); line(17f, 17f, 15.5f, 21.5f, c2)
        }
        Ic.SHOWER -> {
            circle(7.5f, 6.5f, 2.6f, col = SunGold)
            line(7.5f, 2f, 7.5f, 2.8f, SunGold); line(3f, 6.5f, 3.8f, 6.5f, SunGold); line(4.3f, 3.3f, 4.9f, 3.9f, SunGold)
            cloud(1.5f, -1.5f)
            line(10f, 19f, 9.2f, 21.5f, c2); line(14f, 19f, 13.2f, 21.5f, c2)
        }
        Ic.SLEET -> {
            cloud(0f, -3f)
            line(8f, 18f, 7f, 21f, c2); flake(12.5f, 19.8f, 2f, c2); line(17f, 18f, 16f, 21f, c2)
        }
        Ic.SNOW -> {
            cloud(0f, -3f)
            flake(8f, 19.6f, 1.8f, c2); flake(12.5f, 20.6f, 1.8f, c2); flake(17f, 19.6f, 1.8f, c2)
        }
        Ic.SNOWFLAKE -> flake(12f, 12f, 9f, c2)
        Ic.STORM -> {
            cloud(0f, -3f)
            path(c2) { moveTo(12.5f, 16f); lineTo(10.5f, 19f); lineTo(13.5f, 19f); lineTo(11.5f, 22f) }
        }
        Ic.BOOK -> {
            path { moveTo(12f, 6.5f); quadraticTo(8f, 4f, 3.5f, 5f); lineTo(3.5f, 18.5f); quadraticTo(8f, 17.5f, 12f, 19.5f) }
            path { moveTo(12f, 6.5f); quadraticTo(16f, 4f, 20.5f, 5f); lineTo(20.5f, 18.5f); quadraticTo(16f, 17.5f, 12f, 19.5f) }
            line(12f, 6.5f, 12f, 19.5f)
        }
        Ic.MEGAPHONE -> {
            path { moveTo(4f, 9.5f); lineTo(4f, 14.5f); lineTo(7.5f, 14.5f); lineTo(16f, 19f); lineTo(16f, 5f); lineTo(7.5f, 9.5f); close() }
            path { moveTo(7.5f, 14.5f); lineTo(9f, 19.5f) }
            path { moveTo(19f, 9.5f); quadraticTo(20.5f, 12f, 19f, 14.5f) }
        }
        Ic.TAG -> {
            path { moveTo(3.5f, 12.5f); lineTo(11.5f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 12.5f); lineTo(11.5f, 20.5f); close() }
            circle(15.5f, 8.5f, 1.4f, fill = true)
        }
        Ic.IMAGE -> {
            rrect(3.5f, 5f, 20.5f, 19f, 3f)
            path { moveTo(3.5f, 16f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(15.5f, 12.5f); lineTo(20.5f, 17f) }
            circle(15.5f, 9f, 1.5f)
        }
        Ic.INSTA -> { rrect(4f, 4f, 20f, 20f, 5.5f); circle(12f, 12f, 3.8f); circle(16.6f, 7.4f, 1f, fill = true) }
        Ic.CLIPBOARD -> {
            rrect(5f, 5f, 19f, 21f, 2.5f)
            rrect(9f, 3f, 15f, 6.8f, 1.5f)
            line(8.5f, 11.5f, 15.5f, 11.5f); line(8.5f, 15.5f, 13f, 15.5f)
        }
        Ic.TRASH -> {
            line(4.5f, 7f, 19.5f, 7f)
            path { moveTo(6.5f, 7f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 7f) }
            path { moveTo(9.5f, 7f); lineTo(9.5f, 4.5f); lineTo(14.5f, 4.5f); lineTo(14.5f, 7f) }
        }
        Ic.BACK -> { line(5f, 12f, 19f, 12f); path { moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f) } }
        Ic.EXTERNAL -> {
            path { moveTo(14f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 10f) }
            line(19.5f, 4.5f, 11f, 13f)
            path { moveTo(17f, 13.5f); lineTo(17f, 19.5f); lineTo(4.5f, 19.5f); lineTo(4.5f, 7f); lineTo(10.5f, 7f) }
        }
        Ic.CART -> {
            path { moveTo(3f, 4.5f); lineTo(5.5f, 4.5f); lineTo(8f, 15.5f); lineTo(18f, 15.5f); lineTo(20.5f, 8f); lineTo(6.5f, 8f) }
            circle(9f, 19.5f, 1.4f)
            circle(17f, 19.5f, 1.4f)
        }
        Ic.CHECK -> { path { moveTo(4.5f, 12.5f); lineTo(9.5f, 17.5f); lineTo(19.5f, 6.5f) } }
        Ic.WALLET -> {
            rrect(3.5f, 6.5f, 20.5f, 19f, 2.5f)
            path { moveTo(5f, 6.5f); lineTo(16f, 3.5f); lineTo(17f, 6.5f) }
            rrect(14f, 11f, 20.5f, 15f, 1.5f)
        }
        Ic.FLAG -> {
            line(5.5f, 3.5f, 5.5f, 21f)
            path { moveTo(5.5f, 4.5f); quadraticTo(9f, 2.5f, 12.5f, 4.5f); quadraticTo(16f, 6.5f, 19.5f, 4.5f); lineTo(19.5f, 13f); quadraticTo(16f, 15f, 12.5f, 13f); quadraticTo(9f, 11f, 5.5f, 13f) }
        }
        Ic.SEARCH -> { circle(10.5f, 10.5f, 6f); line(15f, 15f, 20f, 20f) }
        Ic.SORT -> {
            line(8f, 4.5f, 8f, 19.5f); path { moveTo(4.5f, 8f); lineTo(8f, 4.5f); lineTo(11.5f, 8f) }
            line(16f, 4.5f, 16f, 19.5f); path { moveTo(12.5f, 16f); lineTo(16f, 19.5f); lineTo(19.5f, 16f) }
        }
        Ic.MAIL -> {
            rrect(3.5f, 5.5f, 20.5f, 18.5f, 2.5f)
            path { moveTo(4f, 7f); lineTo(12f, 13f); lineTo(20f, 7f) }
        }
        Ic.FILTER -> {
            line(4f, 7f, 20f, 7f); line(7f, 12f, 17f, 12f); line(10f, 17f, 14f, 17f)
        }
        Ic.FOG -> { line(4f, 9f, 20f, 9f); line(6f, 13f, 18f, 13f); line(4f, 17f, 20f, 17f) }
        Ic.WIND -> {
            path { moveTo(3.5f, 9f); lineTo(14f, 9f); quadraticTo(17f, 9f, 17f, 6.5f); quadraticTo(17f, 4.5f, 15f, 4.5f) }
            path { moveTo(3.5f, 13f); lineTo(18f, 13f); quadraticTo(20.5f, 13f, 20.5f, 15.5f); quadraticTo(20.5f, 18f, 18f, 18f) }
        }
        Ic.DROP -> path { moveTo(12f, 3.5f); quadraticTo(5.5f, 11f, 5.5f, 14.5f); quadraticTo(5.5f, 20.5f, 12f, 20.5f); quadraticTo(18.5f, 20.5f, 18.5f, 14.5f); quadraticTo(18.5f, 11f, 12f, 3.5f); close() }
        Ic.THERMO -> {
            path { moveTo(10f, 14f); lineTo(10f, 5.5f); quadraticTo(10f, 3.5f, 12f, 3.5f); quadraticTo(14f, 3.5f, 14f, 5.5f); lineTo(14f, 14f) }
            circle(12f, 17f, 3.5f)
        }
    }
}

fun dishIcon(category: String): Ic {
    val c = category.uppercase()
    return when {
        c.contains("ÇORBA") || c.contains("CORBA") -> Ic.SOUP
        c.contains("SALATA") || c.contains("MEZE") -> Ic.SALAD
        c.contains("TATLI") || c.contains("MEYVE") -> Ic.DESSERT
        c.contains("PİLAV") || c.contains("PILAV") || c.contains("MAKARNA") || c.contains("BÖREK") -> Ic.BREAD
        c == "VEGAN" -> Ic.LEAF
        c.contains("ANA") -> Ic.PLATE
        c.contains("KAHVALTI") -> Ic.CUP
        else -> Ic.FOOD
    }
}

fun eventIcon(type: String): Ic = when (type) {
    "SINAV" -> Ic.EXAM
    "ODEV" -> Ic.HOMEWORK
    else -> Ic.BELL
}
