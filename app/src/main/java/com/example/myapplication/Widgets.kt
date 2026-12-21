package com.example.myapplication

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/** Ana ekran widget'larını çizer. Veriler telefonda kayıtlı olandan okunur, internet gerekmez. */
object Widgets {
    fun updateAll(ctx: Context) {
        val app = ctx.applicationContext
        try {
            val mgr = AppWidgetManager.getInstance(app)
            val today = mgr.getAppWidgetIds(ComponentName(app, TodayWidget::class.java))
            if (today.isNotEmpty()) renderToday(app, mgr, today)
            val sched = mgr.getAppWidgetIds(ComponentName(app, ScheduleWidget::class.java))
            if (sched.isNotEmpty()) renderSchedule(app, mgr, sched)
        } catch (_: Exception) {
        }
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 10,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun init(ctx: Context) {
        Store.init(ctx)
        MenuRepo.init(ctx)
        WeatherRepo.init(ctx)
    }

    private fun nowMin(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

    /** Her widget kendi boyutuna göre çizilir (menü sığmazsa sıkıştırılır) */
    fun renderToday(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        init(ctx)
        ids.forEach { renderTodayOne(ctx, mgr, it) }
    }

    /** Menüye kalan yükseklik (dp): widget yüksekliğinden üstteki sabit kısımlar (tarih, hava, ders, başlıklar) çıkar */
    private fun mealHeightDp(mgr: AppWidgetManager, id: Int): Float {
        val o = mgr.getAppWidgetOptions(id)
        // Dikey ekranda kullanılabilir yükseklik MAX_HEIGHT'tır
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            .takeIf { it > 0 } ?: o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        val fixed = 152 * fontScale()    // dp: kenar boşlukları + üst satır + çizgi + ders + yemek başlığı
        return (h - fixed).coerceAtLeast(20f)
    }

    private fun fontScale() = 1f.coerceAtLeast(android.content.res.Resources.getSystem().configuration.fontScale)

    /** n satırın sığacağı yazı boyutu (sp): normalde 14, sığmazsa küçülür (en az 10) */
    private fun mealTextSp(heightDp: Float, n: Int): Float {
        // 1 sp yazı ≈ 1.43 dp satır (14 sp → 20 dp, satır arası dahil)
        val fit = heightDp / (n.coerceAtLeast(1) * 1.43f * fontScale())
        return fit.coerceIn(10f, 14f)
    }

    private fun renderTodayOne(ctx: Context, mgr: AppWidgetManager, id: Int) {
        val today = LocalDate.now()
        val key = today.toString()
        val now = nowMin()
        val v = RemoteViews(ctx.packageName, R.layout.widget_today)
        v.setOnClickPendingIntent(R.id.w_root, openApp(ctx))

        v.setTextViewText(R.id.w_date, "${GUN[today.dayOfWeek.value - 1]}, ${today.dayOfMonth} ${AY[today.monthValue - 1]}")

        // Hava
        val w = WeatherRepo.now
        val d = WeatherRepo.day(key)
        if (w != null && d != null) {
            v.setTextViewText(R.id.w_temp, "${w.temp.roundToInt()}°")
            v.setTextViewText(
                R.id.w_weather,
                "${WeatherRepo.label(w.code)} · ${d.max.roundToInt()}°/${d.min.roundToInt()}°" +
                    if (d.rainProb >= 30) " · yağış %${d.rainProb}" else ""
            )
        } else {
            v.setTextViewText(R.id.w_temp, "")
            v.setTextViewText(R.id.w_weather, "Hava durumu yok")
        }

        // Ders
        val todays = Store.slots.filter { it.day == today.dayOfWeek.value }.sortedBy { it.start }
        val live = todays.firstOrNull { it.start <= now && now < it.end }
        val next = todays.firstOrNull { it.start > now }
        val (label, text) = when {
            live != null -> "ŞU AN" to slotText(live)
            next != null -> "SIRADAKİ" to slotText(next)
            todays.isNotEmpty() -> "DERSLER" to "Bugünkü dersler bitti"
            else -> {
                val n = (1..7).map { today.plusDays(it.toLong()) }.firstNotNullOfOrNull { dd ->
                    Store.slots.filter { it.day == dd.dayOfWeek.value }.minByOrNull { it.start }?.let { dd to it }
                }
                "DERSLER" to (if (n != null) "Bugün ders yok · ${GUN_KISA[n.first.dayOfWeek.value - 1]} ${slotText(n.second)}" else "Bugün ders yok")
            }
        }
        v.setTextViewText(R.id.w_class_label, label)
        v.setTextViewText(R.id.w_class, text)

        // Yemek
        val lunch = MenuRepo.hours(key, "ogle")
        val svc = if (now >= lunch.second) "aksam" else "ogle"
        val (open, close) = MenuRepo.hours(key, svc)
        val service = MenuRepo.days[key]?.services?.get(svc)
        v.setTextViewText(R.id.w_meal_label, (if (svc == "aksam") "AKŞAM YEMEĞİ" else "ÖĞLE YEMEĞİ") + " · ${hm(open)}–${hm(close)}")
        val mealH = mealHeightDp(mgr, id)
        v.setTextViewText(
            R.id.w_meal,
            when {
                service == null -> "Menü indirilmedi"
                service.dishes.isEmpty() -> "Bugün menü yok"
                else -> {
                    val all = service.dishes.map { it to "" }.toMutableList()
                    if (svc == "ogle") {
                        MenuRepo.days[key]?.services?.get("vegan")?.dishes?.firstOrNull { it.isMain }
                            ?.let { all.add(it.copy(category = "") to "Vegan: ") }
                    }
                    // Sığmıyorsa yazı küçülür; en küçük boyutta da sığmıyorsa vegan satırı çıkar
                    val list = if (all.last().second.isNotEmpty() && mealH / (all.size * 1.43f * fontScale()) < 10f) all.dropLast(1) else all
                    val sp = mealTextSp(mealH, list.size)
                    v.setTextViewTextSize(R.id.w_meal, android.util.TypedValue.COMPLEX_UNIT_SP, sp)
                    v.setInt(R.id.w_meal, "setMaxLines", list.size)
                    val sb = android.text.SpannableStringBuilder()
                    list.forEach { (d, prefix) ->
                        if (sb.isNotEmpty()) sb.append("\n")
                        val start = sb.length
                        sb.append(prefix + (if (Store.isFavorite(d.name)) "♥ " else "") + d.name)
                        if (d.isMain) {
                            sb.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, sb.length, 0)
                        }
                        MenuRepo.displayRating(d, key)?.let { r -> sb.append(" ★" + fmt1(r.first)) }
                    }
                    sb
                }
            }
        )
        mgr.updateAppWidget(id, v)
    }

    private fun slotText(s: Slot): String {
        val c = Store.course(s.courseId)
        val room = if (s.room.isNotBlank()) " · ${s.room}" else ""
        return "${hm(s.start)} ${c?.name ?: "Ders"}$room"
    }

    fun renderSchedule(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        init(ctx)
        ids.forEach { id ->
            val v = RemoteViews(ctx.packageName, R.layout.widget_schedule)
            v.setOnClickPendingIntent(R.id.w_root, openApp(ctx))
            try {
                v.setImageViewBitmap(R.id.w_grid, drawWeek(ctx, mgr, id))
            } catch (_: Exception) {
            }
            mgr.updateAppWidget(id, v)
        }
    }

    /** Uygulamadaki kareli haftalık programın aynısını resim olarak çizer. */
    private fun drawWeek(ctx: Context, mgr: AppWidgetManager, id: Int): android.graphics.Bitmap {
        val o = mgr.getAppWidgetOptions(id)
        val dens = ctx.resources.displayMetrics.density
        val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260).coerceAtLeast(160) - 20
        val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 260).coerceAtLeast(120) - 20
        var w = wDp * dens
        var h = hDp * dens
        val maxPx = 1_400_000f
        val k = if (w * h > maxPx) kotlin.math.sqrt(maxPx / (w * h)) else 1f
        w *= k; h *= k
        val u = dens * k // 1dp kaç piksel
        val bmp = android.graphics.Bitmap.createBitmap(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)

