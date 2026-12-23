package com.example.myapplication.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myapplication.Announcement
import com.example.myapplication.AppNews
import com.example.myapplication.AppRelease
import com.example.myapplication.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Ana sayfa: geliştiricinin gönderdiği duyuru */
@Composable
fun AnnouncementCard(a: Announcement) {
    SectionCard(a.title, Ic.MEGAPHONE, "Tamam", { AppNews.hide(a) }) {
        Text(a.body, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Ana sayfa: yeni sürüm hazır */
@Composable
fun UpdateCard(r: AppRelease) {
    val text = AppNews.announcements.firstOrNull { it.kind == "guncelleme" && it.version == r.version }?.body
        ?: "Yeni sürüm hazır. Verilerin silinmeden buradan güncelleyebilirsin."
    SectionCard("Mat Kampüs ${r.version}", Ic.REFRESH) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { AppNews.showUpdate = true }) { Text("Güncelle") }
            TextButton(onClick = { AppNews.hideUpdate(r.version) }) { Text("Sonra") }
        }
    }
}

/** Ayarlar: yüklü sürüm ve elle denetleme */
@Composable
fun UpdateSettings() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val up = AppNews.update
    Text(
        if (up != null) "Yüklü sürüm ${AppNews.installed} · yeni sürüm ${up.version} hazır" else "Yüklü sürüm ${AppNews.installed}",
        style = MaterialTheme.typography.bodyLarge
    )
    result?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (up != null) {
        Button(onClick = { AppNews.showUpdate = true }, modifier = Modifier.fillMaxWidth()) { Text("Güncelle") }
    } else {
        OutlinedButton(
            enabled = !busy,
            onClick = {
                busy = true
                result = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { AppNews.sync(ctx.applicationContext) }
                    result = when {
                        !ok -> "Denetlenemedi. İnternet bağlantını kontrol et."
                        AppNews.update == null -> "En güncel sürümü kullanıyorsun."
                        else -> null
                    }
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "Denetleniyor…" else "Güncellemeleri denetle") }
    }
}

/** Notları gösterir, indirir, gerekirse izin ister ve kurulum penceresini açar */
@Composable
fun UpdateDialog(r: AppRelease, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val st = Updater.state
    var needPermission by remember { mutableStateOf(false) }
    fun go() {
        if (ctx.packageManager.canRequestPackageInstalls()) {
            needPermission = false
            Updater.start(ctx, r)
        } else needPermission = true
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (ctx.packageManager.canRequestPackageInstalls()) go()
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Mat Kampüs ${r.version}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    needPermission -> Text(
                        "Güncellemeyi kurabilmem için telefonunun bir kerelik izni gerekiyor. " +
                            "Açılan sayfada Mat Kampüs için \"Bu kaynaktan izin ver\"i aç, sonra geri dön."
                    )
                    st is Updater.State.Downloading -> {
                        Text("İndiriliyor… %${(st.progress * 100).toInt()}")
                        LinearProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth())
                    }
                    st is Updater.State.Installing -> Text(
                        "Telefonun sorduğunda \"Güncelle\"ye bas. Kurulurken uygulama kapanır, bitince yeniden açabilirsin. " +
                            "Play Protect uygulamayı tanımadığını söylerse \"Uygulamayı tara\"yı seçip devam edebilirsin."
                    )
                    else -> {
                        if (st is Updater.State.Failed) Text(st.message, color = MaterialTheme.colorScheme.error)
                        val mb = if (r.size > 0) String.format(Locale("tr"), " · %.1f MB", r.size / 1_000_000.0) else ""
                        Text(
                            "Yüklü sürüm ${AppNews.installed}$mb · Verilerin silinmez.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            AppNews.plainNotes(r.notes),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .heightIn(max = 340.dp)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                needPermission -> TextButton(onClick = {
                    askPermission.launch(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    )
                }) { Text("İzin ver") }
                st is Updater.State.Downloading -> {}
                st is Updater.State.Installing -> TextButton(onClick = { go() }) { Text("Yeniden aç") }
                else -> TextButton(onClick = { go() }) { Text(if (st is Updater.State.Failed) "Yeniden dene" else "İndir ve kur") }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Kapat") } }
    )
}
