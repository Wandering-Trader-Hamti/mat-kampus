package com.example.myapplication

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** p: fiyat (kart/standart), cash: nakit fiyatı, menu: menü (patates + içecek) fiyatı */
data class CityItem(
    val rest: String,
    val section: String,
    val name: String,
    val desc: String,
    val price: Int,
    val cash: Int?,
    val menu: Int?,
    val tags: List<String>
)

data class CityRest(val name: String, val note: String, val place: String)

/** Kampüsteki yemek alanları; Yemek sekmesinde yemekhaneden sonra ayrı sekmeler olarak görünür */
val FOOD_COURTS = listOf("City", "BAM")

/** City ve BAM yemek alanlarındaki restoranların menüleri (assets/city.json). */
object CityRepo {
    var items: List<CityItem> by mutableStateOf(emptyList())
        private set
    var restaurants: List<CityRest> by mutableStateOf(emptyList())
        private set
    /** etiket kimliği → görünen ad, sıralı */
    var tags: List<Pair<String, String>> by mutableStateOf(emptyList())
        private set
    var updated: String by mutableStateOf("")
        private set
    /** Favori City yemekleri: "Restoran|Yemek" */
    var favs: Set<String> by mutableStateOf(emptySet())
        private set

    fun favKey(i: CityItem) = "${i.rest}|${i.name}"
    fun isFav(i: CityItem) = favKey(i) in favs

    fun loadFavs(ctx: Context) {
        val str = ctx.applicationContext.getSharedPreferences("kampus", Context.MODE_PRIVATE).getString("cityFavs", null)
        favs = runCatching {
            val a = org.json.JSONArray(str ?: "[]")
            (0 until a.length()).map { a.getString(it) }.toSet()
        }.getOrDefault(emptySet())
    }

    fun toggleFav(ctx: Context, i: CityItem) {
        val k = favKey(i)
        favs = if (k in favs) favs - k else favs + k
        ctx.applicationContext.getSharedPreferences("kampus", Context.MODE_PRIVATE).edit()
            .putString("cityFavs", org.json.JSONArray(favs.toList()).toString()).apply()
    }

    fun init(ctx: Context) {
        if (items.isNotEmpty()) return
        loadFavs(ctx)
        runCatching {
            val text = ctx.assets.open("city.json").bufferedReader().use { it.readText() }
            parse(JSONObject(text))
        }
    }

    private fun parse(o: JSONObject) {
        updated = o.optString("updated")
        val r = o.getJSONArray("restaurants")
        restaurants = (0 until r.length()).map { r.getJSONObject(it).let { x -> CityRest(x.getString("n"), x.optString("note"), x.optString("place", "City")) } }
        val t = o.getJSONArray("tags")
        tags = (0 until t.length()).map { t.getJSONArray(it).let { a -> a.getString(0) to a.getString(1) } }
        val a = o.getJSONArray("items")
        items = (0 until a.length()).map { i ->
            val x = a.getJSONObject(i)
            val tg = x.optJSONArray("t")
            CityItem(
                x.getString("r"), x.optString("s"), x.getString("n"), x.optString("d"),
                x.getInt("p"),
                if (x.has("c")) x.getInt("c") else null,
                if (x.has("m")) x.getInt("m") else null,
                if (tg == null) emptyList() else (0 until tg.length()).map { tg.getString(it) }
            )
        }
    }

    fun tagName(id: String): String = tags.firstOrNull { it.first == id }?.second ?: id
}
