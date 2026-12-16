package com.example.myapplication

/**
 * Yama notları. Her yeni sürümde EN ÜSTE eklenir. code = build.gradle'daki versionCode (her seferinde +1).
 * Sürüm adı X.Y.Z: yeni özellik getiren gün Y artar (3.2.0), aynı sürüm üzerindeki düzeltmeler Z'yi artırır (3.1.1, 3.1.2).
 */
data class Release(val code: Int, val name: String, val date: String, val notes: List<String>)

/** Yama notu etiketleri. Not başında "[yeni] ", "[düzeltme] " ya da "[güncelleme] " yazılır. */
enum class NoteKind(val label: String) {
    YENI("Yenilik"), DUZELTME("Hata düzeltme"), GUNCELLEME("Güncelleme")
}

private val TAG_RE = Regex("""^\[(yeni|düzeltme|güncelleme)]\s*""", RegexOption.IGNORE_CASE)

/** Notu (etiket, metin) olarak ayırır; eski etiketsiz notlarda etiketi metinden tahmin eder. */
fun parseNote(n: String): Pair<NoteKind, String> {
    TAG_RE.find(n)?.let { m ->
        val kind = when (m.groupValues[1].lowercase()) {
            "yeni" -> NoteKind.YENI
            "düzeltme" -> NoteKind.DUZELTME
            else -> NoteKind.GUNCELLEME
        }
        return kind to n.substring(m.range.last + 1)
    }
    val t = n.lowercase()
    val kind = when {
        "düzelt" in t || "doğru yer" in t || "takılmıyor" in t || "artık siliniyor" in t -> NoteKind.DUZELTME
        t.startsWith("yeni") || "eklendi" in t || "yeni " in t || "artık" in t && "ekle" in t -> NoteKind.YENI
        else -> NoteKind.GUNCELLEME
    }
    return kind to n
}

