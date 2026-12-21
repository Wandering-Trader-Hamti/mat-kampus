#!/data/data/com.termux/files/usr/bin/bash
# Mat Kampüs puan sunucusu kurulumu (A33, Termux). Laptoptan gonder.bat çalıştırır.
# - puan.py'yi ~/matkampus-puan altına koyar
# - termux-services (runit) ile "puan" servisi olarak 127.0.0.1:8787'de çalıştırır
# - Caddy'ye puan.gezgintuccar.com -> 127.0.0.1:8787 yönlendirmesini ~/sites/puan.caddy olarak ekler (bir kez)
set -e

DIR="$HOME/matkampus-puan"
HERE="$(cd "$(dirname "$0")" && pwd)"
export SVDIR="$PREFIX/var/service"
CADDYFILE="$HOME/panel/Caddyfile"
HOSTNAME_PUAN="puan.gezgintuccar.com"

echo "1/5 Python kontrol ediliyor..."
command -v python >/dev/null 2>&1 || pkg install -y python

echo "2/5 Program kopyalanıyor ($DIR)..."
mkdir -p "$DIR"
cp "$HERE/puan.py" "$DIR/puan.py"

# 3.3.0 kurulumundan kalan eski başlatma yöntemi varsa kaldır
rm -f "$HOME/.termux/boot/matkampus-puan.sh" "$DIR/baslat.sh" "$DIR/durdur.sh"
pkill -f "while true; do python.*matkampus-puan" 2>/dev/null || true

echo "3/5 'puan' servisi kuruluyor (runit)..."
SV="$SVDIR/puan"
mkdir -p "$SV/log" "$PREFIX/var/log/sv/puan"
cat > "$SV/run" <<EOF
#!/data/data/com.termux/files/usr/bin/sh
exec 2>&1
export PUAN_HOST=127.0.0.1
export PUAN_PORT=8787
export PUAN_DB="$DIR/puanlar.db"
exec python "$DIR/puan.py"
EOF
cat > "$SV/log/run" <<EOF
#!/data/data/com.termux/files/usr/bin/sh
exec svlogd -tt "$PREFIX/var/log/sv/puan"
EOF
chmod +x "$SV/run" "$SV/log/run"
rm -f "$SV/down"
# runsvdir yeni klasörü birkaç saniyede fark eder
for i in 1 2 3 4 5 6 7 8 9 10; do
  sv status puan >/dev/null 2>&1 && break
  sleep 1
done
sv restart puan >/dev/null 2>&1 || sv up puan
sleep 2
if curl -fsS "http://127.0.0.1:8787/mk/v1/health" >/dev/null; then
  echo "   Servis çalışıyor (127.0.0.1:8787)."
else
  echo "   Servis yanıt vermedi. Kayıt: tail $PREFIX/var/log/sv/puan/current"
  exit 1
fi

echo "4/5 Caddy yönlendirmesi..."
# Kural (proje dosyası claude/a33-sunucu.md): her sitenin Caddy ayarı ~/sites/<ad>.caddy'de durur,
# ana ~/panel/Caddyfile'a dokunulmaz (o dosyayı panel betikleri baştan yazar, *.caddy'yi içe aktarır).
mkdir -p "$HOME/sites"
SITE="$HOME/sites/puan.caddy"
if [ -f "$SITE" ]; then
  echo "   $SITE zaten var, dokunulmadı."
else
  cat > "$SITE" <<EOF
# Mat Kampus yemek puanlari (puan.py, runit servisi "puan", ~/matkampus-puan)
$HOSTNAME_PUAN {
	reverse_proxy 127.0.0.1:8787
}
EOF
  if caddy validate --config "$CADDYFILE" --adapter caddyfile >/dev/null 2>&1; then
    sv restart caddy || true   # Caddyfile'da grace_period 5s var, takılmaz
    echo "   Eklendi, Caddy yeniden başlatıldı."
  else
    rm -f "$SITE"
    echo "   Caddy ayarı doğrulanamadı, eklenen dosya geri alındı."
    caddy validate --config "$CADDYFILE" --adapter caddyfile 2>&1 | tail -5 || true
    exit 1
  fi
fi

for i in $(seq 1 30); do
  sv status caddy 2>/dev/null | grep -q '^run:' && break
  sleep 2
done
if sv status caddy 2>/dev/null | grep -q '^run:'; then
  echo "   Caddy çalışıyor: $(sv status caddy)"
else
  echo "   Caddy çalışmıyor: $(sv status caddy 2>&1)"
  echo "   Başlatmayı dene: sv up caddy   Kayıt: tail $PREFIX/var/log/sv/caddy/current"
  exit 1
fi

echo "5/5 Dışarıdan deneniyor (https://$HOSTNAME_PUAN)..."
ok=0
for i in 1 2 3 4 5 6; do
  if curl -fsS --max-time 10 "https://$HOSTNAME_PUAN/mk/v1/health" >/dev/null 2>&1; then ok=1; break; fi
  sleep 10
done
echo
if [ "$ok" = 1 ]; then
  echo "Tamam: https://$HOSTNAME_PUAN çalışıyor. Uygulamadaki puanlar artık gönderilir."
else
  echo "Sunucu içeride çalışıyor ama https://$HOSTNAME_PUAN henüz açılmadı."
  echo "Cloudflare'de 'puan' kaydı yoksa ekle; varsa Caddy sertifikayı alırken birkaç dakika sürebilir."
  echo "Sertifika durumu: tail $PREFIX/var/log/sv/caddy/current"
fi
