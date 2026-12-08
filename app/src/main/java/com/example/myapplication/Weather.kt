package com.example.myapplication

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.myapplication.ui.Ic
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class WeatherDay(
    val date: String,
    val code: Int,
    val max: Double,
    val min: Double,
    val rainProb: Int,
    val rainSum: Double,
    val windMax: Double
)

/** time: "2026-12-08T13:00" */
data class WeatherHour(
    val time: String,
    val temp: Double,
    val feels: Double,
    val rainProb: Int,
    val rain: Double,
    val code: Int,
    val wind: Double,
    val isDay: Boolean
)

data class WeatherNow(
    val temp: Double,
    val feels: Double,
    val code: Int,
    val wind: Double,
    val isDay: Boolean
)

/** Beytepe kampüsü için hava durumu (Open-Meteo, ücretsiz). Son veri telefonda saklanır. */
object WeatherRepo {
    private const val URL_STR =
        "https://api.open-meteo.com/v1/forecast?latitude=39.866&longitude=32.735" +
            "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m,is_day" +
            "&hourly=temperature_2m,apparent_temperature,precipitation_probability,precipitation,weather_code,wind_speed_10m,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,wind_speed_10m_max" +
            "&timezone=Europe%2FIstanbul&forecast_days=7"

    private var ctxPrefs: android.content.SharedPreferences? = null

    var now: WeatherNow? by mutableStateOf(null)
        private set
    var days: List<WeatherDay> by mutableStateOf(emptyList())
        private set
    var fetchedAt: Long by mutableStateOf(0L)
        private set
    var hours: List<WeatherHour> by mutableStateOf(emptyList())
        private set

    /** O günün saatlik tahmini (00:00–23:00) */
    fun hoursFor(date: String): List<WeatherHour> = hours.filter { it.time.startsWith(date) }

