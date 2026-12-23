#!/usr/bin/env python3
"""
Mat Kampüs yemek puanlama ve yorum sunucusu.

Sadece Python'un kendi kütüphanelerini kullanır (ek paket gerekmez).
Puanlar ve yorumlar bu telefondaki SQLite dosyasında tutulur; IP adresi ya da kişisel bilgi kaydedilmez.
Her cihaz uygulamanın ürettiği rastgele bir kimlikle tanınır.

Uç noktalar (hepsi /mk/v1 altında, JSON):
  GET  /mk/v1/health
  POST /mk/v1/query   {"dishes": [ad, ...]}                       -> {"ratings": {ad: {"avg", "n", "c"}}}
  POST /mk/v1/rate    {"device", "date", "dish", "ate", "stars", "comment"}
                      ate: yedim mi (true/false); stars 1-5 (yemediyse 0); "delete": true puanı siler
                      dish "city:Restoran:Yemek" ise City yemeğidir: tarih yok sayılır, cihaz başına tek kayıt
  POST /mk/v1/reviews {"dish", "device", "offset", "limit"}       -> öne çıkanlar + sayfalı yorum listesi
  POST /mk/v1/report  {"device", "id"}                           -> yorumu bildir (3 farklı cihaz bildirince gizlenir)
  POST /mk/v1/feedback {"device", "subject", "body", "info"}     -> uygulamadan geri bildirim / hata bildirimi
  GET  /mk/v1/sync     -> {"announcements": [{"id", "title", "body", "kind", "version", "ts"}], "app": son sürüm ya da null}
                      Duyuruları A33 paneli yazar (announcements tablosu); son sürüm GitHub Releases'tan okunur

Ayarlar ortam değişkenleriyle:
  PUAN_HOST (varsayılan 0.0.0.0), PUAN_PORT (varsayılan 8787),
  PUAN_DB   (varsayılan bu dosyanın yanındaki puanlar.db)
  PUAN_SURUM_URL (varsayılan GitHub'daki son sürüm; yalnızca deneme için değiştirilir)

Komut satırı:
  python puan.py              sunucuyu başlatır
  python puan.py ozet         en çok oy alan yemekleri yazar
  python puan.py bildirilen   bildirilen yorumları listeler
  python puan.py gizle ID     bir yorumu gizler       (python puan.py goster ID ile geri açılır)
  python puan.py sil KIMLIK   bir cihazın bütün oylarını ve yorumlarını siler
  python puan.py geribildirim        okunmamış geri bildirimleri gösterir ve okundu yapar
  python puan.py geribildirim hepsi  bütün geri bildirimleri gösterir
"""
import json
import os
import re
import sqlite3
import sys
import threading
import time
import urllib.request
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HOST = os.environ.get("PUAN_HOST", "0.0.0.0")
PORT = int(os.environ.get("PUAN_PORT", "8787"))
DB = os.environ.get("PUAN_DB", os.path.join(os.path.dirname(os.path.abspath(__file__)), "puanlar.db"))

PREFIX = "/mk/v1"
MAX_BODY = 8 * 1024
MAX_QUERY = 80          # bir sorguda en fazla kaç yemek
RATE_DAYS_BACK = 7      # en fazla kaç gün öncesinin yemeği puanlanabilir
MAX_COMMENT = 300
HIDE_AFTER = 3          # bu kadar farklı cihaz bildirirse yorum gizlenir
CITY_DATE = "city"      # City yemeklerinin (ad "city:" ile başlar) tarihi yok
LIMITS = {"rate": 40, "query": 90, "reviews": 90, "report": 20, "feedback": 6,
          "sync": 600}  # dakikada, IP başına (yalnızca bellekte)

REPO = "Wandering-Trader-Hamti/mat-kampus"
SURUM_URL = os.environ.get("PUAN_SURUM_URL", f"https://api.github.com/repos/{REPO}/releases/latest")
SURUM_ARALIK = 5 * 60   # GitHub'a kaç saniyede bir bakılır
DUYURU_GUN = 14         # bundan eski duyurular artık gönderilmez

