package com.example.myapplication

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Yemekhane yemeklerinin Mat Kampüs puanları ve yorumları (kendi sunucumuz, telefon sunucusu).
 * Cihaz rastgele bir kimlikle tanınır; isim, hesap ya da konum gönderilmez.
 * Gönderilemeyen puanlar telefonda sırada bekler, bağlantı gelince gönderilir.
 */
object Ratings {
    /** Sunucunun adresi: ileride değişirse yalnızca burası değişir. */
    const val BASE = "https://puan.gezgintuccar.com/mk/v1"

    /** Kaç gün öncesine kadar puan verilebilir (sunucuyla aynı) */
    const val DAYS_BACK = 7L
    const val MAX_COMMENT = 300

    /** City yemeklerinde gün yok: her cihaz bir yemeğe tek kayıt bırakır, istediği zaman değiştirir */
    const val CITY_DATE = "city"

    /** City yemeğinin sunucudaki adı (yemekhane yemekleriyle karışmasın diye önekli) */
    fun cityKey(rest: String, name: String) = "city:$rest:$name"

    data class Agg(val avg: Double, val n: Int, val c: Int = 0)

    /**
     * Benim o günkü kaydım: yedim mi, kaç yıldız (yemediysem 0), yorum.
     * dish: sunucudaki ad, title/sub: "Değerlendirmelerim" listesinde görünen ad ve yer, ts: yazdığım zaman
     */
    data class MyReview(
        val ate: Boolean, val stars: Int, val comment: String,
        val dish: String = "", val title: String = "", val sub: String = "", val ts: Long = 0L
    )

    data class ReviewItem(
        val id: Long, val date: String, val ate: Boolean, val stars: Int,
        val comment: String, val ts: Long, val mine: Boolean
    )

    data class ReviewPage(
        val agg: Agg, val dist: List<Int>, val best: List<ReviewItem>, val worst: List<ReviewItem>,
        val items: List<ReviewItem>, val total: Int
    )

    private var prefs: SharedPreferences? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val trLocale = Locale("tr")

    var deviceId: String = ""
        private set

    /** Benim kayıtlarım: "tarih|yemek anahtarı" -> kayıt */
    var mine: Map<String, MyReview> by mutableStateOf(emptyMap())
        private set

    /** Sunucudan gelen ortalamalar: yemek anahtarı -> ortalama, oy ve yorum sayısı */
    var agg: Map<String, Agg> by mutableStateOf(emptyMap())
        private set

    /** Son bağlantı denemesi başarısız mı */
    var offline: Boolean by mutableStateOf(false)
        private set

    /** Bekleyen gönderimler: "tarih|yemek adı" -> gönderilecek kayıt (null = sil) */
    private val queue = LinkedHashMap<String, MyReview?>()
    private val lastQuery = ConcurrentHashMap<String, Long>()

    fun init(ctx: Context) {
        if (prefs != null) return
        load(ctx)
    }

