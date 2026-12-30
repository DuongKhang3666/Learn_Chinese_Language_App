"""
Kiểm tra nội dung biên soạn tay trong tools/curated/ trước khi tạo content.db.

Cách dùng:
    python -I tools/check_curated.py [reading|grammar|examples|extras|pics] [cấp…]

- reading_*.json : mọi từ (token cách nhau bởi dấu cách) phải là từ HSK đã học tới vị trí bài đọc
                   (cấp thấp hơn, hoặc cùng cấp và bài <= "after"), hoặc nằm trong "names" của bài.
- grammar_*.json : từ trong câu ví dụ nên thuộc HSK cùng cấp trở xuống (báo từ vượt cấp / không có trong từ điển).
- examples_*.tsv : câu phải chứa đúng từ cần minh hoạ (một token), các token phải có trong từ điển.
Đọc danh sách từ từ app/src/main/assets/content.db (bảng words, dict).
"""
import json
import os
import re
import sqlite3
import sys
from collections import Counter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CUR = os.path.join(ROOT, "tools", "curated")
DB = os.path.join(ROOT, "app", "src", "main", "assets", "content.db")
HAN = re.compile(r"[㐀-鿿]")
NUM = re.compile(r"^[0-9０-９.%:]+$")

db = sqlite3.connect(DB)
WORDS = {s: (lv, ls) for s, lv, ls in db.execute("SELECT simplified, level, lesson FROM words")}
DICT = {s for (s,) in db.execute("SELECT simplified FROM dict")} | set(WORDS)
LESSONS = dict(db.execute("SELECT level, MAX(lesson) FROM words GROUP BY level"))


CHARS = {}
for _s, (_lv, _ls) in WORDS.items():
    if _lv < 8:
        for _c in _s:
            CHARS[_c] = min(CHARS.get(_c, (9, 0)), (_lv, _ls))


def pos(t):
    """Vị trí (cấp, bài) sớm nhất mà người học hiểu được từ `t`; None nếu không có trong từ điển.
    Từ ngoài đề cương (cấp 8 hoặc chỉ có trong từ điển) tính là hiểu được khi đã gặp đủ các chữ của nó."""
    w = WORDS.get(t)
    if w and w[0] < 8:
        return w
    if t not in DICT and not all(c in CHARS for c in t if HAN.match(c)):
        return None
    return max((CHARS.get(c, (9, 0)) for c in t if HAN.match(c)), default=(1, 1))


def clean(t):
    return t.split("|", 1)[0]


def is_word(t):
    return bool(HAN.search(t))


def check_reading(levels):
    total_bad = 0
    ids = Counter()
    for lv in levels:
        p = os.path.join(CUR, f"reading_{lv}.json")
        if not os.path.exists(p):
            continue
        items = json.load(open(p, encoding="utf-8"))
        for it in items:
            ids[it.get("id")] += 1
            after = it["after"]
            if after > LESSONS[lv]:
                print(f"  [{lv}] #{it['id']} after={after} vượt số bài ({LESSONS[lv]})")
            names = set(it.get("names", []))
            bad = Counter()
            n = 0
            texts = [para["zh"] for para in it["body"]] + [it["titleZh"]]
            for z in texts:
                for t in z.split():
                    t = clean(t)
                    if not is_word(t) or NUM.match(t):
                        continue
                    n += 1
                    if t in names:
                        continue
                    w = pos(t)
                    if w is None:
                        bad[t + "?"] += 1
                    elif w[0] > lv or (w[0] == lv and w[1] > after):
                        bad[f"{t}({'7-9' if w[0] == 7 else w[0]}:{w[1]})"] += 1
            for q in it["questions"]:
                if not (0 <= q["a"] < len(q["o"])):
                    print(f"  [{lv}] #{it['id']} đáp án sai chỉ số")
            if bad:
                total_bad += sum(bad.values())
                print(f"  [{lv}] #{it['id']} {it['titleZh']} (sau bài {after}, {n} từ): " + " ".join(sorted(bad)))
    with open(os.path.join(CUR, "reading_kinds.tsv"), encoding="utf-8") as f:
        kinds = {int(l.split("\t")[0]) for l in f if l[0] != "#"}
    if set(ids) - kinds:
        print("  chưa có thể loại (reading_kinds.tsv):", sorted(set(ids) - kinds))
    dup = [k for k, v in ids.items() if v > 1]
    if dup:
        print("  id trùng:", dup)
    print(f"reading: {total_bad} từ ngoài phạm vi")