TR = timezone(timedelta(hours=3))  # Türkiye sürekli UTC+3
DEVICE_RE = re.compile(r"^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")


def norm(name: str) -> str:
    """Yemek adını karşılaştırma anahtarına çevirir (büyük/küçük harf ve boşluk farkı önemsiz)."""
    s = " ".join(str(name).split())
    s = s.replace("I", "ı").replace("İ", "i").lower()
    return s[:120]


def db():
    con = sqlite3.connect(DB, timeout=10)
    con.execute("PRAGMA journal_mode=WAL")
    con.execute("PRAGMA synchronous=NORMAL")
    return con


def init_db():
    with db() as con:
        con.execute(
            """CREATE TABLE IF NOT EXISTS reviews(
                id      INTEGER PRIMARY KEY AUTOINCREMENT,
                device  TEXT NOT NULL,
                dish    TEXT NOT NULL,
                date    TEXT NOT NULL,
                ate     INTEGER NOT NULL DEFAULT 1,
                stars   INTEGER NOT NULL DEFAULT 0 CHECK(stars BETWEEN 0 AND 5),
                comment TEXT NOT NULL DEFAULT '',
                ts      INTEGER NOT NULL,
                hidden  INTEGER NOT NULL DEFAULT 0,
                UNIQUE(device, dish, date))"""
        )
        con.execute("CREATE INDEX IF NOT EXISTS reviews_dish ON reviews(dish)")
        con.execute(
            """CREATE TABLE IF NOT EXISTS reports(
                review   INTEGER NOT NULL,
                reporter TEXT NOT NULL,
                ts       INTEGER NOT NULL,
                PRIMARY KEY(review, reporter))"""
        )
        con.execute(
            """CREATE TABLE IF NOT EXISTS feedback(
                id      INTEGER PRIMARY KEY AUTOINCREMENT,
                device  TEXT NOT NULL,
                subject TEXT NOT NULL,
                body    TEXT NOT NULL,
                info    TEXT NOT NULL DEFAULT '',
                ts      INTEGER NOT NULL,
                seen    INTEGER NOT NULL DEFAULT 0)"""
        )
        # AUTOINCREMENT: silinen duyurunun numarası yeniden kullanılmaz, telefonlar son numarayı hatırlar
        con.execute(
            """CREATE TABLE IF NOT EXISTS announcements(
                id      INTEGER PRIMARY KEY AUTOINCREMENT,
                title   TEXT NOT NULL,
                body    TEXT NOT NULL DEFAULT '',
                kind    TEXT NOT NULL DEFAULT 'duyuru',
                version TEXT NOT NULL DEFAULT '',
                ts      INTEGER NOT NULL,
                deleted INTEGER NOT NULL DEFAULT 0)"""
        )
        # 3.3.0'daki eski tablo varsa oyları taşı
        old = con.execute("SELECT name FROM sqlite_master WHERE type='table' AND name='votes'").fetchone()
        if old:
            con.execute(
                "INSERT OR IGNORE INTO reviews(device, dish, date, ate, stars, comment, ts) "
                "SELECT device, dish, date, 1, stars, '', ts FROM votes"
            )
            con.execute("DROP TABLE votes")


# Puan ortalamasına yalnızca "yedim" diyenlerin yıldızları ve gizlenmemiş kayıtlar girer
AGG_WHERE = "ate=1 AND stars>0 AND hidden=0"


def clean_comment(c) -> str:
    c = str(c or "").replace("\r", "")
    c = re.sub(r"[ \t]+", " ", c)
    c = re.sub(r"\n{3,}", "\n\n", c).strip()
    return c[:MAX_COMMENT]


def agg_for(con, dish):
    avg, n = con.execute(f"SELECT AVG(stars), COUNT(*) FROM reviews WHERE dish=? AND {AGG_WHERE}", (dish,)).fetchone()
    c = con.execute("SELECT COUNT(*) FROM reviews WHERE dish=? AND hidden=0 AND comment<>''", (dish,)).fetchone()[0]
    return {"avg": round(avg or 0, 2), "n": n, "c": c}


