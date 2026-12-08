package com.example.myapplication.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myapplication.CHANGELOG
import com.example.myapplication.CityItem

/** Geri bildirimler geliştiriciye e-posta olarak gider; hazır bir şablonla mail uygulaması açılır. */
object Feedback {
    const val MAIL = "yildirimhamit1644@gmail.com"

    private fun footer(): String =
        "\n\n— — —\nMat Kampüs ${CHANGELOG.first().name} · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}"

    fun send(ctx: Context, subject: String, body: String) {
        val full = body + footer()
        val uri = Uri.parse("mailto:$MAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(full)}")
        val i = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(MAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, full)
        }
        try {
            ctx.startActivity(Intent.createChooser(i, "Mail uygulaması seç").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, "Mail uygulaması bulunamadı. Adres: $MAIL", Toast.LENGTH_LONG).show()
        }
    }
}

private val FOOD_REASONS = listOf(
    "Bu yemek artık satılmıyor",
    "Fiyat değişmiş",
    "Menüde olan bir yemek listede eksik",
    "Yemeğin adı ya da açıklaması yanlış",
    "Etiketler (tavuk, acılı, vejetaryen…) yanlış",
    "Diğer"
)

/** City yemekleri için hata bildirimi: sebepleri seç → İleri → hazır mail. item null ise restoran geneli. */
@Composable
fun FoodFeedbackDialog(item: CityItem?, rest: String?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val picked = remember { mutableStateListOf<String>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppIcon(Ic.FLAG) },
        title = { Text(if (item != null) "Hata bildir" else "Eksik ya da hatalı bilgi bildir") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    item?.let { "${it.name} · ${it.rest} · ${it.price} ₺" } ?: (rest ?: "City"),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.padding(4.dp))
                Text("Sorun ne? (birden fazla seçebilirsin)", style = MaterialTheme.typography.bodySmall)
                FOOD_REASONS.forEach { r ->
                    val on = r in picked
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { if (on) picked.remove(r) else picked.add(r) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = on, onCheckedChange = { if (on) picked.remove(r) else picked.add(r) })
                        Text(r, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    "İleri'ye basınca mail uygulaman hazır bir mesajla açılır; açıklamayı altına yazıp gönder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = picked.isNotEmpty(), onClick = {
                val reasons = FOOD_REASONS.filter { it in picked }.joinToString(", ")
                val restName = item?.rest ?: rest ?: "City"
                val subject = "[Mat Kampüs] Yemek bildirimi: " + (item?.name ?: restName)
                val body = buildString {
                    append("Restoran: $restName\n")
                    if (item != null) {
                        append("Yemek: ${item.name}\n")
                        append("Uygulamadaki fiyat: ${item.price} ₺")
                        item.menu?.let { append(" (menü $it ₺)") }
                        append("\n")
                    }
                    append("Sebep: $reasons\n")
                    append("Doğru bilgi / açıklama: \n")
                }
                Feedback.send(ctx, subject, body)
                onDismiss()
            }) { Text("İleri") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

private val GENERAL_REASONS = listOf(
    "Bir hata buldum",
    "Değerlendirme",
    "Öneri / yeni özellik isteği",
    "Yemek ya da fiyat bilgisi yanlış",
    "Diğer"
)

/** Ayarlar → Geri bildirim: konu seç → İleri → hazır mail */
@Composable
fun GeneralFeedbackDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var picked by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppIcon(Ic.MAIL) },
        title = { Text("Geri bildirim gönder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Ne hakkında yazmak istiyorsun?", style = MaterialTheme.typography.bodySmall)
                GENERAL_REASONS.forEach { r ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { picked = r },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = picked == r, onClick = { picked = r })
                        Spacer(Modifier.width(2.dp))
                        Text(r, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    "İleri'ye basınca mail uygulaman hazır bir mesajla açılır; mesajını altına yaz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = picked != null, onClick = {
                val p = picked ?: return@TextButton
                val body = buildString {
                    append("Konu: $p\n")
                    if (p == GENERAL_REASONS[0]) {
                        append("Hata nerede (hangi ekran)? \n")
                        append("Ne oldu, ne olmasını bekliyordun? \n")
                    } else {
                        append("Mesaj: \n")
                    }
                }
                Feedback.send(ctx, "[Mat Kampüs] $p", body)
                onDismiss()
            }) { Text("İleri") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}
