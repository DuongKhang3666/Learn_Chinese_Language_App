"""
Kiểm tra nội dung biên soạn tay trong tools/curated/ trước khi tạo content.db.

Cách dùng:
    python -I tools/check_curated.py [reading|grammar|examples] [cấp…]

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
            texts = [para["zh"] for para in it["body"]] + [para.get("sp", "") for para in it["body"]] + [it["titleZh"]]
            for z in texts:
                for t in z.split():
                    t = clean(t)
                    if not is_word(t) or NUM.match(t):
                        continue
                    n += 1
                    if t in names:
                        continue
                    w = WORDS.get(t)
                    if w is None:
                        bad[t + ("?" if t not in DICT else "")] += 1
                    elif w[0] > lv or (w[0] == lv and w[1] > after):
                        bad[f"{t}({'7-9' if w[0] == 7 else w[0]}:{w[1]})"] += 1
            for q in it["questions"]:
                if not (0 <= q["a"] < len(q["o"])):
                    print(f"  [{lv}] #{it['id']} đáp án sai chỉ số")
            if bad:
                total_bad += sum(bad.values())
                print(f"  [{lv}] #{it['id']} {it['titleZh']} (sau bài {after}, {n} từ): " + " ".join(sorted(bad)))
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
                    w = WORDS.get(t)
                    if w is None and t not in DICT:
                        bad.append(t + "?")
                    elif w is not None and w[0] > lv:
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
        m = re.match(r"examples_(\d)", fn)
        if not m or (levels and int(m.group(1)) not in levels):
            continue
        for ln, line in enumerate(open(os.path.join(CUR, fn), encoding="utf-8"), 1):
            line = line.rstrip("\r\n")
            if not line.strip() or line.startswith("#"):
                continue
            cols = line.split("\t")
            if len(cols) < 3:
                print(f"  {fn}:{ln} thiếu cột")
                continue
            k, zh, vi = cols[0].strip(), cols[1].strip(), cols[2].strip()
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
