package com.example.myapplication

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/** Derste işlenenler (günlük) kaydı */
data class DiaryEntry(
    val id: String,
    val date: String,
    val courseId: String,
    val courseName: String,
    val text: String,
    val photos: List<String>,
    val createdAt: Long
)

/** Kampüs fırsatı / indirim */
data class Deal(
    val id: String,
    val title: String,
    val place: String,
    val until: String, // "" = bitiş yok
    val detail: String,
    val source: String,
    val createdAt: Long
)

object Journal {
    private var prefs: SharedPreferences? = null
    private var photoDir: File? = null

    var entries: List<DiaryEntry> by mutableStateOf(emptyList())
        private set
    var deals: List<Deal> by mutableStateOf(emptyList())
        private set

    /** Yedekten geri yüklemeden sonra verileri yeniden okur. */
    @Synchronized
    fun reload(ctx: Context) {
        prefs = null
        init(ctx)
    }

    @Synchronized
    fun init(ctx: Context) {
        if (prefs != null) return
        val app = ctx.applicationContext
        val p = app.getSharedPreferences("journal", Context.MODE_PRIVATE)
        prefs = p
        photoDir = File(app.filesDir, "diary").apply { mkdirs() }
        entries = parseArr(p.getString("entries", null)) { o ->
            val ph = o.optJSONArray("photos") ?: JSONArray()
            DiaryEntry(
                o.getString("id"), o.optString("date"), o.optString("courseId"),
                o.optString("courseName"), o.optString("text"),
                (0 until ph.length()).map { ph.getString(it) }, o.optLong("createdAt")
            )
        }
        deals = parseArr(p.getString("deals", null)) { o ->
            Deal(
                o.getString("id"), o.optString("title"), o.optString("place"), o.optString("until"),
                o.optString("detail"), o.optString("source"), o.optLong("createdAt")
            )
        }
        pruneDeals()
    }

    fun courseLabel(e: DiaryEntry): String = Store.course(e.courseId)?.name ?: e.courseName.ifBlank { "Genel" }

    fun saveEntry(e: DiaryEntry) {
        val old = entries.firstOrNull { it.id == e.id }
        old?.photos?.filter { it !in e.photos }?.forEach { runCatching { File(it).delete() } }
        entries = upsert(entries, e) { it.id == e.id }
        persist()
    }

    fun deleteEntry(id: String) {
        entries.firstOrNull { it.id == id }?.photos?.forEach { runCatching { File(it).delete() } }
        entries = entries.filter { it.id != id }
        persist()
    }

    fun saveDeal(d: Deal) { deals = upsert(deals, d) { it.id == d.id }; persist() }
    fun deleteDeal(id: String) { deals = deals.filter { it.id != id }; persist() }

    /** Süresi 3 günden fazla önce dolmuş fırsatları sil. */
    fun pruneDeals() {
        val cutoff = LocalDate.now().minusDays(3).toString()
        val kept = deals.filter { it.until.isBlank() || it.until >= cutoff }
        if (kept.size != deals.size) {
            deals = kept
            persist()
        }
    }