def row_to_item(r, device):
    rid, dev, date, ate, stars, comment, ts = r
    return {"id": rid, "date": date, "ate": bool(ate), "stars": stars, "comment": comment,
            "ts": ts, "mine": dev == device}


# ---------------- Uygulamanın son sürümü (GitHub Releases) ----------------
_surum = None  # {"version", "url", "size", "sha256", "notes"}


def surum_coz(j):
    """GitHub'ın sürüm cevabından uygulamaya gereken bilgiyi çıkarır; APK yoksa None."""
    m = re.match(r"^v?(\d+(?:\.\d+){1,3})$", str(j.get("tag_name", "")).strip())
    if not m or j.get("draft") or j.get("prerelease"):
        return None
    for a in j.get("assets") or []:
        if str(a.get("name", "")).lower().endswith(".apk") and a.get("state") == "uploaded":
            digest = str(a.get("digest") or "")
            return {"version": m.group(1), "url": a.get("browser_download_url", ""), "size": int(a.get("size") or 0),
                    "sha256": digest[7:] if digest.startswith("sha256:") else "",
                    "notes": str(j.get("body") or "").replace("\r", "")[:4000]}
    return None


def surum_dongusu():
    global _surum
    etag = None
    while True:
        try:
            istek = urllib.request.Request(SURUM_URL, headers={"User-Agent": "MatKampusPuan/1"})
            if etag:
                istek.add_header("If-None-Match", etag)
            with urllib.request.urlopen(istek, timeout=20) as r:
                yeni = surum_coz(json.loads(r.read(2_000_000).decode("utf-8")))
                if yeni:  # etiket adı vX.Y.Z değilse ya da APK yoksa son doğru sürüm kalsın
                    _surum = yeni
                etag = r.headers.get("ETag")
        except Exception:
            pass  # 304 (değişmedi) ya da GitHub'a ulaşılamadı: eldeki bilgi kalır
        time.sleep(SURUM_ARALIK)


# ---------------- IP başına basit hız sınırı (diske yazılmaz) ----------------
_hits = {}
_lock = threading.Lock()


def allowed(ip: str, kind: str) -> bool:
    now = time.time()
    key = (ip, kind)
    with _lock:
        lst = [t for t in _hits.get(key, []) if now - t < 60]
        if len(lst) >= LIMITS[kind]:
            _hits[key] = lst
            return False
        lst.append(now)
        _hits[key] = lst
        if len(_hits) > 5000:  # eski kayıtları temizle
            for k in [k for k, v in _hits.items() if not v or now - v[-1] > 60]:
                _hits.pop(k, None)
        return True


