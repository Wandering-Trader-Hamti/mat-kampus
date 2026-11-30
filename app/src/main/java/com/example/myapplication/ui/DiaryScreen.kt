@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.myapplication.ui

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapplication.DiaryEntry
import com.example.myapplication.ImportParser
import com.example.myapplication.Journal
import com.example.myapplication.Store
import com.example.myapplication.newId
import com.example.myapplication.trLong
import com.example.myapplication.trShort
import com.example.myapplication.ui.theme.courseColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun rememberThumb(path: String, maxPx: Int = 480): ImageBitmap? =
    produceState<ImageBitmap?>(null, path, maxPx) {
        value = withContext(Dispatchers.IO) { Journal.decodeSampled(path, maxPx)?.asImageBitmap() }
    }.value

@Composable
fun Thumb(path: String, size: Int = 72, onClick: () -> Unit) {
    val bmp = rememberThumb(path)
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            AppIcon(Ic.IMAGE, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PhotoViewer(path: String, onDismiss: () -> Unit) {
    val bmp = rememberThumb(path, 2048)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) Image(bmp, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth())
        }
    }
}

fun readClipboard(ctx: Context): String = try {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() ?: ""
} catch (_: Exception) {
    ""
}

/** Biçimli metni (tarih:/ders:/özet:) yapıştırıp günlüğe ekler. */
@Composable
fun ImportDialog(hint: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf(readClipboard(ctx).let { if (it.contains(":")) it else "" }) }
    val preview = remember(text) { ImportParser.parse(text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Metinden içe aktar") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Metin") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp)
                )
                OutlinedButton(onClick = { text = readClipboard(ctx) }) {
                    AppIcon(Ic.CLIPBOARD, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Panodan yapıştır")
                }
                val n = preview.entries.size
                Text(
                    if (n == 0) "Tanınan kayıt yok." else "$n not bulundu.",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (n == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = preview.entries.isNotEmpty(),
                onClick = {
                    preview.entries.forEach { Journal.saveEntry(it) }
                    Toast.makeText(ctx, "${preview.entries.size} not eklendi", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            ) { Text("Ekle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

@Composable
fun DiaryScreen() {
    var filter by remember { mutableStateOf<String?>(null) } // courseId
    var edit by remember { mutableStateOf<DiaryEntry?>(null) }
    var showEdit by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<String?>(null) }
    val today = LocalDate.now()

    val list = Journal.entries
        .filter { filter == null || it.courseId == filter }
        .sortedWith(compareByDescending<DiaryEntry> { it.date }.thenByDescending { it.createdAt })
    val grouped = list.groupBy { it.date }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ScreenHeader("Günlük", "Derslerde işlenen konular") {
                    IconButton(onClick = { showImport = true }) { AppIcon(Ic.CLIPBOARD) }
                }
            }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Tümü") })
                    Store.courses.forEach { c ->
                        val n = Journal.entries.count { it.courseId == c.id }
                        FilterChip(
                            selected = filter == c.id,
                            onClick = { filter = if (filter == c.id) null else c.id },
                            label = { Text(if (n > 0) "${c.name} · $n" else c.name) }
                        )
                    }
                }
            }
            if (list.isEmpty()) {
                item {
                    SectionCard("Ders günlüğü", Ic.BOOK) {
                        Text(
                            "Her derste işlenen konuları buraya yaz, tahtanın fotoğraflarını ekle. " +
                                "Notların tarihe ve derse göre düzenlenir; üstteki ders filtresiyle bir dersin " +
                                "dönem boyunca işlenen konularını tek bakışta görebilirsin.\n\n" +
                                "Yeni not eklemek için sağ alttaki butona dokun.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            grouped.forEach { (date, dayEntries) ->
                item(key = "h$date") {
                    val ld = runCatching { LocalDate.parse(date) }.getOrNull()
                    Text(
                        if (ld == null) date else when (ld) {
                            today -> "Bugün · " + ld.trShort()
                            today.minusDays(1) -> "Dün · " + ld.trShort()
                            else -> ld.trLong()
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                    )
                }
                items(dayEntries, key = { it.id }) { e ->
                    val c = Store.course(e.courseId)
                    Card(
                        onClick = { edit = e; showEdit = true },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Row(Modifier.padding(14.dp)) {
                            ColorBar(courseColor(c?.color ?: 7), 22)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    Journal.courseLabel(e),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (e.text.isNotBlank()) Text(e.text, style = MaterialTheme.typography.bodyMedium)
                                if (e.photos.isNotEmpty()) {
                                    Row(
                                        Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        e.photos.forEach { p -> Thumb(p) { viewer = p } }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { edit = null; showEdit = true },
            icon = { AppIcon(Ic.PLUS, size = 18.dp) },
            text = { Text("Not ekle") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (showEdit) EntryDialog(edit, filter) { showEdit = false }
    if (showImport) {
        ImportDialog(
            "Birden fazla notu tek seferde eklemek için \"tarih:\", \"ders:\" ve \"özet:\" satırlarından oluşan, " +
                "notları \"---\" ile ayrılmış bir metin yapıştır. Ders kodu ya da adı yazılabilir."
        ) { showImport = false }
    }
    viewer?.let { PhotoViewer(it) { viewer = null } }
}

@Composable
private fun EntryDialog(entry: DiaryEntry?, defaultCourse: String?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var date by remember { mutableStateOf(entry?.let { runCatching { LocalDate.parse(it.date) }.getOrNull() } ?: LocalDate.now()) }
    var courseId by remember { mutableStateOf(entry?.courseId ?: defaultCourse ?: todaysFirstCourse()) }
    var text by remember { mutableStateOf(entry?.text ?: "") }
    var photos by remember { mutableStateOf(entry?.photos ?: emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) {
            busy = true
            scope.launch {
                val added = withContext(Dispatchers.IO) { Journal.importPhotos(ctx.applicationContext, uris) }
                photos = photos + added
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (entry == null) "Yeni not" else "Notu düzenle") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { pickDate(ctx, date) { date = it } }) { Text(date.trShort()) }
                FieldLabel("Ders")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = courseId.isEmpty(), onClick = { courseId = "" }, label = { Text("Genel") })
                    Store.courses.forEach { c ->
                        FilterChip(selected = courseId == c.id, onClick = { courseId = c.id }, label = { Text(c.name) })
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Bugün işlenenler") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                )
                FieldLabel("Fotoğraflar")
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    photos.forEach { p ->
                        Box {
                            Thumb(p, 64) {}
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .clickable { photos = photos - p },
                                contentAlignment = Alignment.Center
                            ) { AppIcon(Ic.TRASH, size = 14.dp, tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        AppIcon(Ic.IMAGE, size = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(if (busy) "Ekleniyor…" else "Ekle")
                    }
                }
                if (confirmDelete) {
                    Text("Bu not ve fotoğrafları silinecek. Emin misin?", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && (text.isNotBlank() || photos.isNotEmpty()),
                onClick = {
                    Journal.saveEntry(
                        DiaryEntry(
                            entry?.id ?: newId(), date.toString(), courseId, entry?.courseName ?: "",
                            text.trim(), photos, entry?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                    onDismiss()
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (entry != null) {
                    TextButton(onClick = {
                        if (!confirmDelete) confirmDelete = true
                        else {
                            Journal.deleteEntry(entry.id); onDismiss()
                        }
                    }) { Text(if (confirmDelete) "Evet, sil" else "Sil", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        }
    )
}

/** Bugün olan (veya az önce biten) dersi varsayılan seç. */
private fun todaysFirstCourse(): String {
    val now = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    val dow = LocalDate.now().dayOfWeek.value
    val todays = Store.slots.filter { it.day == dow }.sortedBy { it.start }
    return (todays.lastOrNull { it.start <= now } ?: todays.firstOrNull())?.courseId ?: ""
}
