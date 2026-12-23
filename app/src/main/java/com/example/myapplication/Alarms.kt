package com.example.myapplication

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object Notifier {
    const val CH_MEAL = "meal"
    const val CH_EXAM = "exam"
    const val CH_CLASS = "class"
    const val CH_WEATHER = "weather"
    const val CH_NEWS = "news"
    const val CH_APP = "app"

    /** Bildirime dokununca MainActivity güncelleme penceresini açsın */
    const val EXTRA_UPDATE = "openUpdate"

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_MEAL, "Yemekhane", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_EXAM, "Sınav ve hatırlatıcılar", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CLASS, "Ders hatırlatıcı", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_WEATHER, "Hava durumu", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_NEWS, "Bölüm duyuruları", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_APP, "Mat Kampüs haberleri ve güncellemeler", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    fun show(ctx: Context, channel: String, id: Int, title: String, text: String, openUpdate: Boolean = false) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannels(ctx)
        val open = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (openUpdate) open.putExtra(EXTRA_UPDATE, true)
        val pi = PendingIntent.getActivity(
            ctx, if (openUpdate) 1 else 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(id, n)
    }
}

private data class AlarmItem(
    val time: Long,
    val kind: String, // notify, meal, tick
    val channel: String,
    val title: String,
    val text: String,
    val notifId: Int
)

/**
 * Önümüzdeki 8 günün bütün hatırlatmalarını AlarmManager'a kurar.
 * Her alarm çaldığında ve uygulama açıldığında yeniden hesaplanır; böylece internet gerekmez.
 */
object Scheduler {
    private const val BASE_CODE = 1000
    private const val MAX = 120

