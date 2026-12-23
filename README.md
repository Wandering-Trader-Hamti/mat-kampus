<p align="center">
  <img src="docs/logo.png" width="140" alt="Mat Kampüs logosu">
</p>

<h1 align="center">Mat Kampüs</h1>

<p align="center">
  Hacettepe Üniversitesi Matematik Bölümü öğrencileri için kampüs asistanı.<br>
  Ders programı, Beytepe yemekhane menüsü, sınav takvimi, hava durumu ve bölüm duyuruları tek uygulamada.
</p>

<p align="center">
  <a href="../../releases/latest"><b>⬇️ Son sürümü indir (APK)</b></a>
</p>

---

## Özellikler

- **Ana sayfa:** günün özeti: hava durumu, bugünkü dersler, yemekhane menüsü, yaklaşan sınavlar
- **Ders programı:** kareli haftalık program, dersten önce hatırlatma
- **Yemekhane:** Beytepe kahvaltı / öğle / akşam / vegan menüsü, kalori, alerjen, puanlar, açılış-kapanış saatleri; favori yemek bildirimi
- **Takvim:** sınav, ödev ve hatırlatıcılar; sınavdan bir gün önce ve o sabah bildirim
- **Günlük:** derste işlenen konular ve tahta fotoğrafları
- **Duyurular:** Matematik Bölümü duyuruları, yeni duyuru bildirimi
- **City:** City yemek alanındaki restoranların menü ve fiyatları; arama, etiket filtresi (tavuk, soslu, vejetaryen…), fiyata göre sıralama, favoriler
- **Hava durumu:** Beytepe için 7 günlük ve saat saat tahmin; yağmur, kar ve ayaz uyarısı
- **Widget'lar:** "Bugün" ve kareli "Ders programı" ana ekran widget'ları
- Açık / koyu / AMOLED tema, özel vurgu rengi, alt menü ya da yan menü
- Yedekle / geri yükle
- Uygulama içinden geri bildirim ve hata bildirimi (hazır mail şablonuyla)

## Kurulum

1. [Releases](../../releases/latest) sayfasından en yeni `MatKampus….apk` dosyasını indir.
2. Dosyayı aç. Telefon "bilinmeyen kaynaklardan yükleme" izni isterse ver.
3. Play Protect "tanınmayan uygulama" uyarısı gösterebilir; uygulama Play Store'da olmadığı için normaldir, **Yine de yükle** de.

3.4.1'den sonraki sürümler uygulamanın içinden güncellenir: yeni sürüm çıkınca ana sayfadaki **Güncelle**'ye bas (ya da **Ayarlar → Uygulama güncellemesi**). Daha eski bir sürümden geçerken APK'yı bir kez buradan indirip üzerine kur; verilerin silinmez. Yine de güncellemeden önce **Ayarlar → Yedekleme → Yedek oluştur** önerilir.

## Gizlilik

- Hesap yok, giriş yok, reklam yok, analiz/izleme yok.
- Girdiğin her şey (program, notlar, fotoğraflar) yalnızca **telefonunda** saklanır; hiçbir sunucuya gönderilmez.
- Uygulama internetten yalnızca herkese açık verileri **okur**:
  - Yemek menüsü: [beslenme.hacettepe.edu.tr](https://beslenme.hacettepe.edu.tr)
  - Bölüm duyuruları: [mat.hacettepe.edu.tr](https://mat.hacettepe.edu.tr)
  - Hava durumu: [Open-Meteo](https://open-meteo.com)

Mat Kampüs, Hacettepe Üniversitesi'nin resmî uygulaması değildir.

## Geliştirme

Kotlin + Jetpack Compose (Material 3), ek kütüphane kullanılmadan yazıldı.

1. Depoyu klonla ve [Android Studio](https://developer.android.com/studio) ile aç.
2. Telefonunu USB hata ayıklama açık şekilde bağla, **Run**'a bas.

İmzalama anahtarı depoda yoktur; kendi derlemen kendi anahtarınla (ya da Android Studio'nun hata ayıklama anahtarıyla) imzalanır.
Fikir, öneri ve hata bildirimleri için [Issues](../../issues) sayfasını kullanabilir ya da yildirimhamit1644@gmail.com adresine yazabilirsin.

## Emeği geçenler

- **Gezgin Tüccar Hamti**: fikir, tasarım ve testler
- Geliştirme desteği: Claude (Anthropic)

## Lisans

[MIT](LICENSE)