    /** Yedekten geri yüklemede de çağrılır */
    fun load(ctx: Context) {
        val p = ctx.applicationContext.getSharedPreferences("kampus", Context.MODE_PRIVATE)
        prefs = p
        deviceId = p.getString("ratingDevice", null) ?: UUID.randomUUID().toString().also {
            p.edit().putString("ratingDevice", it).apply()
        }
        val cutoff = LocalDate.now().minusDays(400).toString() // "city" tarihli kayıtlar hep kalır
        mine = try {
            val o = JSONObject(p.getString("myRatings", "{}") ?: "{}")
            o.keys().asSequence().filter { it.substringBefore('|') >= cutoff }.associateWith { k ->
                when (val v = o.get(k)) {
                    is JSONObject -> reviewFromJson(v)
                    is Number -> MyReview(true, v.toInt(), "") // 3.3.0'dan kalan yalnızca yıldız kaydı
                    else -> MyReview(true, 0, "")
                }
            }
        } catch (_: Exception) { emptyMap() }
        agg = try {
            val o = JSONObject(p.getString("ratingAgg", "{}") ?: "{}")
            o.keys().asSequence().associateWith {
                val a = o.getJSONObject(it); Agg(a.getDouble("a"), a.getInt("n"), a.optInt("c"))
            }
        } catch (_: Exception) { emptyMap() }
        synchronized(queue) {
            queue.clear()
            try {
                val o = JSONObject(p.getString("ratingQueue", "{}") ?: "{}")
                o.keys().forEach { k ->
                    queue[k] = when (val v = o.get(k)) {
                        is JSONObject -> reviewFromJson(v)
                        is Number -> if (v.toInt() > 0) MyReview(true, v.toInt(), "") else null
                        else -> null
                    }
                }
            } catch (_: Exception) { }
        }
        synchronized(feedbackQueue) {
            feedbackQueue.clear()
            try {
                val a = JSONArray(p.getString("feedbackQueue", "[]") ?: "[]")
                for (i in 0 until a.length()) feedbackQueue.add(a.getJSONObject(i))
            } catch (_: Exception) { }
        }
        // 3.3.2'de sunucu City puanlarını henüz tanımıyordu; o puanları bir kez yeniden gönder
        if (!p.getBoolean("cityResent", false)) {
            synchronized(queue) {
                mine.forEach { (k, r) ->
                    // Eski kayıtlarda ad yok; anahtar da sunucuda aynı yemeğe denk gelir
                    val name = r.dish.ifEmpty { k.substringAfter('|') }
                    if (k.startsWith("$CITY_DATE|") && queue.keys.none { it.startsWith("$CITY_DATE|") && key(it.substringAfter('|')) == key(name) }) {
                        queue["$CITY_DATE|$name"] = r
                    }
                }
            }
            p.edit().putBoolean("cityResent", true).apply()
            save()
        }
        if (queue.isNotEmpty() || feedbackQueue.isNotEmpty()) flush()
    }

    /** Büyük/küçük harf ve boşluk farkını yok sayan anahtar (sunucuyla aynı kural) */
    fun key(name: String): String =
        name.trim().split(Regex("\\s+")).joinToString(" ")
            .replace("I", "ı").replace("İ", "i").lowercase(trLocale).take(120)

    fun myReview(date: String, dish: String): MyReview? = mine["$date|${key(dish)}"]

    fun aggFor(dish: String): Agg? = agg[key(dish)]

    /** Bu günün yemeği puanlanabilir mi? (bugün ya da son 7 gün) */
    fun canRate(date: String): Boolean {
        if (date == CITY_DATE) return true
        val d = try { LocalDate.parse(date) } catch (_: Exception) { return false }
        val today = LocalDate.now()
        return !d.isAfter(today) && !d.isBefore(today.minusDays(DAYS_BACK))
    }

    /** Kaydet ya da güncelle. Yemediysen yıldız sayılmaz, yalnızca görüşün kalır. */
    fun submit(date: String, dish: String, ate: Boolean, stars: Int, comment: String, title: String = dish, sub: String = "") {
        if (!canRate(date)) return
        val c = comment.trim().take(MAX_COMMENT)
        val s = if (ate) stars.coerceIn(0, 5) else 0
        if (s == 0 && c.isEmpty()) { remove(date, dish); return }
        val r = MyReview(ate, s, c, dish, title, sub, System.currentTimeMillis())
        applyLocal(date, dish, r)
        synchronized(queue) { queue["$date|$dish"] = r }
        save(); flush()
    }

    /** Kaydımı sil */
    fun remove(date: String, dish: String) {
        if (!canRate(date)) return
        applyLocal(date, dish, null)
        synchronized(queue) { queue["$date|$dish"] = null }
        save(); flush()
    }

    /** Ortalamayı sunucu cevabını beklemeden ekranda güncelle */
    private fun applyLocal(date: String, dish: String, r: MyReview?) {
        val k = "$date|${key(dish)}"
        val old = mine[k]
        val oldStars = old?.takeIf { it.ate }?.stars ?: 0
        val newStars = r?.takeIf { it.ate }?.stars ?: 0
        val a = agg[key(dish)] ?: Agg(0.0, 0, 0)
        val sum = a.avg * a.n - oldStars + newStars
        val n = a.n - (if (oldStars > 0) 1 else 0) + (if (newStars > 0) 1 else 0)
        val c = a.c - (if (old?.comment.isNullOrEmpty()) 0 else 1) + (if (r?.comment.isNullOrEmpty()) 0 else 1)
        agg = agg + (key(dish) to Agg(if (n > 0) sum / n else 0.0, n.coerceAtLeast(0), c.coerceAtLeast(0)))
        mine = if (r == null) mine - k else mine + (k to r)
    }

