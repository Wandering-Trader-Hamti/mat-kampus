package com.example.myapplication

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Kaydedilmiş bir yemek harcaması. ts: epoch milis */
data class Expense(val id: Long, val ts: Long, val name: String, val place: String, val price: Int)

/** Sepetteki yemek (henüz yenmedi) */
data class CartItem(val id: Long, val name: String, val place: String, val price: Int)

/**
 * limit: dönem başına harcama sınırı (0 = belirlenmedi)
 * period: 0 günlük, 1 haftalık (pazartesi başlar), 2 aylık (ayın 1'i)
 * payType: yemekhanede ödeme şekli, mealPrices'taki sırayla
 */
data class BudgetConfig(
    val limit: Int = 0,
    val period: Int = 2,
    val payType: Int = 0,
    val mealPrices: List<Int> = Budget.DEFAULT_PRICES,
    /** Bar görünümü: false = kullanıma göre yeşil/sarı/kırmızı tek parça, true = her yemek ayrı renk */
    val colorful: Boolean = false
)

/** Yemek bütçesi: yemekhane / City harcamaları, sepet ve dönemlik limit. Veriler yalnızca telefonda. */
object Budget {
    val PAY_NAMES = listOf("Yapı Kredi", "Joker kart", "Yemek burslu")
    val DEFAULT_PRICES = listOf(56, 70, 0)
    val PERIODS = listOf("Günlük", "Haftalık", "Aylık")
    val PERIOD_NOW = listOf("Bugün", "Bu hafta", "Bu ay")

    private var prefs: SharedPreferences? = null

    var config: BudgetConfig by mutableStateOf(BudgetConfig())
        private set
    var expenses: List<Expense> by mutableStateOf(emptyList())
        private set
    var cart: List<CartItem> by mutableStateOf(emptyList())
        private set
    /** En son "yedim" denilen yemekler: "Son menü" ile sepete geri eklenir */
    var lastBatch: List<CartItem> by mutableStateOf(emptyList())
        private set

    private var seq = 0L
    private fun newId(): Long = System.currentTimeMillis() * 100 + (seq++ % 100)

    fun init(ctx: Context) {
        if (prefs != null) return
        load(ctx)
    }

    /** Yedekten geri yüklemeden sonra yeniden okur. */
    fun load(ctx: Context) {
        val p = ctx.applicationContext.getSharedPreferences("kampus", Context.MODE_PRIVATE)
        prefs = p
        config = runCatching {
            val o = JSONObject(p.getString("budget", "{}") ?: "{}")
            val mp = o.optJSONArray("prices")
            BudgetConfig(
                limit = o.optInt("limit", 0),
                period = o.optInt("period", 2).coerceIn(0, 2),
                payType = o.optInt("pay", 0).coerceIn(0, PAY_NAMES.size - 1),
                mealPrices = if (mp != null && mp.length() == DEFAULT_PRICES.size)
                    (0 until mp.length()).map { mp.getInt(it) } else DEFAULT_PRICES,
                colorful = o.optBoolean("colorful", false)
            )
        }.getOrDefault(BudgetConfig())
        expenses = runCatching {
            val a = JSONArray(p.getString("expenses", "[]"))
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                Expense(o.getLong("id"), o.getLong("ts"), o.getString("n"), o.optString("p"), o.getInt("c"))
            }
        }.getOrDefault(emptyList())
        cart = readCart(p, "cart")
        lastBatch = readCart(p, "lastBatch")
    }

    private fun readCart(p: SharedPreferences, key: String): List<CartItem> = runCatching {
        val a = JSONArray(p.getString(key, "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            CartItem(o.getLong("id"), o.getString("n"), o.optString("p"), o.getInt("c"))
        }
    }.getOrDefault(emptyList())

    private fun cartJson(list: List<CartItem>) = JSONArray(list.map {
        JSONObject().put("id", it.id).put("n", it.name).put("p", it.place).put("c", it.price)
    }).toString()

    private fun save() {
        // Bir yıldan eski harcamalar silinir, dosya şişmesin
        val cut = System.currentTimeMillis() - 400L * 24 * 3600 * 1000
        if (expenses.any { it.ts < cut }) expenses = expenses.filter { it.ts >= cut }
        prefs?.edit()
            ?.putString("budget", JSONObject()
                .put("limit", config.limit).put("period", config.period).put("pay", config.payType)
                .put("prices", JSONArray(config.mealPrices)).put("colorful", config.colorful).toString())
            ?.putString("expenses", JSONArray(expenses.map {
                JSONObject().put("id", it.id).put("ts", it.ts).put("n", it.name).put("p", it.place).put("c", it.price)
            }).toString())
            ?.putString("cart", cartJson(cart))
            ?.putString("lastBatch", cartJson(lastBatch))
            ?.apply()
    }

    fun setConfig(ctx: Context, c: BudgetConfig) {
        init(ctx); config = c; save()
    }

    /** Seçili ödeme şekline göre yemekhane öğün fiyatı */
    fun mealPrice(): Int = config.mealPrices.getOrElse(config.payType) { 0 }

    /** Şu anki dönemin başlangıcı (epoch milis) */
    fun periodStart(period: Int = config.period): Long {
        val today = LocalDate.now()
        val d = when (period) {
            0 -> today
            1 -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            else -> today.withDayOfMonth(1)
        }
        return d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun currentExpenses(): List<Expense> {
        val start = periodStart()
        return expenses.filter { it.ts >= start }
    }

    fun spent(): Int = currentExpenses().sumOf { it.price }

    /** Yemekleri bütçeden düş ve "son menü" olarak hatırla */
    fun eat(ctx: Context, items: List<CartItem>) {
        if (items.isEmpty()) return
        init(ctx)
        val now = System.currentTimeMillis()
        expenses = expenses + items.map { Expense(newId(), now, it.name, it.place, it.price) }
        lastBatch = items
        save()
    }

    fun eatOne(ctx: Context, name: String, place: String, price: Int) =
        eat(ctx, listOf(CartItem(newId(), name, place, price)))

    fun addToCart(ctx: Context, name: String, place: String, price: Int) {
        init(ctx)
        cart = cart + CartItem(newId(), name, place, price)
        save()
    }

    fun removeFromCart(ctx: Context, id: Long) {
        init(ctx); cart = cart.filter { it.id != id }; save()
    }

    fun clearCart(ctx: Context) {
        init(ctx); cart = emptyList(); save()
    }

    /** Sepettekilerin hepsini yedim: bütçeden düş, sepeti boşalt */
    fun eatCart(ctx: Context) {
        val items = cart
        if (items.isEmpty()) return
        cart = emptyList()
        eat(ctx, items)
    }

    /** En son yenenleri sepete geri ekle */
    fun restoreLast(ctx: Context) {
        init(ctx)
        cart = cart + lastBatch.map { it.copy(id = newId()) }
        save()
    }

    fun deleteExpense(ctx: Context, id: Long) {
        init(ctx); expenses = expenses.filter { it.id != id }; save()
    }
}
