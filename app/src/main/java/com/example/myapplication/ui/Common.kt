@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.myapplication.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.Dish
import com.example.myapplication.Event
import com.example.myapplication.MenuRepo
import com.example.myapplication.fmt1
import com.example.myapplication.hm
import com.example.myapplication.trShort
import com.example.myapplication.ui.theme.Gold
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Yan menü (hamburger) kullanılıyorsa başlığın solunda menü butonu çıkar. */
val LocalMenuAction = compositionLocalOf<(() -> Unit)?> { null }

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val menu = if (onBack != null) onBack else LocalMenuAction.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = if (menu != null) 0.dp else 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (menu != null) {
            IconButton(onClick = menu) { AppIcon(if (onBack != null) Ic.BACK else Ic.MENU) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SectionCard(
    title: String,
    icon: Ic? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    AppIcon(icon, size = 20.dp, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (action != null && onAction != null) {
                    TextButton(onClick = onAction) { Text(action) }
                }
            }
            content()
        }
    }
}

/** Yuvarlak zeminli küçük ikon */
@Composable
fun IconBadge(ic: Ic, tint: Color = MaterialTheme.colorScheme.primary, bg: Color = MaterialTheme.colorScheme.primaryContainer, size: Dp = 38.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        AppIcon(ic, size = size * 0.55f, tint = tint)
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color) {
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(50)) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ColorBar(color: Color, height: Int = 40) {
    Box(
        Modifier
            .width(4.dp)
            .height(height.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
}

@Composable
fun FieldLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}

/** Yemekhane sitesinin puanı; puan kaç olursa olsun sarı. small: Mat Kampüs puanının yanında geri planda kalsın */
@Composable
fun RatingText(d: Dish, date: String, small: Boolean = false) {
    val r = MenuRepo.displayRating(d, date) ?: return
    val (value, votes, hist) = r
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(Ic.STAR, size = if (small) 12.dp else 14.dp, tint = Gold)
        Spacer(Modifier.width(3.dp))
        Text(
            fmt1(value) + if (hist) " ~" else " ($votes)",
            style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = if (small) FontWeight.Medium else FontWeight.Bold,
            color = Gold
        )
    }
}

/** Öğün açık mı? (bugün için) */
@Composable
fun MealStatusPill(open: Int, close: Int, nowMin: Int) {
    when {
        nowMin in open until close -> {
            val left = close - nowMin
            Pill(
                if (left <= 45) "$left dk sonra kapanıyor" else "Açık",
                MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary
            )
        }
        nowMin < open -> {
            val d = open - nowMin
            Pill(
                if (d >= 60) "${d / 60} sa ${d % 60} dk sonra" else "$d dk sonra",
                MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        else -> Pill("Kapandı", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EventRow(e: Event, today: LocalDate, modifier: Modifier = Modifier) {
    val date = try { LocalDate.parse(e.date) } catch (_: Exception) { today }
    val days = ChronoUnit.DAYS.between(today, date)
    val isExam = e.type == "SINAV"
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(
            eventIcon(e.type),
            tint = if (isExam) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            bg = if (isExam) MaterialTheme.colorScheme.error.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                e.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val time = if (e.start >= 0) {
                " · " + hm(e.start) + if (e.end > e.start) "–" + hm(e.end) else ""
            } else ""
            Text(
                date.trShort() + time,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (e.place.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(Ic.PIN, size = 13.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        e.place,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
            days < 0 -> {}
            days == 0L -> Pill("Bugün", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            days == 1L -> Pill("Yarın", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            else -> Pill("$days gün", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

fun pickTime(ctx: Context, initial: Int, onPick: (Int) -> Unit) {
    val init = if (initial >= 0) initial else 9 * 60
    TimePickerDialog(ctx, { _, h, m -> onPick(h * 60 + m) }, init / 60, init % 60, true).show()
}

fun pickDate(ctx: Context, initial: LocalDate, onPick: (LocalDate) -> Unit) {
    DatePickerDialog(
        ctx,
        { _, y, mo, d -> onPick(LocalDate.of(y, mo + 1, d)) },
        initial.year, initial.monthValue - 1, initial.dayOfMonth
    ).show()
}
