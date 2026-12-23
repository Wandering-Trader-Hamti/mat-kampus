# Mat Kampüs puan sunucusu

Yemekhane yemeklerine verilen yıldızları ve yorumları saklayan küçük sunucu. Yalnızca Python'un kendi kütüphanelerini kullanır ve Termux'ta (Android) çalışır.

- Puanlar sunucudaki `puanlar.db` (SQLite) dosyasında durur.
- IP adresi, isim ya da hesap bilgisi kaydedilmez. Her cihaz, uygulamanın ürettiği rastgele bir kimlikle tanınır.
- Bir cihaz bir yemeğe her gün için tek kayıt bırakır ve bu kaydı değiştirebilir. Puan verilebilecek günler bugün ve son 7 gündür.
- Kayıtta "yedim / yemedim" bilgisi, yıldız ve en fazla 300 karakterlik yorum bulunur. Ortalamaya yalnızca "yedim" diyenlerin yıldızı girer.
- Üç farklı cihazın bildirdiği yorum kendiliğinden gizlenir.

## Kurulum

Laptopta `gonder.bat`'ı çalıştır. Betik `puan.py` ve `kur.sh` dosyalarını SSH ile A33'e gönderir (`a33`, evin dışındaysan `a33-dis`) ve `kur.sh`'yi çalıştırır. `kur.sh` şunları yapar:

- programı `~/matkampus-puan` klasörüne koyar,
- `puan` adlı runit servisi olarak `127.0.0.1:8787`'de çalıştırır (termux-services),
- `puan.gezgintuccar.com` → `127.0.0.1:8787` yönlendirmesini `~/sites/puan.caddy` dosyasına yazar. Ana `~/panel/Caddyfile`'a dokunmaz; o dosya `~/sites/*.caddy`'yi içe aktarır (sunucu kuralları: proje dosyası `claude/a33-sunucu.md`).

Bunun çalışması için Cloudflare'de `puan` adlı bir CNAME kaydı olmalı: hedefi `a33.gezgintuccar.com`, proxy kapalı.

## Komutlar

```
sv status puan                                    # durum (SVDIR=$PREFIX/var/service)
sv restart puan                                   # yeniden başlat
tail $PREFIX/var/log/sv/puan/current              # kayıtlar
python ~/matkampus-puan/puan.py ozet               # en çok oy alan yemekler
python ~/matkampus-puan/puan.py bildirilen         # bildirilen yorumlar
python ~/matkampus-puan/puan.py gizle 12           # 12 numaralı yorumu gizle (goster 12 ile geri açılır)
python ~/matkampus-puan/puan.py sil CIHAZ_KIMLIGI  # bir cihazın bütün kayıtlarını sil
python ~/matkampus-puan/puan.py geribildirim       # uygulamadan gelen yeni geri bildirimler (okundu yapar)
python ~/matkampus-puan/puan.py geribildirim hepsi # bütün geri bildirimler
```

## Uç noktalar

| İstek | Gövde | Cevap |
|---|---|---|
| `GET /mk/v1/health` | | `{"ok": true}` |
| `POST /mk/v1/query` | `{"dishes": ["Mercimek Çorbası", ...]}` | `{"ratings": {"Mercimek Çorbası": {"avg": 4.2, "n": 17, "c": 5}}}` |
| `POST /mk/v1/rate` | `{"device", "date", "dish", "ate": true, "stars": 1-5, "comment": "..."}` | `{"ok": true, "avg", "n", "c"}` |
| `POST /mk/v1/reviews` | `{"dish", "device", "offset": 0, "limit": 15}` | ortalama, yıldız dağılımı, öne çıkanlar (`best`, `worst`) ve sayfalı `items` |
| `POST /mk/v1/report` | `{"device", "id"}` | `{"ok": true}` |
| `GET /mk/v1/sync` | | `{"announcements": [{"id", "title", "body", "kind", "version", "ts"}], "app": {"version", "url", "size", "sha256", "notes"}}` |

`"delete": true` gönderilirse o cihazın o günkü kaydı silinir. `n` oy sayısı, `c` yorum sayısıdır.

## Duyurular ve uygulama içi güncelleme

- **Yeni sürüm:** APK'yı her zamanki gibi GitHub Releases'a yükle (etiket `v3.5.0` biçiminde, dosya `.apk`). Sunucu 5 dakikada bir GitHub'a bakar; uygulama yeni sürümü ana sayfada gösterir, APK'yı GitHub'dan indirip SHA-256 özetini karşılaştırır ve telefonun kurulum penceresini açar.
- **Bildirim:** A33 panelindeki "Mat Kampüs'e bildirim gönder" kutusundan elle gönderilir. Duyurular `puanlar.db` içindeki `announcements` tablosunda durur ve 14 gün sonra artık dağıtılmaz.
- Uygulama `sync`'i her açılışta ve kullanıcının Ayarlar'da seçtiği sıklıkla sorar (10 dk – 3 saat, varsayılan 15 dk); 3. parti bildirim servisi kullanılmaz. Pil tasarrufundaki telefonlarda bildirim daha geç düşebilir.
- Güncelleme bildirimi yalnızca o sürümden eskisini kullananlara gösterilir.