val CHANGELOG = listOf(
    Release(
        34, "3.1.3", "17 Aralık 2026", listOf(
            "[yeni] Yama notlarında her değişikliğin yanında etiketi var: Yenilik, Hata düzeltme ya da Güncelleme"
        )
    ),
    Release(
        33, "3.1.2", "17 Aralık 2026", listOf(
            "[düzeltme] Yan menü sağdaysa sayfalar da aynalanıyor: Ana Sayfa'da sola çekmek menüyü açar, sağa çekmek diğer sekmelere geçer; ikisi artık çakışmıyor",
            "[güncelleme] Bütçe barı varsayılan olarak tek parça ve kullanıma göre yeşil, sarı ya da kırmızı; \"Durum / Renkli\" düğmesiyle her yemeğin ayrı renkte göründüğü görünüme geçebilirsin",
            "[yeni] Harcamalar listesinde her yemeğin limitten aldığı pay küçük bir bar olarak görünüyor"
        )
    ),
    Release(
        32, "3.1.1", "17 Aralık 2026", listOf(
            "[düzeltme] Duyurular: sitedeki en yeni duyurular (ör. mazeret sınav tarihleri) artık geliyor",
            "[güncelleme] Yemekhane menüsünde yalnızca \"Yedim\" kaldı; sepet City için",
            "[güncelleme] Tanıtım turu yenilendi: Yemek sekmeleri, City ve Bütçe dahil (Ayarlar'dan tekrar açılabilir)",
            "[güncelleme] Yan menü Ana Sayfa'da ekranın herhangi bir yerinden çekince de açılıyor"
        )
    ),
    Release(
        31, "3.1.0", "16 Aralık 2026", listOf(
            "[yeni] Yemek bütçesi! Yemek'teki Bütçe sekmesinde günlük, haftalık ya da aylık limit belirle; bar ne kadarını kullandığını, altındaki liste hangi yemeğin ne kadar yer kapladığını gösterir (tarihe ya da fiyata göre)",
            "[yeni] Yemekhane menüsünde \"Yedim\": öğün fiyatı ödeme şekline göre bütçenden düşer (Yapı Kredi 56 ₺, Joker kart 70 ₺, yemek burslu 0 ₺)",
            "[yeni] City yemeklerinde \"Sepete ekle\" ve \"Yedim\" var; sepettekileri tek dokunuşla yiyebilir, \"Son yediklerini ekle\" ile her gün aynı menüyü hızlıca ekleyebilirsin",
            "[güncelleme] Yan menü yeniden yazıldı: kenara kadar gitmeden çekince açılıyor, parmağını akıcı şekilde takip ediyor ve sağdan ya da soldan açılabiliyor (Ayarlar → Menü)",
            "[yeni] Emeği geçenler'e Lamby's eklendi"
        )
    ),
    Release(
        30, "3.0", "15 Aralık 2026", listOf(
            "[güncelleme] City ve BAM artık Yemek'te ayrı sekmeler. BAM menüleri yakında",
            "[yeni] City'ye X Tacos eklendi",
            "[yeni] China Box'ta nakit fiyatları: yemeğe dokununca o yemeğin, \"Nakit fiyatlarını göster\" ile hepsinin nakit fiyatı görünüyor",
            "[güncelleme] Yan menü (hamburger) modunda her sayfada ekranın sol kenarından çekince menü parmağınla birlikte kayarak açılıyor"
        )
    ),
    Release(
        29, "2.9", "8 Aralık 2026", listOf(
            "[güncelleme] Koyu tema yenilendi: kartlar zeminden daha net ayrılıyor, yazılar daha okunaklı",
            "[yeni] City yemeklerini kalbe dokunarak favorilerine ekleyebilir, \"Favorilerim\" ile yalnızca onları görebilirsin",
            "[güncelleme] City fiyat listesi sadeleşti: yemeğin yanında tek fiyat (ve varsa menü fiyatı) yazıyor"
        )
    ),
    Release(
        28, "2.8", "8 Aralık 2026", listOf(
            "[yeni] Ders saati eklerken yer artık kaydırmalı seçiciyle seçiliyor: Derslik, Amfi ya da Online. Derslik ve amfide yalnızca numarayı yazman yeterli",
            "[düzeltme] Yan menü (hamburger) kullanırken tanıtım turu artık doğru yerleri gösteriyor",
            "[yeni] Hava durumunda yağış ihtimalinin yanında beklenen yağış miktarı (mm) da yazıyor",
            "[yeni] Hava kartına dokununca o günün saat saat tahmini açılıyor",
            "[yeni] BAM · City sekmesinde City'deki restoranların (China Box, Juicy Burger, Pizza City, Pilavito) menü ve fiyatları: arama, etiketle filtreleme (tavuk, soslu, sulu, vejetaryen…) ve fiyata göre sıralama",
            "[yeni] Yanlış ya da eksik yemek bilgisini her yemeğin yanındaki bayrakla bildirebilirsin",
            "[yeni] Ayarlar → Geri bildirim: hata, öneri ya da değerlendirmeni hazır bir mail şablonuyla gönder",
            "[güncelleme] Yemekhane: yemek puanlama yakında geliyor"
        )
    ),
    Release(
        27, "2.7", "30 Kasım 2026", listOf(
            "[güncelleme] Yemek sekmelerindeki çizgi artık kaydırırken parmakla birlikte akıyor",
            "[yeni] Yemek ekranına BAM · City sekmesi eklendi (yapım aşamasında)",
            "[güncelleme] Uygulama açık kaynak oldu: GitHub sayfasından indirilebilir"
        )
    ),
    Release(
        26, "2.6", "29 Kasım 2026", listOf(
            "[güncelleme] Logo son hâlini aldı: geyik yüzü korunarak boynuzlar 90 derece çevrilmiş tek bir büyük, altın sarısı Σ oldu"
        )
    ),
    Release(
        25, "2.5", "29 Kasım 2026", listOf(
            "[güncelleme] Logo yenilendi: geyiğin boynuzları artık 90 derece çevrilmiş tek bir büyük Σ işareti"
        )
    ),
    Release(
        24, "2.4", "29 Kasım 2026", listOf(
            "[yeni] Yeni logo: Hacettepe geyiği, boynuzları yukarı bakan Σ (toplam) işaretlerinden",
            "[yeni] Yama notları eklendi: neyin değiştiğini buradan takip edebilirsin",
            "[yeni] Güncellemeden sonraki ilk açılışta yenilikler bir kez gösteriliyor",
            "[güncelleme] Yedekleme kısmına \"güncelleme öncesi yedek almanız önerilir\" notu eklendi"
        )
    ),
    Release(
        23, "2.3", "29 Kasım 2026", listOf(
            "[güncelleme] Uygulamanın adı Mat Kampüs oldu",
            "[yeni] Yedekle / Geri yükle: tüm veriler ve günlük fotoğrafları tek dosyada",
            "[güncelleme] Uygulama artık başkalarıyla paylaşılabilir; güncellemeler verileri silmeden kurulur"
        )
    ),
    Release(
        22, "2.2", "29 Kasım 2026", listOf(
            "[güncelleme] Ders programı widget'ı artık kareli haftalık programı gösteriyor",
            "[güncelleme] Bugün widget'ında öğünün tüm menüsü görünüyor",
            "[yeni] İlk açılışta tanıtım turu (Ayarlar'dan tekrar izlenebilir)",
            "[yeni] Ders renklerinde renk yelpazesiyle serbest renk seçimi",
            "[güncelleme] Emeği geçenler kısmına iletişim adresi"
        )
    ),
    Release(
        21, "2.1", "29 Kasım 2026", listOf(
            "[düzeltme] Sekmeler arası kaydırma çok daha akıcı",
            "[yeni] Ana ekran widget'ları: Bugün ve Ders programı",
            "[yeni] Yemek menüsü, hava durumu ve duyurular için ayrı güncelleme sıklığı",
            "[düzeltme] Okunan duyurulardan \"Yeni\" etiketi kalkıyor",
            "[güncelleme] Fırsatlar bölümü kaldırıldı, Kampüs sekmesi Duyurular oldu",
            "[yeni] Emeği geçenler bölümü"
        )
    ),
    Release(
        20, "2.0", "29 Kasım 2026", listOf(
            "[yeni] Sekmeler ve öğünler arasında sağa-sola kaydırarak geçiş (Ayarlar'dan kapatılabilir)",
            "[yeni] Havaya göre ikonlar: güneş, bulut, yağmur, kar tanesi, şimşek…",
            "[yeni] Günlük: derste işlenen konular ve tahta fotoğrafları",
            "[yeni] Bölüm duyuruları ve yeni duyuru bildirimi"
        )
    ),
    Release(
        12, "1.2", "29 Kasım 2026", listOf(
            "[yeni] Favori yemekler ve favori yemek bildirimi",
            "[yeni] Kaydırılabilir 7 günlük hava durumu",
            "[yeni] Otomatik güncelleme sıklığı ayarı",
            "[yeni] Vurgu renginde serbest renk seçimi",
            "[güncelleme] Yemek sekmeleri: Kahvaltı · Öğle · Akşam · Vegan"
        )
    ),
    Release(
        11, "1.1", "29 Kasım 2026", listOf(
            "[güncelleme] Sade çizgi ikonlar, yeni renkler ve AMOLED tema",
            "[güncelleme] Kareli haftalık ders programı ve aylık takvim",
            "[yeni] Yemekhane açılış-kapanış saatleri",
            "[yeni] Hava durumu ve yağmur / kar / ayaz uyarıları",
            "[güncelleme] Yemek bildirimi öğün açılmadan önce geliyor",
            "[yeni] Alt menü ya da yan (☰) menü seçimi"
        )
    ),
    Release(
        1, "1.0", "29 Kasım 2026", listOf(
            "[yeni] İlk sürüm: ders programı, Beytepe yemekhane menüsü, sınav takvimi ve hatırlatıcılar, karanlık mod"
        )
    )
)
