package com.example.myapplication

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobScheduler
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Geliştiricinin panelden gönderdiği duyuru. kind: "duyuru" ya da "guncelleme" (o zaman version dolu) */
data class Announcement(val id: Long, val title: String, val body: String, val kind: String, val version: String)

/** GitHub'daki son sürüm */
data class AppRelease(val version: String, val url: String, val size: Long, val sha256: String, val notes: String)

/**
 * Duyurular ve yeni sürüm bilgisi. Uygulama kapalıyken de, Ayarlar'da seçilen sıklıkla kendi sunucumuza sorulur
 * (Google hesabı ya da ek kütüphane gerekmez); yeni duyuru varsa bildirim gösterilir.
 */
object AppNews {
    private const val REPO = "Wandering-Trader-Hamti/mat-kampus"
    private const val DOWNLOAD_PREFIX = "https://github.com/$REPO/releases/download/"
    private const val OLD_JOB_ID = 4101 // 3.4.1'deki yarım saatlik iş
    private const val ALARM_CODE = 4102
    private const val RETRY_MIN = 15

    /** Ayarlar'da seçilebilen kontrol sıklıkları (dakika) */
    val CHECK_OPTIONS = listOf(10, 15, 30, 60, 180)

    private var prefs: SharedPreferences? = null

    var installed: String = ""
        private set
    var announcements: List<Announcement> by mutableStateOf(emptyList())
        private set
    var release: AppRelease? by mutableStateOf(null)
        private set
    var checkedAt: Long by mutableStateOf(0L)
        private set
    private var hiddenIds: Set<String> by mutableStateOf(emptySet())
    private var hiddenVersion: String by mutableStateOf("")

    /** Güncelleme penceresi açık mı (bildirime dokununca da açılır) */
    var showUpdate: Boolean by mutableStateOf(false)

    /** Yüklü olandan yeni bir sürüm varsa o */
    val update: AppRelease? get() = release?.takeIf { isNewer(it.version, installed) }

    /** Ana sayfadaki güncelleme kartı: "Sonra" denmediyse */
    val homeUpdate: AppRelease? get() = update?.takeIf { it.version != hiddenVersion }

    /** Ana sayfada gösterilecek, kapatılmamış duyurular */
    val homeAnnouncements: List<Announcement>
        get() = announcements.filter { it.kind != "guncelleme" && it.id.toString() !in hiddenIds }

    fun hide(a: Announcement) {
        hiddenIds = hiddenIds + a.id.toString()
        prefs?.edit()?.putStringSet("hidden", hiddenIds)?.apply()
    }

    fun hideUpdate(version: String) {
        hiddenVersion = version
        prefs?.edit()?.putString("hiddenVersion", version)?.apply()
    }

