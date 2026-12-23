@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.example.myapplication.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.CityItem
import com.example.myapplication.Budget
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.myapplication.CityRepo
import com.example.myapplication.Ratings
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.myapplication.ui.theme.FavColor
import com.example.myapplication.ui.theme.Gold
import java.text.Collator
import java.util.Locale

private val SORTS = listOf("Restorana göre", "Ucuzdan pahalıya", "Pahalıdan ucuza", "A'dan Z'ye", "En yüksek yıldız", "En düşük yıldız")

/** Düğmelerin ekrandaki sırası (SORTS sırası) */
private val SORT_ORDER = listOf(0, 4, 5, 1, 2, 3)

/** Yıldız filtresi: (görünen ad, en az ortalama); 0 = filtre yok. Puanlanmamış yemek hiçbir filtreye girmez */
private val STAR_FILTERS = listOf("Hepsi" to 0.0, "Puanlananlar" to 0.1, "3 ve üstü" to 3.0, "4 ve üstü" to 4.0)
private val MINOR = setOf("icecek", "ekstra")

private sealed interface CityRow {
    data class Rest(val name: String, val note: String) : CityRow
    data class Section(val name: String) : CityRow
    data class Food(val item: CityItem) : CityRow
}

/** City / BAM sekmesi: o yemek alanındaki restoranların menü ve fiyatları; arama, etiket filtresi, sıralama, favoriler, hata bildirimi */
@Composable
fun CityScreen(place: String) {
    val ctx = LocalContext.current
    remember(ctx) { CityRepo.init(ctx) } // menü assets/city.json'dan bir kez okunur
    var query by rememberSaveable { mutableStateOf("") }
    var rest by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(0) }
    var minStar by rememberSaveable { mutableStateOf(0) } // STAR_FILTERS sırası
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var hideMinor by rememberSaveable { mutableStateOf(true) }
    var onlyFav by rememberSaveable { mutableStateOf(false) }
    var showCash by rememberSaveable { mutableStateOf(false) } // China Box gibi nakitte ucuz olan yerlerde nakit fiyatı
    val tags = remember { mutableStateListOf<String>() }
    var report by remember { mutableStateOf<CityItem?>(null) }
    // Tek / Menü seçimi bekleyen alım: (yemek, yedim mi (false = sepete), nakit mi)
    var buying by remember { mutableStateOf<Triple<CityItem, Boolean, Boolean>?>(null) }
    val listState = rememberLazyListState()
    var reportRest by remember { mutableStateOf<String?>(null) }
    var reportGeneral by remember { mutableStateOf(false) }

    val restaurants = CityRepo.restaurants.filter { it.place == place }
    if (restaurants.isEmpty()) {
        FoodCourtComingSoon(place)
        return
    }
    val restNames = restaurants.map { it.name }.toSet()
    val cashRests = CityRepo.items.filter { it.rest in restNames && it.cash != null }.map { it.rest }.toSet()

    val tr = Locale.forLanguageTag("tr")
    val collator = remember { Collator.getInstance(tr) }
    val q = query.trim().lowercase(tr)
    val wantsMinor = tags.any { it in MINOR }
    // Yemeklerin Mat Kampüs ortalamaları (yalnızca puanı olanlar)
    val ratings = Ratings.agg
    val stars = remember(CityRepo.items, ratings) {
        CityRepo.items.mapNotNull { i -> Ratings.aggFor(Ratings.cityKey(i.rest, i.name))?.takeIf { it.n > 0 }?.let { i to it } }.toMap()
    }
    val minAvg = STAR_FILTERS[minStar].second
    val filtered = CityRepo.items.filter {
        it.rest in restNames &&
            (minAvg == 0.0 || (stars[it]?.avg ?: 0.0) >= minAvg) &&
            (rest == null || it.rest == rest) &&
            (!onlyFav || CityRepo.isFav(it)) &&
            tags.all { t -> t in it.tags } &&
            (!hideMinor || wantsMinor || it.tags.none { t -> t in MINOR }) &&
            (q.isEmpty() || it.name.lowercase(tr).contains(q) || it.desc.lowercase(tr).contains(q) ||
                it.rest.lowercase(tr).contains(q) || it.tags.any { t -> CityRepo.tagName(t).lowercase(tr).contains(q) })
    }
    val rows: List<CityRow> = when (sort) {
        0 -> buildList {
            restaurants.forEach { r ->
                val its = filtered.filter { it.rest == r.name }
                if (its.isNotEmpty()) {
                    add(CityRow.Rest(r.name, r.note))
                    its.groupBy { it.section }.forEach { (sec, list) ->
                        add(CityRow.Section(sec))
                        list.forEach { add(CityRow.Food(it)) }
                    }
                }
            }
        }
        1 -> filtered.sortedWith(compareBy<CityItem> { it.price }.thenBy<CityItem, String>(collator) { it.name }).map { CityRow.Food(it) }
        2 -> filtered.sortedWith(compareByDescending<CityItem> { it.price }.thenBy<CityItem, String>(collator) { it.name }).map { CityRow.Food(it) }
        // Puanlanmamışlar her iki yönde de sonda; eşit puanda çok oy alan önce
        4, 5 -> filtered.sortedWith(
            compareBy<CityItem> { it !in stars }
                .thenBy { (stars[it]?.avg ?: 0.0) * (if (sort == 4) -1 else 1) }
                .thenByDescending { stars[it]?.n ?: 0 }
                .thenBy<CityItem, String>(collator) { it.name }
        ).map { CityRow.Food(it) }
        else -> filtered.sortedWith(compareBy<CityItem, String>(collator) { it.name }).map { CityRow.Food(it) }
    }

    // Tanıtım turu "Sepete ekle / Yedim" adımında ilk yemeğe kaydır
    val firstFoodIndex = 1 + (if (filtered.isEmpty()) 1 else 0) + rows.indexOfFirst { it is CityRow.Food }.coerceAtLeast(0)
    LaunchedEffect(TourTargets.active) {
        if (TourTargets.active == "cityActions") runCatching { listState.animateScrollToItem((firstFoodIndex - 1).coerceAtLeast(0)) }
    }
    val firstFood = (rows.firstOrNull { it is CityRow.Food } as? CityRow.Food)?.item

    // Bu yemek alanındaki bütün yemeklerin Mat Kampüs puanları
    val allNames = remember(place, CityRepo.items) {
        CityRepo.items.filter { it.rest in restNames }.map { Ratings.cityKey(it.rest, it.name) }
    }
    LaunchedEffect(allNames) { Ratings.fetch(allNames) }
    var reviewing by remember { mutableStateOf<Pair<CityItem, Int>?>(null) }
    reviewing?.let { (ci, pre) ->
        ReviewScreen(ci.name, ci.rest, Ratings.cityKey(ci.rest, ci.name), Ratings.CITY_DATE, pre) { reviewing = null }
    }
    val scope = rememberCoroutineScope()
    var pulling by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = pulling,
        onRefresh = {
            pulling = true
            scope.launch {
                val ok = Ratings.refresh(allNames)
                pulling = false
                if (!ok) Toast.makeText(ctx, "Puanlar yenilenemedi. İnternet bağlantını kontrol et.", Toast.LENGTH_SHORT).show()
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Yemek, restoran ya da etiket ara") },
                    leadingIcon = { AppIcon(Ic.SEARCH, size = 20.dp) },
                    trailingIcon = {
                        if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Sil") }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = onlyFav,
                        onClick = { onlyFav = !onlyFav },
                        leadingIcon = { AppIcon(if (onlyFav) Ic.HEART_FILL else Ic.HEART, size = 16.dp, tint = if (onlyFav) FavColor else MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = { Text("Favorilerim (${CityRepo.items.count { it.rest in restNames && CityRepo.isFav(it) }})") }
                    )
                    FilterChip(selected = rest == null, onClick = { rest = null }, label = { Text("Tümü") })
                    restaurants.forEach { r ->
                        FilterChip(selected = rest == r.name, onClick = { rest = if (rest == r.name) null else r.name }, label = { Text(r.name) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(Ic.SORT, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text("Sırala", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // Tek satır, yana kaydırılır: filtreler ekranı kaplamasın
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SORT_ORDER.forEach { i ->
                        FilterChip(selected = sort == i, onClick = { sort = i }, label = { Text(SORTS[i]) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(Ic.STAR, size = 16.dp, tint = Gold)
                    Spacer(Modifier.width(6.dp))
                    Text("Mat Kampüs yıldızı", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    STAR_FILTERS.forEachIndexed { i, (label, _) ->
                        FilterChip(selected = minStar == i, onClick = { minStar = i }, label = { Text(label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showFilters = !showFilters }) {
                        AppIcon(Ic.FILTER, size = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(if (tags.isEmpty()) "Filtreler" else "Filtreler (${tags.size})")
                    }
                    if (tags.isNotEmpty()) TextButton(onClick = { tags.clear() }) { Text("Temizle") }
                    Spacer(Modifier.weight(1f))
                    if (cashRests.isNotEmpty() && sort != 0) {
                        FilterChip(
                            selected = showCash,
                            onClick = { showCash = !showCash },
                            label = { Text("Nakit") },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    FilterChip(
                        selected = hideMinor,
                        onClick = { hideMinor = !hideMinor },
                        label = { Text("İçecekleri gizle") }
                    )
                }
                AnimatedVisibility(showFilters) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CityRepo.tags.forEach { (id, label) ->
                            val on = id in tags
                            FilterChip(
                                selected = on,
                                onClick = { if (on) tags.remove(id) else tags.add(id) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                Text(
                    "${filtered.size} sonuç",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (filtered.isEmpty()) {
            item {
                Text(
                    if (onlyFav && CityRepo.favs.isEmpty()) "Henüz favorin yok. Beğendiğin yemeklerin yanındaki kalbe dokun."
                    else if (minStar > 0) "Bu yıldız filtresine uyan yemek yok. \"Hepsi\"ni seçebilir ya da yemeklere ilk puanı sen verebilirsin."
                    else "Aradığın yemek bulunamadı. Filtreleri temizlemeyi dene.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        }
        items(rows) { row ->
            when (row) {
                is CityRow.Rest -> Column(Modifier.padding(top = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.FOOD, size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(row.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { reportRest = row.name; reportGeneral = true }) {
                            AppIcon(Ic.FLAG, size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (row.note.isNotEmpty()) {
                        Text(row.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (row.name in cashRests) {
                        FilterChip(
                            selected = showCash,
                            onClick = { showCash = !showCash },
                            label = { Text(if (showCash) "Nakit fiyatları gösteriliyor" else "Nakit fiyatlarını göster") }
                        )
                    }
                }
                is CityRow.Section -> Text(
                    row.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                )
                is CityRow.Food -> FoodCard(
                    row.item,
                    showRest = sort != 0,
                    fav = CityRepo.isFav(row.item),
                    showCash = showCash,
                    tourFirst = row.item === firstFood,
                    onFav = { CityRepo.toggleFav(ctx, row.item) },
                    onRate = { pre -> reviewing = row.item to pre },
                    onBuy = { eat, cash ->
                        if (row.item.menu != null) buying = Triple(row.item, eat, cash)
                        else buyItem(ctx, row.item, eat, cash, menu = false)
                    }
                ) { report = row.item }
            }
        }
        item {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { reportRest = rest; reportGeneral = true }, modifier = Modifier.fillMaxWidth()) {
                    AppIcon(Ic.FLAG, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Listede olmayan yemek ya da yanlış bilgi bildir")
                }
                Text(
                    "Fiyatlar ${placeAt(place)} menü panolarından alındı (${CityRepo.updated.split("-").reversed().joinToString(".")}); " +
                        "o günden sonra değişmiş olabilir. Yanlış bir şey görürsen yemeğin yanındaki bayrağa dokun.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    }

    report?.let { FoodFeedbackDialog(it, null) { report = null } }
    buying?.let { (item, eat, cash) ->
        AlertDialog(
            onDismissRequest = { buying = null },
            title = { Text(item.name) },
            text = { Text(if (eat) "Hangisini yedin?" else "Hangisini sepete ekleyelim?") },
            confirmButton = {
                TextButton(onClick = { buyItem(ctx, item, eat, cash, menu = true); buying = null }) {
                    Text("Menü · ${item.menu} ₺")
                }
            },
            dismissButton = {
                TextButton(onClick = { buyItem(ctx, item, eat, cash, menu = false); buying = null }) {
                    Text("Tek · ${item.price} ₺")
                }
            }
        )
    }
    if (reportGeneral) FoodFeedbackDialog(null, reportRest ?: place) { reportGeneral = false }
}

/** City yemeğini bütçeye ekle: eat = hemen düş, değilse sepete */
private fun buyItem(ctx: android.content.Context, item: CityItem, eat: Boolean, cash: Boolean, menu: Boolean) {
    val price = when {
        menu && item.menu != null -> item.menu
        cash && item.cash != null -> item.cash
        else -> item.price
    }
    val name = item.name + if (menu) " (menü)" else ""
    if (eat) {
        Budget.eatOne(ctx, name, item.rest, price)
        Toast.makeText(ctx, "Bütçene eklendi: $price ₺", Toast.LENGTH_SHORT).show()
    } else {
        Budget.addToCart(ctx, name, item.rest, price)
        Toast.makeText(ctx, "Sepete eklendi (Bütçe sekmesi)", Toast.LENGTH_SHORT).show()
    }
}

/** "City'deki", "BAM'daki" (Türkçe ünlü uyumu) */
private fun placeAt(place: String) = if (place == "BAM") "BAM'daki" else "$place'deki"

/** Henüz restoranı eklenmemiş yemek alanı (şimdilik BAM) */
@Composable
private fun FoodCourtComingSoon(place: String) {
    var report by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBadge(Ic.FOOD, size = 56.dp)
        Text("$place yakında", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "${placeAt(place).replaceFirstChar { it.uppercase() }} restoranların menü ve fiyatları henüz eklenmedi. Menü fotoğrafları toplanınca bir güncellemeyle gelecek.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OutlinedButton(onClick = { report = true }) {
            AppIcon(Ic.FLAG, size = 18.dp)
            Spacer(Modifier.width(8.dp))
            Text("$place menüsü gönder / öner")
        }
    }
    if (report) FoodFeedbackDialog(null, place) { report = false }
}

@Composable
private fun FoodCard(
    item: CityItem,
    showRest: Boolean,
    fav: Boolean,
    showCash: Boolean,
    tourFirst: Boolean,
    onFav: () -> Unit,
    onBuy: (eat: Boolean, cash: Boolean) -> Unit,
    onRate: (preStars: Int) -> Unit,
    onReport: () -> Unit
) {
    // Nakit fiyatı olan yemeğe dokununca o yemeğin nakit fiyatı açılır / kapanır
    var peek by remember(item) { mutableStateOf(false) }
    val cashOn = item.cash != null && (showCash || peek)
    Card(
        onClick = { if (item.cash != null) peek = !peek },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (showRest) {
                    Text(
                        "${item.rest} · ${item.section}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(item.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), fontWeight = FontWeight.SemiBold)
                if (item.desc.isNotEmpty()) {
                    Text(item.desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val tagText = item.tags.filter { t -> t != "ekstra" }.joinToString(" · ") { t -> CityRepo.tagName(t) }
                if (tagText.isNotEmpty()) {
                    Text(tagText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (cashOn) {
                    Text("${item.cash} ₺", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("nakit · kartla ${item.price} ₺", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("${item.price} ₺", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (item.cash != null) {
                        Text("nakit için dokun", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item.menu?.let { m ->
                    Text("menü $m ₺", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onFav, modifier = Modifier.size(40.dp)) {
                AppIcon(
                    if (fav) Ic.HEART_FILL else Ic.HEART,
                    size = 19.dp,
                    tint = if (fav) FavColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onReport, modifier = Modifier.padding(end = 4.dp).size(40.dp)) {
                AppIcon(Ic.FLAG, size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Bütçe: sepete ekle / yedim
        Row(
            Modifier
                .padding(start = 8.dp, end = 8.dp, bottom = 6.dp)
                .then(if (tourFirst) Modifier.tourTarget("cityActions") else Modifier),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { onBuy(false, cashOn) }) {
                AppIcon(Ic.CART, size = 16.dp, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("Sepete ekle")
            }
            TextButton(onClick = { onBuy(true, cashOn) }) {
                AppIcon(Ic.CHECK, size = 16.dp, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("Yedim")
            }
        }
        // Mat Kampüs puanı: yemekhanedeki gibi yıldızlar ve ortalama
        RatingRow(
            Ratings.cityKey(item.rest, item.name), Ratings.CITY_DATE,
            Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
        ) { onRate(it) }
    }
}
