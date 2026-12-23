package com.example.myapplication

import android.content.Context
import android.text.Html
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class Dish(
    val name: String,
    val category: String,
    val kcal: Int,
    val rating: Double,
    val votes: Int,
    val allergens: List<String>
) {
    val isMain: Boolean
        get() {
            val c = category.uppercase()
            return c.contains("ANA") || c == "VEGAN"
        }
}

/**
 * Yemekhane sitesindeki "Alerjen Maddeleri Listesi" (beslenme.hacettepe.edu.tr).
 * short: yemek kartında görünen kısa ad, full: listedeki açıklama
 */
data class Allergen(val code: String, val short: String, val full: String)

val ALLERGENS = listOf(
    Allergen("A", "Gluten", "Gluten içeren tahıllar: buğday, çavdar, arpa, yulaf veya bunların hibrit türleri ve ürünleri"),
    Allergen("B", "Kabuklu deniz ürünü", "Kabuklular (karides, yengeç, ıstakoz gibi) ve ürünleri"),
    Allergen("C", "Yumurta", "Yumurta ve yumurta ürünleri"),
    Allergen("D", "Süt", "Süt ve süt ürünleri (laktoz dahil)"),
    Allergen("E", "Balık", "Balık ve balık ürünleri"),
    Allergen("F", "Hardal", "Hardal ve hardal ürünleri"),
    Allergen("G", "Yer fıstığı", "Yer fıstığı ve yer fıstığı ürünleri"),
    Allergen("H", "Soya", "Soya fasulyesi ve soya fasulyesi ürünleri"),
    Allergen("İ", "Kereviz", "Kereviz ve kereviz ürünleri"),
    Allergen("J", "Acı bakla", "Acı bakla ve acı bakla ürünleri"),
    Allergen("K", "Sert kabuklu yemiş", "Badem, fındık, ceviz, kaju, pikan cevizi, Brezilya fındığı, Antep fıstığı, macadamia ve ürünleri"),
    Allergen("L", "Sülfit", "Kükürt dioksit ve sülfitler (10 mg/kg veya 10 mg/L'den fazla olanlar)"),
    Allergen("M", "Yumuşakça", "Yumuşakçalar (midye, kalamar, ahtapot gibi) ve ürünleri"),
    Allergen("N", "Susam", "Susam tohumu ve susam tohumu ürünleri")
)

/** "A" -> "Gluten (A)"; listede olmayan kod olduğu gibi yazılır */
fun allergenLabel(code: String): String {
    val c = code.trim().let { if (it == "I" || it == "i") "İ" else it }
    return ALLERGENS.firstOrNull { it.code == c }?.let { "${it.short} (${it.code})" } ?: code
}

data class Service(val time: String, val dishes: List<Dish>)

data class DayMenu(val date: String, val fetchedAt: Long, val services: Map<String, Service>) {
    val isEmpty: Boolean get() = services.values.all { it.dishes.isEmpty() }
}

/** Beytepe yemekhanesi menüsü: beslenme.hacettepe.edu.tr'den çekilir, telefonda saklanır. */
object MenuRepo {
    private const val BASE = "https://beslenme.hacettepe.edu.tr/"
    private const val LOCATION = 1 // Beytepe
    val SERVICES = listOf("ogle", "aksam", "vegan", "sabah")

    private var file: File? = null