    /** "3.10.0" > "3.9.2" */
    fun isNewer(a: String, b: String): Boolean {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    @Synchronized
    fun init(ctx: Context) {
        if (prefs != null) return
        val app = ctx.applicationContext
        val p = app.getSharedPreferences("appnews", Context.MODE_PRIVATE)
        installed = app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: ""
        checkedAt = p.getLong("checkedAt", 0L)
        hiddenIds = p.getStringSet("hidden", emptySet())?.toSet() ?: emptySet()
        hiddenVersion = p.getString("hiddenVersion", "") ?: ""
        try {
            p.getString("last", null)?.let { read(JSONObject(it)) }
        } catch (_: Exception) { }
        prefs = p
    }

    private fun read(o: JSONObject) {
        val a = o.optJSONArray("announcements") ?: JSONArray()
        announcements = (0 until a.length()).map { i ->
            val j = a.getJSONObject(i)
            Announcement(j.getLong("id"), j.optString("title"), j.optString("body"), j.optString("kind"), j.optString("version"))
        }
        val r = o.optJSONObject("app")
        release = r?.let {
            AppRelease(it.optString("version"), it.optString("url"), it.optLong("size"), it.optString("sha256"), it.optString("notes"))
        }?.takeIf { it.url.startsWith(DOWNLOAD_PREFIX) } // yalnızca kendi GitHub sayfamızdan indir
    }

    /** Sunucuya sorar, yeni duyuruları bildirir. Engelleyen çağrı; true: cevap alındı. */
    @Synchronized
    fun sync(ctx: Context, minAge: Long = 0L): Boolean {
        val app = ctx.applicationContext
        Store.init(app)
        init(app)
        val p = prefs ?: return false
        if (minAge > 0 && System.currentTimeMillis() - checkedAt in 0 until minAge) return true
        val o = try {
            JSONObject(fetch(Ratings.BASE + "/sync"))
        } catch (_: Exception) {
            // Sunucumuza ulaşılamıyorsa en azından yeni sürümü doğrudan GitHub'dan öğren
            val r = try { fromGitHub() } catch (_: Exception) { null } ?: return false
            JSONObject().put("app", r).put("announcements", JSONArray(announcements.map {
                JSONObject().put("id", it.id).put("title", it.title).put("body", it.body).put("kind", it.kind).put("version", it.version)
            }))
        }
        // Sunucu yeni açıldıysa sürümü henüz bilmiyor olabilir; bildiğimizi koru
        if (o.isNull("app")) release?.let {
            o.put("app", JSONObject().put("version", it.version).put("url", it.url).put("size", it.size)
                .put("sha256", it.sha256).put("notes", it.notes))
        }
        try { read(o) } catch (_: Exception) { return false }
        checkedAt = System.currentTimeMillis()

        val newest = announcements.maxOfOrNull { it.id } ?: 0L
        val known = p.getLong("lastId", -1L)
        val e = p.edit().putString("last", o.toString()).putLong("checkedAt", checkedAt)
            .putLong("lastId", maxOf(newest, known, 0L))
        if (known < 0) {
            // İlk kurulum: eski duyuruları bildirme, ana sayfaya da yığma
            hiddenIds = announcements.map { it.id.toString() }.toSet()
            e.putStringSet("hidden", hiddenIds)
        }
        e.commit() // bildirimden önce yazılsın, aynı duyuru iki kez gelmesin
        if (known >= 0 && Store.settings.appNotif) {
            announcements.filter { it.id > known }.sortedBy { it.id }.forEach { notify(app, it) }
        }
        return true
    }

    private fun notify(app: Context, a: Announcement) {
        val isUpdate = a.kind == "guncelleme"
        if (isUpdate && !isNewer(a.version, installed)) return
        Notifier.show(app, Notifier.CH_APP, 3000 + (a.id % 1000).toInt(), a.title, a.body, openUpdate = isUpdate)
    }

    private fun fromGitHub(): JSONObject? {
        val j = JSONObject(fetch("https://api.github.com/repos/$REPO/releases/latest"))
        val assets = j.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (!a.optString("name").endsWith(".apk", ignoreCase = true)) continue
            return JSONObject().put("version", j.optString("tag_name").removePrefix("v"))
                .put("url", a.optString("browser_download_url")).put("size", a.optLong("size"))
                .put("sha256", a.optString("digest").removePrefix("sha256:")).put("notes", j.optString("body").take(4000))
        }
        return null
    }

    private fun fetch(url: String): String {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 8_000
        con.readTimeout = 10_000
        con.useCaches = false
        con.setRequestProperty("User-Agent", "MatKampus/$installed")
        try {
            return con.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            con.disconnect()
        }
    }

    /** GitHub'daki sürüm notunu düz yazıya çevirir (kurulum bölümü uygulama içinde gereksiz) */
    fun plainNotes(md: String): String =
        md.replace("\r", "").substringBefore("### Kurulum").substringBefore("## Kurulum").lines()
            .map { l -> l.replace("**", "").replace("`", "").replace(Regex("^\\s*#+\\s*"), "").replace(Regex("^\\s*[-*]\\s+"), "• ") }
            .joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()

    /**
     * Sıradaki arka plan kontrolünü kurar. Zaten kuruluysa zamanını değiştirmez; delayMin verilirse baştan kurar.
     * Uyku modunda da çalışan alarm kullanılır (Android bunu en sık 9-10 dakikada bir çaldırır).
     */
    @Synchronized
    fun schedule(ctx: Context, delayMin: Int? = null) {
        val app = ctx.applicationContext
        Store.init(app)
        init(app)
        val p = prefs ?: return
        app.getSystemService(JobScheduler::class.java)?.cancel(OLD_JOB_ID)
        val am = app.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            app, ALARM_CODE, Intent(app, NewsAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!Store.settings.appNotif) {
            am.cancel(pi)
            p.edit().remove("nextCheck").apply()
            return
        }
        val now = System.currentTimeMillis()
        val period = Store.settings.appCheckMin.coerceAtLeast(10) * 60_000L
        val planned = p.getLong("nextCheck", 0L)
        val next = when {
            delayMin != null -> now + delayMin * 60_000L
            planned > now && planned <= now + period -> planned
            else -> now + period
        }
        p.edit().putLong("nextCheck", next).apply()
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        }
    }

    /** Alarm çalınca: önce sıradakini kurar (zincir kopmasın), sonra sorar; internet yoksa daha erken yeniden dener. */
    fun onAlarm(ctx: Context) {
        val period = Store.also { it.init(ctx) }.settings.appCheckMin
        schedule(ctx, period)
        if (!sync(ctx) && period > RETRY_MIN) schedule(ctx, RETRY_MIN)
    }
}

class NewsAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try { AppNews.onAlarm(app) } catch (_: Exception) { }
            pending.finish()
        }.start()
    }
}

/** Yeni sürümü indirip telefonun kendi kurulum penceresini açar. */
object Updater {
    sealed interface State {
        data object Idle : State
        data class Downloading(val progress: Float) : State
        data object Installing : State
        data class Failed(val message: String) : State
    }