    fun rescheduleAll(ctx: Context) {
        val app = ctx.applicationContext
        Store.init(app)
        val am = app.getSystemService(AlarmManager::class.java)
        val ap = app.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        val prev = ap.getInt("count", 0)
        for (i in 0 until prev) {
            val pi = PendingIntent.getBroadcast(
                app, BASE_CODE + i, baseIntent(app, i),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }

        val s = Store.settings
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val limit = now + 8L * 24 * 3600_000
        val today = LocalDate.now()
        fun at(d: LocalDate, min: Int): Long =
            LocalDateTime.of(d, java.time.LocalTime.of(0, 0)).plusMinutes(min.toLong())
                .atZone(zone).toInstant().toEpochMilli()

        val items = mutableListOf<AlarmItem>()

        // Yemek kontrolü: öğün açılışından mealLeadMin dakika önce
        if (s.mealNotif || s.favNotif) {
            MenuRepo.init(app)
            for (i in 0..1) {
                val d = today.plusDays(i.toLong())
                if (s.mealLunch) {
                    val open = MenuRepo.hours(d.toString(), "ogle").first
                    items += AlarmItem(at(d, open - s.mealLeadMin), "meal", "ogle", "", "", 500 + i)
                }
                if (s.mealDinner) {
                    val open = MenuRepo.hours(d.toString(), "aksam").first
                    items += AlarmItem(at(d, open - s.mealLeadMin), "meal", "aksam", "", "", 510 + i)
                }
            }
        }

        // Hava durumu
        if (s.weatherNotif) {
            for (i in 0..1) {
                val d = today.plusDays(i.toLong())
                items += AlarmItem(at(d, s.weatherTime), "weather", Notifier.CH_WEATHER, "", "", 520 + i)
            }
        }

        // Ders hatırlatıcıları
        if (s.classReminderMin > 0) {
            for (i in 0..7) {
                val d = today.plusDays(i.toLong())
                Store.slots.filter { it.day == d.dayOfWeek.value }.forEach { sl ->
                    val c = Store.course(sl.courseId) ?: return@forEach
                    val place = if (sl.room.isNotBlank()) " · ${sl.room}" else ""
                    items += AlarmItem(
                        at(d, sl.start - s.classReminderMin), "notify", Notifier.CH_CLASS,
                        "${c.name} ${s.classReminderMin} dk sonra",
                        "${hm(sl.start)}–${hm(sl.end)}$place",
                        (sl.id + d).hashCode()
                    )
                }
            }
        }

        // Sınav ve hatırlatıcılar
        Store.events.forEach { e ->
            val d = try { LocalDate.parse(e.date) } catch (_: Exception) { return@forEach }
            val timeStr = if (e.start >= 0) "Saat ${hm(e.start)}" else "Tüm gün"
            val place = if (e.place.isNotBlank()) " · ${e.place}" else ""
            if (s.examDayBefore) {
                items += AlarmItem(
                    at(d.minusDays(1), s.examDayBeforeTime), "notify", Notifier.CH_EXAM,
                    "Yarın: ${e.title}", "$timeStr$place", (e.id + "b").hashCode()
                )
            }
            if (s.examMorning && (e.start < 0 || s.examMorningTime < e.start)) {
                val luck = if (e.type == "SINAV") ". Başarılar!" else ""
                items += AlarmItem(
                    at(d, s.examMorningTime), "notify", Notifier.CH_EXAM,
                    "Bugün: ${e.title}", "$timeStr$place$luck", (e.id + "m").hashCode()
                )
            }
        }

        // Bölüm duyuruları: öğlen ve akşam kontrol
        if (s.newsNotif) {
            for (i in 0..1) {
                val d = today.plusDays(i.toLong())
                items += AlarmItem(at(d, 12 * 60 + 30), "news", Notifier.CH_NEWS, "", "", 530 + i)
                items += AlarmItem(at(d, 18 * 60 + 30), "news", Notifier.CH_NEWS, "", "", 540 + i)
            }
        }

        MenuRepo.init(app)
        // Widget'ları ders başlangıç/bitişlerinde, öğle kapanışında ve gece yarısı tazele
        for (i in 0..1) {
            val d = today.plusDays(i.toLong())
            val times = mutableSetOf(1, MenuRepo.hours(d.toString(), "ogle").second)
            Store.slots.filter { it.day == d.dayOfWeek.value }.forEach { times += it.start; times += it.end }
            times.forEach { m -> items += AlarmItem(at(d, m), "widget", "", "", "", 0) }
        }

        // Bakım alarmı: zincir hiç kopmasın
        items += AlarmItem(at(today.plusDays(1), 3 * 60 + 15), "tick", "", "", "", 0)

        val list = items.filter { it.time > now && it.time <= limit }.sortedBy { it.time }.take(MAX)
        list.forEachIndexed { i, it ->
            val intent = baseIntent(app, i)
                .putExtra("kind", it.kind).putExtra("channel", it.channel)
                .putExtra("title", it.title).putExtra("text", it.text)
                .putExtra("notifId", it.notifId)
            val pi = PendingIntent.getBroadcast(
                app, BASE_CODE + i, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it.time, pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it.time, pi)
                }
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it.time, pi)
            }
        }
        ap.edit().putInt("count", list.size).apply()
        Widgets.updateAll(app)
    }

    private fun baseIntent(ctx: Context, i: Int): Intent =
        Intent(ctx, AlarmReceiver::class.java).setAction("com.example.myapplication.ALARM_$i")
}