def check_grammar(levels):
    ids = Counter()
    total = 0
    for lv in range(1, 8):
        p = os.path.join(CUR, f"grammar_{lv}.json")
        items = json.load(open(p, encoding="utf-8"))
        for it in items:
            ids[it.get("id")] += 1
            if lv not in levels:
                continue
            if it.get("after", 0) > LESSONS[lv] or it.get("after", 1) < 1:
                print(f"  [{lv}] #{it.get('id')} after ngoài phạm vi")
            bad = []
            for e in it["examples"]:
                for t in e["zh"].split():
                    t = clean(t)
                    if not is_word(t) or NUM.match(t):
                        continue
                    w = pos(t)
                    if w is None:
                        bad.append(t + "?")
                    elif w[0] > lv:
                        bad.append(f"{t}({w[0]})")
            if bad:
                total += len(bad)
                print(f"  [{lv}] #{it.get('id')} {it['title']}: {' '.join(bad)}")
    dup = [k for k, v in ids.items() if v > 1 or k is None]
    if dup:
        print("  id trùng/thiếu:", dup)
    print(f"grammar: {sum(ids.values())} bài, {total} từ cần xem")


def check_examples(levels):
    missing_target = no_dict = above = rows = 0
    seen = Counter()
    for fn in sorted(os.listdir(CUR)):
        m = re.match(r"(?:examples_|words_n)(\d)", fn)
        if not m or (levels and int(m.group(1)) not in levels):
            continue
        zh_col = 1 if fn.startswith("examples") else 3  # words_n*: chữ, Hán Việt, nghĩa, câu, dịch
        for ln, line in enumerate(open(os.path.join(CUR, fn), encoding="utf-8"), 1):
            line = line.rstrip("\r\n")
            if not line.strip() or line.startswith("#"):
                continue
            cols = line.split("\t")
            if len(cols) < zh_col + 2:
                print(f"  {fn}:{ln} thiếu cột")
                continue
            k, zh, vi = cols[0].strip(), cols[zh_col].strip(), cols[zh_col + 1].strip()
            if not zh and zh_col == 3:
                continue
            rows += 1
            seen[k] += 1
            if k not in WORDS:
                print(f"  {fn}:{ln} '{k}' không phải từ HSK")
                continue
            toks = [clean(t) for t in zh.split()]
            if k not in toks:
                missing_target += 1
                print(f"  {fn}:{ln} thiếu token '{k}': {zh}")
            for t in toks:
                if not is_word(t) or NUM.match(t):
                    continue
                if t not in DICT:
                    no_dict += 1
                    print(f"  {fn}:{ln} '{t}' không có trong từ điển: {zh}")
                elif t in WORDS and WORDS[t][0] > max(WORDS[k][0], 4) + 1:
                    above += 1
            if not vi or not re.search(r"[.?!…”\"]$", vi):
                print(f"  {fn}:{ln} bản dịch thiếu dấu câu cuối: {vi}")
            if not re.search(r"[。？！…”]$", zh.replace(" ", "")):
                print(f"  {fn}:{ln} câu thiếu dấu câu cuối: {zh}")
    dup = [k for k, v in seen.items() if v > 1]
    print(f"examples: {rows} câu, thiếu từ đích {missing_target}, token lạ {no_dict}, từ vượt cấp {above}, từ có >1 câu: {len(dup)}")


