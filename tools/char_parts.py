"""Cấu tạo chữ: bộ thủ, các phần gợi nghĩa / gợi âm, mẹo nhớ.

Nguồn: dictionary.txt của Make Me a Hanzi (LGPL, từ Unihan và CJKlib), số bộ thủ của Unihan (kRSUnicode),
tên bộ thủ và mẹo nhớ tự soạn ở tools/curated/radicals.tsv, char_tips.tsv.
"""
import json
import os
import re
import zipfile

CURATED_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "curated")
ALSO_SOUND = re.compile(r"(\S) (?:also )?provides the pronunciation")
KIND = {"pictophonetic": "p", "ideographic": "i", "pictographic": "x"}

# Phần chữ mà nghĩa tự lấy từ từ điển không hợp để giải thích chữ: chữ → (Hán Việt, nghĩa).
FIXED = {
    "吾": ("ngô", "ta"), "乍": ("sạ", "chợt, mới"), "巴": ("ba", "bám vào"), "肖": ("tiếu", "giống"), "京": ("kinh", "kinh đô"),
    "甬": ("dũng", "lối đi có tường"), "咅": ("", ""), "壴": ("", "cái trống"), "卬": ("ngang", "ngẩng lên"), "尃": ("phu", "trải rộng"),
    "乂": ("nghệ", "hai nét chéo"), "元": ("nguyên", "đứng đầu"), "才": ("tài", "tài năng"), "正": ("chính", "ngay thẳng"),
    "由": ("do", "do, từ"), "兀": ("ngột", "cao mà bằng"), "亢": ("cang", "cao"), "天": ("thiên", "trời"), "分": ("phân", "chia"),
    "乃": ("nãi", "bèn, là"), "且": ("thả", "vả lại"), "专": ("chuyên", "chuyên chú"), "戋": ("tiên", "nhỏ, mỏng"), "刍": ("sô", "cỏ khô"),
    "召": ("triệu", "gọi đến"), "兰": ("lan", "hoa lan"), "林": ("lâm", "rừng"), "居": ("cư", "ở"), "胡": ("hồ", "bừa bãi"),
    "吕": ("lữ", "xương sống"), "吴": ("ngô", "nước Ngô"), "亥": ("hợi", "chi Hợi"), "昆": ("côn", "anh cả"), "爰": ("viên", "kéo, dẫn"),
    "冘": ("", ""), "丁": ("đinh", "can Đinh"), "予": ("dư", "cho"), "俞": ("du", "ưng thuận"), "禺": ("ngu", ""), "丙": ("bính", "can Bính"),
    "昜": ("dương", "sáng sủa"), "畐": ("phúc", "đầy đủ"), "本": ("bản", "gốc"), "果": ("quả", "quả, trái"), "乇": ("", ""), "番": ("phiên", "lượt"),
    "尔": ("nhĩ", "ngươi"), "从": ("tòng", "đi theo"), "射": ("xạ", "bắn"), "与": ("dữ", "cùng, và"), "也": ("dã", "cũng"), "当": ("đương", "đang"),
    "竟": ("cánh", "cuối cùng"), "艮": ("cấn", "dừng, bền"), "相": ("tương", "lẫn nhau"), "氐": ("đê", "gốc, nền"), "矦": ("hầu", ""),
    "阿": ("a", ""), "夷": ("di", "bằng phẳng"), "尧": ("nghiêu", "cao"), "敖": ("ngao", "rong chơi"), "娄": ("lâu", ""), "曹": ("tào", "bọn, lũ"),
    "丈": ("trượng", "trượng, đo dài"), "丘": ("khâu", "gò đất"), "可": ("khả", "có thể"), "旨": ("chỉ", "ý định"), "柬": ("giản", "chọn; tấm thiếp"),
}


def rows(name, n):
    for line in open(os.path.join(CURATED_DIR, name), encoding="utf-8"):
        line = line.rstrip("\r\n")
        if line and not line.startswith("#"):
            yield (line.split("\t") + [""] * n)[:n]


def load_radicals():
    return [dict(no=int(no), ch=ch, variants=v, strokes=int(s), pinyin=py, hanViet=hv, meaningVi=m, tip=tip)
            for no, ch, v, s, py, hv, m, tip in rows("radicals.tsv", 8)]


def radical_numbers(raw):
    out = {}
    for line in zipfile.ZipFile(os.path.join(raw, "Unihan.zip")).open("Unihan_IRGSources.txt"):
        p = line.decode("utf-8").rstrip("\n").split("\t")
        if len(p) == 3 and p[1] == "kRSUnicode":
            out[chr(int(p[0][2:], 16))] = int(re.match(r"\d+", p[2])[0])
    return out


def char_columns(raw, chars, describe):
    """Trả về {chữ: {radical, kind, parts, tip}}; describe(chữ) = (pinyin, Hán Việt, nghĩa) của một phần đứng riêng."""
    numbers, tips = radical_numbers(raw), dict(rows("char_tips.tsv", 2))
    names = {}
    for r in load_radicals():
        for f in [r["ch"]] + r["variants"].split():
            names.setdefault(f, (r["pinyin"], r["hanViet"], r["meaningVi"]))
    data = {}
    for line in open(os.path.join(raw, "dictionary.txt"), encoding="utf-8"):
        d = json.loads(line)
        data[d["character"]] = d

    def part(c, role):
        py, hv, m = names.get(c) or describe(c)
        if c in FIXED:
            hv, m = FIXED[c]
        return {"c": c, "r": role, "py": py, "hv": hv.lower(), "m": m}

    out = {}
    for ch in chars:
        d = data.get(ch, {})
        e = d.get("etymology") or {}
        kind = KIND.get(e.get("type"), "")
        leaves = [c for c in d.get("decomposition", "") if not 0x2FF0 <= ord(c) <= 0x2FFF]
        sound, sense = e.get("phonetic", ""), e.get("semantic", "")
        also = ALSO_SOUND.search(e.get("hint", ""))
        if kind == "i" and also:
            # "… 我 also provides the pronunciation": phần này vừa góp nghĩa vừa gợi âm.
            kind, sound = "p", also[1]
            sense = next((c for c in leaves if c != sound), "") if len(leaves) == 2 else ""
        if kind == "p" and sound and sense:
            parts = [part(sense, "s"), part(sound, "p")]
        elif kind == "p" and sound:
            parts = [part(c, "p" if c == sound else "") for c in (leaves if sound in leaves else [sound])]
        elif kind == "x":
            parts = []
        else:
            parts = [part(c, "") for c in leaves] if len(leaves) > 1 and "？" not in leaves else []
        # Phần không có nghĩa hay âm nào để nói thì không giúp gì cho người học.
        parts = [p for p in parts if p["m"] or p["py"]]
        if len(parts) < 2 and not any(p["r"] == "p" for p in parts):
            parts = []
        out[ch] = dict(radical=numbers.get(ch, 0), kind=kind, tip=tips.get(ch, ""),
                       parts=json.dumps(parts, ensure_ascii=False, separators=(",", ":")) if parts else "")
    return out
