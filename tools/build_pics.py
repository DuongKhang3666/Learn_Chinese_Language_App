"""Hình minh hoạ đóng gói trong app: app/src/main/assets/pic/<mã>.webp (bản web chép từ đây khi build).

- Emoji trong đề thi, chủ đề, huy hiệu → Fluent Emoji 3D của Microsoft (MIT, https://github.com/microsoft/fluentui-emoji).
  Tên file = mã Unicode nối bằng "-", bỏ fe0f (🍚 → 1f35a.webp).
- Ảnh chụp: tools/curated/photos.tsv (tên, tâm cắt, giấy phép, tác giả, trang nguồn), trong đề ghi @tên.

    python -I tools/build_pics.py --list                    in đường dẫn cần lấy trong kho Fluent Emoji
    python -I tools/build_pics.py --fluent <kho>            tạo hình emoji
    python -I tools/build_pics.py --photos <thư mục ảnh gốc> tạo ảnh (file gốc: <tên>.jpg)
Cần Pillow. Ảnh được cắt vuông theo cột "tâm": x,y (0 đến 1), độ phóng.
"""
import csv
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CURATED = os.path.join(ROOT, "tools", "curated")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "pic")
_ONE = "[\U0001F000-\U0001FAFF\u2600-\u2604\u2607-\u26FF\u2705\u2708-\u270D\u2709\u231A\u23F0\u2744\u27A1\u2B05-\u2B07\u2B50]"
EMOJI = re.compile(f"{_ONE}[\ufe0f\U0001F3FB-\U0001F3FF]*(?:\u200d[\U0001F000-\U0001FAFF\u2600-\u27BF]\ufe0f?)*")
# Emoji viết trong code (TOPIC_ICONS, huy hiệu, kết quả).
IN_CODE = "👶 🩺 😊 🎭 🏠 🍜 👕 ✈️ 🌳 🎓 💼 💰 🔬 📰 🎨 ⚽ 🏙️ ⚖️ 💬 💡 🏃 📈 📏 ⏰ 🧭 🔗 📦 🀄 📘 📚 🧠 🔥 📐 📖 🏆".split()


def code(e):
    return "-".join(f"{ord(c):x}" for c in e if c != "\ufe0f")


def needed():
    out = set(IN_CODE)
    for p in glob.glob(os.path.join(CURATED, "exam_*.txt")):
        out |= set(EMOJI.findall(open(p, encoding="utf-8").read()))
    for name in ("situations.txt", "work.txt"):  # cột hình của dòng "# id | cấp | [nhóm |] hình | …"
        for line in open(os.path.join(CURATED, name), encoding="utf-8"):
            if line[0] == "#":
                out |= set(EMOJI.findall(line))
    return {code(e): e for e in out}


def photos():
    p = os.path.join(CURATED, "photos.tsv")
    return list(csv.DictReader(open(p, encoding="utf-8"), delimiter="\t")) if os.path.exists(p) else []


def fluent_paths(repo):
    """mã → đường dẫn PNG 3D trong kho."""
    index = {}
    for m in glob.glob(os.path.join(repo, "assets", "*", "metadata.json")):
        d = json.load(open(m, encoding="utf-8"))
        folder = os.path.basename(os.path.dirname(m))
        slug = folder.lower().replace(" ", "_")
        tones = "unicodeSkintones" in d
        index["-".join(x for x in d["unicode"].split() if x != "fe0f")] = (
            f"assets/{folder}/Default/3D/{slug}_3d_default.png" if tones else f"assets/{folder}/3D/{slug}_3d.png")
    return index


def save(im, name, size, q):
    from PIL import Image
    im.resize((size, size), Image.LANCZOS).save(os.path.join(OUT, name + ".webp"), "WEBP", quality=q, method=6)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    mode, src = sys.argv[1], sys.argv[2]
    need = needed()
    if mode in ("--list", "--fluent"):
        index = fluent_paths(src)
        missing = [f"{e} {c}" for c, e in need.items() if c not in index]
        if missing:
            print("THIẾU:", missing, file=sys.stderr)
        if mode == "--list":
            print("\n".join(index[c] for c in need if c in index))
            return
    from PIL import Image
    os.makedirs(OUT, exist_ok=True)
    if mode == "--fluent":
        for c in need:
            if c in index:
                save(Image.open(os.path.join(src, index[c])).convert("RGBA"), c, 160, 82)
    else:
        for r in photos():
            im = Image.open(os.path.join(src, r["tên"] + ".jpg")).convert("RGB")
            x, y, zoom = map(float, r["tâm"].split(","))
            side = min(im.size) / zoom
            left = min(max(im.width * x - side / 2, 0), im.width - side)
            top = min(max(im.height * y - side / 2, 0), im.height - side)
            save(im.crop(tuple(map(round, (left, top, left + side, top + side)))), r["tên"], 400, 78)
    keep = {c + ".webp" for c in need} | {r["tên"] + ".webp" for r in photos()}
    for f in os.listdir(OUT):
        if f.endswith(".webp") and f not in keep:
            os.remove(os.path.join(OUT, f))
    fs = [f for f in os.listdir(OUT) if f.endswith(".webp")]
    print(len(fs), "hình,", sum(os.path.getsize(os.path.join(OUT, f)) for f in fs) // 1024, "KB; thiếu:", sorted(keep - set(fs)))


if __name__ == "__main__":
    main()
