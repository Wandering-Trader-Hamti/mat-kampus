package com.example.myapplication

/** Yama notları. Her yeni sürümde EN ÜSTE eklenir. code = build.gradle'daki versionCode. */
data class Release(val code: Int, val name: String, val date: String, val notes: List<String>)

val CHANGELOG = listOf(
    Release(
        30, "3.0", "15 Aralık 2026", listOf(
            "City ve BAM artık Yemek'te ayrı sekmeler. BAM menüleri yakında",
            "City'ye X Tacos eklendi",
            "China Box'ta nakit fiyatları: yemeğe dokununca o yemeğin, \"Nakit fiyatlarını göster\" ile hepsinin nakit fiyatı görünüyor",
            "Yan menü (hamburger) modunda her sayfada ekranın sol kenarından çekince menü parmağınla birlikte kayarak açılıyor"
        )
    ),
    Release(
        29, "2.9", "8 Aralık 2026", listOf(
            "Koyu tema yenilendi: kartlar zeminden daha net ayrılıyor, yazılar daha okunaklı",
            "City yemeklerini kalbe dokunarak favorilerine ekleyebilir, \"Favorilerim\" ile yalnızca onları görebilirsin",
            "City fiyat listesi sadeleşti: yemeğin yanında tek fiyat (ve varsa menü fiyatı) yazıyor"
        )
    ),
    Release(
        28, "2.8", "8 Aralık 2026", listOf(
            "Ders saati eklerken yer artık kaydırmalı seçiciyle seçiliyor: Derslik, Amfi ya da Online. Derslik ve amfide yalnızca numarayı yazman yeterli",
            "Yan menü (hamburger) kullanırken tanıtım turu artık doğru yerleri gösteriyor",
            "Hava durumunda yağış ihtimalinin yanında beklenen yağış miktarı (mm) da yazıyor",
            "Hava kartına dokununca o günün saat saat tahmini açılıyor",
            "BAM · City sekmesinde City'deki restoranların (China Box, Juicy Burger, Pizza City, Pilavito) menü ve fiyatları: arama, etiketle filtreleme (tavuk, soslu, sulu, vejetaryen…) ve fiyata göre sıralama",
            "Yanlış ya da eksik yemek bilgisini her yemeğin yanındaki bayrakla bildirebilirsin",
            "Ayarlar → Geri bildirim: hata, öneri ya da değerlendirmeni hazır bir mail şablonuyla gönder",
            "Yemekhane: yemek puanlama yakında geliyor"
        )
    ),
    Release(
        27, "2.7", "30 Kasım 2026", listOf(
            "Yemek sekmelerindeki çizgi artık kaydırırken parmakla birlikte akıyor",
            "Yemek ekranına BAM · City sekmesi eklendi (yapım aşamasında)",
            "Uygulama açık kaynak oldu: GitHub sayfasından indirilebilir"
        )
    ),
    Release(
        26, "2.6", "29 Kasım 2026", listOf(
            "Logo son hâlini aldı: geyik yüzü korunarak boynuzlar 90 derece çevrilmiş tek bir büyük, altın sarısı Σ oldu"
        )
    ),
    Release(
        25, "2.5", "29 Kasım 2026", listOf(
            "Logo yenilendi: geyiğin boynuzları artık 90 derece çevrilmiş tek bir büyük Σ işareti"
        )
    ),
    Release(
        24, "2.4", "29 Kasım 2026", listOf(
            "Yeni logo: Hacettepe geyiği, boynuzları yukarı bakan Σ (toplam) işaretlerinden",
            "Yama notları eklendi: neyin değiştiğini buradan takip edebilirsin",
            "Güncellemeden sonraki ilk açılışta yenilikler bir kez gösteriliyor",
            "Yedekleme kısmına \"güncelleme öncesi yedek almanız önerilir\" notu eklendi"
        )
    ),
    Release(
        23, "2.3", "29 Kasım 2026", listOf(
            "Uygulamanın adı Mat Kampüs oldu",
            "Yedekle / Geri yükle: tüm veriler ve günlük fotoğrafları tek dosyada",
            "Uygulama artık başkalarıyla paylaşılabilir; güncellemeler verileri silmeden kurulur"
        )
    ),
    Release(
        22, "2.2", "29 Kasım 2026", listOf(
            "Ders programı widget'ı artık kareli haftalık programı gösteriyor",
            "Bugün widget'ında öğünün tüm menüsü görünüyor",
            "İlk açılışta tanıtım turu (Ayarlar'dan tekrar izlenebilir)",
            "Ders renklerinde renk yelpazesiyle serbest renk seçimi",
            "Emeği geçenler kısmına iletişim adresi"
        )
    ),
    Release(
        21, "2.1", "29 Kasım 2026", listOf(
            "Sekmeler arası kaydırma çok daha akıcı",
            "Ana ekran widget'ları: Bugün ve Ders programı",
            "Yemek menüsü, hava durumu ve duyurular için ayrı güncelleme sıklığı",
            "Okunan duyurulardan \"Yeni\" etiketi kalkıyor",
            "Fırsatlar bölümü kaldırıldı, Kampüs sekmesi Duyurular oldu",
            "Emeği geçenler bölümü"
        )
    ),
    Release(
        20, "2.0", "29 Kasım 2026", listOf(
            "Sekmeler ve öğünler arasında sağa-sola kaydırarak geçiş (Ayarlar'dan kapatılabilir)",
            "Havaya göre ikonlar: güneş, bulut, yağmur, kar tanesi, şimşek…",
            "Günlük: derste işlenen konular ve tahta fotoğrafları",
            "Bölüm duyuruları ve yeni duyuru bildirimi"
        )
    ),
    Release(
        12, "1.2", "29 Kasım 2026", listOf(
            "Favori yemekler ve favori yemek bildirimi",
            "Kaydırılabilir 7 günlük hava durumu",
            "Otomatik güncelleme sıklığı ayarı",
            "Vurgu renginde serbest renk seçimi",
            "Yemek sekmeleri: Kahvaltı · Öğle · Akşam · Vegan"
        )
    ),
    Release(
        11, "1.1", "29 Kasım 2026", listOf(
            "Sade çizgi ikonlar, yeni renkler ve AMOLED tema",
            "Kareli haftalık ders programı ve aylık takvim",
            "Yemekhane açılış-kapanış saatleri",
            "Hava durumu ve yağmur / kar / ayaz uyarıları",
            "Yemek bildirimi öğün açılmadan önce geliyor",
            "Alt menü ya da yan (☰) menü seçimi"
        )
    ),
    Release(
        1, "1.0", "29 Kasım 2026", listOf(
            "İlk sürüm: ders programı, Beytepe yemekhane menüsü, sınav takvimi ve hatırlatıcılar, karanlık mod"
        )
    )
)
