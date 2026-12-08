@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.myapplication.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.Course
import com.example.myapplication.GUN_KISA
import com.example.myapplication.Scheduler
import com.example.myapplication.Slot
import com.example.myapplication.Store
import com.example.myapplication.hm
import com.example.myapplication.newId
import com.example.myapplication.ui.theme.CoursePalette
import com.example.myapplication.ui.theme.courseColor
import java.time.LocalDate
import java.time.LocalTime

private val STARTS = (8..17).map { it * 60 + 40 } // 08:40 ... 17:40

@Composable
fun ScheduleScreen() {
    var editSlot by remember { mutableStateOf<Slot?>(null) }
    var presetDay by remember { mutableStateOf(1) }
    var presetStart by remember { mutableStateOf(8 * 60 + 40) }
    var showSlot by remember { mutableStateOf(false) }
    var editCourse by remember { mutableStateOf<Course?>(null) }
    var showCourse by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, top = 16.dp, end = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader("Haftalık program", "Boş bir kareye dokunarak ders ekle")
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Box(Modifier.padding(start = 4.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)) {
                    TimetableGrid(
                        onSlot = { editSlot = it; showSlot = true },
                        onEmpty = { d, st -> editSlot = null; presetDay = d; presetStart = st; showSlot = true }
                    )
                }
            }
            Text(
                "Derslerim",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
            Store.courses.forEach { c ->
                Card(
                    onClick = { editCourse = c; showCourse = true },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(courseColor(c.color))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            val sub = listOf(c.code, c.teacher).filter { it.isNotBlank() }.joinToString(" · ")
                            if (sub.isNotEmpty()) {
                                Text(
                                    sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val n = Store.slots.filter { it.courseId == c.id }.sumOf { (it.end - it.start + 10) / 60 }
                        Text(
                            "$n saat/hafta",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            OutlinedButton(onClick = { editCourse = null; showCourse = true }) { Text("Yeni ders") }
        }
        ExtendedFloatingActionButton(
            onClick = {
                editSlot = null
                val dow = LocalDate.now().dayOfWeek.value
                presetDay = if (dow > 5) 1 else dow
                presetStart = 8 * 60 + 40
                showSlot = true
            },
            icon = { AppIcon(Ic.PLUS, size = 18.dp) },
            text = { Text("Ders saati") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (showSlot) SlotDialog(editSlot, presetDay, presetStart) { showSlot = false }
    if (showCourse) CourseDialog(editCourse) { showCourse = false }
}

@Composable
private fun TimetableGrid(onSlot: (Slot) -> Unit, onEmpty: (Int, Int) -> Unit) {
    val slots = Store.slots
    val days = when {
        slots.any { it.day == 7 } -> (1..7).toList()
        slots.any { it.day == 6 } -> (1..6).toList()
        else -> (1..5).toList()
    }
    var gridStart = 8 * 60 + 30
    slots.minOfOrNull { it.start }?.let { if (it < gridStart) gridStart = it - it % 30 }
    var gridEnd = 17 * 60 + 30
    slots.maxOfOrNull { it.end }?.let { if (it > gridEnd) gridEnd = it + (30 - it % 30) % 30 }
    val hourH = 60.dp
    val totalH = hourH * ((gridEnd - gridStart) / 60f)
    val hourPx = with(LocalDensity.current) { hourH.toPx() }
    val now = LocalTime.now()
    val nowMin = now.hour * 60 + now.minute
    val todayDow = LocalDate.now().dayOfWeek.value
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val firstLabel = (gridStart until gridEnd).firstOrNull { it % 60 == 40 } ?: gridStart

    Column {
        Row {
            Spacer(Modifier.width(40.dp))
            days.forEach { d ->
                Box(Modifier.weight(1f).padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                    val isToday = d == todayDow
                    Text(
                        GUN_KISA[d - 1],
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        color = if (isToday) primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Row(Modifier.height(totalH)) {
            Box(Modifier.width(40.dp).fillMaxHeight()) {
                var t = firstLabel
                while (t < gridEnd) {
                    Text(
                        hm(t),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.offset(y = hourH * ((t - gridStart) / 60f) - 7.dp)
                    )
                    t += 60
                }
            }
            days.forEach { d ->
                val isToday = d == todayDow
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 1.5.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isToday) primary.copy(alpha = 0.07f) else Color.Transparent)
                        .drawBehind {
                            var t = firstLabel
                            while (t < gridEnd) {
                                val y = (t - gridStart) / 60f * hourPx
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                t += 60
                            }
                        }
                        .pointerInput(d, gridStart) {
                            detectTapGestures { off ->
                                val m = gridStart + (off.y / hourPx * 60f).toInt()
                                val st = STARTS.lastOrNull { it <= m } ?: STARTS.first()
                                onEmpty(d, st)
                            }
                        }
                ) {
                    slots.filter { it.day == d }.forEach { sl ->
                        val c = Store.course(sl.courseId)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .offset(y = hourH * ((sl.start - gridStart) / 60f))
                                .height(hourH * ((sl.end - sl.start) / 60f))
                                .padding(1.5.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(courseColor(c?.color ?: 0))
                                .clickable { onSlot(sl) }
                                .padding(horizontal = 5.dp, vertical = 4.dp)
                        ) {
                            Column {
                                Text(
                                    c?.name ?: "Ders",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (sl.room.isNotBlank()) {
                                    Text(
                                        sl.room,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    if (isToday && nowMin in gridStart until gridEnd) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .offset(y = hourH * ((nowMin - gridStart) / 60f) - 1.dp)
                                .height(2.dp)
                                .background(primary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotDialog(slot: Slot?, defaultDay: Int, defaultStart: Int, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var courseId by remember { mutableStateOf(slot?.courseId ?: Store.courses.firstOrNull()?.id ?: "") }
    var day by remember { mutableStateOf(slot?.day ?: defaultDay) }
    var start by remember { mutableStateOf(slot?.start ?: defaultStart) }
    var hours by remember { mutableStateOf(slot?.let { ((it.end - it.start + 10) / 60).coerceIn(1, 4) } ?: 2) }
    val parsed = remember { parseRoom(slot?.room ?: "") }
    var kind by remember { mutableStateOf(parsed.first) }
    var roomNo by remember { mutableStateOf(parsed.second) }
    val end = start + hours * 60 - 10

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (slot == null) "Ders saati ekle" else "Ders saatini düzenle") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FieldLabel("Ders")
                if (Store.courses.isEmpty()) Text("Önce \"Derslerim\" kısmından bir ders ekle.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Store.courses.forEach { c ->
                        FilterChip(selected = courseId == c.id, onClick = { courseId = c.id }, label = { Text(c.name) })
                    }
                }
                FieldLabel("Gün")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { d ->
                        FilterChip(selected = day == d, onClick = { day = d }, label = { Text(GUN_KISA[d - 1]) })
                    }
                }
                FieldLabel("Başlangıç")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    STARTS.forEach { t ->
                        FilterChip(selected = start == t, onClick = { start = t }, label = { Text(hm(t)) })
                    }
                    FilterChip(
                        selected = start !in STARTS,
                        onClick = { pickTime(ctx, start) { start = it } },
                        label = { Text(if (start !in STARTS) hm(start) else "Diğer…") }
                    )
                }
                FieldLabel("Süre")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..4).forEach { h ->
                        FilterChip(selected = hours == h, onClick = { hours = h }, label = { Text("$h saat") })
                    }
                }
                Text(
                    "${hm(start)} – ${hm(end)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FieldLabel("Yer")
                PlaceSwitch(kind) { kind = it }
                AnimatedVisibility(visible = kind != 2) {
                    OutlinedTextField(
                        value = roomNo,
                        onValueChange = { roomNo = it },
                        label = { Text(if (kind == 1) "Amfi no (örn. M5)" else "Derslik no (örn. 24)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = courseId.isNotEmpty(),
                onClick = {
                    Store.saveSlot(Slot(slot?.id ?: newId(), courseId, day, start, end, buildRoom(kind, roomNo)))
                    Scheduler.rescheduleAll(ctx)
                    onDismiss()
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (slot != null) {
                    TextButton(onClick = {
                        Store.deleteSlot(slot.id)
                        Scheduler.rescheduleAll(ctx)
                        onDismiss()
                    }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        }
    )
}

private val PLACES = listOf("Derslik", "Amfi", "Online")

/** "Derslik 24" → (0, "24"), "Amfi M5" → (1, "M5"), "Online" → (2, ""); eski serbest metinler derslik no olarak açılır */
private fun parseRoom(room: String): Pair<Int, String> {
    val r = room.trim()
    val low = r.lowercase()
    return when {
        low.startsWith("online") || low.startsWith("çevrim") -> 2 to ""
        low.startsWith("amfi") || low.startsWith("anfi") -> 1 to r.drop(4).trim().trimStart('-', ' ')
        low.startsWith("derslik") -> 0 to r.drop(7).trim().trimStart('-', ' ')
        else -> 0 to r
    }
}

private fun buildRoom(kind: Int, no: String): String {
    val n = no.trim()
    return when (kind) {
        2 -> "Online"
        1 -> if (n.isEmpty()) "Amfi" else "Amfi $n"
        else -> if (n.isEmpty()) "" else "Derslik $n"
    }
}

/** Üç kademeli kaydırmalı seçici: yuvarlak bar içinde kayan topuz */
@Composable
private fun PlaceSwitch(selected: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(cs.surfaceContainerHighest)
    ) {
        val seg = maxWidth / PLACES.size
        val segPx = with(density) { seg.toPx() }
        var drag by remember { mutableStateOf<Float?>(null) }
        val target = drag?.let { with(density) { it.toDp() } } ?: (seg * selected)
        val x by animateDpAsState(target, tween(if (drag != null) 0 else 220), label = "knob")
        Box(
            Modifier
                .offset(x = x)
                .width(seg)
                .fillMaxHeight()
                .padding(4.dp)
                .clip(CircleShape)
                .background(cs.primary)
        )
        Row(
            Modifier
                .fillMaxSize()
                .pointerInput(segPx) {
                    detectTapGestures { o -> onSelect((o.x / segPx).toInt().coerceIn(0, PLACES.size - 1)) }
                }
                .pointerInput(segPx, selected) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = selected * segPx },
                        onDragEnd = {
                            val i = (((drag ?: 0f) + segPx / 2) / segPx).toInt().coerceIn(0, PLACES.size - 1)
                            drag = null
                            onSelect(i)
                        },
                        onDragCancel = { drag = null }
                    ) { ch, dx ->
                        ch.consume()
                        drag = ((drag ?: 0f) + dx).coerceIn(0f, segPx * (PLACES.size - 1))
                    }
                }
        ) {
            val near = drag?.let { ((it + segPx / 2) / segPx).toInt() } ?: selected
            PLACES.forEachIndexed { i, label ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (i == near) FontWeight.Bold else FontWeight.Medium,
                        color = if (i == near) cs.onPrimary else cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseDialog(course: Course?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(course?.name ?: "") }
    var code by remember { mutableStateOf(course?.code ?: "") }
    var teacher by remember { mutableStateOf(course?.teacher ?: "") }
    var color by remember { mutableStateOf(course?.color ?: (Store.courses.size % CoursePalette.size)) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        ColorPickerDialog(
            initial = courseColor(color),
            onDismiss = { showPicker = false },
            onPick = { c ->
                // Negatif tutulsun diye alfa her zaman tam (0xFF......) olur
                color = c.toArgb() or (0xFF shl 24)
                showPicker = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (course == null) "Yeni ders" else "Dersi düzenle") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Ders adı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(code, { code = it }, label = { Text("Ders kodu (örn. MTK111)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(teacher, { teacher = it }, label = { Text("Hoca") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FieldLabel("Renk")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CoursePalette.forEachIndexed { i, col ->
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(col)
                                .then(
                                    if (i == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { color = i }
                        )
                    }
                    val custom = color < 0
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (custom) androidx.compose.ui.graphics.Brush.linearGradient(listOf(courseColor(color), courseColor(color)))
                                else androidx.compose.ui.graphics.Brush.sweepGradient(
                                    (0..360 step 45).map { Color.hsv(it.toFloat(), 0.8f, 0.95f) }
                                )
                            )
                            .then(
                                if (custom) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { showPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        if (custom) AppIcon(Ic.PALETTE, size = 16.dp, tint = Color.White)
                    }
                }
                if (confirmDelete) {
                    Text(
                        "Bu dersi silersen haftalık programdaki saatleri de silinir. Emin misin?",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    Store.saveCourse(Course(course?.id ?: newId(), code.trim(), name.trim(), teacher.trim(), color))
                    Scheduler.rescheduleAll(ctx)
                    onDismiss()
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (course != null) {
                    TextButton(onClick = {
                        if (!confirmDelete) {
                            confirmDelete = true
                        } else {
                            Store.deleteCourse(course.id)
                            Scheduler.rescheduleAll(ctx)
                            onDismiss()
                        }
                    }) { Text(if (confirmDelete) "Evet, sil" else "Sil", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        }
    )
}