object MealCheck {
    /** svc: "ogle" veya "aksam" */
    fun run(ctx: Context, svc: String) {
        val app = ctx.applicationContext
        Store.init(app)
        MenuRepo.init(app)
        val s = Store.settings
        if (!s.mealNotif && !s.favNotif) return
        val today = LocalDate.now().toString()
        val cached = MenuRepo.days[today]
        if (cached == null || System.currentTimeMillis() - cached.fetchedAt > 6 * 3600_000L) {
            try { MenuRepo.refresh(app, false) } catch (_: Exception) { }
        }
        val day = MenuRepo.days[today] ?: return
        val svcName = if (svc == "aksam") "Akşam" else "Öğle"
        val (open, close) = MenuRepo.hours(today, svc)
        val hours = "${hm(open)}–${hm(close)}"
        val cands = mutableListOf<Pair<Dish, String>>()
        day.services[svc]?.dishes?.filter { it.isMain }?.forEach { cands += it to svcName.lowercase() }
        if (s.mealVegan && svc == "ogle") {
            day.services["vegan"]?.dishes?.filter { it.isMain }?.forEach { cands += it to "vegan" }
        }
        // Favori yemek varsa önce onu bildir
        if (s.favNotif) {
            val all = (day.services[svc]?.dishes ?: emptyList()) +
                (if (svc == "ogle") day.services["vegan"]?.dishes ?: emptyList() else emptyList())
            val favs = all.filter { Store.isFavorite(it.name) }.map { it.name }.distinct()
            if (favs.isNotEmpty()) {
                Notifier.show(
                    app, Notifier.CH_MEAL, if (svc == "aksam") 78 else 77,
                    "Favori yemeğin bugün menüde",
                    "${favs.joinToString(", ")}. $svcName yemeği $hours arası."
                )
                return
            }
        }
        if (!s.mealNotif || cands.isEmpty()) return

        val best = cands.mapNotNull { (d, label) ->
            MenuRepo.history(d.name, today)?.let { Triple(d, label, it) }
        }.maxByOrNull { it.third.first }

        if (best != null && best.third.first >= s.mealThreshold) {
            Notifier.show(
                app, Notifier.CH_MEAL, if (svc == "aksam") 78 else 77,
                "Bugün yemek güzel görünüyor",
                "${best.first.name} (${best.second}) daha önce ${fmt1(best.third.first)}★ almış (${best.third.second} oy). $svcName yemeği $hours arası."
            )
        } else if (s.mealAlways) {
            val list = day.services[svc]?.dishes?.joinToString(", ") { it.name } ?: return
            Notifier.show(app, Notifier.CH_MEAL, if (svc == "aksam") 78 else 77, "$svcName menüsü · $hours", list)
        }
    }
}

object WeatherCheck {
    fun run(ctx: Context) {
        val app = ctx.applicationContext
        Store.init(app)
        WeatherRepo.init(app)
        val s = Store.settings
        if (!s.weatherNotif) return
        WeatherRepo.refresh(app)
        val evening = s.weatherTime >= 12 * 60
        val target = if (evening) LocalDate.now().plusDays(1) else LocalDate.now()
        val d = WeatherRepo.day(target.toString()) ?: return
        val notable = WeatherRepo.notable(d)
        if (!notable && !s.weatherAlways) return
        val whenStr = if (evening) "Yarın" else "Bugün"
        val tips = WeatherRepo.advice(d)
        val text = "${WeatherRepo.label(d.code)}, ${d.min.toInt()}° / ${d.max.toInt()}°" +
            (if (d.rainProb > 0) ", yağış %${d.rainProb}" else "") +
            (if (tips.isNotEmpty()) ". " + tips.joinToString(" ") else ".")
        Notifier.show(app, Notifier.CH_WEATHER, 88, "$whenStr Beytepe'de hava", text)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                when (intent.getStringExtra("kind")) {
                    "notify" -> Notifier.show(
                        app,
                        intent.getStringExtra("channel") ?: Notifier.CH_EXAM,
                        intent.getIntExtra("notifId", 1),
                        intent.getStringExtra("title") ?: "",
                        intent.getStringExtra("text") ?: ""
                    )
                    "meal" -> MealCheck.run(app, intent.getStringExtra("channel") ?: "ogle")
                    "weather" -> WeatherCheck.run(app)
                    "news" -> {
                        Store.init(app)
                        if (Store.settings.newsNotif) {
                            val fresh = NewsRepo.refresh(app)
                            if (fresh.isNotEmpty()) {
                                Notifier.show(
                                    app, Notifier.CH_NEWS, 90,
                                    if (fresh.size == 1) "Yeni bölüm duyurusu" else "${fresh.size} yeni bölüm duyurusu",
                                    fresh.joinToString("\n") { it.title }
                                )
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { Scheduler.rescheduleAll(app) } catch (_: Exception) { }
                // Mat Kampüs haberlerinin kontrol zinciri koptuysa yeniden kur
                try { AppNews.schedule(app) } catch (_: Exception) { }
                pending.finish()
            }
        }.start()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val replaced = intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || replaced) {
            Scheduler.rescheduleAll(context)
            AppNews.schedule(context)
            if (replaced) Updater.onReplaced(context)
        }
    }
}
