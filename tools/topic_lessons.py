"""Chia bài từ vựng cho HSK 4 trở lên theo chủ đề (dùng trong build_content.py).

Mỗi cấp chia thành vài "vòng" theo độ thông dụng (từ thường gặp học trước). Trong một vòng, mỗi nhóm chủ đề là một
chặng và mỗi bài chỉ gồm từ của một chủ đề (hoặc hai, ba chủ đề gần nhau khi còn lẻ ít từ).
"""
import os
from collections import defaultdict

CURATED_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "curated")

# Số vòng của mỗi cấp và các nhóm chủ đề (tên chặng, khoá chủ đề).
ROUNDS = {4: 3, 5: 4, 6: 4, 7: 10, 8: 3}
GROUPS = [
    ("Con người, cảm xúc", ["people", "body", "feel", "char"]),
    ("Đời sống hằng ngày", ["home", "food", "shop", "travel", "nature"]),
    ("Học tập, công việc", ["edu", "work", "econ", "tech"]),
    ("Văn hoá, xã hội", ["media", "art", "sport", "soc", "law"]),
    ("Giao tiếp, hành động", ["comm", "think", "act", "change"]),
    ("Mô tả, nối ý", ["quality", "time", "place", "func", "matter", "idiom"]),
]
TARGET, MIN_OWN, MAX_SIZE = 13, 8, 18


def load_topics():
    """topics.tsv → ([(khoá, tên)], {(cấp, từ): khoá})"""
    names, topic = [], {}
    for line in open(os.path.join(CURATED_DIR, "topics.tsv"), encoding="utf-8"):
        line = line.rstrip("\n")
        if not line or line.startswith("#"):
            continue
        if line.startswith("== "):
            names.append(tuple(line[3:].split("\t")))
            continue
        key, level, ws = line.split("\t")
        for w in ws.split():
            if (int(level), w) in topic:
                raise SystemExit(f"LỖI topics.tsv: {w} (cấp {level}) có hai chủ đề")
            topic[int(level), w] = key
    return names, topic


def split_even(ws, k):
    cuts = [round(i * len(ws) / k) for i in range(k + 1)]
    return [ws[a:b] for a, b in zip(cuts, cuts[1:])]


def topic_lessons(level, ws, topic_of, names):
    """ws: từ của cấp, đã xếp từ thông dụng đến ít gặp → [(tên chặng, tên bài, [từ])]"""
    name = dict(names)
    out, count = [], defaultdict(int)
    for r, band in enumerate(split_even(ws, ROUNDS[level]), 1):
        by = defaultdict(list)
        for w in band:
            by[topic_of(w)].append(w)
        for gname, keys in GROUPS:
            blocks, rest = [], []
            for k in keys:
                if len(by[k]) >= MIN_OWN:
                    blocks += [([k], part) for part in split_even(by[k], max(1, round(len(by[k]) / TARGET)))]
                elif by[k]:
                    rest.append((k, by[k]))
            # Chủ đề còn ít từ: ghép với chủ đề kế tiếp trong nhóm.
            cur_k, cur = [], []
            for k, part in rest:
                if cur and len(cur) + len(part) > MAX_SIZE:
                    blocks.append((cur_k, cur)); cur_k, cur = [], []
                cur_k, cur = cur_k + [k], cur + part
            if cur:
                small = min((b for b in blocks if len(b[1]) + len(cur) <= MAX_SIZE + 2), key=lambda b: len(b[1]), default=None)
                if len(cur) < 6 and small:
                    small[0].extend(k for k in cur_k if k not in small[0]); small[1].extend(cur)
                else:
                    blocks.append((cur_k, cur))
            for ks, part in blocks:
                if len(ks) == 1:
                    count[ks[0]] += 1
                    title = f"{name[ks[0]]} {count[ks[0]]}"
                else:
                    title = " · ".join(name[k].split(",")[0] for k in ks)
                out.append((f"Vòng {r} · {gname}", title, part))
    return out