class Handler(BaseHTTPRequestHandler):
    server_version = "MatKampusPuan/1"
    sys_version = ""

    def log_message(self, fmt, *args):
        pass  # IP'li erişim kaydı tutma

    def client_ip(self):
        return (self.headers.get("CF-Connecting-IP")
                or (self.headers.get("X-Forwarded-For") or "").split(",")[0].strip()
                or self.client_address[0])

    def send(self, code, obj):
        body = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def read_json(self):
        n = int(self.headers.get("Content-Length") or 0)
        if n <= 0 or n > MAX_BODY:
            return None
        try:
            return json.loads(self.rfile.read(n).decode("utf-8"))
        except Exception:
            return None

    def do_GET(self):
        if self.path == PREFIX + "/health":
            return self.send(200, {"ok": True})
        if self.path == PREFIX + "/sync":
            return self.sync()
        self.send(404, {"error": "bulunamadi"})

    def sync(self):
        if not allowed(self.client_ip(), "sync"):
            return self.send(429, {"error": "cok_fazla_istek"})
        with db() as con:
            rows = con.execute(
                "SELECT id, title, body, kind, version, ts FROM announcements WHERE deleted=0 AND ts>? "
                "ORDER BY id DESC LIMIT 5", (int(time.time()) - DUYURU_GUN * 86400,)).fetchall()
        self.send(200, {"announcements": [dict(zip(("id", "title", "body", "kind", "version", "ts"), r)) for r in rows],
                        "app": _surum})

    def do_POST(self):
        if self.path == PREFIX + "/query":
            return self.query()
        if self.path == PREFIX + "/rate":
            return self.rate()
        if self.path == PREFIX + "/reviews":
            return self.reviews()
        if self.path == PREFIX + "/report":
            return self.report()
        if self.path == PREFIX + "/feedback":
            return self.feedback()
        self.send(404, {"error": "bulunamadi"})

    def query(self):
        if not allowed(self.client_ip(), "query"):
            return self.send(429, {"error": "cok_fazla_istek"})
        data = self.read_json()
        names = data.get("dishes") if isinstance(data, dict) else None
        if not isinstance(names, list):
            return self.send(400, {"error": "gecersiz"})
        names = [str(n) for n in names[:MAX_QUERY] if str(n).strip()]
        keys = {}
        for n in names:
            keys.setdefault(norm(n), []).append(n)
        out = {}
        if keys:
            q = ",".join("?" * len(keys))
            with db() as con:
                rows = con.execute(
                    f"SELECT dish, AVG(CASE WHEN {AGG_WHERE} THEN stars END), "
                    f"SUM(CASE WHEN {AGG_WHERE} THEN 1 ELSE 0 END), "
                    f"SUM(CASE WHEN hidden=0 AND comment<>'' THEN 1 ELSE 0 END) "
                    f"FROM reviews WHERE dish IN ({q}) GROUP BY dish",
                    list(keys),
                ).fetchall()
            for dish, avg, cnt, com in rows:
                if not cnt and not com:
                    continue
                for original in keys.get(dish, []):
                    out[original] = {"avg": round(avg or 0, 2), "n": cnt or 0, "c": com or 0}
        self.send(200, {"ratings": out})

    def rate(self):
        if not allowed(self.client_ip(), "rate"):
            return self.send(429, {"error": "cok_fazla_istek"})
        d = self.read_json()
        if not isinstance(d, dict):
            return self.send(400, {"error": "gecersiz"})
        device = str(d.get("device", "")).lower()
        date = str(d.get("date", ""))
        dish = norm(d.get("dish", ""))
        delete = bool(d.get("delete", False))
        ate = bool(d.get("ate", True))
        comment = clean_comment(d.get("comment", ""))
        try:
            stars = int(d.get("stars", 0) or 0)
        except Exception:
            return self.send(400, {"error": "gecersiz_puan"})
        if not DEVICE_RE.match(device):
            return self.send(400, {"error": "gecersiz_cihaz"})
        if not dish:
            return self.send(400, {"error": "gecersiz_yemek"})
        if not 0 <= stars <= 5:
            return self.send(400, {"error": "gecersiz"})
        if dish.startswith("city:"):
            # City yemeklerinde gün yok: her cihaz bir yemeğe tek kayıt bırakır
            date = CITY_DATE
        else:
            if not DATE_RE.match(date):
                return self.send(400, {"error": "gecersiz"})
            try:
                day = datetime.strptime(date, "%Y-%m-%d").date()
            except ValueError:
                return self.send(400, {"error": "gecersiz_tarih"})
            today = datetime.now(TR).date()
            if day > today or day < today - timedelta(days=RATE_DAYS_BACK):
                return self.send(422, {"error": "tarih_disinda"})
        if not ate:
            stars = 0  # yemeyen puan veremez, yalnızca görüş yazabilir
        if stars == 0 and not comment:
            delete = True  # boş kayıt tutma
        with db() as con:
            if delete:
                con.execute("DELETE FROM reviews WHERE device=? AND dish=? AND date=?", (device, dish, date))
            else:
                # Yorum değiştiyse eski bildirimler sıfırlanır
                prev = con.execute("SELECT id, comment FROM reviews WHERE device=? AND dish=? AND date=?",
                                   (device, dish, date)).fetchone()
                con.execute(
                    "INSERT INTO reviews(device, dish, date, ate, stars, comment, ts) VALUES(?,?,?,?,?,?,?) "
                    "ON CONFLICT(device, dish, date) DO UPDATE SET ate=excluded.ate, stars=excluded.stars, "
                    "comment=excluded.comment, ts=excluded.ts",
                    (device, dish, date, int(ate), stars, comment, int(time.time())),
                )
                if prev and prev[1] != comment:
                    con.execute("DELETE FROM reports WHERE review=?", (prev[0],))
                    con.execute("UPDATE reviews SET hidden=0 WHERE id=? AND hidden=1", (prev[0],))
            res = agg_for(con, dish)
        self.send(200, {"ok": True, **res})

    def reviews(self):
        if not allowed(self.client_ip(), "reviews"):
            return self.send(429, {"error": "cok_fazla_istek"})
        d = self.read_json()
        if not isinstance(d, dict):
            return self.send(400, {"error": "gecersiz"})
        dish = norm(d.get("dish", ""))
        device = str(d.get("device", "")).lower()
        try:
            offset = max(0, int(d.get("offset", 0)))
            limit = min(30, max(1, int(d.get("limit", 15))))
        except Exception:
            return self.send(400, {"error": "gecersiz"})
        if not dish:
            return self.send(400, {"error": "gecersiz_yemek"})
        cols = "id, device, date, ate, stars, comment, ts"
        base = "FROM reviews WHERE dish=? AND hidden=0 AND comment<>''"
        with db() as con:
            res = agg_for(con, dish)
            dist = {s: 0 for s in range(1, 6)}
            for st, cnt in con.execute(f"SELECT stars, COUNT(*) FROM reviews WHERE dish=? AND {AGG_WHERE} GROUP BY stars", (dish,)):
                dist[st] = cnt
            best, worst = [], []
            if offset == 0:
                # Öne çıkanlar: en yüksek puanlı yorumların en yenileri ve en düşük puanlıların en yenileri
                best = [row_to_item(r, device) for r in con.execute(
                    f"SELECT {cols} {base} AND ate=1 AND stars>=4 ORDER BY stars DESC, ts DESC LIMIT 2", (dish,))]
                worst = [row_to_item(r, device) for r in con.execute(
                    f"SELECT {cols} {base} AND ate=1 AND stars BETWEEN 1 AND 2 ORDER BY stars ASC, ts DESC LIMIT 2", (dish,))]
            items = [row_to_item(r, device) for r in con.execute(
                f"SELECT {cols} {base} ORDER BY ts DESC LIMIT ? OFFSET ?", (dish, limit, offset))]
        self.send(200, {**res, "dist": [dist[s] for s in range(1, 6)], "best": best, "worst": worst,
                        "items": items, "total": res["c"]})

    def report(self):
        if not allowed(self.client_ip(), "report"):
            return self.send(429, {"error": "cok_fazla_istek"})
        d = self.read_json()
        if not isinstance(d, dict):
            return self.send(400, {"error": "gecersiz"})
        device = str(d.get("device", "")).lower()
        try:
            rid = int(d.get("id"))
        except Exception:
            return self.send(400, {"error": "gecersiz"})
        if not DEVICE_RE.match(device):
            return self.send(400, {"error": "gecersiz_cihaz"})
        with db() as con:
            row = con.execute("SELECT device FROM reviews WHERE id=?", (rid,)).fetchone()
            if not row:
                return self.send(404, {"error": "bulunamadi"})
            if row[0] == device:
                return self.send(400, {"error": "kendi_yorumun"})
            con.execute("INSERT OR IGNORE INTO reports(review, reporter, ts) VALUES(?,?,?)",
                        (rid, device, int(time.time())))
            n = con.execute("SELECT COUNT(*) FROM reports WHERE review=?", (rid,)).fetchone()[0]
            if n >= HIDE_AFTER:
                con.execute("UPDATE reviews SET hidden=1 WHERE id=?", (rid,))
        self.send(200, {"ok": True})


