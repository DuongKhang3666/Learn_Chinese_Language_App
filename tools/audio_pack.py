"""Gói bản ghi âm người thật thành assets/audio/<gói>.bin (các file MP3 nối liền) và bảng audio (từ → gói, vị trí, độ dài).

Nguồn: github.com/hugolpz/audio-cmn (CC BY-SA 4.0) — Yue Tan (từ HSK), Chen Wang (âm tiết).
HSK 1–3 lấy bản 64 kbps, các cấp sau 24 kbps cho nhẹ. Từ không có bản thu, hoặc có nhiều cách đọc (không biết
bản thu đọc âm nào), thì không đưa vào: app tự dùng giọng máy.
"""
import os
import re
import unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "audio")
PINYIN_SCREEN = os.path.join(ROOT, "web", "src", "screens", "Pinyin.tsx")
TONES = {"\u0304": 1, "\u0301": 2, "\u030c": 3, "\u0300": 4}


def syllable_key(py):
    """"mǎ" → "ma3", "lǜ" → "lv4", thanh nhẹ → số 5."""
    tone, out = 5, ""
    for c in unicodedata.normalize("NFD", py.lower()):
        if c in TONES:
            tone = TONES[c]
        elif c == "\u0308":
            out = out[:-1] + "v"
        else:
            out += c
    return f"{out}{tone}"


def pack_audio(words, readings, src):
    """readings: {từ: tập cách đọc trong từ điển}. Trả về các dòng của bảng audio."""
    if not os.path.isdir(src):
        raise SystemExit(f"LỖI: chưa có {src} — chạy tools/download_data.sh")
    path = lambda q, kind, name: os.path.join(src, q, kind, f"cmn-{name}.mp3")
    packs, stats = {}, {}
    for w in words:
        level, s = w["level"], w["simplified"]
        many = len(readings.get(s, ())) > 1
        f = path("64k" if level <= 3 else "24k-abr", "hsk", s)
        if len(s) == 1 and (many or not os.path.exists(f)):
            f = path("64k", "syllabs", syllable_key(w["pinyin"]))
        elif many:
            f = ""
        ok = os.path.exists(f)
        a, b = stats.get(level, (0, 0))
        stats[level] = (a + ok, b + 1)
        if ok:
            packs.setdefault(f"hsk{level}", []).append((s, f))
    sample = open(PINYIN_SCREEN, encoding="utf-8").read()
    for py in dict.fromkeys(re.findall(r"'([a-zà-üāēīōūǎěǐǒǔǚǜǘǖ]{1,7})'", unicodedata.normalize("NFC", sample))):
        k = syllable_key(py)
        if not k.endswith("5") or k == "ma5":
            f = path("64k", "syllabs", k)
            if os.path.exists(f):
                packs.setdefault("pinyin", []).append((k, f))
    os.makedirs(OUT_DIR, exist_ok=True)
    for fn in os.listdir(OUT_DIR):
        if fn.endswith(".bin"):
            os.remove(os.path.join(OUT_DIR, fn))
    rows, total = [], 0
    for name, items in packs.items():
        blob = bytearray()
        for text, f in items:
            data = open(f, "rb").read()
            rows.append(dict(text=text, pack=name, start=len(blob), size=len(data)))
            blob += data
        open(os.path.join(OUT_DIR, f"{name}.bin"), "wb").write(blob)
        total += len(blob)
    print(f"  giọng người thật: {len(rows)} bản thu, {total / 1e6:.1f} MB; theo cấp: "
          + ", ".join(f"{k}: {a}/{b}" for k, (a, b) in sorted(stats.items())))
    return rows
