"""Tạo font giao diện từ Lexend (OFL 1.1, https://github.com/googlefonts/lexend):
ghép thêm các chữ pinyin còn thiếu (ǖ ǘ ǚ ǜ ǹ), cắt bớt ký tự không dùng, xuất TTF cho Android và WOFF2 cho web.

    python tools/build_font.py <Lexend[wght].ttf>      (cần: pip install fonttools brotli)
"""
import os, sys
from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.ttLib.tables._g_l_y_f import Glyph, GlyphComponent

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TTF = os.path.join(ROOT, "app/src/main/res/font/lexend.ttf")
WOFF = os.path.join(ROOT, "web/public/fonts/lexend.woff2")

font = TTFont(sys.argv[1])
cmap, glyf, gvar = font.getBestCmap(), font["glyf"], font["gvar"]  # đọc gvar trước khi thêm glyph


def bounds(name):
    g = glyf[name]
    g.recalcBounds(glyf)
    return g


def compose(ch, base, mark):
    """Thêm chữ [ch] = [base] + dấu [mark] đặt giữa, ngay phía trên."""
    if ord(ch) in cmap:
        return
    b, m = cmap[ord(base)], cmap[ord(mark)]
    gb, gm = bounds(b), bounds(m)
    dx = round((gb.xMin + gb.xMax) / 2 - (gm.xMin + gm.xMax) / 2)
    dy = round(gb.yMax + 45 - gm.yMin)
    comps = []
    for name, x, y in ((b, 0, 0), (m, dx, dy)):
        c = GlyphComponent()
        c.glyphName, c.x, c.y, c.flags = name, x, y, 0x0002 | 0x0004
        comps.append(c)
    comps[0].flags |= 0x0200  # USE_MY_METRICS
    g = Glyph()
    g.numberOfContours, g.components = -1, comps
    name = "uni%04X" % ord(ch)
    font.setGlyphOrder(font.getGlyphOrder() + [name])
    glyf.glyphs[name] = g
    glyf.glyphOrder = font.getGlyphOrder()
    g.recalcBounds(glyf)
    font["hmtx"][name] = font["hmtx"][b]
    gvar.variations[name] = []
    for t in font["cmap"].tables:
        if t.isUnicode():
            t.cmap[ord(ch)] = name


for ch, base, mark in (("ǖ", "ü", "¯"), ("ǘ", "ü", "´"), ("ǚ", "ü", "ˇ"), ("ǜ", "ü", "`"), ("ǹ", "n", "`")):
    compose(ch, base, mark)

keep = list(range(0x20, 0x250)) + list(range(0x300, 0x32A)) + list(range(0x1E00, 0x1F00)) + list(range(0x2010, 0x2040)) + [0x20AB, 0x2122, 0x2212, 0xD7]
opt = subset.Options()
opt.layout_features = ["kern", "liga", "mark", "mkmk", "ccmp", "tnum", "locl"]
opt.name_IDs = ["*"]
s = subset.Subsetter(opt)
s.populate(unicodes=keep)
s.subset(font)
for path, flavor in ((TTF, None), (WOFF, "woff2")):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    font.flavor = flavor
    font.save(path)
    print(path, os.path.getsize(path) // 1024, "KB")