    /** Seçilen fotoğrafları küçültüp uygulamanın kendi klasörüne kopyalar (galeriden silinse de kalır). */
    fun importPhotos(ctx: Context, uris: List<Uri>): List<String> {
        val dir = photoDir ?: File(ctx.filesDir, "diary").apply { mkdirs() }
        val out = mutableListOf<String>()
        for (u in uris) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 2200 || bounds.outHeight / sample > 2200) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: continue
                val f = File(dir, newId() + ".jpg")
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                bmp.recycle()
                out += f.absolutePath
            } catch (_: Exception) {
            }
        }
        return out
    }

    fun decodeSampled(path: String, maxPx: Int): Bitmap? = try {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, b)
        var s = 1
        while (b.outWidth / s > maxPx || b.outHeight / s > maxPx) s *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s })
    } catch (_: Exception) {
        null
    }

    private fun persist() {
        val p = prefs ?: return
        p.edit()
            .putString("entries", JSONArray(entries.map {
                JSONObject().put("id", it.id).put("date", it.date).put("courseId", it.courseId)
                    .put("courseName", it.courseName).put("text", it.text)
                    .put("photos", JSONArray(it.photos)).put("createdAt", it.createdAt)
            }).toString())
            .putString("deals", JSONArray(deals.map {
                JSONObject().put("id", it.id).put("title", it.title).put("place", it.place)
                    .put("until", it.until).put("detail", it.detail).put("source", it.source)
                    .put("createdAt", it.createdAt)
            }).toString())
            .apply()
    }

    private fun <T> parseArr(s: String?, f: (JSONObject) -> T): List<T> {
        if (s == null) return emptyList()
        return try {
            val a = JSONArray(s)
            (0 until a.length()).map { f(a.getJSONObject(it)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun <T> upsert(list: List<T>, item: T, same: (T) -> Boolean): List<T> {
        val i = list.indexOfFirst(same)
        return if (i >= 0) list.toMutableList().also { it[i] = item } else listOf(item) + list
    }
}

/**
 * Claude'un verdiği metni okur. Örnek:
 *
 * #KAMPUSUM
 * tarih: 2026-11-29
 * ders: MTK111
 * özet: Limitin ε-δ tanımı işlendi...
 * ---
 * başlık: X Makarna'da %20 indirim
 * yer: Beytepe
 * bitiş: 15.12.2026
 * detay: Öğrenci kartıyla
 * kaynak: @hacettepehabercisi
 */
object ImportParser {
    data class Result(val entries: List<DiaryEntry>, val deals: List<Deal>)

    private val KEYS = mapOf(
        "tarih" to "date", "gün" to "date", "gun" to "date",
        "ders" to "course",
        "özet" to "text", "ozet" to "text", "not" to "text", "konu" to "text", "işlenen" to "text",
        "başlık" to "title", "baslik" to "title", "fırsat" to "title", "firsat" to "title",
        "yer" to "place", "mekan" to "place",
        "bitiş" to "until", "bitis" to "until", "son" to "until", "son gün" to "until", "son gun" to "until",
        "detay" to "detail", "açıklama" to "detail", "aciklama" to "detail",
        "kaynak" to "source"
    )

    fun parse(text: String): Result {
        val entries = mutableListOf<DiaryEntry>()
        val deals = mutableListOf<Deal>()
        val blocks = text.replace("\r", "").split(Regex("\n\\s*-{3,}\\s*\n|\n\\s*={3,}\\s*\n"))
        var lastDate = LocalDate.now().toString()
        for (block in blocks) {
            val map = linkedMapOf<String, String>()
            var lastKey: String? = null
            for (raw in block.lines()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val idx = line.indexOf(':')
                val keyRaw = if (idx in 1..12) line.substring(0, idx).trim().lowercase(java.util.Locale("tr")) else null
                val key = keyRaw?.let { KEYS[it] }
                if (key != null) {
                    map[key] = line.substring(idx + 1).trim()
                    lastKey = key
                } else if (lastKey != null) {
                    map[lastKey] = (map[lastKey] ?: "") + "\n" + line
                }
            }
            if (map.isEmpty()) continue
            val date = map["date"]?.let { parseDate(it) }
            if (date != null) lastDate = date.toString()
            val now = System.currentTimeMillis()
            if (map["title"] != null) {
                deals += Deal(
                    newId(), map["title"]!!.trim(), map["place"]?.trim() ?: "",
                    map["until"]?.let { parseDate(it)?.toString() } ?: "",
                    map["detail"]?.trim() ?: "", map["source"]?.trim() ?: "", now
                )
            } else if (map["text"] != null || map["course"] != null) {
                val courseText = map["course"]?.trim() ?: ""
                val c = matchCourse(courseText)
                entries += DiaryEntry(
                    newId(), date?.toString() ?: lastDate, c?.id ?: "",
                    if (c == null) courseText else "", map["text"]?.trim() ?: "", emptyList(), now
                )
            }
        }
        return Result(entries, deals)
    }

    private fun norm(s: String) = s.lowercase(java.util.Locale("tr"))
        .replace("ı", "i").replace("ğ", "g").replace("ü", "u").replace("ş", "s").replace("ö", "o").replace("ç", "c")
        .replace(" ", "").replace("-", "")

    fun matchCourse(t: String): Course? {
        if (t.isBlank()) return null
        val n = norm(t)
        return Store.courses.firstOrNull { it.code.isNotBlank() && norm(it.code) == n }
            ?: Store.courses.firstOrNull { it.code.isNotBlank() && n.contains(norm(it.code)) }
            ?: Store.courses.firstOrNull { norm(it.name) == n }
            ?: Store.courses.firstOrNull { n.contains(norm(it.name)) || norm(it.name).contains(n) }
    }

    fun parseDate(s: String): LocalDate? {
        val t = s.trim()
        runCatching { return LocalDate.parse(t.take(10)) }
        Regex("""(\d{1,2})[./](\d{1,2})[./](\d{4})""").find(t)?.let {
            return runCatching {
                LocalDate.of(it.groupValues[3].toInt(), it.groupValues[2].toInt(), it.groupValues[1].toInt())
            }.getOrNull()
        }
        Regex("""(\d{1,2})\s+(\p{L}+)\s+(\d{4})""").find(t)?.let { m ->
            val mi = AY.indexOfFirst { norm(it) == norm(m.groupValues[2]) }
            if (mi >= 0) return runCatching {
                LocalDate.of(m.groupValues[3].toInt(), mi + 1, m.groupValues[1].toInt())
            }.getOrNull()
        }
        when (norm(t)) {
            "bugun" -> return LocalDate.now()
            "dun" -> return LocalDate.now().minusDays(1)
            "yarin" -> return LocalDate.now().plusDays(1)
        }
        return null
    }
}
