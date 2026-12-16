package com.example.myapplication

import android.content.Context
import android.content.SharedPreferences
import android.text.Html
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class NewsItem(
    val id: String,
    val category: String, // "genel" | "ders"
    val dateText: String,
    val date: String, // ISO, sıralama için ("" bilinmiyorsa)
    val title: String,
    val url: String,
    val attachments: List<Pair<String, String>>, // (başlık, url)
    val isNew: Boolean
)

/**
 * mat.hacettepe.edu.tr duyuruları (Genel + Ders ve Sınav).
 * Site sayfaları eski bir kopyayı gönderiyor; güncel duyuruları tarayıcıda sitenin kendi veri servisinden
 * (hacettepemath.vercel.app/api/content) yüklüyor. Biz de önce oradan okuyoruz, olmazsa sayfaya bakıyoruz.
 */
object NewsRepo {
    private const val BASE = "https://mat.hacettepe.edu.tr"
    private val PAGES = listOf("genel" to "$BASE/duyurular/", "ders" to "$BASE/duyurular/ders-sinav/")
    private const val API = "https://hacettepemath.vercel.app/api/content?k="
    /** kategori → (API anahtarı) */
    private val API_KEYS = listOf("genel" to "announcements", "ders" to "examNotices")
    private const val MAX_PER_CAT = 150

    private var prefs: SharedPreferences? = null

    var items: List<NewsItem> by mutableStateOf(emptyList())
        private set
    var fetchedAt: Long by mutableStateOf(0L)
        private set
    var refreshing: Boolean by mutableStateOf(false)
        private set
    var lastError: String? by mutableStateOf(null)
        private set
    var readIds: Set<String> by mutableStateOf(emptySet())
        private set

    fun markRead(id: String) {
        if (id in readIds) return
        readIds = readIds + id
        prefs?.edit()?.putStringSet("read", readIds)?.apply()
    }

    fun unreadCount(): Int = items.count { it.isNew && it.id !in readIds }

    /** Yedekten geri yüklemeden sonra verileri yeniden okur. */
    @Synchronized
    fun reload(ctx: Context) {
        prefs = null
        init(ctx)
    }

