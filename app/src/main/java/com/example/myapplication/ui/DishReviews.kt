@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.myapplication.ui

import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapplication.Dish
import com.example.myapplication.Ratings
import com.example.myapplication.fmt1
import com.example.myapplication.ui.theme.Gold
import kotlinx.coroutines.launch
import java.time.LocalDate

/** İki ya da daha fazla seçenekli, parmakla kaydırılabilen seçici (ders yeri seçicisiyle aynı his) */
@Composable
fun SlideSwitch(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val count = options.size
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(CircleShape)
            .background(cs.surfaceContainerHighest)
    ) {
        val seg = maxWidth / count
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
                    detectTapGestures { o -> onSelect((o.x / segPx).toInt().coerceIn(0, count - 1)) }
                }
                .pointerInput(segPx, selected) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = selected * segPx },
                        onDragEnd = {
                            val i = (((drag ?: 0f) + segPx / 2) / segPx).toInt().coerceIn(0, count - 1)
                            drag = null
                            onSelect(i)
                        },
                        onDragCancel = { drag = null }
                    ) { ch, dx ->
                        ch.consume()
                        drag = ((drag ?: 0f) + dx).coerceIn(0f, segPx * (count - 1))
                    }
                }
        ) {
            val near = drag?.let { ((it + segPx / 2) / segPx).toInt() } ?: selected
            options.forEachIndexed { i, label ->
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

/** Yıldız sırası; onPick verilirse dokunulabilir */
@Composable
fun StarRow(stars: Int, size: Dp = 16.dp, touch: Dp = size, onPick: ((Int) -> Unit)? = null) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (s in 1..5) {
            Box(
                Modifier
                    .size(touch)
                    .clip(CircleShape)
                    .then(if (onPick != null) Modifier.clickable { onPick(s) } else Modifier),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(Ic.STAR, size = size, tint = if (s <= stars) Gold else muted)
            }
        }
    }
}

/** Ortalama puan çubuğu: 3,6 gibi ara değerlerde yıldız kısmen dolar */
@Composable
fun StarBar(avg: Double, size: Dp = 20.dp) {
    val fraction = (avg / 5.0).toFloat().coerceIn(0f, 1f)
    Box {
        StarRow(0, size = size)
        Box(Modifier.drawWithContent { clipRect(right = this.size.width * fraction) { this@drawWithContent.drawContent() } }) {
            StarRow(5, size = size)
        }
    }
}

private val AYLAR = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

/** "21 Aralık · Yemekhane" */
private fun placeLabel(date: String): String = try {
    val d = LocalDate.parse(date)
    "${d.dayOfMonth} ${AYLAR[d.monthValue - 1]} · Yemekhane"
} catch (_: Exception) { "Yemekhane" }

private fun ago(ts: Long): String {
    val sec = System.currentTimeMillis() / 1000 - ts
    return when {
        sec < 60 -> "az önce"
        sec < 3600 -> "${sec / 60} dk önce"
        sec < 86400 -> "${sec / 3600} sa önce"
        sec < 2 * 86400 -> "dün"
        sec < 30 * 86400 -> "${sec / 86400} gün önce"
        else -> "${sec / (30 * 86400)} ay önce"
    }
}

/** Yemekhane yemeği için puan sayfası */
@Composable
fun DishReviewSheet(d: Dish, date: String, preStars: Int, onDismiss: () -> Unit) =
    ReviewScreen(d.name, null, d.name, date, preStars, onDismiss)

/**
 * Yemeğe dokununca açılan tam ekran sayfa: ortalama, kendi puanın ve yorumun,
 * öne çıkan yorumlar (en yüksek ve en düşük puanlıların en yenileri) ve bütün yorumlar.
 * dishName sunucudaki addır (City için Ratings.cityKey), title ekranda görünen ad.
 */
