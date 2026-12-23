package com.example.myapplication

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

data class Course(
    val id: String,
    val code: String,
    val name: String,
    val teacher: String,
    val color: Int
)

/** day: 1 = Pazartesi ... 7 = Pazar, start/end: gün içindeki dakika */
data class Slot(
    val id: String,
    val courseId: String,
    val day: Int,
    val start: Int,
    val end: Int,
    val room: String
)

/** type: SINAV, ODEV, DIGER. start/end: dakika, -1 = saat yok */
data class Event(
    val id: String,
    val title: String,
    val type: String,
    val date: String,
    val start: Int,
    val end: Int,
    val place: String,
    val note: String
)

data class Settings(
    val name: String = "",
    val theme: Int = 0, // 0 sistem, 1 açık, 2 koyu, 3 AMOLED
    val accent: Int = 0, // Accents.size = özel renk
    val customAccent: Int = 0xFF3B6EF5.toInt(),
    // Otomatik güncelleme sıklığı: 0 her açılışta, 1 saatte bir, 2 günde bir, 3 haftada bir, 4 ayda bir, 5 sadece elle
    val refreshMenu: Int = 2,
    val refreshWeather: Int = 1,
    val refreshNews: Int = 1,
    val favNotif: Boolean = true,
    val swipeNav: Boolean = true,
    val tourDone: Boolean = false,
    val lastSeenVersion: Int = 0,
    val newsNotif: Boolean = true,
    val appNotif: Boolean = true, // geliştiricinin gönderdiği duyuru ve güncelleme bildirimleri
    val appCheckMin: Int = 15, // bu bildirimler kaç dakikada bir kontrol edilsin
    val navStyle: Int = 0, // 0 alt menü, 1 yan (hamburger) menü
    val mealNotif: Boolean = true,
    val mealLunch: Boolean = true,
    val mealDinner: Boolean = false,
    val mealLeadMin: Int = 120, // öğün açılışından kaç dk önce
    val mealThreshold: Double = 3.8,
    val weatherNotif: Boolean = true,
    val weatherTime: Int = 21 * 60,
    val weatherAlways: Boolean = false,
    val mealVegan: Boolean = true,
    val mealAlways: Boolean = false,
    val examDayBefore: Boolean = true,
    val examDayBeforeTime: Int = 20 * 60,
    val examMorning: Boolean = true,
    val examMorningTime: Int = 8 * 60,
    val classReminderMin: Int = 10, // 0 = kapalı
    val ratingNoteRead: Boolean = false, // yemek puanlama "yakında" notu okundu mu
    val budgetTourDone: Boolean = false, // yemek bütçesi tanıtımı gösterildi mi
    val drawerRight: Boolean = false, // yan menü sağdan açılsın (sağlak kullanım)
    val seeded: Boolean = false
)

fun newId(): String = UUID.randomUUID().toString()

val GUN = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
val GUN_KISA = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
val AY = listOf(
    "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
    "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
)

fun LocalDate.trLong(): String = "$dayOfMonth ${AY[monthValue - 1]} $year, ${GUN[dayOfWeek.value - 1]}"
fun LocalDate.trShort(): String = "$dayOfMonth ${AY[monthValue - 1]} ${GUN[dayOfWeek.value - 1]}"
fun hm(m: Int): String = String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)

object Store {
    private var prefs: SharedPreferences? = null