    @Synchronized
    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("news", Context.MODE_PRIVATE)
        prefs = p
        fetchedAt = p.getLong("fetchedAt", 0L)
        readIds = p.getStringSet("read", emptySet())?.toSet() ?: emptySet()
        items = try {
            val a = JSONArray(p.getString("items", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val at = o.optJSONArray("att") ?: JSONArray()
                NewsItem(
                    o.getString("id"), o.optString("cat"), o.optString("dt"), o.optString("d"),
                    o.optString("t"), o.optString("u"),
                    (0 until at.length()).map { j ->
                        val x = at.getJSONObject(j); x.optString("t") to x.optString("u")
                    },
                    o.optBoolean("n")
                )
            }.filter { it.category != "etkinlik" } // 3.1 denemesindeki seminer kayıtları
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Yeni eklenen duyuruları döndürür (ilk indirmede boş). Engelleyen çağrı. */
    fun refresh(ctx: Context): List<NewsItem> {
        init(ctx)
        synchronized(this) {
            if (refreshing) return emptyList()
            refreshing = true
        }
        lastError = null
        try {
            val all = mutableListOf<NewsItem>()
            for ((i, pair) in API_KEYS.withIndex()) {
                val (cat, key) = pair
                val fromApi = try {
                    parseApi(cat, key, fetch(API + key))
                } catch (_: Exception) {
                    emptyList()
                }
                // Servis yanıt vermezse sitenin sayfasına bak (daha eski olabilir)
                all += fromApi.ifEmpty {
                    try {
                        parse(cat, fetch(PAGES[i].second))
                    } catch (_: Exception) {
                        emptyList()
                    }
                }.take(MAX_PER_CAT)
            }
            if (all.isEmpty()) {
                lastError = "Duyurular alınamadı. İnternet bağlantını kontrol et."
                return emptyList()
            }
            val oldIds = items.map { it.id }.toSet()
            val sorted = all.distinctBy { it.id }.sortedByDescending { it.date }
            // Yeni bir kaynak (ör. etkinlikler) ilk kez geldiğinde hepsini "yeni" sayıp bildirim yağdırma
            val oldCats = items.map { it.category }.toSet()
            val fresh = if (oldIds.isEmpty()) emptyList() else sorted.filter { it.id !in oldIds && it.category in oldCats }
            val freshIds = fresh.map { it.id }.toSet()
            items = sorted.map { if (it.id in freshIds) it.copy(isNew = true) else it }
            fetchedAt = System.currentTimeMillis()
            save()
            return fresh
        } finally {
            refreshing = false
        }
    }

    private fun fetch(url: String): String {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 10_000
        con.readTimeout = 15_000
        con.instanceFollowRedirects = true
        con.useCaches = false
        // Bazı sunucular tanımadığı istemcilere eski/önbellekteki sayfayı verebiliyor; tarayıcı gibi görün
        con.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
        )
        con.setRequestProperty("Cache-Control", "no-cache")
        con.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9")
        try {
            return con.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            con.disconnect()
        }
    }

    private val LI_SPLIT = Regex("""<li class="py-[^"]*">""")
    private val DATE_RE = Regex("""<p class="text-xs text-slate-500">(.*?)</p>""", RegexOption.DOT_MATCHES_ALL)
    private val BADGE_RE = Regex("""<span class="badge-blink[^"]*">[^<]*</span>""")
    private val TITLE_RE = Regex("""<(a|span)([^>]*?)class="mt-1 block[^"]*">(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL)
    private val HREF_RE = Regex("""href="([^"]+)"""")
    private val ATT_RE = Regex("""<a href="([^"]+)"[^>]*class="text-sm[^"]*">(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)

    private fun clean(s: String): String =
        Html.fromHtml(s.replace(Regex("<!--.*?-->"), ""), Html.FROM_HTML_MODE_LEGACY).toString()
            .replace(Regex("\\s+"), " ").trim()

    private fun abs(u: String): String {
        val x = if (u.startsWith("/")) BASE + u else u
        return x.replace(" ", "%20")
    }

    fun parse(cat: String, html: String): List<NewsItem> {
        val start = html.indexOf("<ul class=\"divide-y")
        if (start < 0) return emptyList()
        val end = html.indexOf("</main>", start).let { if (it < 0) html.length else it }
        val chunks = html.substring(start, end).split(LI_SPLIT).drop(1)
        return chunks.mapNotNull { ch ->
            val isNew = BADGE_RE.containsMatchIn(ch)
            val c = BADGE_RE.replace(ch, "")
            val dateText = DATE_RE.find(c)?.groupValues?.get(1)?.let { clean(it) } ?: ""
            val tm = TITLE_RE.find(c) ?: return@mapNotNull null
            val title = clean(tm.groupValues[3])
            if (title.isEmpty()) return@mapNotNull null
            val atts = ATT_RE.findAll(c).map { clean(it.groupValues[2]) to abs(it.groupValues[1]) }.toList()
            val url = HREF_RE.find(tm.groupValues[2])?.groupValues?.get(1)?.let { abs(it) }
                ?: atts.firstOrNull()?.second ?: ""
            val mainDate = dateText.substringBefore("·").trim()
            val iso = ImportParser.parseDate(mainDate)?.toString() ?: ""
            NewsItem(
                (cat + "|" + mainDate + "|" + title).hashCode().toString(),
                cat, dateText, iso, title, url, atts, isNew
            )
        }
    }

    /** Sitenin veri servisinden gelen JSON: {"announcements":[{id,date,badge,title,pdfUrl,updatedDate,subLinks:[{label,url}]}]} */
    fun parseApi(cat: String, key: String, json: String): List<NewsItem> {
        val arr = JSONObject(json).optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = clean(o.optString("title"))
            if (title.isEmpty()) return@mapNotNull null
            val date = o.optString("date").trim()
            val upd = o.optString("updatedDate").trim()
            val dateText = if (upd.isNotEmpty()) "$date · Güncelleme: $upd" else date
            val subs = o.optJSONArray("subLinks")
            val atts = if (subs == null) emptyList() else (0 until subs.length()).mapNotNull { j ->
                val x = subs.optJSONObject(j) ?: return@mapNotNull null
                val u = x.optString("url")
                if (u.isEmpty()) null else clean(x.optString("label")).ifEmpty { "Bağlantı" } to abs(u)
            }
            val pdf = o.optString("pdfUrl")
            val url = if (pdf.isNotEmpty()) abs(pdf) else atts.firstOrNull()?.second ?: ""
            val iso = ImportParser.parseDate(date)?.toString() ?: ""
            NewsItem(
                // Kimlik eski sürümlerdekiyle aynı kalsın: aynı duyuru "yeni" diye tekrar bildirilmesin
                (cat + "|" + date + "|" + title).hashCode().toString(),
                cat, dateText, iso, title, url, atts, o.optString("badge").equals("yeni", ignoreCase = true)
            )
        }
    }

    private fun save() {
        prefs?.edit()
            ?.putLong("fetchedAt", fetchedAt)
            ?.putString("items", JSONArray(items.map { n ->
                JSONObject().put("id", n.id).put("cat", n.category).put("dt", n.dateText).put("d", n.date)
                    .put("t", n.title).put("u", n.url).put("n", n.isNew)
                    .put("att", JSONArray(n.attachments.map { JSONObject().put("t", it.first).put("u", it.second) }))
            }).toString())
            ?.apply()
    }

    fun recent(days: Long = 21): List<NewsItem> {
        val cut = LocalDate.now().minusDays(days).toString()
        return items.filter { it.date >= cut }
    }
}
