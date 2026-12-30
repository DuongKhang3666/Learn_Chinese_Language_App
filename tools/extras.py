"""Đọc nội dung luyện thêm (tools/curated/) thành bảng extras. id cố định trong từng loại: khoá tiến độ "<loại>:<id>".

confuse.txt — nhóm từ dễ nhầm (cf)
    # id | cấp | từ1 từ2 … | ý chính
    = từ | khi nào dùng            - câu | dịch        (ví dụ của từ ngay trên)
    ! điều cần nhớ                 > 12 34             (id bài ngữ pháp nói kỹ hơn)
    ? câu có ___ | đáp án | dịch [| các lựa chọn, mặc định là các từ của nhóm]
mistakes.txt — câu sai (er)
    @ mã | tên nhóm lỗi
    id | cấp | câu sai, chỗ sai trong [ ] | câu đúng | dịch | giải thích
situations.txt — hội thoại (st)
    # id | cấp | hình | tên | tên tiếng Trung | bối cảnh | vai A | vai B (người học)
    A: câu | dịch                  * mẫu câu | dịch
work.txt — lộ trình Đi làm (wk): như situations.txt, cấp là độ khó tương đương HSK
    == tên nhóm bài
    @ các từ của bài (mỗi từ chỉ ở một bài; tiến độ học từ: khoá "wv:<id>")
speak.txt — đề thi nói (sp)
    # id | cấp | số đề
    repeat | câu | dịch            photo | hình | câu mẫu | dịch
    retell | đoạn | dịch           story | hình hình … | bài mẫu | dịch
    answer | câu hỏi | dịch câu hỏi | bài mẫu | dịch
Câu tiếng Trung tách từ bằng dấu cách, "字|pīnyīn" để chỉ định cách đọc.
"""
import json
import os
import re

CURATED_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "curated")
BLANK = "___"


def lines(name):
    path = os.path.join(CURATED_DIR, name)
    if not os.path.exists(path):
        return
    for ln, line in enumerate(open(path, encoding="utf-8"), 1):
        line = line.strip()
        if line and not line.startswith("//"):
            yield f"{name}:{ln}", line


def cells(s):
    # "字|pīnyīn" không có dấu cách quanh gạch đứng nên không lẫn với gạch ngăn cột.
    return [c.strip() for c in s.split(" | ")]


def load_confuse(sent):
    out = []
    for at, line in lines("confuse.txt"):
        k, rest = line[0], line[1:].strip()
        c = cells(rest)
        if k == "#":
            words = c[2].split()
            cur = dict(tip=c[3], w=[], n=[], q=[], g=[])
            out.append(dict(kind="cf", id=int(c[0]), level=int(c[1]), title=" / ".join(words), sub=" ".join(words), data=cur))
        elif k == "=":
            cur["w"].append(dict(w=c[0], py=sent(c[0])[1].lower(), d=c[1], ex=[]))
        elif k == "-":
            cur["w"][-1]["ex"].append([*sent(c[0]), c[1]])
        elif k == "!":
            cur["n"].append(rest)
        elif k == ">":
            cur["g"] = [int(x) for x in rest.split()]
        elif k == "?":
            assert BLANK in c[0] and len(c) in (3, 4), at
            zh, py = sent(c[0].replace(BLANK, c[1]))
            o = c[3].split() if len(c) > 3 else out[-1]["sub"].split()
            assert c[1].replace("|", " ").split()[0] in o, f"{at}: đáp án không nằm trong lựa chọn"
            s = " ".join(t.split("|")[0] for t in c[0].split())
            cur["q"].append(dict(s=s, a=c[1].split("|")[0], o=o, zh=zh, py=py, vi=c[2]))
        else:
            raise SystemExit(f"LỖI {at}: {line}")
    return out


def load_mistakes(sent):
    out = []
    for at, line in lines("mistakes.txt"):
        if line[0] == "@":
            code, title = cells(line[1:])
            continue
        c = cells(line)
        assert len(c) == 6 and "[" in c[2], at
        toks, bad, inside = [], [], False
        for t in c[2].split():
            inside = inside or t.startswith("[")
            if inside:
                bad.append(len(toks))
            if t.endswith("]"):
                inside = False
            toks.append(t.strip("[]").split("|")[0])
        zh, py = sent(c[3])
        out.append(dict(kind="er", id=int(c[0]), level=int(c[1]), title=title, sub=code,
                        data=dict(w=toks, b=bad, zh=zh, py=py, vi=c[4], n=c[5])))
    return out


def load_situations(sent, name="situations.txt", kind="st"):
    out, group = [], ""
    for at, line in lines(name):
        if line.startswith("== "):
            group = line[3:]
        elif line[0] == "@":
            cur["w"] = line[1:].split()
        elif line[0] == "#":
            c = cells(line[1:])
            assert len(c) == 8, at
            cur = dict(icon=c[2], scene=c[5], a=c[6], b=c[7], l=[], k=[])
            if group:
                cur["g"] = group
            out.append(dict(kind=kind, id=int(c[0]), level=int(c[1]), title=c[3], sub=c[4], data=cur))
        elif line[0] == "*":
            zh, vi = cells(line[1:])
            cur["k"].append([*sent(zh), vi])
        else:
            who, rest = line.split(":", 1)
            zh, vi = cells(rest)
            assert who in "AB", at
            cur["l"].append([who, *sent(zh), vi])
    return out


def load_work(sent):
    return load_situations(sent, "work.txt", "wk")


def load_work_units():
    """[(tên nhóm, [từ])] của lộ trình Đi làm, theo thứ tự bài."""
    out = []
    for _, line in lines("work.txt"):
        if line.startswith("== "):
            out.append((line[3:], []))
        elif line[0] == "@":
            out[-1][1].extend(line[1:].split())
    return out


def work_sentences():
    """(câu tách từ, dịch) của mọi lời thoại và mẫu câu trong lộ trình Đi làm."""
    return [tuple(cells(line.split(":", 1)[1] if line[0] in "AB" else line[1:])) for _, line in lines("work.txt") if line[:2] in ("A:", "B:", "* ")]


def load_speak(sent):
    out = []
    for at, line in lines("speak.txt"):
        if line[0] == "#":
            c = cells(line[1:])
            cur = []
            out.append(dict(kind="sp", id=int(c[0]), level=int(c[1]), title=f"Đề {c[2]}", sub=c[2], data=cur))
            continue
        k, *c = cells(line)
        it = dict(t=k)
        if k in ("photo", "story"):
            it["p"] = c.pop(0).split()
        elif k == "answer":
            q, qvi = c.pop(0), c.pop(0)
            it["q"], it["qpy"] = sent(q)
            it["qvi"] = qvi
        elif k not in ("repeat", "retell"):
            raise SystemExit(f"LỖI {at}: {line}")
        assert len(c) == 2, at
        it["zh"], it["py"] = sent(c[0])
        it["vi"] = c[1]
        cur.append(it)
    return out


def load_extras(sent):
    out = load_confuse(sent) + load_mistakes(sent) + load_situations(sent) + load_work(sent) + load_speak(sent)
    keys = [(x["kind"], x["id"]) for x in out]
    dup = {k for k in keys if keys.count(k) > 1}
    if dup:
        raise SystemExit(f"LỖI extras: id trùng {sorted(dup)}")
    for x in out:
        x["data"] = json.dumps(x["data"], ensure_ascii=False, separators=(",", ":"))
    print("  luyện thêm:", {k: sum(1 for x in out if x["kind"] == k) for k in ("cf", "er", "st", "wk", "sp")})
    return out
