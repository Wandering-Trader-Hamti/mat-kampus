package com.example.myapplication.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapplication.CHANGELOG
import com.example.myapplication.Release
import com.example.myapplication.NoteKind
import com.example.myapplication.parseNote
import androidx.compose.ui.graphics.Color

/** Yeşil: yenilik, kırmızı: hata düzeltme, mavi: güncelleme */
fun noteColor(k: NoteKind) = when (k) {
    NoteKind.YENI -> Color(0xFF2EB67D)
    NoteKind.DUZELTME -> Color(0xFFE5484D)
    NoteKind.GUNCELLEME -> Color(0xFF5B8DEF)
}

@Composable
fun NoteTag(k: NoteKind) {
    val c = noteColor(k)
    Text(
        k.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = c,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun ReleaseBlock(r: Release, latest: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sürüm ${r.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (latest) {
                Spacer(Modifier.width(8.dp))
                Pill("Güncel", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(Modifier.weight(1f))
            Text(r.date, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        r.notes.forEach { n ->
            val (kind, text) = parseNote(n)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                NoteTag(kind)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Tüm sürümlerin yama notları (tam ekran). */
@Composable
fun PatchNotesScreen(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.padding(start = 8.dp, end = 16.dp, top = 24.dp)) {
                    ScreenHeader("Yama notları", "Uygulamada neyin değiştiği", onBack = onClose)
                }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(CHANGELOG, key = { it.code }) { r ->
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Box(Modifier.padding(16.dp)) { ReleaseBlock(r, r == CHANGELOG.first()) }
                        }
                    }
                }
            }
        }
    }
}

/** Güncellemeden sonraki ilk açılışta bir kez gösterilen "Yenilikler" penceresi. */
@Composable
fun WhatsNewDialog(sinceCode: Int, onClose: () -> Unit) {
    val list = CHANGELOG.filter { it.code > sinceCode }.ifEmpty { CHANGELOG.take(1) }
        .let { if (sinceCode == 0) it.take(1) else it }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Yenilikler") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                list.forEachIndexed { i, r -> ReleaseBlock(r, i == 0) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Tamam") } }
    )
}
