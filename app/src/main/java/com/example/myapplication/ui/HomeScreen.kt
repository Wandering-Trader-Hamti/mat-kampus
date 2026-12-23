package com.example.myapplication.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import java.time.LocalTime
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.example.myapplication.trShort
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.AppNews
import com.example.myapplication.GUN
import com.example.myapplication.MenuRepo
import com.example.myapplication.NewsRepo
import com.example.myapplication.Slot
import com.example.myapplication.Store
import com.example.myapplication.WeatherRepo
import com.example.myapplication.fmt1
import com.example.myapplication.hm
import com.example.myapplication.trLong
import com.example.myapplication.ui.theme.courseColor
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

@Composable
fun HomeScreen(onNavigate: (Int) -> Unit, onSettings: () -> Unit) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }
    val today = now.toLocalDate()
    val nowMin = now.hour * 60 + now.minute
    val name = Store.settings.name
    val greet = when (now.hour) {
        in 5..11 -> "Günaydın"
        in 12..17 -> "İyi günler"
        in 18..22 -> "İyi akşamlar"
        else -> "İyi geceler"
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenHeader(if (name.isBlank()) greet else "$greet, $name", today.trLong()) {
                IconButton(onClick = onSettings, modifier = Modifier.tourTarget("settings")) { AppIcon(Ic.SETTINGS) }
            }
        }
        AppNews.homeUpdate?.let { r -> item(key = "update") { UpdateCard(r) } }
        items(AppNews.homeAnnouncements, key = { "ann${it.id}" }) { AnnouncementCard(it) }
        item { Box(Modifier.tourTarget("weather")) { WeatherCard(today, now.hour) } }
        item { TodayClasses(today, nowMin) { onNavigate(1) } }
        item { TodayMeal(today, nowMin) { onNavigate(2) } }
        item { Upcoming(today) { onNavigate(3) } }
        item { CampusPeek(today) { onNavigate(5) } }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeatherCard(today: LocalDate, hour: Int) {
    val w = WeatherRepo.now
    val days = WeatherRepo.days.filter { it.date >= today.toString() }
    val age = WeatherRepo.fetchedAt
    val ageText = if (age == 0L) "" else {
        val mins = ((System.currentTimeMillis() - age) / 60_000).toInt()
        when {
            mins < 60 -> "az önce güncellendi"
            mins < 24 * 60 -> "${mins / 60} sa önce güncellendi"
            else -> "${mins / (24 * 60)} gün önce güncellendi"
        }
    }
    var hourly by remember { mutableStateOf<String?>(null) }
    hourly?.let { HourlyWeatherDialog(it) { hourly = null } }
    SectionCard("Hava · Beytepe", Ic.THERMO) {
        if (days.isEmpty()) {
            Text(
                "Hava durumu internet bağlantısı olunca yüklenecek.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@SectionCard
        }
        // Akşamları doğrudan yarından başla
        val startPage = if (hour >= 20 && days.size > 1) 1 else 0
        val pager = rememberPagerState(initialPage = startPage, pageCount = { days.size })
        HorizontalPager(state = pager, pageSpacing = 16.dp, verticalAlignment = Alignment.Top) { i ->
            val d = days[i]
            val isToday = d.date == today.toString()
            val ld = LocalDate.parse(d.date)
            val title = when (i) {
                0 -> if (isToday) "Bugün" else ld.trShort()
                1 -> if (days[0].date == today.toString()) "Yarın" else ld.trShort()
                else -> ld.trShort()
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { hourly = d.date }
                    .heightIn(min = 110.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val nowW = if (isToday) w else null
                    val code = nowW?.code ?: d.code
                    val day = nowW?.isDay ?: true
                    AppIcon(
                        WeatherRepo.icon(code, day),
                        size = 48.dp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        accent = WeatherRepo.accent(code, day)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (nowW != null) "${nowW.temp.roundToInt()}°" else "${d.max.roundToInt()}°",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (nowW != null) "${WeatherRepo.label(nowW.code)} · hissedilen ${nowW.feels.roundToInt()}°"
                            else WeatherRepo.label(d.code),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "${d.max.roundToInt()}° / ${d.min.roundToInt()}°",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(Ic.DROP, size = 13.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(3.dp))
                            Text(
                                if (d.rainSum >= 0.1) "%${d.rainProb} · ${fmt1(d.rainSum).replace('.', ',')} mm" else "%${d.rainProb}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(Ic.WIND, size = 13.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(3.dp))
                            Text(
                                "${d.windMax.roundToInt()} km/sa",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                val tips = WeatherRepo.advice(d)
                Text(
                    if (tips.isNotEmpty()) tips.joinToString(" ") else "Dikkat gerektiren bir durum yok.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                repeat(days.size) { i ->
                    Box(
                        Modifier
                            .size(if (i == pager.currentPage) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (i == pager.currentPage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
            }
            Text(
                if (ageText.isEmpty()) "saat saat için dokun" else "saat saat için dokun · $ageText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TodayClasses(today: LocalDate, nowMin: Int, onOpen: () -> Unit) {
    val dow = today.dayOfWeek.value
    val todays = Store.slots.filter { it.day == dow }.sortedBy { it.start }
    SectionCard("Bugünkü dersler", Ic.GRID, "Program", onOpen) {
        when {
            Store.slots.isEmpty() -> {
                Text(
                    "Henüz ders programın yok. Program sekmesinden ders saatlerini ekle, burada her gün otomatik görünsün.",
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = onOpen) { Text("Programı ayarla") }
            }
            todays.isEmpty() -> {
                Text("Bugün ders yok.", style = MaterialTheme.typography.bodyLarge)
                val next = (1..7).map { today.plusDays(it.toLong()) }.firstNotNullOfOrNull { d ->
                    Store.slots.filter { it.day == d.dayOfWeek.value }.minByOrNull { it.start }?.let { d to it }
                }
                if (next != null) {
                    val c = Store.course(next.second.courseId)
                    Text(
                        "Sıradaki: ${GUN[next.first.dayOfWeek.value - 1]} ${hm(next.second.start)} · ${c?.name ?: ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                val nextIdx = todays.indexOfFirst { it.start > nowMin }
                todays.forEachIndexed { i, sl -> ClassLine(sl, nowMin, isNext = i == nextIdx) }
                if (todays.all { it.end <= nowMin }) {
                    Text(
                        "Bugünkü derslerin bitti.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ClassLine(sl: Slot, nowMin: Int, isNext: Boolean) {
    val c = Store.course(sl.courseId)
    val done = nowMin >= 0 && sl.end <= nowMin
    val live = sl.start <= nowMin && nowMin < sl.end
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (done) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ColorBar(courseColor(c?.color ?: 0), 40)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                c?.name ?: "Ders",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val room = if (sl.room.isNotBlank()) " · ${sl.room}" else ""
            Text(
                "${hm(sl.start)}–${hm(sl.end)}$room",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        when {
            live -> Pill("Şu an", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            isNext && nowMin >= 0 -> {
                val diff = sl.start - nowMin
                val t = if (diff >= 60) "${diff / 60} sa ${diff % 60} dk" else "$diff dk"
                Pill("$t sonra", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun TodayMeal(today: LocalDate, nowMin: Int, onOpen: () -> Unit) {
    val key = today.toString()
    val day = MenuRepo.days[key]
    // Akşam 14:00'ten sonra akşam yemeğini göster
    val lunch = MenuRepo.hours(key, "ogle")
    val svc = if (nowMin >= lunch.second) "aksam" else "ogle"
    val (open, close) = MenuRepo.hours(key, svc)
    SectionCard(if (svc == "aksam") "Akşam yemeği" else "Öğle yemeği", Ic.FOOD, "Menü", onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(Ic.CLOCK, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(
                "${hm(open)} – ${hm(close)}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            MealStatusPill(open, close, nowMin)
        }
        if (day == null) {
            Text(
                if (MenuRepo.refreshing) "Menü indiriliyor… ${MenuRepo.progress}"
                else "Menü henüz indirilmedi. İnternete bağlanınca otomatik indirilir, sonra internetsiz de görünür.",
                style = MaterialTheme.typography.bodyMedium
            )
            return@SectionCard
        }
        val service = day.services[svc]
        if (service == null || service.dishes.isEmpty()) {
            Text("Bugün için menü yok (hafta sonu veya tatil olabilir).", style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        service.dishes.forEach { d ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(dishIcon(d.category), size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Text(
                    d.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (d.isMain) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RatingText(d, key)
            }
        }
        val vegan = if (svc == "ogle") day.services["vegan"]?.dishes?.firstOrNull { it.isMain } else null
        if (vegan != null) {
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(Ic.LEAF, size = 18.dp, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Vegan: ${vegan.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RatingText(vegan, key)
            }
        }
        val kcal = service.dishes.sumOf { it.kcal }
        if (kcal > 0) {
            Text(
                "Toplam $kcal kcal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Upcoming(today: LocalDate, onOpen: () -> Unit) {
    val list = Store.events
        .filter { it.date >= today.toString() }
        .sortedWith(compareBy({ it.date }, { it.start }))
        .take(3)
    SectionCard("Yaklaşanlar", Ic.CALENDAR, "Takvim", onOpen) {
        if (list.isEmpty()) {
            Text("Yaklaşan sınav veya hatırlatıcı yok.", style = MaterialTheme.typography.bodyMedium)
        } else {
            list.forEach { EventRow(it, today) }
        }
    }
}

@Composable
private fun CampusPeek(today: LocalDate, onOpen: () -> Unit) {
    val news = NewsRepo.recent(21).take(2)
    if (news.isEmpty()) return
    SectionCard("Bölüm duyuruları", Ic.MEGAPHONE, "Tümü", onOpen) {
        news.forEach { NewsCard(it, compact = true) }
    }
}

/** Hava kartına dokununca: o günün saat saat tahmini */
@Composable
private fun HourlyWeatherDialog(date: String, onDismiss: () -> Unit) {
    val list = WeatherRepo.hoursFor(date)
    val ld = LocalDate.parse(date)
    val isToday = ld == LocalDate.now()
    val nowHour = remember { LocalTime.now().hour }
    // Bugünse şimdiki saatten, değilse sabah 07:00'den başla
    val startIdx = (if (isToday) nowHour else 7).coerceIn(0, (list.size - 1).coerceAtLeast(0))
    val state = rememberLazyListState(initialFirstVisibleItemIndex = startIdx)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isToday) "Bugün saat saat" else "${ld.trShort()} saat saat") },
        text = {
            if (list.isEmpty()) {
                Text("Saatlik tahmin henüz yok. İnternet varken hava durumunu güncelle (uygulamayı yeniden aç).")
            } else {
                LazyColumn(
                    state = state,
                    modifier = Modifier.heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(list.size) { i ->
                        val h = list[i]
                        val hh = h.time.substringAfter('T').take(5)
                        val past = isToday && i < nowHour
                        val fg = if (past) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                        val sub = MaterialTheme.colorScheme.onSurfaceVariant
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isToday && i == nowHour) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(hh, style = MaterialTheme.typography.labelLarge, color = fg, modifier = Modifier.width(48.dp))
                            AppIcon(
                                WeatherRepo.icon(h.code, h.isDay),
                                size = 26.dp,
                                tint = sub,
                                accent = WeatherRepo.accent(h.code, h.isDay)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${h.temp.roundToInt()}° · ${WeatherRepo.label(h.code)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fg
                                )
                                Text(
                                    "hissedilen ${h.feels.roundToInt()}°",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sub
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AppIcon(Ic.DROP, size = 12.dp, tint = sub)
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        if (h.rain >= 0.1) "%${h.rainProb} · ${fmt1(h.rain).replace('.', ',')} mm" else "%${h.rainProb}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sub
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AppIcon(Ic.WIND, size = 12.dp, tint = sub)
                                    Spacer(Modifier.width(3.dp))
                                    Text("${h.wind.roundToInt()} km/sa", style = MaterialTheme.typography.labelSmall, color = sub)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}
