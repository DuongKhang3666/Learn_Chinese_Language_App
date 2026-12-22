"""
Đặt lại "after" của bài đọc và ngữ pháp HSK 4 trở lên sau khi đổi cách xếp bài từ vựng.

    python -I tools/build_content.py <thư_mục_tạm>     # tạo content.db theo cách xếp mới
    python -I tools/place_items.py                     # sửa grammar_*.json, reading_*.json
    python -I tools/build_content.py <thư_mục_tạm>     # tạo lại

- Bài đọc: đặt ngay sau bài từ vựng mà tới đó mọi từ trong bài đã học (từ trong "names" không tính).
- Ngữ pháp: rải đều trong cấp, giữ nguyên thứ tự.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_curated as C  # noqa: E402

sys.stdout.reconfigure(encoding="utf-8")
for lv in range(4, 8):
    n = C.LESSONS[lv]
    p = os.path.join(C.CUR, f"grammar_{lv}.json")
    items = json.load(open(p, encoding="utf-8"))
    for i, it in enumerate(items):
        it["after"] = 1 + i * n // len(items)
    json.dump(items, open(p, "w", encoding="utf-8", newline="\n"), ensure_ascii=False, indent=1)

    p = os.path.join(C.CUR, f"reading_{lv}.json")
    items = json.load(open(p, encoding="utf-8"))
    for it in items:
        names = set(it.get("names", []))
        need = 1
        for z in [para["zh"] for para in it["body"]] + [it["titleZh"]]:
            for t in z.split():
                t = C.clean(t)
                if C.is_word(t) and not C.NUM.match(t) and t not in names:
                    w = C.pos(t)
                    if w and w[0] == lv:
                        need = max(need, w[1])
        it["after"] = need
    # Nhiều bài dồn vào một chỗ thì đẩy bớt sang các bài sau (tối đa 2 bài đọc mỗi bài từ vựng).
    used = {}
    for it in sorted(items, key=lambda x: x["after"]):
        a = it["after"]
        while used.get(a, 0) >= 2 and a < n:
            a += 1
        used[a] = used.get(a, 0) + 1
        it["after"] = a
    json.dump(items, open(p, "w", encoding="utf-8", newline="\n"), ensure_ascii=False, indent=1)
    print(lv, n, sorted(it["after"] for it in items))