    var days: Map<String, DayMenu> by mutableStateOf(emptyMap())
        private set
    var refreshing: Boolean by mutableStateOf(false)
        private set
    var progress: String by mutableStateOf("")
        private set
    var lastRefresh: Long by mutableStateOf(0L)
        private set
    var lastError: String? by mutableStateOf(null)
        private set

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "menu.json")
        file = f
        if (f.exists()) {
            try {
                val o = JSONObject(f.readText())
                lastRefresh = o.optLong("lastRefresh", 0L)
                val d = o.optJSONObject("days") ?: JSONObject()
                val map = mutableMapOf<String, DayMenu>()
                d.keys().forEach { k -> map[k] = dayFromJson(d.getJSONObject(k)) }
                days = map
            } catch (e: Exception) {
                days = emptyMap()
            }
        }
    }

    /**
     * full = true: 3 hafta geri (puan geçmişi için) ve 5 hafta ileri.
     * full = false: sadece bugün ve yarın (bildirim kontrolü için hızlı).
     * Engelleyen (blocking) fonksiyon, arka plan iş parçacığında çağrılmalı.
     */
    fun refresh(ctx: Context, full: Boolean): Boolean {
        init(ctx)
        synchronized(this) {
            if (refreshing) return false
            refreshing = true
        }
        lastError = null
        try {
            val today = LocalDate.now()
            val now = System.currentTimeMillis()
            val current = days
            val targets = mutableListOf<LocalDate>()
            if (full) {
                for (i in -21..35) {
                    val d = today.plusDays(i.toLong())
                    val dm = current[d.toString()]
                    val need = when {
                        dm == null -> true
                        i in -7..0 -> true // puanlar hâlâ değişiyor
                        i > 0 -> dm.isEmpty || now - dm.fetchedAt > 12 * 3600_000L
                        else -> false
                    }
                    if (need) targets += d
                }
            } else {
                targets += today
                targets += today.plusDays(1)
            }

            val result = current.toMutableMap()
            var ok = 0
            var fail = 0
            for ((idx, d) in targets.withIndex()) {
                progress = "${idx + 1}/${targets.size}"
                try {
                    result[d.toString()] = fetchDay(d.toString())
                    ok++
                } catch (e: Exception) {
                    fail++
                    if (ok == 0 && fail >= 2) break // büyük ihtimalle internet yok
                }
            }
            if (ok == 0 && targets.isNotEmpty()) {
                lastError = "İnternete bağlanılamadı. Kayıtlı menü gösteriliyor."
                return false
            }
            val cutoff = today.minusDays(60).toString()
            days = result.filterKeys { it >= cutoff }
            lastRefresh = System.currentTimeMillis()
            save()
            return true
        } finally {
            refreshing = false
            progress = ""
        }
    }

    /** Bu yemeğin, verilen tarihten önceki günlerde aldığı oyların ağırlıklı ortalaması. */
    fun history(name: String, beforeDate: String): Pair<Double, Int>? {
        var sum = 0.0
        var votes = 0
        val seen = HashSet<String>()
        for ((k, dm) in days) {
            if (k >= beforeDate) continue
            for (s in dm.services.values) for (d in s.dishes) {
                if (d.votes > 0 && d.name.equals(name, ignoreCase = true) && seen.add(k + "|" + d.name)) {
                    sum += d.rating * d.votes
                    votes += d.votes
                }
            }
        }
        return if (votes > 0) (sum / votes) to votes else null
    }

    /** Ekranda gösterilecek puan: günün kendi puanı, yoksa geçmiş ortalama. */
    fun displayRating(d: Dish, date: String): Triple<Double, Int, Boolean>? {
        if (d.votes > 0) return Triple(d.rating, d.votes, false)
        val h = history(d.name, date) ?: return null
        return Triple(h.first, h.second, true)
    }

    private val DEFAULT_HOURS = mapOf(
        "sabah" to (8 * 60 to 9 * 60 + 15),
        "ogle" to (11 * 60 + 30 to 14 * 60),
        "aksam" to (17 * 60 to 19 * 60),
        "vegan" to (11 * 60 + 30 to 14 * 60)
    )

    /** Öğünün açılış-kapanış saati (dakika). Sitede yoksa bilinen varsayılan. */
    fun hours(date: String, keyIn: String): Pair<Int, Int> {
        val key = if (keyIn == "vegan") "ogle" else keyIn // vegan normal öğün saatinde verilir
        val t = days[date]?.services?.get(key)?.time
        return parseRange(t) ?: days.values.asSequence()
            .mapNotNull { parseRange(it.services[key]?.time) }.firstOrNull()
            ?: DEFAULT_HOURS[key] ?: (12 * 60 to 14 * 60)
    }

    fun parseRange(t: String?): Pair<Int, Int>? {
        if (t.isNullOrBlank()) return null
        val m = Regex("""(\d{1,2})[:.](\d{2})\s*-\s*(\d{1,2})[:.](\d{2})""").find(t) ?: return null
        val g = m.groupValues
        return (g[1].toInt() * 60 + g[2].toInt()) to (g[3].toInt() * 60 + g[4].toInt())
    }

    // ---------------- ağ ve ayrıştırma ----------------

    private fun fetchDay(date: String): DayMenu {
        val con = URL("$BASE?date=$date&location_id=$LOCATION").openConnection() as HttpURLConnection
        con.connectTimeout = 10_000
        con.readTimeout = 15_000
        con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) MatKampus/2.3")
        try {
            if (con.responseCode != 200) throw RuntimeException("HTTP ${con.responseCode}")
            val html = con.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parse(date, html)
        } finally {
            con.disconnect()
        }
    }

    private val TIME_RE = Regex("""<strong class="text-dark">([^<]+)</strong>""")
    private val CARD_RE = Regex("""<div class="menu-card"([^>]*)>""")
    private val LI_RE = Regex("""<li>\s*<i class="fa-solid fa-circle-dot"></i>\s*([^<]+?)\s*</li>""")

    private fun attr(attrs: String, name: String): String =
        Regex("""\s$name="([^"]*)"""").find(attrs)?.groupValues?.get(1) ?: ""

    private fun unescape(s: String): String =
        Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().trim()

    fun parse(date: String, html: String): DayMenu {
        val map = mutableMapOf<String, Service>()
        for (key in SERVICES) {
            val start = html.indexOf("<section id=\"$key\"")
            if (start < 0) continue
            var end = html.indexOf("<section id=", start + 10)
            if (end < 0) end = html.length
            val sec = html.substring(start, end)
            val weekly = sec.indexOf("weekly-view")
            val daily = if (weekly > 0) sec.substring(0, weekly) else sec
            val time = TIME_RE.find(daily)?.groupValues?.get(1)?.trim()?.replace(" ", "") ?: ""
            val dishes = mutableListOf<Dish>()
            if (key == "sabah") {
                LI_RE.findAll(daily).forEach {
                    dishes += Dish(unescape(it.groupValues[1]), "KAHVALTI", 0, 0.0, 0, emptyList())
                }
            } else {
                CARD_RE.findAll(daily).forEach { m ->
                    val a = m.groupValues[1]
                    val id = attr(a, "data-id")
                    val title = unescape(attr(a, "data-title"))
                    if (title.isEmpty()) return@forEach
                    val cat = unescape(attr(a, "data-category"))
                    val kcal = attr(a, "data-cal").toIntOrNull() ?: 0
                    val allergens = try {
                        val arr = JSONArray(unescape(attr(a, "data-alerjenler")).ifEmpty { "[]" })
                        (0 until arr.length()).map { arr.getJSONObject(it).optString("kodu") }
                    } catch (e: Exception) {
                        emptyList()
                    }
                    var rating = 0.0
                    var votes = 0
                    if (id.isNotEmpty()) {
                        val r = Regex(
                            """id="rating-value-$id"[^>]*>([0-9.]+)</span>\s*<span class="vote-count-text">\((\d+)\)"""
                        ).find(daily)
                        if (r != null) {
                            rating = r.groupValues[1].toDoubleOrNull() ?: 0.0
                            votes = r.groupValues[2].toIntOrNull() ?: 0
                        }
                    }
                    dishes += Dish(title, cat, kcal, rating, votes, allergens)
                }
            }
            map[key] = Service(time, dishes)
        }
        return DayMenu(date, System.currentTimeMillis(), map)
    }

    // ---------------- kayıt ----------------

    private fun save() {
        val f = file ?: return
        val d = JSONObject()
        days.forEach { (k, v) -> d.put(k, dayToJson(v)) }
        val o = JSONObject().put("lastRefresh", lastRefresh).put("days", d)
        try {
            val tmp = File(f.parentFile, "menu.json.tmp")
            tmp.writeText(o.toString())
            tmp.renameTo(f)
        } catch (_: Exception) {
        }
    }

    private fun dayToJson(dm: DayMenu): JSONObject {
        val s = JSONObject()
        dm.services.forEach { (k, v) ->
            s.put(k, JSONObject().put("time", v.time).put("dishes", JSONArray(v.dishes.map { d ->
                JSONObject().put("n", d.name).put("c", d.category).put("k", d.kcal)
                    .put("r", d.rating).put("v", d.votes).put("a", JSONArray(d.allergens))
            })))
        }
        return JSONObject().put("date", dm.date).put("fetchedAt", dm.fetchedAt).put("services", s)
    }

    private fun dayFromJson(o: JSONObject): DayMenu {
        val s = o.optJSONObject("services") ?: JSONObject()
        val map = mutableMapOf<String, Service>()
        s.keys().forEach { k ->
            val so = s.getJSONObject(k)
            val arr = so.optJSONArray("dishes") ?: JSONArray()
            val dishes = (0 until arr.length()).map { i ->
                val d = arr.getJSONObject(i)
                val al = d.optJSONArray("a") ?: JSONArray()
                Dish(
                    d.optString("n"), d.optString("c"), d.optInt("k"),
                    d.optDouble("r", 0.0), d.optInt("v"),
                    (0 until al.length()).map { al.getString(it) }
                )
            }
            map[k] = Service(so.optString("time"), dishes)
        }
        return DayMenu(o.optString("date"), o.optLong("fetchedAt"), map)
    }
}
