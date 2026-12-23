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
        43, "3.4.2", "23 Aralık 2026", listOf(
            "[yeni] Mat Kampüs bildirimlerinin kaç dakikada bir kontrol edileceğini seçebilirsin: 10 dk, 15 dk, 30 dk, 1 saat ya da 3 saat (Ayarlar → Uygulama güncellemesi)",
            "[düzeltme] Bildirimler telefon uykudayken de, uygulamayı açmadan geliyor"
        )
    ),
    Release(
        42, "3.4.1", "23 Aralık 2026", listOf(
            "[yeni] Uygulama artık kendi içinden güncelleniyor: yeni sürüm çıkınca ana sayfada görünür, \"Güncelle\"ye basman yeter",
            "[yeni] Yeni sürüm ve önemli haberler bildirim olarak geliyor (Ayarlar → Uygulama güncellemesi'nden kapatabilirsin)"
        )
    ),
    Release(
        41, "3.4.0", "23 Aralık 2026", listOf(
            "[yeni] Alerjenler artık adıyla yazıyor (Gluten, Süt, Yumurta…); Yemek sayfasındaki \"Alerjen listesi\" bütün kodları açıklıyor",
            "[yeni] City'de yıldıza göre sıralama ve yıldız filtresi (puanlananlar, 3 ve üstü, 4 ve üstü)",
            "[yeni] Yemek kartlarında Mat Kampüs ortalaması yıldız çubuğuyla görünüyor; solda \"Senin değerlendirmen\" yazıyor",
            "[güncelleme] Yemek puanları kaç olursa olsun sarı; Mat Kampüs yıldızları büyük, yemekhane sitesinin puanı küçük",
            "[güncelleme] Yemek sayfasında ve \"Bugün\" widget'ında yemek yazıları büyüdü"
        )
    ),
    Release(
        40, "3.3.4", "21 Aralık 2026", listOf(
            "[güncelleme] \"Bugün\" widget'ı: menü sığmayınca yemekler yan yana yazılmıyor, yazı boyutu küçülüyor",
            "[yeni] Geri bildirimde \"Cihaz ve sürüm bilgisini ekle\" düğmesi: basarsan bilgi mesajına eklenir, basmazsan cihaz bilgisi gönderilmez"
        )
    ),
    Release(
        39, "3.3.3", "21 Aralık 2026", listOf(
            "[yeni] Ayarlar → Değerlendirmelerim: verdiğin bütün puanları ve yazdığın yorumları gör, dokunarak düzenle ya da sil",
            "[yeni] Hata bildirimi ve geri bildirim artık uygulamanın içinden doğrudan gönderiliyor; mail uygulaması gerekmiyor (internet yoksa sonra gönderilir)",
            "[güncelleme] City yemeklerinin altında da yemekhanedeki gibi yıldızlar ve Mat Kampüs puanı görünüyor",
            "[güncelleme] Puanını gönderince ya da silince puan sayfası kapanıp yemek listesine dönülüyor",
            "[güncelleme] Aşağı çekip yenileme artık yalnızca puanları yeniliyor; menü eskisi gibi kendi düzeninde güncelleniyor",
            "[düzeltme] \"Bugün\" widget'ında menü sığmayınca yarım kalıyordu; artık widget'ın boyutuna göre sıkıştırılıyor"
        )
    ),
    Release(
        38, "3.3.2", "21 Aralık 2026", listOf(
            "[yeni] City yemeklerini de puanlayıp yorum yazabilirsin: her yemeğin sağ altındaki yıldıza dokun (her yemeğe bir puan, istediğin zaman değiştirirsin)",
            "[yeni] Yemekhane ve City'de ekranı aşağı çekince puanlar yenileniyor (yemekhanede bugünün menüsü de)",
            "[düzeltme] Puan ve yorum sayfasında aşağı kaydırınca sayfanın yukarı zıplayıp takılması düzeltildi; sayfa artık tam ekran açılıyor"
        )
    ),
    Release(
        37, "3.3.1", "21 Aralık 2026", listOf(
            "[yeni] Yemeğe dokununca puan sayfası açılıyor: \"Yemeği yedin mi?\" sorusunu kaydırmalı Yedim / Yemedim seçiciyle cevapla",
            "[yeni] Yorum yazabilirsin (en fazla 300 karakter); yorumlar isimsiz görünür",
            "[yeni] Yemedim dersen yıldız vermezsin ama neden almadığını yazabilirsin; ortalamaya yalnızca yiyenlerin puanı girer",
            "[yeni] Öne çıkan yorumlar: en yüksek ve en düşük puan verenlerin en yeni yorumları; \"Tüm yorumlar\" ile hepsi, en yeniden eskiye",
            "[yeni] Puan dağılımı: kaç kişinin kaç yıldız verdiği bar olarak görünüyor",
            "[yeni] Uygunsuz yorumu bayrakla bildirebilirsin; birkaç kişi bildirince yorum gizlenir",
            "[güncelleme] Kart altındaki yıldızlar artık puan sayfasını açıyor; yorum sayısı da görünüyor"
        )
    ),
    Release(
        36, "3.3.0", "21 Aralık 2026", listOf(
            "[yeni] Yemek puanlama: yemekhanedeki her yemeği altındaki yıldızlarla 1-5 arası puanla",
            "[yeni] Mat Kampüs puanı: her yemeğin altında uygulamayı kullananların ortalaması ve oy sayısı görünür",
            "[yeni] Bugünün ve son 7 günün yemeklerini puanlayabilirsin; aynı yıldıza tekrar basınca puanın geri alınır",
            "[güncelleme] Puanlar hesapsız ve isimsiz; internet yokken verdiğin puan telefonda bekler, bağlantı gelince gönderilir",
            "[güncelleme] Tanıtıma puanlama adımı eklendi; \"Yakında: yemek puanlama\" notu kaldırıldı"
        )
    ),
    Release(
        35, "3.2.0", "19 Aralık 2026", listOf(
            "[güncelleme] Pizza City: orta boy pizzalar (8 çeşit) ve fiyatları eklendi",
            "[güncelleme] Quatro Cafe tostlarının tamamı eklendi: bazlama tostlar, Ayvalık tostu ve kumru",
            "[yeni] Quattro Pastane: simit, poğaça, açma, sigara böreği ve gözleme",
            "[güncelleme] Pizza City içecek menüsü eklendi (çay, kahveler, soğuk içecekler)",
            "[yeni] Yeni etiket: Pizza"
        )
    ),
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