    var state: State by mutableStateOf(State.Idle)
        internal set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Synchronized
    fun start(ctx: Context, r: AppRelease) {
        if (state is State.Downloading) return
        state = State.Downloading(0f)
        val app = ctx.applicationContext
        scope.launch {
            state = try {
                val apk = download(app, r)
                install(app, apk, r.version)
                State.Installing
            } catch (e: UpdateException) {
                State.Failed(e.message ?: "")
            } catch (_: java.io.IOException) {
                State.Failed("İndirilemedi. İnternet bağlantını ve boş alanı kontrol edip yeniden dene.")
            } catch (_: Exception) {
                State.Failed("Kurulum başlatılamadı. Yeniden dene.")
            }
        }
    }

    private class UpdateException(msg: String) : Exception(msg)

    private fun dir(ctx: Context) = File(ctx.cacheDir, "guncelleme")

    /** İndirilen eski APK'ları siler */
    fun clean(ctx: Context) { dir(ctx).deleteRecursively() }

    private fun download(ctx: Context, r: AppRelease): File {
        val dir = dir(ctx).apply { mkdirs() }
        val apk = File(dir, "MatKampus-${r.version}.apk")
        // Daha önce tamamı indiyse yeniden indirme
        if (r.sha256.isNotEmpty() && apk.isFile && apk.length() == r.size && sha256(apk) == r.sha256) return apk
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, "indiriliyor")
        val con = URL(r.url).openConnection() as HttpURLConnection
        con.connectTimeout = 15_000
        con.readTimeout = 30_000
        con.setRequestProperty("User-Agent", "MatKampus/${AppNews.installed}")
        val md = MessageDigest.getInstance("SHA-256")
        var done = 0L
        try {
            if (con.responseCode != 200) throw java.io.IOException("HTTP ${con.responseCode}")
            val total = if (r.size > 0) r.size else con.contentLengthLong
            con.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        done += n
                        if (total > 0) state = State.Downloading((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            con.disconnect()
        }
        val hash = md.digest().joinToString("") { "%02x".format(it) }
        if (r.size > 0 && done != r.size || r.sha256.isNotEmpty() && hash != r.sha256) {
            part.delete()
            throw UpdateException("İndirilen dosya eksik ya da bozuk. Yeniden dene.")
        }
        if (!part.renameTo(apk)) throw java.io.IOException("rename")
        return apk
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = i.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Android, imzası farklı ya da daha eski bir APK'yı zaten reddeder; kurulumu kullanıcı onaylar. */
    private fun install(ctx: Context, apk: File, version: String) {
        val info = ctx.packageManager.getPackageArchiveInfo(apk.path, 0)
        if (info == null || info.packageName != ctx.packageName) throw UpdateException("İndirilen dosya Mat Kampüs değil.")
        val pi = ctx.packageManager.packageInstaller
        pi.mySessions.forEach { try { pi.abandonSession(it.sessionId) } catch (_: Exception) { } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(ctx.packageName)
        params.setSize(apk.length())
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            s.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                s.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0) // sonucu sistem ekler
            val done = PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java), flags)
            ctx.getSharedPreferences("appnews", Context.MODE_PRIVATE).edit().putString("installing", version).commit()
            s.commit(done.intentSender)
        }
    }

    /** Güncellemeden sonra: haber ver, inen dosyayı sil */
    fun onReplaced(ctx: Context) {
        val p = ctx.getSharedPreferences("appnews", Context.MODE_PRIVATE)
        val v = p.getString("installing", null)
        AppNews.init(ctx)
        if (v != null && v == AppNews.installed) {
            Notifier.show(ctx, Notifier.CH_APP, 2999, "Mat Kampüs güncellendi", "Sürüm $v kuruldu. Açmak için dokun.")
        }
        p.edit().remove("installing").apply()
        clean(ctx)
    }
}

/** Kurulumun sonucu: onay penceresini açar ya da hatayı gösterir */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                try {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                    Updater.state = Updater.State.Failed("Kurulum penceresi açılamadı. Yeniden dene.")
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.state = Updater.State.Idle
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.state = Updater.State.Idle // vazgeçildi
            PackageInstaller.STATUS_FAILURE_BLOCKED ->
                Updater.state = Updater.State.Failed("Telefon kurulumu engelledi (Play Protect ya da Otomatik Engelleyici olabilir).")
            PackageInstaller.STATUS_FAILURE_STORAGE ->
                Updater.state = Updater.State.Failed("Telefonda yeterli boş alan yok.")
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE, PackageInstaller.STATUS_FAILURE_INVALID ->
                Updater.state = Updater.State.Failed("Bu dosya yüklü uygulamanın üzerine kurulamıyor.")
            else -> Updater.state = Updater.State.Failed("Kurulum tamamlanamadı. Yeniden dene.")
        }
    }
}