def _feedback_method(self):
    if not allowed(self.client_ip(), "feedback"):
        return self.send(429, {"error": "cok_fazla_istek"})
    d = self.read_json()
    if not isinstance(d, dict):
        return self.send(400, {"error": "gecersiz"})
    device = str(d.get("device", "")).lower()
    subject = " ".join(str(d.get("subject", "")).split())[:200]
    body = str(d.get("body", "")).replace("\r", "").strip()[:3000]
    info = " ".join(str(d.get("info", "")).split())[:300]
    if not DEVICE_RE.match(device) or not (subject or body):
        return self.send(400, {"error": "gecersiz"})
    with db() as con:
        con.execute("INSERT INTO feedback(device, subject, body, info, ts) VALUES(?,?,?,?,?)",
                    (device, subject, body, info, int(time.time())))
    self.send(200, {"ok": True})


Handler.feedback = _feedback_method


def geribildirim(hepsi=False):
    with db() as con:
        q = "SELECT id, device, subject, body, info, ts, seen FROM feedback"
        rows = con.execute(q + ("" if hepsi else " WHERE seen=0") + " ORDER BY ts").fetchall()
        if not rows:
            print("Yeni geri bildirim yok." if not hepsi else "Hiç geri bildirim yok.")
        for rid, dev, subject, body, info, ts, seen in rows:
            when = datetime.fromtimestamp(ts, TR).strftime("%d.%m.%Y %H:%M")
            print(f"#{rid}  {when}  {'' if seen else '[YENİ] '}{subject}")
            print(f"     cihaz {dev[:8]}…  {info}")
            for line in body.splitlines() or [""]:
                print("     " + line)
            print()
        con.execute("UPDATE feedback SET seen=1 WHERE seen=0")


