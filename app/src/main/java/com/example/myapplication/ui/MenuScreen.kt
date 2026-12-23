@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.example.myapplication.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ALLERGENS
import com.example.myapplication.allergenLabel
import com.example.myapplication.Dish
import com.example.myapplication.GUN_KISA
import com.example.myapplication.FOOD_COURTS
import com.example.myapplication.MenuRepo
import com.example.myapplication.Store
import androidx.compose.runtime.LaunchedEffect
import com.example.myapplication.Budget
import android.widget.Toast
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import com.example.myapplication.trShort
import com.example.myapplication.ui.theme.FavColor
import com.example.myapplication.ui.theme.Gold
import com.example.myapplication.Ratings
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.example.myapplication.fmt1
import com.example.myapplication.hm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.util.Date
import java.util.Locale

private val SVC_KEYS = listOf("sabah", "ogle", "aksam", "vegan")
private val SVC_NAMES = listOf("Kahvaltı", "Öğle", "Akşam", "Vegan")

/** Yemek'teki alt sayfalar: öğünler, sonra City ve BAM, en sonda Bütçe */
val PAGE_CITY get() = SVC_KEYS.size
val PAGE_BUDGET get() = SVC_KEYS.size + FOOD_COURTS.size

@Composable
fun MenuScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    var sel by remember { mutableStateOf(today) }
    val initialSvc = remember {
        val m = LocalTime.now().let { it.hour * 60 + it.minute }
        when {
            m < MenuRepo.hours(today.toString(), "sabah").second -> 0
            m < MenuRepo.hours(today.toString(), "ogle").second -> 1
            else -> 2
        }
    }
    // Yemekhane öğünlerinden sonra iki sayfa: City ve BAM yemek alanları (CityScreen)
    val svcPager = rememberPagerState(initialPage = initialSvc, pageCount = { PAGE_BUDGET + 1 })
    // Tanıtım turu istediği alt sayfaya geçer
    LaunchedEffect(TourNav.mealPage) {
        TourNav.mealPage?.let { svcPager.animateScrollToPage(it) }
    }
    val swipe = Store.settings.swipeNav
    val dates = remember(today) { (-3..20).map { today.plusDays(it.toLong()) } }
    val rowState = rememberLazyListState(initialFirstVisibleItemIndex = 2)
    var showAllergens by remember { mutableStateOf(false) }
    if (showAllergens) AllergenDialog { showAllergens = false }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp)) {
            val last = if (MenuRepo.lastRefresh == 0L) "henüz güncellenmedi"
            else "güncellendi " + SimpleDateFormat("d MMM HH:mm", Locale("tr")).format(Date(MenuRepo.lastRefresh))
            ScreenHeader(
                "Yemekhane",
                if (MenuRepo.refreshing) "Beytepe · indiriliyor ${MenuRepo.progress}" else "Beytepe · $last"
            ) {
                if (MenuRepo.refreshing) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(12.dp))
                } else {
                    IconButton(onClick = {
                        val app = ctx.applicationContext
                        scope.launch(Dispatchers.IO) { MenuRepo.refresh(app, true) }
                    }) { AppIcon(Ic.REFRESH) }
                }
            }
        }
        MenuRepo.lastError?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(dates) { d ->
                val selected = d == sel
                val dm = MenuRepo.days[d.toString()]
                val hasMenu = dm?.isEmpty == false
                val hasFav = dm != null && dm.services.values.any { sv -> sv.dishes.any { Store.isFavorite(it.name) } }
                Card(
                    onClick = { sel = d },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        Modifier
                            .width(52.dp)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (d == today) "Bugün" else GUN_KISA[d.dayOfWeek.value - 1],
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Box(Modifier.height(14.dp), contentAlignment = Alignment.Center) {
                            when {
                                hasFav -> AppIcon(Ic.HEART_FILL, size = 11.dp, tint = if (selected) MaterialTheme.colorScheme.onPrimary else FavColor)
                                hasMenu -> Text("•", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        val cartN = Budget.cart.size
        val tabNames = SVC_NAMES + FOOD_COURTS + (if (cartN > 0) "Bütçe · $cartN" else "Bütçe")
        val indicatorColor = MaterialTheme.colorScheme.primary
        ScrollableTabRow(
            selectedTabIndex = svcPager.currentPage,
            edgePadding = 8.dp,
            indicator = { positions ->
                // Çizgi parmakla birlikte kayar: mevcut sayfa + kaydırma oranı
                if (positions.isNotEmpty()) {
                    val pos = (svcPager.currentPage + svcPager.currentPageOffsetFraction)
                        .coerceIn(0f, (positions.size - 1).toFloat())
                    val i0 = kotlin.math.floor(pos).toInt()
                    val i1 = (i0 + 1).coerceAtMost(positions.size - 1)
                    val f = pos - i0
                    val left = androidx.compose.ui.unit.lerp(positions[i0].left, positions[i1].left, f)
                    val width = androidx.compose.ui.unit.lerp(positions[i0].width, positions[i1].width, f)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .wrapContentSize(Alignment.BottomStart)
                            .offset(x = left)
                            .width(width)
                            .height(3.dp)
                            .background(indicatorColor, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                    )
                }
            }
        ) {
            tabNames.forEachIndexed { i, n ->
                Tab(
                    selected = svcPager.currentPage == i,
                    onClick = { scope.launch { svcPager.animateScrollToPage(i) } },
                    text = { Text(n, maxLines = 1) }
                )
            }
        }
        HorizontalPager(
            state = svcPager,
            userScrollEnabled = swipe,
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.Top
        ) { svc ->
            if (svc == PAGE_BUDGET) {
                BudgetScreen()
                return@HorizontalPager
            }
            if (svc >= SVC_KEYS.size) {
                CityScreen(FOOD_COURTS[svc - SVC_KEYS.size])
                return@HorizontalPager
            }
            val key = sel.toString()
            val day = MenuRepo.days[key]
            val service = day?.services?.get(SVC_KEYS[svc])
            val (open, close) = MenuRepo.hours(key, SVC_KEYS[svc])
            val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
            LaunchedEffect(key, svc, service?.dishes?.size) {
                service?.dishes?.let { list -> Ratings.fetch(list.map { it.name }) }
            }
            // Aşağı çekince yalnızca puanlar yenilenir (menü eskisi gibi kendi düzeninde ya da sağ üstteki düğmeyle)
            var pulling by remember { mutableStateOf(false) }
            PullToRefreshBox(
                isRefreshing = pulling,
                onRefresh = {
                    pulling = true
                    scope.launch {
                        val names = service?.dishes?.map { it.name }.orEmpty()
                        val ok = names.isEmpty() || Ratings.refresh(names)
                        pulling = false
                        if (!ok) Toast.makeText(ctx, "Puanlar yenilenemedi. İnternet bağlantını kontrol et.", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (SVC_KEYS[svc] == "vegan") {
                    item {
                        Row(
                            Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(Ic.LEAF, size = 16.dp, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Vegan menü, normal yemekle aynı saatlerde seçenek olarak verilir.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(Ic.CLOCK, size = 34.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${SVC_NAMES[svc]} · ${hm(open)} – ${hm(close)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Açılış ${hm(open)}, kapanış ${hm(close)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (sel == today) MealStatusPill(open, close, nowMin)
                                }
                                Text(
                                    listOf("sabah" to "Kahvaltı", "ogle" to "Öğle", "aksam" to "Akşam").joinToString("   ") { (k, n) ->
                                        val h = MenuRepo.hours(key, k)
                                        "$n ${hm(h.first)}–${hm(h.second)}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                val upcomingFavs = MenuRepo.days.entries
                    .filter { it.key >= today.toString() }
                    .sortedBy { it.key }
                    .flatMap { (date, dm) ->
                        dm.services.values.flatMap { it.dishes }.filter { Store.isFavorite(it.name) }
                            .map { it.name }.distinct().map { date to it }
                    }
                    .take(3)
                if (upcomingFavs.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AppIcon(Ic.HEART_FILL, size = 16.dp, tint = FavColor)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Yaklaşan favorilerin", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                }
                                upcomingFavs.forEach { (date, name) ->
                                    val ld = LocalDate.parse(date)
                                    Text(
                                        "$name · " + if (ld == today) "bugün" else ld.trShort(),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
                when {
                    day == null -> item {
                        InfoText(
                            if (MenuRepo.refreshing) "Menü indiriliyor…"
                            else "Bu günün menüsü henüz indirilmedi. İnternet varken \"Güncelle\"ye bas."
                        )
                    }
                    service == null || service.dishes.isEmpty() -> item { InfoText("Bu öğün için menü yok.") }
                    else -> {
                        item {
                            val mealName = if (SVC_KEYS[svc] == "vegan") "Vegan öğle yemeği" else "${SVC_NAMES[svc]} yemeği"
                            MealEatBar(mealName, service.dishes.firstOrNull { it.isMain }?.name ?: service.dishes.first().name)
                        }
                        item {
                            val kcal = service.dishes.sumOf { it.kcal }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (kcal > 0) {
                                    AppIcon(Ic.FLAME, size = 17.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Toplam $kcal kcal",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { showAllergens = true }) { Text("Alerjen listesi") }
                            }
                        }
                        items(service.dishes.size) { i -> DishCard(service.dishes[i], key, first = i == 0) }
                    }
                }
                item {
                    Text(
                        "Sağ üstteki küçük puan yemekhane sitesinin puanıdır: (sayı) o günün oy sayısı, ~ aynı yemeğin geçmiş ortalaması. " +
                            "Alttaki büyük yıldızlardan soldaki senin puanın, sağdaki Mat Kampüs ortalamasıdır: yemeğe dokunarak puan ver, yorum yaz ve başkalarının yorumlarını oku; aşağı çekerek puanları yenile. " +
                            "Bugünün ve son 7 günün yemeklerini puanlayabilirsin.\n" +
                            "Kalbe dokunarak yemeği favorilere ekleyebilirsin; favorin menüye girdiğinde bildirim gelir.\n" +
                            "Kalorilere ekmek dahil değildir. Kaynak: beslenme.hacettepe.edu.tr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            }
        }
    }
}

/** Yemekhane öğününü bütçeye ekleme: "Yedim" (fiyat ödeme şekline göre) */
@Composable
private fun MealEatBar(mealName: String, mainDish: String) {
    val ctx = LocalContext.current
    val price = Budget.mealPrice()
    val payName = Budget.PAY_NAMES[Budget.config.payType]
    val label = "$mealName · $mainDish"
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.tourTarget("mealEat")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(Ic.WALLET, size = 18.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Bu öğünü yedin mi?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "$payName · $price ₺",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Button(
                onClick = {
                    Budget.eatOne(ctx, label, "Yemekhane", price)
                    Toast.makeText(ctx, "Bütçene eklendi: $price ₺", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                AppIcon(Ic.CHECK, size = 18.dp, tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(6.dp))
                Text("Yedim")
            }
        }
    }
}

/** Alerjen kodlarının ne anlama geldiği */
@Composable
private fun AllergenDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alerjen listesi") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(ALLERGENS) { a ->
                    Row {
                        Text(
                            a.code,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(28.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(a.short, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(a.full, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    Text(
                        "Kaynak: beslenme.hacettepe.edu.tr. Alerjin varsa yemekhane görevlisine de sor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}

@Composable
private fun InfoText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
    )
}

@Composable
private fun DishCard(d: Dish, date: String, first: Boolean = false) {
    // null: kapalı; 0: açık; 1-5: o yıldız seçili açılır
    var sheet by remember { mutableStateOf<Int?>(null) }
    sheet?.let { pre -> DishReviewSheet(d, date, pre) { sheet = null } }
    Card(
        onClick = { sheet = 0 },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
      Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(dishIcon(d.category), size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (d.category != "KAHVALTI") {
                    Text(
                        d.category.lowercase(Locale("tr")).replaceFirstChar { it.titlecase(Locale("tr")) },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    d.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    fontWeight = if (d.isMain) FontWeight.Bold else FontWeight.SemiBold
                )
                val extra = buildList {
                    if (d.kcal > 0) add("${d.kcal} kcal")
                    if (d.allergens.isNotEmpty()) add("Alerjen: " + d.allergens.joinToString(", ") { allergenLabel(it) })
                }
                if (extra.isNotEmpty()) {
                    Text(
                        extra.joinToString("\n"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            RatingText(d, date, small = true)
            val fav = Store.isFavorite(d.name)
            IconButton(onClick = { Store.toggleFavorite(d.name) }) {
                AppIcon(
                    if (fav) Ic.HEART_FILL else Ic.HEART,
                    size = 20.dp,
                    tint = if (fav) FavColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        RatingRow(d.name, date, if (first) Modifier.tourTarget("dishRate") else Modifier) { sheet = it }
      }
    }
}