def check_pics():
    """Mọi emoji và ảnh (@tên) trong đề thi phải có hình trong assets/pic."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    from build_pics import OUT, needed, photos
    names = {r["tên"] for r in photos()}
    used = set()
    for fn in sorted(os.listdir(CUR)):
        if fn.startswith("exam_"):
            used |= set(re.findall(r"@([a-z0-9-]+)", open(os.path.join(CUR, fn), encoding="utf-8").read()))
    want = set(needed()) | used
    missing = [w for w in sorted(want) if not os.path.exists(os.path.join(OUT, w + ".webp"))]
    print(f"hình: {len(want)} cần, thiếu {missing}, ảnh chưa ghi nguồn {sorted(used - names)}, ảnh không dùng {sorted(names - used)}")


def check_extras():
    """confuse / mistakes / situations / speak: từ phải có trong từ điển, không vượt quá xa cấp của bài."""
    sys.path.insert(0, os.path.join(ROOT, "tools"))
    import extras

    seen, bad, hard, work = [], 0, Counter(), set()

    def sent(raw):
        seen.append(raw)
        return " ".join(clean(t) for t in raw.split()), ""

    grammar = {g for (g,) in db.execute("SELECT id FROM grammar")}
    for load in (extras.load_confuse, extras.load_mistakes, extras.load_situations, extras.load_work, extras.load_speak):
        items = load(sent)
        for x in items:
            name, d = f"{x['kind']}:{x['id']}", x["data"]
            if x["kind"] == "cf":
                ws = [w["w"] for w in d["w"]]
                if ws != x["sub"].split():
                    print(f"LỖI {name}: phần giải thích {ws} không khớp {x['sub']}"); bad += 1
                for w in d["w"]:
                    if w["w"] not in WORDS:
                        print(f"  {name}: {w['w']} không có trong bảng từ")
                    if not w["ex"] or not any(w["w"] in e[0].split() or w["w"] in e[0].replace(" ", "") for e in w["ex"]):
                        print(f"LỖI {name}: thiếu ví dụ cho {w['w']}"); bad += 1
                if len(d["q"]) < 2:
                    print(f"LỖI {name}: cần ít nhất 2 câu điền"); bad += 1
                if set(d["g"]) - grammar:
                    print(f"LỖI {name}: không có bài ngữ pháp {set(d['g']) - grammar}"); bad += 1
                texts = [e[0] for w in d["w"] for e in w["ex"]] + [q["zh"] for q in d["q"]]
            elif x["kind"] == "er":
                if "".join(d["w"]) == d["zh"].replace(" ", ""):
                    print(f"LỖI {name}: câu sai giống câu đúng"); bad += 1
                texts = [d["zh"]]
            elif x["kind"] in ("st", "wk"):
                if x["kind"] == "wk":
                    said = {t for s in [l[1] for l in d["l"]] + [k[0] for k in d["k"]] for t in s.split()}
                    for w in d["w"]:
                        if w not in WORDS:
                            print(f"LỖI {name}: {w} không có trong bảng từ"); bad += 1
                        if w not in said:
                            print(f"LỖI {name}: {w} không xuất hiện trong bài"); bad += 1
                        if w in work:
                            print(f"LỖI {name}: {w} đã có ở bài khác"); bad += 1
                        work.add(w)
                texts = [l[1] for l in d["l"]] + [k[0] for k in d["k"]]
            else:
                texts = [i["zh"] for i in d] + [i["q"] for i in d if "q" in i]
            for t in " ".join(texts).split():
                if not is_word(t):
                    continue
                if t not in DICT and not all(c in CHARS for c in t if HAN.match(c)):
                    print(f"LỖI {name}: “{t}” không có trong từ điển"); bad += 1
                elif t not in DICT and len(t) > 3:
                    print(f"  {name}: “{t}” dài, nên tách nhỏ")
                elif (pos(t) or (9, 0))[0] > x["level"] + 1:
                    hard[(name, x["level"], t)] += 1
        print(f"{load.__name__}: {len(items)} mục")
    print("Từ khó hơn cấp của bài từ 2 cấp trở lên:", len(hard))
    print("  " + ", ".join(f"{n}(HSK{lv}) {t}" for n, lv, t in list(hard)[:80]))
    return bad


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    what = sys.argv[1] if len(sys.argv) > 1 else "all"
    lv = [int(x) for x in sys.argv[2:]] or list(range(1, 8))
    if what in ("reading", "all"):
        check_reading(lv)
    if what in ("grammar", "all"):
        check_grammar(lv)
    if what in ("examples", "all"):
        check_examples(lv)
    if what in ("extras", "all"):
        check_extras()
    if what in ("pics", "all"):
        check_pics()
