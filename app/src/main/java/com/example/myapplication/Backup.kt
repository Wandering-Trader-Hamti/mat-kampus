package com.example.myapplication

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Bütün kullanıcı verisini (program, sınavlar, ayarlar, favoriler, günlük + fotoğraflar) tek dosyaya yedekler. */
object Backup {
    private const val FORMAT = "matkampus-yedek"

    fun export(ctx: Context, uri: Uri): Int {
        val app = ctx.applicationContext
        val kampus = app.getSharedPreferences("kampus", Context.MODE_PRIVATE)
        val journal = app.getSharedPreferences("journal", Context.MODE_PRIVATE)
        val news = app.getSharedPreferences("news", Context.MODE_PRIVATE)
        val o = JSONObject()
            .put("format", FORMAT)
            .put("version", 1)
            .put("createdAt", System.currentTimeMillis())
        val k = JSONObject()
        for (key in listOf("courses", "slots", "events", "settings", "favorites", "cityFavs", "budget", "expenses", "cart", "lastBatch", "ratingDevice", "myRatings")) {
            kampus.getString(key, null)?.let { k.put(key, it) }
        }
        o.put("kampus", k)
        val j = JSONObject()
        for (key in listOf("entries", "deals")) journal.getString(key, null)?.let { j.put(key, it) }
        o.put("journal", j)
        o.put("newsRead", JSONArray(news.getStringSet("read", emptySet())?.toList() ?: emptyList<String>()))
        // Günlük fotoğrafları
        val photos = JSONObject()
        val dir = File(app.filesDir, "diary")
        var count = 0
        dir.listFiles()?.forEach { f ->
            if (f.isFile) {
                photos.put(f.name, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
                count++
            }
        }
        o.put("photos", photos)
        app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(o.toString().toByteArray(Charsets.UTF_8)) }
            ?: throw IllegalStateException("Dosya açılamadı")
        return count
    }

    /** Yedeği geri yükler; mevcut verilerin üzerine yazar. */
    fun import(ctx: Context, uri: Uri) {
        val app = ctx.applicationContext
        val text = app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw IllegalStateException("Dosya okunamadı")
        val o = JSONObject(text)
        if (o.optString("format") != FORMAT) throw IllegalArgumentException("Bu bir Mat Kampüs yedek dosyası değil")

        // Fotoğraflar
        val dir = File(app.filesDir, "diary").apply { mkdirs() }
        o.optJSONObject("photos")?.let { ph ->
            ph.keys().forEach { name ->
                val safe = File(name).name // klasör dışına yazılmasın
                File(dir, safe).writeBytes(Base64.decode(ph.getString(name), Base64.NO_WRAP))
            }
        }

        val kampus = app.getSharedPreferences("kampus", Context.MODE_PRIVATE).edit()
        o.optJSONObject("kampus")?.let { k -> k.keys().forEach { kampus.putString(it, k.getString(it)) } }
        kampus.commit()

        val journal = app.getSharedPreferences("journal", Context.MODE_PRIVATE).edit()
        o.optJSONObject("journal")?.let { j ->
            j.keys().forEach { key ->
                var v = j.getString(key)
                if (key == "entries") v = remapPhotoPaths(v, dir)
                journal.putString(key, v)
            }
        }
        journal.commit()

        o.optJSONArray("newsRead")?.let { a ->
            val set = (0 until a.length()).map { a.getString(it) }.toSet()
            app.getSharedPreferences("news", Context.MODE_PRIVATE).edit().putStringSet("read", set).commit()
        }

        Store.reload(app)
        Journal.reload(app)
        NewsRepo.reload(app)
        CityRepo.loadFavs(app)
        Budget.load(app)
        Ratings.load(app)
        Scheduler.rescheduleAll(app)
    }

    /** Fotoğraf yolları eski uygulamanın klasörünü gösteriyor olabilir; yeni klasöre çevir. */
    private fun remapPhotoPaths(entriesJson: String, dir: File): String {
        return try {
            val arr = JSONArray(entriesJson)
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                val ph = e.optJSONArray("photos") ?: continue
                val fixed = JSONArray()
                for (p in 0 until ph.length()) fixed.put(File(dir, File(ph.getString(p)).name).absolutePath)
                e.put("photos", fixed)
            }
            arr.toString()
        } catch (_: Exception) {
            entriesJson
        }
    }
}