    /** Bekleyen kayıtları gönderir */
    fun flush() {
        scope.launch {
            if (synchronized(feedbackQueue) { feedbackQueue.isNotEmpty() }) flushFeedback()
            val items = synchronized(queue) { queue.entries.map { it.key to it.value } }
            for ((k, r) in items) {
                val date = k.substringBefore('|')
                val dish = k.substringAfter('|')
                val body = JSONObject().put("device", deviceId).put("date", date).put("dish", dish)
                if (r == null) body.put("delete", true)
                else body.put("ate", r.ate).put("stars", r.stars).put("comment", r.comment)
                val (code, resp) = post("/rate", body) ?: run { offline = true; return@launch }
                offline = false
                if (code in 200..299 || code in 400..499 && code != 429) {
                    // 4xx: tarih geçti ya da geçersiz; tekrar denemenin anlamı yok
                    synchronized(queue) { if (queue.containsKey(k) && queue[k] == r) queue.remove(k) }
                    if (code in 200..299 && resp != null) {
                        agg = agg + (key(dish) to Agg(resp.optDouble("avg", 0.0), resp.optInt("n"), resp.optInt("c")))
                    }
                    save()
                } else return@launch
            }
        }
    }

    /** Ekrandaki yemeklerin ortalamalarını sunucudan ister (aynı liste için 3 dakikada bir) */
    fun fetch(dishes: List<String>, force: Boolean = false) {
        val names = dishes.distinct()
        if (names.isEmpty()) return
        val sig = names.sorted().joinToString("|").hashCode().toString() + ":" + names.size
        val now = System.currentTimeMillis()
        if (!force && now - (lastQuery[sig] ?: 0L) < 3 * 60_000L) return
        lastQuery[sig] = now
        scope.launch { if (!refresh(names)) lastQuery.remove(sig) }
    }

    /** Ortalamaları hemen yeniler (aşağı çekip yenilemede beklenir). Başarılıysa true. */
    suspend fun refresh(dishes: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (synchronized(queue) { queue.isNotEmpty() }) flush()
        var ok = true
        for (names in dishes.distinct().chunked(80)) {
            val (code, resp) = post("/query", JSONObject().put("dishes", JSONArray(names))) ?: run {
                offline = true; return@withContext false
            }
            offline = false
            if (code != 200 || resp == null) { ok = false; continue }
            val r = resp.optJSONObject("ratings") ?: JSONObject()
            val updated = agg.toMutableMap()
            val pendingKeys = synchronized(queue) { queue.keys.map { key(it.substringAfter('|')) }.toSet() }
            for (n in names) {
                val k = key(n)
                if (k in pendingKeys) continue // gönderilmemiş kaydım varsa yereldeki tahmini koru
                val a = r.optJSONObject(n)
                if (a != null) updated[k] = Agg(a.optDouble("avg", 0.0), a.optInt("n"), a.optInt("c")) else updated.remove(k)
            }
            agg = updated
        }
        save()
        ok
    }

    /** Bir yemeğin yorumları; offset 0 iken öne çıkanlar (en yüksek ve en düşük puanlı son yorumlar) da gelir */
    suspend fun reviews(dish: String, offset: Int, limit: Int = 15): ReviewPage? = withContext(Dispatchers.IO) {
        val body = JSONObject().put("dish", dish).put("device", deviceId).put("offset", offset).put("limit", limit)
        val (code, o) = post("/reviews", body) ?: run { offline = true; return@withContext null }
        offline = false
        if (code != 200 || o == null) return@withContext null
        fun list(name: String): List<ReviewItem> {
            val arr = o.optJSONArray(name) ?: return emptyList()
            return (0 until arr.length()).map {
                val j = arr.getJSONObject(it)
                ReviewItem(
                    j.optLong("id"), j.optString("date"), j.optBoolean("ate", true), j.optInt("stars"),
                    j.optString("comment"), j.optLong("ts"), j.optBoolean("mine")
                )
            }
        }
        val a = Agg(o.optDouble("avg", 0.0), o.optInt("n"), o.optInt("c"))
        if (offset == 0 && synchronized(queue) { queue.keys.none { key(it.substringAfter('|')) == key(dish) } }) {
            agg = agg + (key(dish) to a)
            save()
        }
        val d = o.optJSONArray("dist")
        ReviewPage(
            a, (0 until 5).map { d?.optInt(it) ?: 0 }, list("best"), list("worst"), list("items"), o.optInt("total")
        )
    }