def ozet():
    with db() as con:
        total, devices = con.execute("SELECT COUNT(*), COUNT(DISTINCT device) FROM reviews").fetchone()
        com = con.execute("SELECT COUNT(*) FROM reviews WHERE comment<>''").fetchone()[0]
        fb = con.execute("SELECT COUNT(*) FROM feedback WHERE seen=0").fetchone()[0]
        print(f"Toplam {total} kayıt, {com} yorum, {devices} cihaz · {fb} okunmamış geri bildirim\n")
        for dish, avg, cnt in con.execute(
            f"SELECT dish, AVG(stars), COUNT(*) FROM reviews WHERE {AGG_WHERE} GROUP BY dish ORDER BY COUNT(*) DESC LIMIT 30"
        ):
            print(f"{avg:4.2f}  ({cnt:4d})  {dish}")


def bildirilen():
    with db() as con:
        rows = con.execute(
            "SELECT r.id, r.hidden, COUNT(p.reporter), r.dish, r.comment FROM reviews r "
            "JOIN reports p ON p.review=r.id GROUP BY r.id ORDER BY COUNT(p.reporter) DESC"
        ).fetchall()
    if not rows:
        print("Bildirilen yorum yok.")
    for rid, hidden, n, dish, comment in rows:
        print(f"#{rid}  {n} bildirim  {'GİZLİ' if hidden else 'açık'}  [{dish}]  {comment}")


def main():
    init_db()
    if len(sys.argv) > 1 and sys.argv[1] == "ozet":
        return ozet()
    if len(sys.argv) > 1 and sys.argv[1] == "bildirilen":
        return bildirilen()
    if len(sys.argv) > 1 and sys.argv[1] == "geribildirim":
        return geribildirim(len(sys.argv) > 2 and sys.argv[2] == "hepsi")
    if len(sys.argv) > 2 and sys.argv[1] in ("gizle", "goster"):
        with db() as con:
            n = con.execute("UPDATE reviews SET hidden=? WHERE id=?",
                            (1 if sys.argv[1] == "gizle" else 0, int(sys.argv[2].lstrip("#")))).rowcount
        return print("Tamam." if n else "Böyle bir yorum yok.")
    if len(sys.argv) > 2 and sys.argv[1] == "sil":
        with db() as con:
            n = con.execute("DELETE FROM reviews WHERE device=?", (sys.argv[2].lower(),)).rowcount
        return print(f"{n} kayıt silindi")
    threading.Thread(target=surum_dongusu, daemon=True).start()
    srv = ThreadingHTTPServer((HOST, PORT), Handler)
    srv.daemon_threads = True
    print(f"Mat Kampüs puan ve yorum sunucusu {HOST}:{PORT} üzerinde çalışıyor (veritabanı: {DB})", flush=True)
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