    var courses: List<Course> by mutableStateOf(emptyList())
        private set
    var slots: List<Slot> by mutableStateOf(emptyList())
        private set
    var events: List<Event> by mutableStateOf(emptyList())
        private set
    var settings: Settings by mutableStateOf(Settings())
        private set
    var favorites: List<String> by mutableStateOf(emptyList())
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
        val p = ctx.applicationContext.getSharedPreferences("kampus", Context.MODE_PRIVATE)
        prefs = p
        courses = parseList(p.getString("courses", null)) { o ->
            Course(
                o.getString("id"), o.optString("code"), o.optString("name"),
                o.optString("teacher"), o.optInt("color")
            )
        }
        slots = parseList(p.getString("slots", null)) { o ->
            Slot(
                o.getString("id"), o.optString("courseId"), o.optInt("day", 1),
                o.optInt("start"), o.optInt("end"), o.optString("room")
            )
        }
        events = parseList(p.getString("events", null)) { o ->
            Event(
                o.getString("id"), o.optString("title"), o.optString("type", "DIGER"),
                o.optString("date"), o.optInt("start", -1), o.optInt("end", -1),
                o.optString("place"), o.optString("note")
            )
        }
        settings = parseSettings(p.getString("settings", null))
        favorites = try {
            val a = JSONArray(p.getString("favorites", "[]"))
            (0 until a.length()).map { a.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
        if (!settings.seeded) seed()
    }

    fun course(id: String): Course? = courses.firstOrNull { it.id == id }

    fun saveCourse(c: Course) { courses = courses.upsert(c) { it.id == c.id }; persist() }
    fun deleteCourse(id: String) {
        courses = courses.filter { it.id != id }
        slots = slots.filter { it.courseId != id }
        persist()
    }

    fun saveSlot(s: Slot) { slots = slots.upsert(s) { it.id == s.id }; persist() }
    fun deleteSlot(id: String) { slots = slots.filter { it.id != id }; persist() }

    fun saveEvent(e: Event) { events = events.upsert(e) { it.id == e.id }; persist() }
    fun deleteEvent(id: String) { events = events.filter { it.id != id }; persist() }

    fun updateSettings(f: (Settings) -> Settings) { settings = f(settings); persist() }

    fun isFavorite(name: String): Boolean = favorites.any { it.equals(name, ignoreCase = true) }
    fun toggleFavorite(name: String) {
        favorites = if (isFavorite(name)) favorites.filterNot { it.equals(name, ignoreCase = true) }
        else favorites + name
        persist()
    }

    private fun seed() {
        courses = listOf(
            Course(newId(), "MTK111", "Analiz I", "E. Özçağ", 0),
            Course(newId(), "MTK141", "Soyut Matematik I", "", 1),
            Course(newId(), "MTK151", "Analitik Geometri I", "Mesut Şahin", 2),
            Course(newId(), "FİZ113", "Fizik I", "", 3),
            Course(newId(), "TKD103", "Türk Dili I", "", 4)
        )
        // 2026-2027 Güz Genel Sınav Takvimi (mat.hacettepe.edu.tr)
        events = listOf(
            Event(newId(), "Soyut Matematik I Final", "SINAV", "2027-01-04", 11 * 60 + 40, 13 * 60 + 10, "Derslik 24 / 14 / 16 / 04 / 02", ""),
            Event(newId(), "Fizik I Final", "SINAV", "2027-01-05", 12 * 60 + 40, 14 * 60 + 30, "Derslik 24", ""),
            Event(newId(), "Türk Dili I Final", "SINAV", "2027-01-05", 14 * 60 + 40, 15 * 60 + 20, "Derslik 24", ""),
            Event(newId(), "Analiz I Final", "SINAV", "2027-01-06", 10 * 60, 11 * 60 + 30, "Derslik 24 / 04", ""),
            Event(newId(), "Analitik Geometri I Final", "SINAV", "2027-01-11", 15 * 60 + 30, 17 * 60, "Derslik 24 / 04", "")
        )
        settings = settings.copy(seeded = true)
        persist()
    }

    private fun persist() {
        val p = prefs ?: return
        p.edit()
            .putString("courses", JSONArray(courses.map {
                JSONObject().put("id", it.id).put("code", it.code).put("name", it.name)
                    .put("teacher", it.teacher).put("color", it.color)
            }).toString())
            .putString("slots", JSONArray(slots.map {
                JSONObject().put("id", it.id).put("courseId", it.courseId).put("day", it.day)
                    .put("start", it.start).put("end", it.end).put("room", it.room)
            }).toString())
            .putString("events", JSONArray(events.map {
                JSONObject().put("id", it.id).put("title", it.title).put("type", it.type)
                    .put("date", it.date).put("start", it.start).put("end", it.end)
                    .put("place", it.place).put("note", it.note)
            }).toString())
            .putString("settings", settingsJson(settings).toString())
            .putString("favorites", JSONArray(favorites).toString())
            .apply()
    }

    private fun settingsJson(s: Settings): JSONObject = JSONObject()
        .put("name", s.name).put("theme", s.theme)
        .put("accent", s.accent).put("navStyle", s.navStyle)
        .put("customAccent", s.customAccent).put("refreshMenu", s.refreshMenu)
        .put("refreshWeather", s.refreshWeather).put("refreshNews", s.refreshNews)
        .put("favNotif", s.favNotif).put("swipeNav", s.swipeNav).put("tourDone", s.tourDone)
        .put("lastSeenVersion", s.lastSeenVersion).put("newsNotif", s.newsNotif).put("appNotif", s.appNotif).put("appCheckMin", s.appCheckMin)
        .put("mealNotif", s.mealNotif).put("mealLunch", s.mealLunch)
        .put("mealDinner", s.mealDinner).put("mealLeadMin", s.mealLeadMin)
        .put("weatherNotif", s.weatherNotif).put("weatherTime", s.weatherTime)
        .put("weatherAlways", s.weatherAlways)
        .put("mealThreshold", s.mealThreshold).put("mealVegan", s.mealVegan)
        .put("mealAlways", s.mealAlways)
        .put("examDayBefore", s.examDayBefore).put("examDayBeforeTime", s.examDayBeforeTime)
        .put("examMorning", s.examMorning).put("examMorningTime", s.examMorningTime)
        .put("classReminderMin", s.classReminderMin).put("seeded", s.seeded)
        .put("ratingNoteRead", s.ratingNoteRead)
        .put("budgetTourDone", s.budgetTourDone).put("drawerRight", s.drawerRight)

    private fun parseSettings(str: String?): Settings {
        if (str == null) return Settings()
        return try {
            val o = JSONObject(str)
            val d = Settings()
            Settings(
                name = o.optString("name", d.name),
                theme = o.optInt("theme", d.theme),
                accent = o.optInt("accent", d.accent),
                customAccent = o.optInt("customAccent", d.customAccent),
                refreshMenu = o.optInt("refreshMenu", d.refreshMenu),
                refreshWeather = o.optInt("refreshWeather", d.refreshWeather),
                refreshNews = o.optInt("refreshNews", d.refreshNews),
                favNotif = o.optBoolean("favNotif", d.favNotif),
                swipeNav = o.optBoolean("swipeNav", d.swipeNav),
                tourDone = o.optBoolean("tourDone", d.tourDone),
                lastSeenVersion = o.optInt("lastSeenVersion", d.lastSeenVersion),
                newsNotif = o.optBoolean("newsNotif", d.newsNotif),
                appNotif = o.optBoolean("appNotif", d.appNotif),
                appCheckMin = o.optInt("appCheckMin", d.appCheckMin),
                navStyle = o.optInt("navStyle", d.navStyle),
                mealNotif = o.optBoolean("mealNotif", d.mealNotif),
                mealLunch = o.optBoolean("mealLunch", d.mealLunch),
                mealDinner = o.optBoolean("mealDinner", d.mealDinner),
                mealLeadMin = o.optInt("mealLeadMin", d.mealLeadMin),
                weatherNotif = o.optBoolean("weatherNotif", d.weatherNotif),
                weatherTime = o.optInt("weatherTime", d.weatherTime),
                weatherAlways = o.optBoolean("weatherAlways", d.weatherAlways),
                mealThreshold = o.optDouble("mealThreshold", d.mealThreshold),
                mealVegan = o.optBoolean("mealVegan", d.mealVegan),
                mealAlways = o.optBoolean("mealAlways", d.mealAlways),
                examDayBefore = o.optBoolean("examDayBefore", d.examDayBefore),
                examDayBeforeTime = o.optInt("examDayBeforeTime", d.examDayBeforeTime),
                examMorning = o.optBoolean("examMorning", d.examMorning),
                examMorningTime = o.optInt("examMorningTime", d.examMorningTime),
                classReminderMin = o.optInt("classReminderMin", d.classReminderMin),
                ratingNoteRead = o.optBoolean("ratingNoteRead", false),
                budgetTourDone = o.optBoolean("budgetTourDone", false),
                drawerRight = o.optBoolean("drawerRight", false),
                seeded = o.optBoolean("seeded", false)
            )
        } catch (e: Exception) {
            Settings()
        }
    }

    private fun <T> parseList(s: String?, f: (JSONObject) -> T): List<T> {
        if (s == null) return emptyList()
        return try {
            val a = JSONArray(s)
            (0 until a.length()).map { f(a.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun <T> List<T>.upsert(item: T, same: (T) -> Boolean): List<T> {
        val i = indexOfFirst(same)
        return if (i >= 0) toMutableList().also { it[i] = item } else this + item
    }
}

val REFRESH_LABELS = listOf("Her açılışta", "Saatte bir", "Günde bir", "Haftada bir", "Ayda bir", "Sadece elle")

/** Seçilen sıklığa göre güncelleme zamanı geldi mi? */
fun refreshDue(mode: Int, last: Long, now: Long = System.currentTimeMillis()): Boolean {
    val hour = 3600_000L
    return when (mode) {
        0 -> true
        1 -> now - last > hour
        2 -> last == 0L || java.time.Instant.ofEpochMilli(last)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate() != LocalDate.now()
        3 -> now - last > 7 * 24 * hour
        4 -> now - last > 30 * 24 * hour
        else -> false
    }
}
