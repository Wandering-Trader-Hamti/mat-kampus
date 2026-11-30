@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.myapplication.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.example.myapplication.AY
import com.example.myapplication.GUN_KISA
import java.time.YearMonth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.Event
import com.example.myapplication.Scheduler
import com.example.myapplication.Store
import com.example.myapplication.hm
import com.example.myapplication.newId
import com.example.myapplication.trShort
import java.time.LocalDate

private val TYPES = listOf("SINAV" to "Sınav", "ODEV" to "Ödev", "DIGER" to "Diğer")

@Composable
fun CalendarScreen() {
    val today = LocalDate.now()
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf(today) }
    var edit by remember { mutableStateOf<Event?>(null) }
    var show by remember { mutableStateOf(false) }
    val byDate = Store.events.groupBy { it.date }
    val upcoming = Store.events
        .filter { it.date >= today.toString() }
        .sortedWith(compareBy({ it.date }, { it.start }))
    val dayEvents = (byDate[selected.toString()] ?: emptyList()).sortedBy { it.start }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader("Takvim", "Sınavlar, ödevler ve hatırlatıcılar")
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { month = month.minusMonths(1) }) { AppIcon(Ic.CHEVRON_L) }
                        Text(
                            "${AY[month.monthValue - 1]} ${month.year}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { month = month.plusMonths(1) }) { AppIcon(Ic.CHEVRON_R) }
                    }
                    Row(Modifier.padding(top = 4.dp, bottom = 4.dp)) {
                        GUN_KISA.forEach {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    val first = month.atDay(1)
                    val offset = first.dayOfWeek.value - 1
                    val cells = offset + month.lengthOfMonth()
                    val rows = (cells + 6) / 7
                    for (r in 0 until rows) {
                        Row {
                            for (c in 0 until 7) {
                                val idx = r * 7 + c - offset + 1
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (idx in 1..month.lengthOfMonth()) {
                                        val date = month.atDay(idx)
                                        DayCell(
                                            date = date,
                                            isToday = date == today,
                                            isSelected = date == selected,
                                            events = byDate[date.toString()] ?: emptyList(),
                                            hasClass = Store.slots.any { it.day == date.dayOfWeek.value }
                                        ) { selected = date }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        Modifier.padding(top = 8.dp, start = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(MaterialTheme.colorScheme.error, "Sınav")
                        LegendDot(MaterialTheme.colorScheme.primary, "Ödev / diğer")
                    }
                }
            }

            Text(
                selected.trShort(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp)
            )
            if (dayEvents.isEmpty()) {
                Text(
                    "Bu gün için kayıt yok. Eklemek için sağ alttaki butona bas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            dayEvents.forEach { e -> EventCard(e, today) { edit = e; show = true } }

            Text(
                "Yaklaşanlar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
            if (upcoming.isEmpty()) {
                Text("Yaklaşan bir şey yok.", modifier = Modifier.padding(start = 4.dp))
            }
            upcoming.forEach { e -> EventCard(e, today) { edit = e; show = true } }
            Text(
                "Final tarihleri bölümün 2026-2027 Güz Genel Sınav Takvimi'nden eklendi. " +
                    "Değişirse karta dokunup düzenleyebilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(4.dp)
            )
        }
        ExtendedFloatingActionButton(
            onClick = { edit = null; show = true },
            icon = { AppIcon(Ic.PLUS, size = 18.dp) },
            text = { Text("Ekle") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (show) EventDialog(edit, selected) { show = false }
}

@Composable
private fun EventCard(e: Event, today: LocalDate, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        EventRow(e, today, Modifier.padding(14.dp))
        if (e.note.isNotBlank()) {
            Text(
                e.note,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 64.dp, end = 14.dp, bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    events: List<Event>,
    hasClass: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val bg = when {
        isSelected -> cs.primary
        isToday -> cs.primaryContainer
        else -> Color.Transparent
    }
    val fg = when {
        isSelected -> cs.onPrimary
        isToday -> cs.onPrimaryContainer
        date.dayOfWeek.value >= 6 -> cs.onSurfaceVariant
        else -> cs.onSurface
    }
    Column(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .then(if (hasClass && !isSelected && !isToday) Modifier.background(cs.surfaceContainerHigh) else Modifier)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "${date.dayOfMonth}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
            color = fg
        )
        Row(
            Modifier
                .height(8.dp)
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            events.take(3).forEach { e ->
                val dot = when {
                    isSelected -> cs.onPrimary
                    e.type == "SINAV" -> cs.error
                    else -> cs.primary
                }
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(dot)
                )
            }
        }
    }
}

@Composable
private fun EventDialog(ev: Event?, defaultDate: LocalDate, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(ev?.title ?: "") }
    var type by remember { mutableStateOf(ev?.type ?: "SINAV") }
    var date by remember { mutableStateOf(ev?.let { runCatching { LocalDate.parse(it.date) }.getOrNull() } ?: defaultDate) }
    var start by remember { mutableStateOf(ev?.start ?: (10 * 60)) }
    var end by remember { mutableStateOf(ev?.end ?: -1) }
    var place by remember { mutableStateOf(ev?.place ?: "") }
    var note by remember { mutableStateOf(ev?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (ev == null) "Yeni hatırlatıcı" else "Düzenle") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    title, { title = it },
                    label = { Text("Başlık (örn. Fizik Vizesi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TYPES.forEach { (k, label) ->
                        FilterChip(selected = type == k, onClick = { type = k }, label = { Text(label) })
                    }
                }
                FieldLabel("Tarih")
                OutlinedButton(onClick = { pickDate(ctx, date) { date = it } }) { Text(date.trShort()) }
                FieldLabel("Saat")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { pickTime(ctx, start) { start = it } }) {
                        Text(if (start >= 0) "Başlangıç " + hm(start) else "Saat yok")
                    }
                    OutlinedButton(onClick = { pickTime(ctx, if (end >= 0) end else start + 90) { end = it } }) {
                        Text(if (end >= 0) "Bitiş " + hm(end) else "Bitiş –")
                    }
                }
                TextButton(onClick = { start = -1; end = -1 }) { Text("Saatsiz (tüm gün)") }
                OutlinedTextField(
                    place, { place = it },
                    label = { Text("Yer / derslik") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    note, { note = it },
                    label = { Text("Not (konular vb.)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    Store.saveEvent(
                        Event(
                            ev?.id ?: newId(), title.trim(), type, date.toString(),
                            start, if (start >= 0) end else -1, place.trim(), note.trim()
                        )
                    )
                    Scheduler.rescheduleAll(ctx)
                    onDismiss()
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (ev != null) {
                    TextButton(onClick = {
                        Store.deleteEvent(ev.id)
                        Scheduler.rescheduleAll(ctx)
                        onDismiss()
                    }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        }
    )
}
