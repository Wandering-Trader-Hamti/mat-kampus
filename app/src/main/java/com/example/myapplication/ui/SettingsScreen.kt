@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.myapplication.ui

import com.example.myapplication.Ratings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myapplication.AppNews
import com.example.myapplication.MenuRepo
import com.example.myapplication.NewsRepo
import com.example.myapplication.R
import com.example.myapplication.REFRESH_LABELS
import com.example.myapplication.Notifier
import com.example.myapplication.Scheduler
import com.example.myapplication.Settings
import com.example.myapplication.CHANGELOG
import com.example.myapplication.Store
import com.example.myapplication.WeatherRepo
import com.example.myapplication.fmt1
import com.example.myapplication.hm
import com.example.myapplication.ui.theme.Accents
import com.example.myapplication.ui.theme.FavColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit, onReplayTour: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = Store.settings
    var name by remember { mutableStateOf(s.name) }
    var showPicker by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var showMyReviews by remember { mutableStateOf(false) }
    val sysDark = isSystemInDarkTheme()

    fun update(f: (Settings) -> Settings) {
        Store.updateSettings(f)
        Scheduler.rescheduleAll(ctx)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader("Ayarlar", onBack = onBack)

        SectionCard("Görünüm", Ic.SUN) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; Store.updateSettings { st -> st.copy(name = it.trim()) } },
                label = { Text("Adın (ana sayfadaki selam için)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FieldLabel("Tema")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Sistem", "Açık", "Koyu", "AMOLED").forEachIndexed { i, label ->
                    FilterChip(
                        selected = s.theme == i,
                        onClick = { Store.updateSettings { it.copy(theme = i) } },
                        label = { Text(label) }
                    )
                }
            }
            Text(
                "AMOLED: arka planlar tamamen siyah olur, AMOLED ekranlarda pil de tasarruf eder.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FieldLabel("Vurgu rengi")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val dark = s.theme >= 2 || (s.theme == 0 && sysDark)
                Accents.forEachIndexed { i, a ->
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (dark) a.third else a.second)
                            .then(
                                if (s.accent == i) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { Store.updateSettings { it.copy(accent = i) } }
                    )
                }
                val custom = androidx.compose.ui.graphics.Color(s.customAccent)
                val isCustom = s.accent !in Accents.indices
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCustom) Brush.linearGradient(listOf(custom, custom))
                            else Brush.sweepGradient((0..360 step 45).map { androidx.compose.ui.graphics.Color.hsv(it.toFloat(), 0.8f, 0.95f) })
                        )
                        .then(
                            if (isCustom) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            else Modifier
                        )
                        .clickable { showPicker = true },
                    contentAlignment = Alignment.Center
                ) {
                    if (isCustom) AppIcon(Ic.PALETTE, size = 18.dp, tint = androidx.compose.ui.graphics.Color.White)
                }
            }
            Text(
                "Son daire: renk yelpazesinden istediğin rengi seç.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SwitchRow(
                "Kaydırarak geçiş",
                "Sekmeler (ve kahvaltı/öğle/akşam gibi alt sekmeler) arasında sağa sola kaydırarak geç",
                s.swipeNav
            ) { v -> Store.updateSettings { it.copy(swipeNav = v) } }
            FieldLabel("Menü")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = s.navStyle == 0,
                    onClick = { Store.updateSettings { it.copy(navStyle = 0) } },
                    label = { Text("Alt menü") }
                )
                FilterChip(
                    selected = s.navStyle == 1,
                    onClick = { Store.updateSettings { it.copy(navStyle = 1) } },
                    label = { Text("Yan menü (☰)") }
                )
            }
            if (s.navStyle == 1) {
                FieldLabel("Yan menü hangi taraftan açılsın?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !s.drawerRight,
                        onClick = { Store.updateSettings { it.copy(drawerRight = false) } },
                        label = { Text("Soldan (solak)") }
                    )
                    FilterChip(
                        selected = s.drawerRight,
                        onClick = { Store.updateSettings { it.copy(drawerRight = true) } },
                        label = { Text("Sağdan (sağlak)") }
                    )
                }
            }
            Text(
                if (s.drawerRight && s.navStyle == 1)
                    "Yan menü: üstteki ☰ butonuna dokunarak ya da ekranın sağ kısmından sola çekerek açılır."
                else "Yan menü: üstteki ☰ butonuna dokunarak ya da ekranın sol kısmından sağa çekerek açılır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Yemek bildirimi", Ic.FOOD) {
            SwitchRow("Favori yemek bildirimi", "Favorilerindeki bir yemek menüye girdiğinde haber ver", s.favNotif) { v ->
                update { it.copy(favNotif = v) }
            }
            SwitchRow("Güzel yemek bildirimi", "Ana yemek daha önce yüksek puan aldıysa haber ver", s.mealNotif) { v ->
                update { it.copy(mealNotif = v) }
            }
            if (s.mealNotif || s.favNotif) {
                SwitchRow("Öğle yemeği", null, s.mealLunch) { v -> update { it.copy(mealLunch = v) } }
                SwitchRow("Akşam yemeği", null, s.mealDinner) { v -> update { it.copy(mealDinner = v) } }
                FieldLabel("Yemekhane açılmadan ne kadar önce?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 120, 180).forEach { m ->
                        FilterChip(
                            selected = s.mealLeadMin == m,
                            onClick = { update { it.copy(mealLeadMin = m) } },
                            label = { Text(if (m < 60) "$m dk" else "${m / 60} saat") }
                        )
                    }
                }
                val lunchOpen = MenuRepo.hours(java.time.LocalDate.now().toString(), "ogle").first
                Text(
                    "Örnek: öğle ${hm(lunchOpen)}'da açılıyorsa bildirim ${hm(lunchOpen - s.mealLeadMin)}'da gelir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FieldLabel("Puan eşiği (güzel yemek bildirimi için)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3.5, 3.8, 4.0, 4.3).forEach { v ->
                        FilterChip(
                            selected = s.mealThreshold == v,
                            onClick = { update { it.copy(mealThreshold = v) } },
                            label = { Text("${fmt1(v)} ve üstü") }
                        )
                    }
                }
                SwitchRow("Vegan menüyü de dikkate al", null, s.mealVegan) { v -> update { it.copy(mealVegan = v) } }
                SwitchRow("Her gün menüyü bildir", "Puan düşük olsa da günün menüsünü gönder", s.mealAlways) { v ->
                    update { it.copy(mealAlways = v) }
                }
            }
        }

        SectionCard("Favori yemeklerim", Ic.HEART) {
            if (Store.favorites.isEmpty()) {
                Text(
                    "Henüz favorin yok. Yemek sekmesinde bir yemeğin yanındaki kalbe dokunarak ekleyebilirsin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Store.favorites.forEach { f ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(Ic.HEART_FILL, size = 16.dp, tint = FavColor)
                    Spacer(Modifier.size(10.dp))
                    Text(f, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { Store.toggleFavorite(f) }) { Text("Kaldır") }
                }
            }
        }

        SectionCard(
            "Değerlendirmelerim", Ic.STAR,
            if (Ratings.mine.isNotEmpty()) "Tümü (${Ratings.mine.size})" else null,
            if (Ratings.mine.isNotEmpty()) ({ showMyReviews = true }) else null
        ) {
            val last = Ratings.myAll().take(3)
            if (last.isEmpty()) {
                Text(
                    "Henüz bir yemeği puanlamadın. Yemekhanede ya da City'de bir yemeğe dokunarak puan verip yorum yazabilirsin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            last.forEach { (k, r) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { showMyReviews = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            r.title.ifEmpty { r.dish.ifEmpty { k.substringAfter('|').replaceFirstChar { it.titlecase() } } },
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1
                        )
                        if (r.comment.isNotEmpty()) {
                            Text(
                                r.comment, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                    if (r.ate && r.stars > 0) StarRow(r.stars, size = 13.dp)
                    else Text("Yemedim", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        SectionCard("Hava durumu", Ic.CLOUD) {
            SwitchRow(
                "Hava uyarısı",
                "Yağmur, kar, ayaz veya kuvvetli rüzgâr varsa önceden haber ver",
                s.weatherNotif
            ) { v -> update { it.copy(weatherNotif = v) } }
            if (s.weatherNotif) {
                TimeRow("Bildirim saati", s.weatherTime) { t -> update { it.copy(weatherTime = t) } }
                Text(
                    if (s.weatherTime >= 12 * 60) "Bu saatte ertesi günün havası kontrol edilir."
                    else "Bu saatte o günün havası kontrol edilir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SwitchRow("Her gün bildir", "Hava güzel olsa da tahmini gönder", s.weatherAlways) { v ->
                    update { it.copy(weatherAlways = v) }
                }
            }
        }

        SectionCard("Bölüm duyuruları", Ic.MEGAPHONE) {
            SwitchRow(
                "Yeni duyuru bildirimi",
                "mat.hacettepe.edu.tr'ye yeni duyuru gelince haber ver (günde iki kez kontrol edilir)",
                s.newsNotif
            ) { v -> update { it.copy(newsNotif = v) } }
        }

        SectionCard("Sınav ve hatırlatıcılar", Ic.EXAM) {
            SwitchRow("Bir gün önce hatırlat", null, s.examDayBefore) { v -> update { it.copy(examDayBefore = v) } }
            if (s.examDayBefore) TimeRow("Saat", s.examDayBeforeTime) { t -> update { it.copy(examDayBeforeTime = t) } }
            HorizontalDivider()
            SwitchRow("O gün sabah hatırlat", null, s.examMorning) { v -> update { it.copy(examMorning = v) } }
            if (s.examMorning) TimeRow("Saat", s.examMorningTime) { t -> update { it.copy(examMorningTime = t) } }
        }

        SectionCard("Ders hatırlatıcı", Ic.BELL) {
            Text("Dersten kaç dakika önce bildirim gelsin?", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 5, 10, 15, 30).forEach { m ->
                    FilterChip(
                        selected = s.classReminderMin == m,
                        onClick = { update { it.copy(classReminderMin = m) } },
                        label = { Text(if (m == 0) "Kapalı" else "$m dk") }
                    )
                }
            }
        }

        SectionCard("Veri güncelleme", Ic.REFRESH) {
            Text(
                "Uygulama internetsiz çalışır. İnternet varken, uygulamayı açtığında her veri aşağıda seçtiğin " +
                    "sıklıkla kendini yeniler. Bir veri eski kalırsa yanındaki yenile butonuna bas.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            RefreshRow(
                "Yemek menüsü", MenuRepo.lastRefresh, s.refreshMenu, MenuRepo.refreshing,
                { m -> Store.updateSettings { it.copy(refreshMenu = m) } }
            ) { app -> MenuRepo.refresh(app, true) }
            HorizontalDivider()
            RefreshRow(
                "Hava durumu", WeatherRepo.fetchedAt, s.refreshWeather, false,
                { m -> Store.updateSettings { it.copy(refreshWeather = m) } }
            ) { app -> WeatherRepo.refresh(app) }
            HorizontalDivider()
            RefreshRow(
                "Bölüm duyuruları", NewsRepo.fetchedAt, s.refreshNews, NewsRepo.refreshing,
                { m -> Store.updateSettings { it.copy(refreshNews = m) } }
            ) { app -> NewsRepo.refresh(app) }
            Text(
                "Not: Bildirimler (yemek, hava, duyuru) zamanı gelince gereken veriyi kendileri indirir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = {
                Notifier.show(ctx, Notifier.CH_EXAM, 999, "Test bildirimi", "Bildirimler çalışıyor.")
                Toast.makeText(ctx, "Bildirim gönderildi", Toast.LENGTH_SHORT).show()
            }) { Text("Test bildirimi gönder") }
        }

        SectionCard("Uygulama güncellemesi", Ic.REFRESH) {
            UpdateSettings()
            HorizontalDivider()
            SwitchRow(
                "Mat Kampüs bildirimleri",
                "Yeni sürüm çıkınca ya da önemli bir haber olunca bildir",
                s.appNotif
            ) { v ->
                update { it.copy(appNotif = v) }
                AppNews.schedule(ctx)
            }
            if (s.appNotif) {
                Text("Kaç dakikada bir kontrol edilsin?", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppNews.CHECK_OPTIONS.forEach { m ->
                        FilterChip(
                            selected = s.appCheckMin == m,
                            onClick = {
                                update { it.copy(appCheckMin = m) }
                                AppNews.schedule(ctx, m)
                            },
                            label = { Text(if (m < 60) "$m dk" else "${m / 60} saat") }
                        )
                    }
                }
                Text(
                    "Yeni haberler genelde bu süre içinde bildirim olarak gelir. Sık kontrol biraz daha fazla pil harcar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        BackupCard()

        SectionCard("Yama notları", Ic.BOOK, "Tümü", { showNotes = true }) {
            val r = CHANGELOG.first()
            Text(
                "Sürüm ${r.name} · ${r.date}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            r.notes.take(3).forEach { n ->
                val (kind, text) = com.example.myapplication.parseNote(n)
                Row(verticalAlignment = Alignment.Top) {
                    NoteTag(kind)
                    Spacer(Modifier.width(6.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
            }
            if (r.notes.size > 3) {
                Text(
                    "ve ${r.notes.size - 3} değişiklik daha…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedButton(
            onClick = {
                onReplayTour()
                Store.updateSettings { it.copy(tourDone = false) }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Tanıtımı tekrar izle") }

        SectionCard("Geri bildirim", Ic.MAIL) {
            Text(
                "Bir hata mı buldun, önerin mi var? Konuyu seç ve mesajını yaz; doğrudan geliştiriciye gider, mail uygulaması gerekmez.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { showFeedback = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Geri bildirim gönder")
            }
        }

        SectionCard("Emeği geçenler", Ic.HEART) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val img = ImageBitmap.imageResource(R.drawable.hamti)
                Image(
                    painter = BitmapPainter(img, filterQuality = FilterQuality.None),
                    contentDescription = "Gezgin Tüccar Hamti",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Gezgin Tüccar Hamti",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Fikir, tasarım ve testler",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val img = ImageBitmap.imageResource(R.drawable.lambys)
                Image(
                    painter = BitmapPainter(img, filterQuality = FilterQuality.None),
                    contentDescription = "Lamby's",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Lamby's",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Duygusal destek",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                "Fikirlerini, önerilerini ya da bulduğun hataları yaz:",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedButton(onClick = {
                try {
                    ctx.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_SENDTO,
                            android.net.Uri.parse("mailto:yildirimhamit1644@gmail.com?subject=" + android.net.Uri.encode("Mat Kampüs hakkında"))
                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {
                    Toast.makeText(ctx, "E-posta uygulaması bulunamadı", Toast.LENGTH_SHORT).show()
                }
            }) { Text("yildirimhamit1644@gmail.com") }
            HorizontalDivider()
            Text(
                "Geliştirme desteği: Claude (Anthropic)\n" +
                    "Veri kaynakları: beslenme.hacettepe.edu.tr · mat.hacettepe.edu.tr · Open-Meteo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            "Mat Kampüs · Sürüm ${CHANGELOG.first().name}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(4.dp)
        )
        Spacer(Modifier.height(24.dp))
    }

    if (showNotes) PatchNotesScreen { showNotes = false }
    if (showFeedback) GeneralFeedbackDialog { showFeedback = false }
    if (showMyReviews) MyReviewsScreen { showMyReviews = false }

    if (showPicker) {
        ColorPickerDialog(
            initial = androidx.compose.ui.graphics.Color(s.customAccent),
            onDismiss = { showPicker = false },
            onPick = { c ->
                Store.updateSettings { it.copy(customAccent = c.toArgb(), accent = Accents.size) }
                showPicker = false
            }
        )
    }
}

@Composable
private fun SwitchRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun TimeRow(title: String, minutes: Int, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { pickTime(ctx, minutes, onPick) }) { Text(hm(minutes)) }
    }
}

@Composable
private fun RefreshRow(
    title: String,
    last: Long,
    mode: Int,
    busy: Boolean,
    onMode: (Int) -> Unit,
    refresh: (android.content.Context) -> Any?
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "Son: " + if (last == 0L) "hiç" else
                    java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("tr")).format(java.util.Date(last)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (busy || working) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
        } else {
            androidx.compose.material3.IconButton(onClick = {
                val app = ctx.applicationContext
                working = true
                scope.launch(Dispatchers.IO) {
                    try { refresh(app) } catch (_: Exception) { }
                    com.example.myapplication.Widgets.updateAll(app)
                    working = false
                }
            }) { AppIcon(Ic.REFRESH) }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        REFRESH_LABELS.forEachIndexed { i, label ->
            FilterChip(selected = mode == i, onClick = { onMode(i) }, label = { Text(label) })
        }
    }
}

@Composable
private fun BackupCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var confirmUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val exporter = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            busy = true
            val app = ctx.applicationContext
            scope.launch(Dispatchers.IO) {
                val msg = try {
                    val n = com.example.myapplication.Backup.export(app, uri)
                    "Yedek oluşturuldu" + if (n > 0) " ($n fotoğraf dahil)" else ""
                } catch (e: Exception) {
                    "Yedek oluşturulamadı: ${e.message}"
                }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    busy = false
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val importer = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) confirmUri = uri }

    SectionCard("Yedekleme", Ic.CLIPBOARD) {
        Text(
            "Ders programın, sınavların, ayarların, favorilerin ve günlüğün (fotoğraflarıyla) tek bir dosyaya kaydedilir. " +
                "Telefon değiştirirken ya da uygulamayı silip yeniden kurarken bu dosyayla geri yükleyebilirsin.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(Ic.BELL, size = 16.dp, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(
                "Yeni bir sürüm kurmadan önce yedek almanız önerilir.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy, onClick = {
                exporter.launch("MatKampus-yedek-${java.time.LocalDate.now()}.json")
            }) { Text(if (busy) "Hazırlanıyor…" else "Yedek oluştur") }
            OutlinedButton(enabled = !busy, onClick = {
                importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
            }) { Text("Yedekten geri yükle") }
        }
    }

    confirmUri?.let { uri ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmUri = null },
            title = { Text("Yedek geri yüklensin mi?") },
            text = { Text("Bu telefondaki mevcut program, sınav, ayar ve günlük kayıtlarının yerine yedektekiler gelecek.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmUri = null
                    busy = true
                    val app = ctx.applicationContext
                    scope.launch(Dispatchers.IO) {
                        val msg = try {
                            com.example.myapplication.Backup.import(app, uri)
                            "Yedek geri yüklendi"
                        } catch (e: Exception) {
                            "Geri yüklenemedi: ${e.message}"
                        }
                        kotlinx.coroutines.withContext(Dispatchers.Main) {
                            busy = false
                            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Geri yükle") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmUri = null }) { Text("Vazgeç") }
            }
        )
    }
}