        val textCol = ctx.getColor(R.color.widget_text)
        val dimCol = ctx.getColor(R.color.widget_text_dim)
        val lineCol = ctx.getColor(R.color.widget_divider)
        val accent = ctx.getColor(R.color.widget_accent)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val tp = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG)

        val slots = Store.slots
        val days = when {
            slots.any { it.day == 7 } -> (1..7).toList()
            slots.any { it.day == 6 } -> (1..6).toList()
            else -> (1..5).toList()
        }
        var gs = 8 * 60 + 30
        slots.minOfOrNull { it.start }?.let { if (it < gs) gs = it - it % 30 }
        var ge = 17 * 60 + 30
        slots.maxOfOrNull { it.end }?.let { if (it > ge) ge = it + (30 - it % 30) % 30 }

        val left = 30 * u
        val top = 18 * u
        val colW = (w - left) / days.size
        val gridH = h - top
        val perMin = gridH / (ge - gs)
        val today = LocalDate.now().dayOfWeek.value
        val now = nowMin()

        // Gün başlıkları
        tp.textSize = 11 * u
        tp.textAlign = android.graphics.Paint.Align.CENTER
        days.forEachIndexed { i, d ->
            val isToday = d == today
            tp.color = if (isToday) accent else dimCol
            tp.isFakeBoldText = isToday
            c.drawText(GUN_KISA[d - 1], left + colW * i + colW / 2, top - 6 * u, tp)
            if (isToday) {
                p.color = accent; p.alpha = 26
                c.drawRoundRect(left + colW * i + 1.5f * u, top, left + colW * (i + 1) - 1.5f * u, h, 8 * u, 8 * u, p)
            }
        }
        // Saat çizgileri
        tp.isFakeBoldText = false
        tp.textSize = 8.5f * u
        tp.textAlign = android.graphics.Paint.Align.LEFT
        tp.color = dimCol
        p.color = lineCol; p.alpha = 255; p.strokeWidth = 1f
        var t = (gs until ge).firstOrNull { it % 60 == 40 } ?: gs
        while (t < ge) {
            val y = top + (t - gs) * perMin
            c.drawLine(left, y, w, y, p)
            c.drawText(hm(t), 0f, y + 3 * u, tp)
            t += 60
        }
        // Dersler
        days.forEachIndexed { i, d ->
            slots.filter { it.day == d }.forEach { sl ->
                val course = Store.course(sl.courseId)
                val x0 = left + colW * i + 1.5f * u
                val x1 = left + colW * (i + 1) - 1.5f * u
                val y0 = top + (sl.start - gs) * perMin + 1.5f * u
                val y1 = top + (sl.end - gs) * perMin - 1.5f * u
                p.color = courseColorArgb(course?.color ?: 0)
                p.alpha = if (d == today && sl.end <= now) 120 else 255
                c.drawRoundRect(x0, y0, x1, y1, 6 * u, 6 * u, p)
                val pad = 4 * u
                val innerW = (x1 - x0 - 2 * pad).toInt()
                if (innerW > 4) {
                    tp.color = android.graphics.Color.WHITE
                    tp.textSize = 9.5f * u
                    tp.isFakeBoldText = true
                    val lineH = tp.fontSpacing
                    val maxLines = (((y1 - y0 - 2 * pad) / lineH).toInt()).coerceAtLeast(1)
                    val nameLines = if (sl.room.isNotBlank() && maxLines >= 3) maxLines - 1 else maxLines
                    val name = course?.name ?: "Ders"
                    val lay = android.text.StaticLayout.Builder.obtain(name, 0, name.length, tp, innerW)
                        .setMaxLines(nameLines).setEllipsize(android.text.TextUtils.TruncateAt.END)
                        .setIncludePad(false).build()
                    c.save()
                    c.clipRect(x0, y0, x1, y1)
                    c.translate(x0 + pad, y0 + pad)
                    lay.draw(c)
                    if (sl.room.isNotBlank() && maxLines >= 3) {
                        tp.isFakeBoldText = false
                        tp.textSize = 8.5f * u
                        tp.alpha = 220
                        val room = android.text.TextUtils.ellipsize(sl.room, tp, innerW.toFloat(), android.text.TextUtils.TruncateAt.END).toString()
                        c.drawText(room, 0f, lay.height + tp.textSize, tp)
                        tp.alpha = 255
                    }
                    c.restore()
                }
            }
        }
        // Şu anki saat çizgisi
        val ti = days.indexOf(today)
        if (ti >= 0 && now in gs until ge) {
            val y = top + (now - gs) * perMin
            p.color = accent; p.alpha = 255; p.strokeWidth = 2 * u
            c.drawLine(left + colW * ti, y, left + colW * (ti + 1), y, p)
            c.drawCircle(left + colW * ti + 2 * u, y, 3 * u, p)
        }
        if (slots.isEmpty()) {
            tp.color = dimCol
            tp.textSize = 12 * u
            tp.textAlign = android.graphics.Paint.Align.CENTER
            tp.isFakeBoldText = false
            c.drawText("Ders programı boş", w / 2, top + gridH / 2, tp)
        }
        return bmp
    }

    private fun courseColorArgb(i: Int): Int {
        val pal = intArrayOf(
            0xFF4C7DF0.toInt(), 0xFF8E6CEF.toInt(), 0xFF1FA6A0.toInt(), 0xFF3DA35D.toInt(),
            0xFFE0577D.toInt(), 0xFFE5A630.toInt(), 0xFF3BA7E0.toInt(), 0xFF6B7280.toInt()
        )
        return if (i < 0) i else pal[i % pal.size]
    }
}

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Widgets.renderToday(context, appWidgetManager, appWidgetIds)
    }

    // Widget yeniden boyutlandırılınca menü yeni boyuta göre sığdırılır
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        Widgets.renderToday(context, appWidgetManager, intArrayOf(appWidgetId))
    }
}

class ScheduleWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Widgets.renderSchedule(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        Widgets.renderSchedule(context, appWidgetManager, intArrayOf(appWidgetId))
    }
}