    /** Uygunsuz yorumu bildir */
    suspend fun report(id: Long): Boolean = withContext(Dispatchers.IO) {
        val (code, _) = post("/report", JSONObject().put("device", deviceId).put("id", id)) ?: return@withContext false
        code in 200..299
    }

    private fun reviewFromJson(o: JSONObject) =
        MyReview(
            o.optBoolean("ate", true), o.optInt("s"), o.optString("c"),
            o.optString("d"), o.optString("t"), o.optString("u"), o.optLong("ts")
        )

    private fun reviewToJson(r: MyReview) =
        JSONObject().put("ate", r.ate).put("s", r.stars).put("c", r.comment)
            .put("d", r.dish).put("t", r.title).put("u", r.sub).put("ts", r.ts)

    /** "Değerlendirmelerim": bütün kayıtlarım, en yeniden eskiye. first: "tarih|anahtar" */
    fun myAll(): List<Pair<String, MyReview>> =
        mine.entries.map { it.key to it.value }
            .sortedWith(compareByDescending<Pair<String, MyReview>> { it.second.ts }.thenByDescending { it.first.substringBefore('|') })

    // ---------------- Geri bildirim (sunucuya, mail yerine) ----------------
    private val feedbackQueue = ArrayList<JSONObject>()

    /** Geri bildirimi sunucuya gönderir; internet yoksa sıraya koyar. true: hemen gönderildi */
    suspend fun sendFeedback(subject: String, body: String, info: String): Boolean = withContext(Dispatchers.IO) {
        val o = JSONObject().put("device", deviceId).put("subject", subject.take(200)).put("body", body.take(3000))
            .put("info", info.take(300))
        synchronized(feedbackQueue) { feedbackQueue.add(o) }
        save()
        flushFeedback()
    }

    @Synchronized
    private fun flushFeedback(): Boolean {
        while (true) {
            val o = synchronized(feedbackQueue) { feedbackQueue.firstOrNull() } ?: return true
            val (code, _) = post("/feedback", o) ?: run { offline = true; return false }
            offline = false
            if (code == 429 || code >= 500) return false
            synchronized(feedbackQueue) { feedbackQueue.remove(o) }
            save()
        }
    }

    private fun post(path: String, body: JSONObject): Pair<Int, JSONObject?>? = try {
        val con = URL(BASE + path).openConnection() as HttpURLConnection
        con.connectTimeout = 8_000
        con.readTimeout = 10_000
        con.requestMethod = "POST"
        con.doOutput = true
        con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        con.setRequestProperty("User-Agent", "MatKampus/" + (CHANGELOG.firstOrNull()?.name ?: ""))
        try {
            con.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = con.responseCode
            val text = (if (code < 400) con.inputStream else con.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            code to (try { text?.let { JSONObject(it) } } catch (_: Exception) { null })
        } finally {
            con.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    private fun save() {
        val p = prefs ?: return
        val m = JSONObject(); mine.forEach { (k, v) -> m.put(k, reviewToJson(v)) }
        val a = JSONObject(); agg.forEach { (k, v) -> a.put(k, JSONObject().put("a", v.avg).put("n", v.n).put("c", v.c)) }
        val q = JSONObject()
        synchronized(queue) { queue.forEach { (k, v) -> q.put(k, if (v == null) JSONObject.NULL else reviewToJson(v)) } }
        val f = JSONArray(); synchronized(feedbackQueue) { feedbackQueue.forEach { f.put(it) } }
        p.edit().putString("myRatings", m.toString()).putString("ratingAgg", a.toString())
            .putString("ratingQueue", q.toString()).putString("feedbackQueue", f.toString()).apply()
    }
}
