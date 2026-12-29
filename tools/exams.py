"""Đọc đề thi thử (tools/curated/exam_<cấp>_<số>.txt) thành JSON cho bảng exams.

Cấu trúc đề theo tài liệu chính thức của 汉考国际 (đề HSK 1–6 bản mới, thi chính thức từ 13/12/2026; HSK 7–9). Câu hỏi tự soạn.

    ---                  mở nhóm mới (ngân hàng đáp án riêng)
    # Nghe | 12            phần thi | số phút
    ## pick | hướng dẫn    dạng câu, xem dưới
    > 女: …                lời thoại (phần Nghe: đọc lên; phần khác: hiện ra). Dòng ">" sau một câu hỏi mở nhóm mới.
    ? câu hỏi | đúng | sai | sai      (pick) đáp án đúng viết đầu tiên, script tự xáo
    ? câu | ✓ hoặc ✗                  (judge)
    = vế trái | đáp án                (match) các đáp án của nhóm thành ngân hàng A, B, C…; "+ …" là đáp án thừa
    = 1 | đoạn văn                    (order) viết theo thứ tự đúng
    = câu có (pinyin) | chữ           (type)
    = câu hỏi | đáp án                (short) tự chấm
    = đề | từ bắt buộc | bài mẫu | số chữ tối thiểu     (write, speak) tự chấm

Hình: emoji (hiện bằng Fluent Emoji) hoặc @tên (ảnh trong photos.tsv); thêm hình mới thì chạy tools/build_pics.py.
"""
import os
import random
import re

CURATED_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "curated")
HAN = re.compile(r"[㐀-鿿]")


def lines_of(s):
    """"女: … / 男: …" → [["女", "…"], …]"""
    out = []
    for part in re.split(r" / (?=\S{1,2}: )", s):
        sp, text = part.split(": ", 1)
        out.append([{"M": "男", "F": "女", "N": ""}.get(sp, sp), text.strip()])
    return out


def exam_files():
    out = []
    for fn in os.listdir(CURATED_DIR):
        m = re.fullmatch(r"exam_(\d)_(\d+)\.txt", fn)
        if m:
            out.append((int(m[1]), int(m[2]), os.path.join(CURATED_DIR, fn)))
    return sorted(out)


def parse_exam(path, seed, show):
    """show(text) đổi chuỗi hiển thị sang dạng cuối (thêm pinyin cho HSK 1–2)."""
    rnd = random.Random(seed)
    sections, part, group, spoken = [], None, None, False
    say = lambda t: re.sub(r"\|[^\s|]+", "", t).replace(" ", "")

    def new_group():
        g = dict(i=[])
        part["g"].append(g)
        return g

    for ln, line in enumerate(open(path, encoding="utf-8"), 1):
        line = line.rstrip("\n")
        if not line.strip():
            continue
        if line == "---":
            group = None
        elif line.startswith("## "):
            kind, hint = line[3:].split(" | ", 1)
            part = dict(k=kind, h=hint, g=[])
            sections[-1]["p"].append(part)
            group = None
        elif line.startswith("# "):
            name, minutes = line[2:].split(" | ")
            spoken = name == "Nghe"
            sections.append(dict(n=name, m=int(minutes), p=[]))
        elif line.startswith("> "):
            if group is None or group["i"]:
                group = new_group()
            (sp, text), = lines_of(line[2:])
            if part["k"] == "order":
                continue
            if spoken or part["k"] == "speak":
                group.setdefault("a", []).append([sp, say(text)])
            else:
                group.setdefault("t", []).extend(show(x) for x in text.split("\\n"))
        else:
            if group is None:
                group = new_group()
            mark, body = line[0], re.split(r" ?(?<!\S)\| ", line[1:].strip() if line[1:].strip()[0] != "|" else " " + line[1:].strip())
            body = [b.strip() for b in body]
            k, item = part["k"], {}
            if mark == "+":
                group.setdefault("_bank", []).append(body[0])
                continue
            q = body[0].replace("★ ", "★")
            if k in ("pick", "judge"):
                assert mark == "?", (path, ln)
                if k == "judge":
                    assert body[1] in "✓✗", (path, ln)
                    item = dict(q=show(q), o=["Đúng", "Sai"], r=0 if body[1] == "✓" else 1)
                else:
                    opts = body[1:]
                    assert len(opts) in (3, 4) and len(set(opts)) == len(opts), (path, ln, opts)
                    order = opts[:]
                    rnd.shuffle(order)
                    item = dict(o=[show(o) for o in order], r=order.index(opts[0]))
                    if q:
                        item["q"] = show(q)
                    if spoken and q:
                        item["s"] = say(q)
            elif k in ("match", "order"):
                assert mark == "=" and len(body) == 2, (path, ln, body)
                group.setdefault("_bank", []).append(body[1])
                item["_a"] = body[1]
                if k == "order":
                    item["q"] = f"Đoạn {body[0]}"
                elif spoken:
                    item["a"] = [[s, say(t)] for s, t in lines_of(body[0])]
                else:
                    item["q"] = show(body[0])
            elif k == "type":
                item = dict(q=show(body[0]), x=body[1])
            else:  # short, write, speak
                assert k in ("short", "write", "speak") and mark == "=", (path, ln, k)
                item = dict(q=body[0].replace("\\n", "\n"), x=body[-1 if k == "short" else 2].replace("\\n", "\n"))
                if k != "short":
                    if body[1]:
                        item["w"] = body[1]
                    if len(body) > 3:
                        item["n"] = int(body[3])
            group["i"].append(item)
    for s in sections:
        for p in s["p"]:
            for g in p["g"]:
                bank = g.pop("_bank", None)
                if bank:
                    assert len(set(bank)) == len(bank), (path, bank)
                    order = bank[:]
                    while order == bank:
                        rnd.shuffle(order)
                    g["b"] = [show(b) for b in order]
                    for it in g["i"]:
                        it["r"] = order.index(it.pop("_a"))
    return sections


def count_items(sections):
    return [sum(len(g["i"]) for p in s["p"] for g in p["g"]) for s in sections]