    @Synchronized
    fun init(ctx: Context) {
        if (ctxPrefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("weather", Context.MODE_PRIVATE)
        ctxPrefs = p
        p.getString("json", null)?.let { runCatching { parseJson(JSONObject(it)) } }
        fetchedAt = p.getLong("fetchedAt", 0L)
    }

    fun day(date: String): WeatherDay? = days.firstOrNull { it.date == date }

    /** Engelleyen çağrı; arka planda çalıştır. */
    fun refresh(ctx: Context): Boolean {
        init(ctx)
        return try {
            val con = URL(URL_STR).openConnection() as HttpURLConnection
            con.connectTimeout = 10_000
            con.readTimeout = 10_000
            val text = try {
                con.inputStream.bufferedReader().use { it.readText() }
            } finally {
                con.disconnect()
            }
            val o = JSONObject(text)
            parseJson(o)
            fetchedAt = System.currentTimeMillis()
            ctxPrefs?.edit()?.putString("json", text)?.putLong("fetchedAt", fetchedAt)?.apply()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun parseJson(o: JSONObject) {
        o.optJSONObject("current")?.let { c ->
            now = WeatherNow(
                c.optDouble("temperature_2m"), c.optDouble("apparent_temperature"),
                c.optInt("weather_code"), c.optDouble("wind_speed_10m"), c.optInt("is_day", 1) == 1
            )
        }
        o.optJSONObject("hourly")?.let { h ->
            val ht = h.optJSONArray("time")
            if (ht != null) {
                fun hd(name: String, i: Int) = h.optJSONArray(name)?.optDouble(i, 0.0) ?: 0.0
                hours = (0 until ht.length()).map { i ->
                    WeatherHour(
                        ht.getString(i),
                        hd("temperature_2m", i), hd("apparent_temperature", i),
                        h.optJSONArray("precipitation_probability")?.optInt(i) ?: 0,
                        hd("precipitation", i),
                        h.optJSONArray("weather_code")?.optInt(i) ?: 0,
                        hd("wind_speed_10m", i),
                        (h.optJSONArray("is_day")?.optInt(i, 1) ?: 1) == 1
                    )
                }
            }
        }
        val d = o.optJSONObject("daily") ?: return
        val t = d.optJSONArray("time") ?: return
        fun dbl(a: JSONArray?, i: Int) = a?.optDouble(i, 0.0) ?: 0.0
        days = (0 until t.length()).map { i ->
            WeatherDay(
                t.getString(i),
                d.optJSONArray("weather_code")?.optInt(i) ?: 0,
                dbl(d.optJSONArray("temperature_2m_max"), i),
                dbl(d.optJSONArray("temperature_2m_min"), i),
                d.optJSONArray("precipitation_probability_max")?.optInt(i) ?: 0,
                dbl(d.optJSONArray("precipitation_sum"), i),
                dbl(d.optJSONArray("wind_speed_10m_max"), i)
            )
        }
    }

    // ---------------- yorumlama ----------------

    fun label(code: Int): String = when (code) {
        0 -> "Açık"
        1 -> "Çoğunlukla açık"
        2 -> "Parçalı bulutlu"
        3 -> "Kapalı"
        45, 48 -> "Sisli"
        51, 53, 55, 56, 57 -> "Çisenti"
        61, 63, 66 -> "Yağmurlu"
        65, 67 -> "Kuvvetli yağmur"
        71, 73, 77 -> "Karlı"
        75 -> "Yoğun kar"
        80, 81 -> "Sağanak"
        82 -> "Kuvvetli sağanak"
        85, 86 -> "Kar sağanağı"
        95, 96, 99 -> "Gök gürültülü fırtına"
        else -> "—"
    }

    fun icon(code: Int, isDay: Boolean = true): Ic = when (code) {
        0, 1 -> if (isDay) Ic.SUN else Ic.MOON
        2 -> if (isDay) Ic.PARTLY else Ic.PARTLY_NIGHT
        3 -> Ic.CLOUD
        45, 48 -> Ic.FOG
        51, 53, 55 -> Ic.DRIZZLE
        56, 57, 66, 67 -> Ic.SLEET
        61, 63 -> Ic.RAIN
        65 -> Ic.HEAVY_RAIN
        80, 81, 82 -> Ic.SHOWER
        71, 73, 77 -> Ic.SNOW
        75, 85, 86 -> Ic.SNOWFLAKE
        95, 96, 99 -> Ic.STORM
        else -> Ic.CLOUD
    }

    /** İkonun vurgu rengi: güneş sarı, yağmur mavi, kar buz mavisi, şimşek mor, ay gri-mavi. */
    fun accent(code: Int, isDay: Boolean = true): androidx.compose.ui.graphics.Color {
        val c = when (code) {
            0, 1, 2 -> if (isDay) 0xFFF5B400 else 0xFF9FB0D9
            in 51..67, in 80..82 -> 0xFF3D8BFD
            in 71..77, 85, 86 -> 0xFF5BC8F0
            in 95..99 -> 0xFF9B6CF2
            else -> 0xFF8A93A3
        }
        return androidx.compose.ui.graphics.Color(c)
    }

    private fun isRain(code: Int) = code in 51..67 || code in 80..82 || code in 95..99
    private fun isSnow(code: Int) = code in 71..77 || code == 85 || code == 86

    /** Gün için kısa tavsiyeler; boşsa dikkat gerektiren bir durum yok. */
    fun advice(d: WeatherDay): List<String> {
        val out = mutableListOf<String>()
        when {
            d.code in 95..99 -> out += "Fırtına bekleniyor, dışarıda uzun süre kalma."
            isSnow(d.code) -> out += "Kar bekleniyor; kalın giyin, yollar kaygan olabilir."
            isRain(d.code) || d.rainProb >= 50 ->
                out += "Yağmur ihtimali %${d.rainProb}. Şemsiyeni almayı unutma."
        }
        val min = d.min.roundToInt()
        when {
            min <= -3 -> out += "Sabah dondurucu soğuk (${min}°). Bere, eldiven ve atkı şart."
            min <= 2 -> out += "Sabah çok soğuk (${min}°). Kalın mont ve bere iyi olur."
            min <= 6 && out.isEmpty() -> out += "Hava serin (${min}°), mont almayı unutma."
        }
        if (d.windMax >= 40) out += "Kuvvetli rüzgâr bekleniyor (${d.windMax.roundToInt()} km/sa)."
        if (d.max >= 32) out += "Çok sıcak (${d.max.roundToInt()}°). Su almayı unutma."
        return out
    }

    /** Bildirim gerektiren durum var mı (yağmur, kar, fırtına, ayaz, kuvvetli rüzgâr). */
    fun notable(d: WeatherDay): Boolean =
        isRain(d.code) || isSnow(d.code) || d.rainProb >= 50 || d.min <= 2 || d.windMax >= 40 || d.max >= 32
}
