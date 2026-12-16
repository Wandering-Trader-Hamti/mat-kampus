@file:OptIn(ExperimentalLayoutApi::class)

package com.example.myapplication.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.myapplication.Budget
import com.example.myapplication.Expense
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Harcama çubuğundaki parçaların renkleri (sırayla döner) */
private val SEG_COLORS = listOf(
    Color(0xFF5B8DEF), Color(0xFF2EB67D), Color(0xFFE0A100), Color(0xFFB46EE0),
    Color(0xFF00A6B5), Color(0xFFE0607E), Color(0xFF7C9A2D), Color(0xFF8A7CF0)
)

/** Kullanım oranına göre: yeşil (rahat), sarı (dikkat), kırmızı (bitti / aşıldı) */
private fun statusColor(frac: Float) = when {
    frac < 0.6f -> Color(0xFF2EB67D)
    frac < 0.9f -> Color(0xFFE0A100)
    else -> Color(0xFFE5484D)
}

private val TIME_FMT = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.forLanguageTag("tr"))

private fun tl(v: Int) = "%,d ₺".format(Locale.forLanguageTag("tr"), v)

/** Yemek → Bütçe: dönemlik limit, sepet, harcamalar */
@Composable
fun BudgetScreen() {
    val ctx = LocalContext.current
    remember(ctx) { Budget.init(ctx) }
    val cfg = Budget.config
    val list = Budget.currentExpenses()
    val spent = list.sumOf { it.price }
    var sortByPrice by rememberSaveable { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    // Her harcamanın rengi tarih sırasına göre sabit kalır (sıralama değişse de bar ile liste eşleşir)
    val byDate = list.sortedBy { it.ts }
    val colorOf = byDate.withIndex().associate { (i, e) -> e.id to SEG_COLORS[i % SEG_COLORS.size] }
    val shown = if (sortByPrice) list.sortedWith(compareByDescending<Expense> { it.price }.thenByDescending { it.ts })
    else list.sortedByDescending { it.ts }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Özet ve bar
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.tourTarget("budgetCard")
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.WALLET, size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Yemek bütçesi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${Budget.PERIOD_NOW[cfg.period]} · ${Budget.PAY_NAMES[cfg.payType]} (öğün ${tl(Budget.mealPrice())})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showSettings = true }) { Text("Ayarla") }
                    }
                    if (cfg.limit <= 0) {
                        Text(
                            "${Budget.PERIOD_NOW[cfg.period]} ${tl(spent)} harcadın. Limit belirlersen ne kadarını kullandığını bar üzerinde görürsün.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = { showSettings = true }) { Text("Limit belirle") }
                    } else {
                        val frac = spent.toFloat() / cfg.limit
                        val over = spent > cfg.limit
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(tl(spent), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(
                                " / ${tl(cfg.limit)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SegmentBar(byDate, colorOf, cfg.limit, over, cfg.colorful)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (cfg.colorful) "Her renk bir yemek" else "Renk kullanıma göre: yeşil, sarı, kırmızı",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = cfg.colorful,
                                onClick = { Budget.setConfig(ctx, cfg.copy(colorful = !cfg.colorful)) },
                                label = { Text(if (cfg.colorful) "Renkli" else "Durum") },
                                leadingIcon = { AppIcon(Ic.PALETTE, size = 16.dp) }
                            )
                        }
                        Text(
                            if (over) "Limiti ${tl(spent - cfg.limit)} aştın (%${(frac * 100).roundToInt()})"
                            else "%${(frac * 100).roundToInt()} kullanıldı · ${tl(cfg.limit - spent)} kaldı",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (cfg.colorful) {
                                if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            } else statusColor(frac)
                        )
                        Text(
                            "${Budget.PERIODS[cfg.period]} bütçe · " + when (cfg.period) {
                                0 -> "her gün sıfırlanır"
                                1 -> "her pazartesi sıfırlanır"
                                else -> "her ayın 1'inde sıfırlanır"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        // Sepet
        item { CartCard() }
        // Harcamalar
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    "Harcamalar (${list.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(selected = !sortByPrice, onClick = { sortByPrice = false }, label = { Text("Tarihe göre") })
                Spacer(Modifier.width(6.dp))
                FilterChip(selected = sortByPrice, onClick = { sortByPrice = true }, label = { Text("Fiyata göre") })
            }
        }
        if (shown.isEmpty()) {
            item {
                Text(
                    "${Budget.PERIOD_NOW[cfg.period]} henüz bir şey kaydetmedin. Yemekhane menüsünde ya da City'de \"Yedim\"e dokun.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(shown, key = { it.id }) { e ->
            val c = if (cfg.colorful) colorOf[e.id] ?: SEG_COLORS[0] else MaterialTheme.colorScheme.primary
            ExpenseRow(e, c, cfg.limit, spent) { Budget.deleteExpense(ctx, e.id) }
        }
        item {
            Text(
                "Bütçe verilerin yalnızca bu telefonda saklanır ve Ayarlar → Yedekleme'ye dahildir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    if (showSettings) BudgetSettingsDialog { showSettings = false }
}

/** Harcamaları sırayla renkli parçalar olarak gösteren bar; limit aşılırsa kenarı kırmızı */
@Composable
private fun SegmentBar(byDate: List<Expense>, colorOf: Map<Long, Color>, limit: Int, over: Boolean, colorful: Boolean) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val err = MaterialTheme.colorScheme.error
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clip(RoundedCornerShape(8.dp))
    ) {
        drawRect(track)
        if (!colorful) {
            // Tek parça: doluluk kadar, kullanıma göre renkli
            val spent = byDate.sumOf { it.price }
            val frac = if (limit > 0) spent.toFloat() / limit else 0f
            drawRoundRect(
                statusColor(frac), Offset.Zero, Size(size.width * frac.coerceIn(0f, 1f), size.height),
                CornerRadius(8.dp.toPx())
            )
            return@Canvas
        }
        var x = 0f
        val total = maxOf(limit, byDate.sumOf { it.price }).toFloat().coerceAtLeast(1f)
        byDate.forEach { e ->
            val w = size.width * e.price / total
            if (w > 0f) {
                drawRect(colorOf[e.id] ?: Color.Gray, Offset(x, 0f), Size(w, size.height))
                // parçalar arasında ince boşluk
                drawRect(track, Offset(x + w - 1.dp.toPx(), 0f), Size(1.dp.toPx(), size.height))
            }
            x += w
        }
        if (over) {
            // limit çizgisi
            val lx = size.width * limit / total
            drawRect(err, Offset(lx - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
            drawRoundRect(err, Offset.Zero, size, CornerRadius(8.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun ExpenseRow(e: Expense, color: Color, limit: Int, spent: Int, onDelete: () -> Unit) {
    val share = if (limit > 0) e.price * 100f / limit else if (spent > 0) e.price * 100f / spent else 0f
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text(
                    "${e.place} · " + TIME_FMT.format(Instant.ofEpochMilli(e.ts).atZone(ZoneId.systemDefault())),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // Bu yemeğin limitten (limit yoksa toplamdan) aldığı pay
                val track = MaterialTheme.colorScheme.surfaceContainerHighest
                Canvas(
                    Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                ) {
                    drawRect(track)
                    drawRoundRect(color, Offset.Zero, Size(size.width * (share / 100f).coerceIn(0f, 1f), size.height), CornerRadius(3.dp.toPx()))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(tl(e.price), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "%" + (if (share >= 10f || share == 0f) share.roundToInt().toString() else "%.1f".format(Locale.forLanguageTag("tr"), share)) +
                        if (limit > 0) " limit" else " toplam",
                    style = MaterialTheme.typography.labelSmall,
                    color = color
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                AppIcon(Ic.TRASH, size = 17.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CartCard() {
    val ctx = LocalContext.current
    val cart = Budget.cart
    val last = Budget.lastBatch
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.tourTarget("budgetCart")
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(Ic.CART, size = 20.dp, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (cart.isEmpty()) "Sepet boş" else "Sepet · ${cart.size} ürün · ${tl(cart.sumOf { it.price })}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (cart.isNotEmpty()) TextButton(onClick = { Budget.clearCart(ctx) }) { Text("Boşalt") }
            }
            if (cart.isEmpty()) {
                Text(
                    "City'de \"Sepete ekle\"ye dokunduklarını burada toplarsın.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            cart.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        Text(c.place, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(tl(c.price), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { Budget.removeFromCart(ctx, c.id) }, modifier = Modifier.size(40.dp)) {
                        AppIcon(Ic.TRASH, size = 17.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (cart.isNotEmpty()) {
                Button(onClick = { Budget.eatCart(ctx) }, modifier = Modifier.fillMaxWidth()) {
                    AppIcon(Ic.CHECK, size = 18.dp, tint = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("Hepsini yedim · ${tl(cart.sumOf { it.price })}")
                }
            }
            OutlinedButton(
                onClick = { Budget.restoreLast(ctx) },
                enabled = last.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                AppIcon(Ic.REFRESH, size = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text("Son yediklerini sepete ekle")
            }
            if (last.isNotEmpty()) {
                Text(
                    "Son: " + last.joinToString(" + ") { it.name } + " · ${tl(last.sumOf { it.price })}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

/** Limit, dönem ve yemekhane ödeme şekli */
@Composable
private fun BudgetSettingsDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val c = Budget.config
    var limit by remember { mutableStateOf(if (c.limit > 0) c.limit.toString() else "") }
    var period by remember { mutableIntStateOf(c.period) }
    var pay by remember { mutableIntStateOf(c.payType) }
    val prices = remember { c.mealPrices.map { it.toString() }.toMutableList().let { androidx.compose.runtime.mutableStateListOf(*it.toTypedArray()) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppIcon(Ic.WALLET) },
        title = { Text("Bütçe ayarları") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel("Ne sıklıkla yenilensin?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Budget.PERIODS.forEachIndexed { i, p ->
                        FilterChip(selected = period == i, onClick = { period = i }, label = { Text(p) })
                    }
                }
                OutlinedTextField(
                    value = limit,
                    onValueChange = { v -> limit = v.filter { it.isDigit() }.take(6) },
                    label = { Text("${Budget.PERIODS[period]} limit (₺)") },
                    placeholder = { Text("örn. " + listOf("200", "1000", "3000")[period]) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                FieldLabel("Yemekhanede nasıl ödüyorsun?")
                Budget.PAY_NAMES.forEachIndexed { i, n ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = pay == i, onClick = { pay = i })
                        Text(n, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = prices[i],
                            onValueChange = { v -> prices[i] = v.filter { it.isDigit() }.take(4) },
                            suffix = { Text("₺") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(96.dp)
                        )
                    }
                }
                Text(
                    "Öğün fiyatları değişirse buradan düzeltebilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Budget.setConfig(
                    ctx,
                    c.copy(
                        limit = limit.toIntOrNull() ?: 0,
                        period = period,
                        payType = pay,
                        mealPrices = prices.mapIndexed { i, p -> p.toIntOrNull() ?: Budget.DEFAULT_PRICES[i] }
                    )
                )
                onDismiss()
            }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}