@Composable
fun ReviewScreen(title: String, subtitle: String?, dishName: String, date: String, preStars: Int, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val can = Ratings.canRate(date)
    val existing = Ratings.myReview(date, dishName)

    var ate by remember { mutableIntStateOf(if (existing?.ate == false) 1 else 0) } // 0 = Yedim, 1 = Yemedim
    var stars by remember { mutableIntStateOf(if (preStars > 0) preStars else existing?.stars ?: 0) }
    var comment by remember { mutableStateOf(existing?.comment ?: "") }

    var reload by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf<Ratings.ReviewPage?>(null) }
    val all = remember { mutableStateListOf<Ratings.ReviewItem>() }
    var showAll by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var reportItem by remember { mutableStateOf<Ratings.ReviewItem?>(null) }

    LaunchedEffect(reload) {
        loading = true
        val p = Ratings.reviews(dishName, 0)
        failed = p == null
        if (p != null) {
            page = p
            all.clear(); all.addAll(p.items)
        }
        loading = false
    }

    // Gönderince / silince sayfa kapanır, yemek listesine dönülür
    fun submitted(msg: String) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        onDismiss()
    }

    // Tam ekran pencere: alttan açılan sayfa kaydırırken liste ile çekişip zıplıyordu
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
      Surface(Modifier.fillMaxSize(), color = cs.background) {
       Column(
           Modifier
               .fillMaxSize()
               .systemBarsPadding()
               .imePadding()
       ) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss) { AppIcon(Ic.BACK) }
            Text("Puan ve yorumlar", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Başlık ve ortalama
            item {
                val a = page?.agg ?: Ratings.aggFor(dishName)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (subtitle != null) {
                        Text(subtitle, style = MaterialTheme.typography.labelLarge, color = cs.primary)
                    }
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (a != null && a.n > 0) {
                            Text(fmt1(a.avg), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                StarBar(a.avg, size = 26.dp)
                                Text(
                                    "${a.n} oy · ${a.c} yorum · Mat Kampüs",
                                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                "Henüz Mat Kampüs puanı yok" + if (a != null && a.c > 0) " · ${a.c} yorum" else "",
                                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant
                            )
                        }
                    }
                    val dist = page?.dist
                    if (dist != null && dist.sum() > 0) {
                        val max = dist.max().coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 4.dp)) {
                            for (s in 5 downTo 1) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("$s", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(12.dp))
                                    AppIcon(Ic.STAR, size = 11.dp, tint = Gold)
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(cs.surfaceContainerHighest)
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(dist[s - 1].toFloat() / max)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(Gold)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "${dist[s - 1]}", style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant, modifier = Modifier.width(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Kendi görüşün
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (existing != null) "Senin görüşün" else "Görüşünü paylaş",
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold
                        )
                        if (!can) {
                            Text(
                                if (date != Ratings.CITY_DATE && date > LocalDate.now().toString()) "Bu yemeği yemek günü puanlayabilirsin."
                                else "Bu günün puanlama süresi geçti. Bugünün ve son 7 günün yemeklerini puanlayabilirsin.",
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                            )
                        } else {
                            Text("Yemeği yedin mi?", style = MaterialTheme.typography.bodyMedium)
                            SlideSwitch(listOf("Yedim", "Yemedim"), ate, { ate = it })
                            if (ate == 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StarRow(stars, size = 30.dp, touch = 44.dp) { stars = it }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        listOf("", "Kötü", "Pek değil", "İdare eder", "İyi", "Çok iyi")[stars],
                                        style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant
                                    )
                                }
                            } else {
                                Text(
                                    "Yemediğin yemeğe yıldız veremezsin ama neden almadığını ya da görüşünü yazabilirsin.",
                                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                                )
                            }
                            OutlinedTextField(
                                value = comment,
                                onValueChange = { if (it.length <= Ratings.MAX_COMMENT) comment = it },
                                placeholder = { Text(if (ate == 0) "Nasıldı? (isteğe bağlı)" else "Görüşün") },
                                supportingText = { Text("${comment.length}/${Ratings.MAX_COMMENT} · yorumlar isimsiz görünür") },
                                minLines = 2,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val ok = if (ate == 0) stars > 0 else comment.isNotBlank()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                if (existing != null) {
                                    TextButton(onClick = {
                                        Ratings.remove(date, dishName)
                                        stars = 0; comment = ""; ate = 0
                                        submitted("Puanın ve yorumun silindi")
                                    }) { Text("Sil") }
                                    Spacer(Modifier.width(8.dp))
                                }
                                Button(enabled = ok, onClick = {
                                    Ratings.submit(date, dishName, ate == 0, stars, comment, title, subtitle ?: placeLabel(date))
                                    submitted(if (existing != null) "Güncellendi" else "Teşekkürler, gönderildi")
                                }) { Text(if (existing != null) "Güncelle" else "Gönder") }
                            }
                            if (Ratings.offline) {
                                Text(
                                    "Sunucuya şu an ulaşılamıyor; gönderdiğin puan telefonunda bekler, bağlantı gelince gönderilir.",
                                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Öne çıkanlar ve bütün yorumlar
            val p = page
            when {
                loading && p == null -> item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                    }
                }
                failed && p == null -> item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text("Yorumlar yüklenemedi. İnternet bağlantını kontrol et.", color = cs.onSurfaceVariant)
                        TextButton(onClick = { reload++ }) { Text("Tekrar dene") }
                    }
                }
                p != null && p.total == 0 -> item {
                    Text(
                        "Henüz yorum yok. İlk yorumu sen yaz.",
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant
                    )
                }
                p != null -> {
                    if (p.best.isNotEmpty()) {
                        item { SectionTitle("En beğenenler") }
                        items(p.best, key = { "b" + it.id }) { ReviewCard(it) { reportItem = it } }
                    }
                    if (p.worst.isNotEmpty()) {
                        item { SectionTitle("En beğenmeyenler") }
                        items(p.worst, key = { "w" + it.id }) { ReviewCard(it) { reportItem = it } }
                    }
                    if (!showAll) {
                        item {
                            OutlinedButton(onClick = { showAll = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("Tüm yorumlar (${p.total})")
                            }
                        }
                    } else {
                        item { SectionTitle("Tüm yorumlar · en yeniler önce") }
                        items(all, key = { "a" + it.id }) { ReviewCard(it) { reportItem = it } }
                        if (all.size < p.total) {
                            item {
                                OutlinedButton(
                                    enabled = !loadingMore,
                                    onClick = {
                                        loadingMore = true
                                        scope.launch {
                                            Ratings.reviews(dishName, all.size)?.let { more ->
                                                val have = all.map { it.id }.toSet()
                                                all.addAll(more.items.filter { it.id !in have })
                                            }
                                            loadingMore = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(if (loadingMore) "Yükleniyor…" else "Daha fazla göster") }
                            }
                        }
                    }
                }
            }
        }
       }
      }
    }

    reportItem?.let { r ->
        AlertDialog(
            onDismissRequest = { reportItem = null },
            title = { Text("Yorumu bildir") },
            text = { Text("Bu yorum uygunsuz mu? Birkaç kişi bildirirse yorum gizlenir.") },
            confirmButton = {
                TextButton(onClick = {
                    reportItem = null
                    scope.launch {
                        val ok = Ratings.report(r.id)
                        Toast.makeText(ctx, if (ok) "Bildirildi, teşekkürler" else "Bildirilemedi", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Bildir") }
            },
            dismissButton = { TextButton(onClick = { reportItem = null }) { Text("Vazgeç") } }
        )
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun ReviewCard(r: Ratings.ReviewItem, onReport: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (r.mine) cs.secondaryContainer else cs.surfaceContainer)
    ) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (r.ate && r.stars > 0) StarRow(r.stars, size = 14.dp)
                else Pill("Yemedi", cs.surfaceContainerHighest, cs.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text(
                    (if (r.mine) "Senin yorumun · " else "") + ago(r.ts),
                    style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (!r.mine) {
                    IconButton(onClick = onReport, modifier = Modifier.size(32.dp)) {
                        AppIcon(Ic.FLAG, size = 15.dp, tint = cs.onSurfaceVariant)
                    }
                } else Spacer(Modifier.height(32.dp))
            }
            Text(r.comment, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 10.dp))
        }
    }
}

/**
 * Yemek kartlarının altındaki satır: solda kendi yıldızların (dokununca puan sayfası o yıldızla açılır),
 * sağda Mat Kampüs ortalaması yıldız çubuğuyla. Yemekhane ve City'de aynı.
 */
@Composable
fun RatingRow(dishName: String, date: String, modifier: Modifier = Modifier, onOpen: (Int) -> Unit) {
    val can = Ratings.canRate(date)
    val mine = Ratings.myReview(date, dishName)
    val a = Ratings.aggFor(dishName)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f)) {
            Text("Senin değerlendirmen", style = MaterialTheme.typography.labelMedium, color = muted)
            Box(Modifier.height(32.dp), contentAlignment = Alignment.CenterStart) {
                when {
                    mine?.ate == false -> Pill("Yemedim", MaterialTheme.colorScheme.surfaceContainerHighest, muted)
                    can -> StarRow(mine?.stars ?: 0, size = 22.dp, touch = 28.dp) { onOpen(it) }
                    mine != null -> StarRow(mine.stars, size = 22.dp, touch = 28.dp)
                    else -> Text(
                        if (date > LocalDate.now().toString()) "Yemek günü verebilirsin" else "Süresi geçti",
                        style = MaterialTheme.typography.bodyMedium,
                        color = muted
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        val has = a != null && a.n > 0
        Column(horizontalAlignment = Alignment.End) {
            Text("Mat Kampüs", style = MaterialTheme.typography.labelMedium, color = muted)
            Row(Modifier.height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                if (has) {
                    Text(
                        fmt1(a!!.avg),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Gold
                    )
                    Spacer(Modifier.width(4.dp))
                }
                StarBar(if (has) a!!.avg else 0.0, size = 22.dp)
            }
            Text(
                (if (has) "${a!!.n} oy" else "Henüz puan yok") + if (a != null && a.c > 0) " · ${a.c} yorum" else "",
                style = MaterialTheme.typography.labelMedium, color = muted
            )
        }
    }
}

/** Ayarlar → Değerlendirmelerim: kullanıcının bütün puan ve yorumları; dokununca düzenlenir */
@Composable
fun MyReviewsScreen(onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf<Pair<String, Ratings.MyReview>?>(null) }
    editing?.let { (k, r) ->
        val date = k.substringBefore('|')
        val name = r.dish.ifEmpty { k.substringAfter('|') }
        ReviewScreen(
            r.title.ifEmpty { name }, r.sub.ifEmpty { null }.takeIf { date == Ratings.CITY_DATE },
            name, date, 0
        ) { editing = null }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = cs.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { AppIcon(Ic.BACK) }
                    Text("Değerlendirmelerim", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                }
                val all = Ratings.myAll()
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            if (all.isEmpty()) "Henüz bir yemeği puanlamadın. Yemek sekmesinde bir yemeğe dokunarak puan verebilirsin."
                            else "${all.size} değerlendirme. Düzenlemek ya da silmek için dokun; yemekhane yemekleri 7 gün boyunca düzenlenebilir.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                        )
                    }
                    items(all, key = { it.first }) { (k, r) ->
                        val date = k.substringBefore('|')
                        val can = Ratings.canRate(date)
                        Card(
                            onClick = { if (can) editing = k to r },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val sub = r.sub.ifEmpty { if (date == Ratings.CITY_DATE) "City" else placeLabel(date) }
                                Text(sub, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                                Text(
                                    r.title.ifEmpty { r.dish.ifEmpty { k.substringAfter('|').replaceFirstChar { it.titlecase() } } },
                                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (r.ate && r.stars > 0) StarRow(r.stars, size = 15.dp)
                                    else Pill("Yemedim", cs.surfaceContainerHighest, cs.onSurfaceVariant)
                                    Spacer(Modifier.weight(1f))
                                    if (r.ts > 0) Text(ago(r.ts / 1000), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                                if (r.comment.isNotEmpty()) Text(r.comment, style = MaterialTheme.typography.bodyMedium)
                                if (!can) Text("Düzenleme süresi geçti", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
