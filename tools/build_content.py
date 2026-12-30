"""
Tạo app/src/main/assets/content.db từ các nguồn dữ liệu mở.

Cách dùng:
    python -I tools/build_content.py <thư_mục_dữ_liệu_thô>

Thư mục dữ liệu thô cần có (tải bằng tools/download_data.sh):
    complete.min.json        drkameleon/complete-hsk-vocabulary (MIT) — pinyin, độ thông dụng, nghĩa tiếng Anh
    CVDICT.u8                ph0ngp/CVDICT (CC BY-SA 4.0) — từ điển Trung–Việt
    unihan/Unihan_*.txt      Unicode Unihan — âm Hán Việt (kVietnamese)
    graphics.txt             skishore/makemeahanzi (Arphic PL) — nét viết
    cmn_sentences.tsv.bz2, vie_sentences.tsv.bz2, eng_sentences.tsv.bz2,
    cmn-vie_links.tsv.bz2, cmn-eng_links.tsv.bz2   Tatoeba (CC BY 2.0 FR) — câu ví dụ

Cấp HSK của từ, chữ lấy theo đề cương HSK mới (11/2025, thi từ 2026) trong tools/syllabus/ (ofou/hsk, MIT).
Từ chỉ có trong danh sách HSK 2021 được giữ ở cấp 8 = "Mở rộng" để thẻ ôn cũ không mất nội dung.

Nội dung biên soạn tay trong tools/curated/: lessons.txt (bài theo chủ đề HSK 1–3), words_*.tsv, examples_*.tsv, grammar_*.json, reading_*.json.

Schema bảng lấy từ app/schemas/.../ContentDatabase/<version>.json do Room xuất ra,
nên file .db luôn khớp đúng với entity Kotlin.
"""
import bz2
import csv
import json
import os
import re
import sqlite3
import sys
import unicodedata
from collections import Counter, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from audio_pack import pack_audio  # noqa: E402
from char_parts import char_columns, load_radicals  # noqa: E402
from extras import load_extras  # noqa: E402
from exams import count_items, exam_files, parse_exam  # noqa: E402
import polyphones  # noqa: E402
from extras import load_work_units, work_sentences  # noqa: E402
from topic_lessons import load_topics, split_even, topic_lessons  # noqa: E402
from word_class import TIME_TOPIC, syllabus_codes, word_class  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCHEMA_DIR = os.path.join(ROOT, "app", "schemas", "vn.hoctiengtrung.data.content.ContentDatabase")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "content.db")
CURATED_DIR = os.path.join(ROOT, "tools", "curated")
SYLLABUS_DIR = os.path.join(ROOT, "tools", "syllabus")
EXTRA_LEVEL = 8  # từ ngoài đề cương mới
SYLLABUS_LEVEL = {"一": 1, "二": 2, "三": 3, "四": 4, "五": 5, "六": 6, "七": 7}
HAN_RE = re.compile(r"[㐀-鿿豈-﫿]")

# ---------------------------------------------------------------- pinyin

TONE_MARKS = {
    "a": "āáǎàa", "e": "ēéěèe", "i": "īíǐìi", "o": "ōóǒòo", "u": "ūúǔùu", "ü": "ǖǘǚǜü",
}


def syllable_to_mark(syl: str) -> str:
    """'hao3' -> 'hǎo', 'lu:4' -> 'lǜ', 'ma5' -> 'ma'."""
    m = re.fullmatch(r"([A-Za-zü:]+)([1-5])", syl)
    if not m:
        return syl.replace("u:", "ü").replace("U:", "Ü")
    body, tone = m.group(1).replace("u:", "ü").replace("U:", "Ü").replace("v", "ü"), int(m.group(2))
    if tone == 5:
        return body
    low = body.lower()
    if "a" in low:
        idx = low.index("a")
    elif "e" in low:
        idx = low.index("e")
    elif "ou" in low:
        idx = low.index("o")
    else:
        idx = max(i for i, ch in enumerate(low) if ch in "aeiouü") if any(ch in "aeiouü" for ch in low) else -1
    if idx < 0:
        return body
    ch = low[idx]
    marked = TONE_MARKS[ch][tone - 1]
    if body[idx].isupper():
        marked = marked.upper()
    return body[:idx] + marked + body[idx + 1:]


def numeric_to_marks(p: str) -> str:
    return " ".join(syllable_to_mark(s) for s in p.split())


def plain(p: str) -> str:
    """Bỏ dấu thanh/số, khoảng trắng; ü -> v; chữ thường."""
    p = p.replace("u:", "v").replace("ü", "v").replace("Ü", "v")
    p = unicodedata.normalize("NFD", p)
    p = "".join(c for c in p if unicodedata.category(c) != "Mn")
    return re.sub(r"[^a-z]", "", p.lower())


def numeric_key(p: str) -> str:
    p = p.lower().replace("u:", "v").replace("ü", "v")
    return re.sub(r"\s+", "", p)


# ---------------------------------------------------------------- nguồn

def load_cvdict(path):
    entries = []
    line_re = re.compile(r"^(\S+) (\S+) \[([^\]]*)\] /(.*)/\s*$")
    with open(path, encoding="utf-8") as f:
        for line in f:
            if line.startswith("#"):
                continue
            m = line_re.match(line.strip())
            if not m:
                continue
            trad, simp, pin, defs = m.groups()
            entries.append((trad, simp, pin, [d for d in defs.split("/") if d]))
    return entries


REF_RE = re.compile(r"([㐀-鿿|]+)\[([^\]]+)\]")


SKIP_PART = re.compile(r"biến thể|variant|^họ\b|^surname|xem |dùng trong|[A-Za-z㐀-鿿]*\[|[㐀-鿿]")
VARIANT_PREFIX = ("biến thể của", "biến thể cũ của", "variant of", "dạng cổ của", "old variant", "dạng khác của")
PINYIN_REF_RE = re.compile(r"\s*\[[A-Za-z0-9:,ü ]+\]")


def clean_defs(defs, limit=4):
    out, classifiers = [], []
    for d in defs:
        d = REF_RE.sub(lambda m: m.group(1).split("|")[-1], d)
        d = PINYIN_REF_RE.sub("", d).strip()
        if d.startswith(("CL:", "LT:")):
            classifiers.append(d[3:].strip())
            continue
        low = d.lower()
        if low.startswith(VARIANT_PREFIX) and (out or len(defs) > 1):
            continue
        if d and d not in out:
            out.append(d)
    text = "; ".join(out[:limit])
    if classifiers:
        text += f" (lượng từ: {', '.join(c.split(',')[0] for c in classifiers[:1])})"
    return text


def load_unihan(unihan_dir):
    viet, mandarin, trad_variant = {}, {}, {}
    with open(os.path.join(unihan_dir, "Unihan_Readings.txt"), encoding="utf-8") as f:
        for line in f:
            if not line.startswith("U+"):
                continue
            cp, field, val = line.rstrip("\n").split("\t", 2)
            ch = chr(int(cp[2:], 16))
            if field == "kVietnamese":
                viet[ch] = [v for v in val.split() if v]
            elif field == "kMandarin":
                mandarin[ch] = val.split()[0]
    with open(os.path.join(unihan_dir, "Unihan_Variants.txt"), encoding="utf-8") as f:
        for line in f:
            if not line.startswith("U+"):
                continue
            cp, field, val = line.rstrip("\n").split("\t", 2)
            if field == "kTraditionalVariant":
                ch = chr(int(cp[2:], 16))
                trad_variant[ch] = [chr(int(v[2:].split("<")[0], 16)) for v in val.split()]
    return viet, mandarin, trad_variant


def load_wiktionary_hanviet(path):
    """Âm Hán Việt từ Wiktionary (bản trích kaikki.org, CC BY-SA). Trả về {chữ: [âm, ...]}."""
    out = defaultdict(list)
    loose = defaultdict(list)
    gloss_re = re.compile(r"Sino-Vietnamese reading of (.+)")

    def add(ch, r, target=out):
        r = r.strip().lower()
        if r and " " not in r and len(ch) == 1 and HAN_RE.match(ch) and r not in target[ch]:
            target[ch].append(r)

    if not os.path.exists(path):
        return out, loose
    with open(path, encoding="utf-8") as f:
        for line in f:
            if '"romanization"' not in line and "han-viet-reading" not in line:
                continue
            d = json.loads(line)
            if d.get("pos") == "romanization":
                for s in d.get("senses", []):
                    for g in s.get("glosses", []):
                        m = gloss_re.match(g)
                        if m:
                            for ch in re.findall(r"[㐀-鿿豈-﫿]", m.group(1)):
                                add(ch, d["word"])
            elif d.get("pos") == "character":
                rels = list(d.get("related", []))
                for s in d.get("senses", []):
                    rels += s.get("related", [])
                for rel in rels:
                    if "han-viet-reading" in rel.get("tags", []):
                        add(d["word"], rel["word"])
    # Bổ sung: mục chữ Hán chỉ có "forms" Hán-Nôm (lẫn âm Nôm, nên xếp sau).
    with open(path, encoding="utf-8") as f:
        for line in f:
            if '"Hán-Nôm"' not in line or '"character"' not in line:
                continue
            d = json.loads(line)
            if d.get("pos") == "character":
                for fm in d.get("forms", []):
                    if "Hán-Nôm" in fm.get("tags", []):
                        add(d["word"], fm["form"], loose)
    return out, loose


# Âm Hán Việt chuẩn cho các chữ thông dụng mà dữ liệu tự động hay chọn sai/thiếu.
HANVIET_OVERRIDES = {
    "这": "giá", "這": "giá", "们": "môn", "們": "môn", "很": "ngận", "她": "tha", "它": "tha",
    "您": "nâm", "做": "tố", "了": "liễu", "也": "dã", "吗": "ma", "呢": "ni", "吧": "ba",
    "那": "na", "哪": "na", "什": "thập", "么": "ma", "怎": "chẩm", "谁": "thùy", "爸": "ba",
    "妈": "ma", "哥": "ca", "姐": "tỉ", "弟": "đệ", "妹": "muội", "喝": "hát", "吃": "ngật",
    "看": "khán", "听": "thính", "写": "tả", "读": "độc", "学": "học", "习": "tập", "汉": "hán",
    "语": "ngữ", "字": "tự", "岁": "tuế", "块": "khối", "钱": "tiền", "点": "điểm", "分": "phân",
    "饭": "phạn", "菜": "thái", "茶": "trà", "水": "thủy", "杯": "bôi", "桌": "trác", "椅": "ỷ",
    "电": "điện", "脑": "não", "视": "thị", "影": "ảnh", "猫": "miêu", "狗": "cẩu", "米": "mễ",
    "苹": "bình", "果": "quả", "热": "nhiệt", "冷": "lãnh", "睡": "thụy", "觉": "giác",
    "住": "trú", "想": "tưởng", "爱": "ái", "喜": "hỉ", "欢": "hoan", "认": "nhận", "识": "thức",
    "朋": "bằng", "友": "hữu", "同": "đồng", "医": "y", "院": "viện", "生": "sinh", "先": "tiên",
    "小": "tiểu", "大": "đại", "多": "đa", "少": "thiểu", "个": "cá", "和": "hòa", "的": "đích",
    "好": "hảo", "说": "thuyết", "话": "thoại", "打": "đả", "开": "khai", "车": "xa", "出": "xuất",
    "租": "tô", "飞": "phi", "机": "cơ", "站": "trạm", "商": "thương", "店": "điếm", "买": "mãi",
    "卖": "mại", "东": "đông", "西": "tây", "衣": "y", "服": "phục", "天": "thiên", "气": "khí",
    "雨": "vũ", "下": "hạ", "上": "thượng", "前": "tiền", "后": "hậu", "里": "lí", "外": "ngoại",
    "家": "gia", "能": "năng", "会": "hội", "去": "khứ", "来": "lai", "回": "hồi", "坐": "tọa",
    "叫": "khiếu", "名": "danh", "今": "kim", "明": "minh", "昨": "tạc", "年": "niên", "月": "nguyệt",
    "日": "nhật", "号": "hiệu", "星": "tinh", "期": "kỳ", "时": "thời", "候": "hậu", "现": "hiện",
    "在": "tại", "中": "trung", "午": "ngọ", "国": "quốc", "北": "bắc", "京": "kinh", "儿": "nhi",
    "子": "tử", "女": "nữ", "男": "nam", "人": "nhân", "老": "lão", "师": "sư", "校": "hiệu",
    "工": "công", "作": "tác", "些": "ta", "没": "một", "不": "bất", "对": "đối", "起": "khởi",
    "谢": "tạ", "客": "khách", "气": "khí", "再": "tái", "见": "kiến", "请": "thỉnh", "问": "vấn",
    "喂": "uy", "几": "kỉ", "本": "bản", "书": "thư", "都": "đô", "就": "tựu", "还": "hoàn",
    "要": "yếu", "让": "nhượng", "给": "cấp", "跟": "căn", "从": "tòng", "到": "đáo", "把": "bả",
    "被": "bị", "比": "tỉ", "得": "đắc", "地": "địa", "着": "trứ", "过": "quá", "跑": "bão",
    "笑": "tiếu", "快": "khoái", "慢": "mạn", "长": "trường", "高": "cao", "累": "lụy",
    "忙": "mang", "病": "bệnh", "药": "dược", "身": "thân", "体": "thể", "眼": "nhãn", "睛": "tinh",
    "脸": "kiểm", "鼻": "tị", "嘴": "chủy", "手": "thủ", "脚": "cước", "颜": "nhan", "色": "sắc",
    "红": "hồng", "白": "bạch", "黑": "hắc", "蓝": "lam", "绿": "lục", "黄": "hoàng", "鱼": "ngư",
    "鸡": "kê", "蛋": "đản", "肉": "nhục", "面": "diện", "包": "bao", "饺": "giảo", "糖": "đường",
    "咖": "ca", "啡": "phê", "啤": "bi", "酒": "tửu", "奶": "nãi", "牛": "ngưu", "旁": "bàng",
    "边": "biên", "左": "tả", "右": "hữu", "间": "gian", "房": "phòng", "门": "môn", "路": "lộ",
    "走": "tẩu", "远": "viễn", "近": "cận", "离": "li", "已": "dĩ", "经": "kinh", "正": "chính",
    "真": "chân", "非": "phi", "常": "thường", "最": "tối", "太": "thái", "更": "canh", "又": "hựu",
    "因": "nhân", "为": "vi", "所": "sở", "以": "dĩ", "但": "đãn", "是": "thị", "如": "như",
    "虽": "tuy", "然": "nhiên", "可": "khả", "觉": "giác", "怕": "phạ", "怪": "quái", "做": "tố",
    "帮": "bang", "助": "trợ", "找": "trảo", "送": "tống", "等": "đẳng", "准": "chuẩn", "备": "bị",
    "完": "hoàn", "错": "thác", "懂": "đổng", "知": "tri", "道": "đạo", "告": "cáo", "诉": "tố",
    "该": "cai", "应": "ưng", "必": "tất", "须": "tu", "已经": "", "旅": "lữ", "游": "du",
    "便": "tiện", "宜": "nghi", "贵": "quý", "新": "tân", "旧": "cựu", "鞋": "hài", "穿": "xuyên",
    "洗": "tẩy", "澡": "táo", "歌": "ca", "唱": "xướng", "跳": "khiêu", "舞": "vũ", "玩": "ngoạn",
    "球": "cầu", "踢": "thích", "篮": "lam", "运": "vận", "动": "động", "考": "khảo", "试": "thí",
    "题": "đề", "课": "khóa", "班": "ban", "教": "giáo", "室": "thất", "黑板": "", "铅": "duyên",
    "笔": "bút", "纸": "chỉ", "张": "trương", "件": "kiện", "条": "điều", "双": "song", "次": "thứ",
    "第": "đệ", "些": "ta", "每": "mỗi", "两": "lưỡng", "零": "linh", "一": "nhất", "二": "nhị",
    "三": "tam", "四": "tứ", "五": "ngũ", "六": "lục", "七": "thất", "八": "bát", "九": "cửu",
    "十": "thập", "百": "bách", "千": "thiên", "万": "vạn", "半": "bán", "刻": "khắc", "早": "tảo",
    "晚": "vãn", "上午": "", "啊": "a", "哦": "ngạc", "嗯": "ân", "呀": "nha", "哈": "cáp",
    "办": "biện", "场": "trường", "闻": "văn", "亮": "lượng", "父": "phụ", "祖": "tổ",
    "我": "ngã", "录": "lục", "率": "suất", "筷": "khoái", "袜": "miệt", "贴": "thiếp", "迅": "tấn",
    "逛": "cuống", "合": "hợp", "延": "diên", "容": "dung", "厅": "sảnh", "抓": "trảo", "属": "thuộc", "易": "dị", "树": "thụ", "石": "thạch", "厂": "xưởng", "员": "viên", "联": "liên", "用": "dụng", "事": "sự", "已": "dĩ", "雨": "vũ", "五": "ngũ", "女": "nữ",
}
# Chữ đa âm: âm Hán Việt theo cách đọc (pinyin số hoặc không dấu).
POLY_HV = {
    "长": {"zhang": "trưởng", "chang": "trường"}, "乐": {"yue": "nhạc", "le": "lạc"},
    "为": {"wei4": "vị", "wei2": "vi"}, "少": {"shao4": "thiếu", "shao3": "thiểu"},
    "脏": {"zang1": "tang", "zang4": "tạng"}, "分": {"fen4": "phận", "fen1": "phân"},
    "便": {"pian": "tiện", "bian": "tiện"}, "相": {"xiang4": "tướng", "xiang1": "tương"},
    "重": {"chong": "trùng", "zhong": "trọng"}, "行": {"hang": "hàng", "xing": "hành"},
    "干": {"gan4": "cán", "gan1": "can"}, "会": {"kuai": "cối", "hui": "hội"},
    "角": {"jue": "giác", "jiao": "giác"}, "降": {"xiang": "hàng", "jiang": "giáng"},
    "调": {"diao": "điệu", "tiao": "điều"}, "种": {"zhong": "chủng"},
    "好": {"hao4": "hiếu", "hao3": "hảo"}, "处": {"chu4": "xứ", "chu3": "xử"},
    "当": {"dang4": "đáng", "dang1": "đương"}, "更": {"geng4": "cánh", "geng1": "canh"},
    "只": {"zhi1": "chích", "zhi3": "chỉ"}, "传": {"zhuan": "truyện", "chuan": "truyền"},
    "藏": {"zang": "tạng", "cang": "tàng"}, "朝": {"chao": "triều", "zhao": "triêu"},
    "将": {"jiang1": "tương", "jiang4": "tướng"}, "率": {"lv": "suất", "shuai": "suất"},
    "恶": {"e4": "ác", "wu4": "ố", "e3": "ác"}, "应": {"ying1": "ưng", "ying4": "ứng"},
    "得": {"de": "đắc", "dei": "đắc"}, "觉": {"jiao": "giác", "jue": "giác"},
    "数": {"shu3": "số", "shu4": "số"}, "还": {"huan": "hoàn", "hai": "hoàn"},
    "背": {"bei": "bối"}, "教": {"jiao": "giáo"}, "差": {"cha": "sai", "chai": "sai", "ci": "si"},
    "说": {"shui": "thuyết", "shuo": "thuyết"}, "着": {"zhao": "trước", "zhe": "trứ", "zhuo": "trước"},
    "难": {"nan4": "nạn", "nan2": "nan"}, "空": {"kong4": "không", "kong1": "không"},
    "似": {"shi": "tự", "si": "tự"}, "看": {"kan": "khán"}, "倒": {"dao3": "đảo", "dao4": "đảo"},
    "假": {"jia4": "giá", "jia3": "giả"}, "量": {"liang": "lượng"}, "供": {"gong": "cung"},
    "参": {"can": "tham", "shen": "sâm"}, "系": {"xi": "hệ", "ji": "hệ"}, "都": {"dou": "đô", "du": "đô"},
    "大": {"da": "đại", "dai": "đại"}, "车": {"che": "xa", "ju": "xa"}, "地": {"de": "địa", "di": "địa"},
    "和": {"he": "hòa", "huo": "hòa"}, "要": {"yao4": "yếu", "yao1": "yêu"},
    "强": {"qiang": "cường", "jiang": "cưỡng"}, "似乎": {}, "济": {"ji": "tế"},
    "露": {"lu": "lộ", "lou": "lộ"}, "薄": {"bao": "bạc", "bo": "bạc"}, "血": {"xie": "huyết", "xue": "huyết"},
    "看": {"kan": "khán"}, "朴": {"pu": "phác"}, "转": {"zhuan": "chuyển"}, "曾": {"ceng": "tằng", "zeng": "tăng"},
}

HANVIET_OVERRIDES.update({
    "任": "nhiệm", "责": "trách", "拍": "phách", "达": "đạt", "义": "nghĩa", "胖": "bàn", "齐": "tề",
    "剧": "kịch", "衫": "sam", "础": "sở", "带": "đới", "希": "hy", "箱": "tương", "汁": "trấp",
    "规": "quy", "赛": "tái", "际": "tế",
    "园": "viên", "原": "nguyên", "检": "kiểm", "餐": "xan", "咱": "cha", "疼": "đông", "碰": "bính",
    "爬": "ba", "晴": "tình", "掉": "điệu", "推": "thôi", "板": "bản", "司": "ty", "单": "đơn",
    "受": "thụ", "鸟": "điểu", "腿": "thối", "骑": "kỵ", "省": "tỉnh", "随": "tùy", "座": "tọa",
    "忘": "vong", "差": "sai", "难": "nan", "山": "sơn", "坏": "hoại", "假": "giả", "行": "hành",
    "政": "chính", "稳": "ổn", "挑": "khiêu", "季": "quý", "顶": "đỉnh", "殊": "thù", "松": "tùng",
    "斗": "đấu", "销": "tiêu", "临": "lâm", "镜": "kính", "湿": "thấp", "暗": "ám", "伙": "hỏa",
    "摸": "mạc", "袋": "đại", "寄": "ký", "摇": "dao", "沉": "trầm", "折": "chiết", "扩": "khuếch",
    "笨": "bổn", "棵": "khỏa", "综": "tổng", "胸": "hung", "叶": "diệp", "宁": "ninh", "鲜": "tiên",
    "王": "vương", "乎": "hồ", "归": "quy", "圾": "sắc",
    "搞": "cảo", "唯": "duy", "拥": "ủng", "抢": "thương", "傻": "sọa", "棒": "bổng", "厌": "yếm",
    "呆": "ngai", "协": "hiệp", "摄": "nhiếp", "射": "xạ", "偷": "thâu", "肤": "phu", "厉": "lệ",
    "骗": "phiến", "滚": "cổn", "击": "kích", "洞": "động", "扔": "nhưng", "咬": "giảo", "贷": "thải",
    "瘦": "sấu", "稍": "sảo", "滑": "hoạt", "剪": "tiễn", "挤": "tễ", "染": "nhiễm", "赔": "bồi",
    "汗": "hãn", "挣": "tranh", "肩": "kiên", "逻": "la", "铃": "linh", "悄": "tiễu", "煤": "môi",
    "帘": "liêm", "柜": "quỹ", "胶": "giao", "羽": "vũ", "慰": "úy", "岸": "ngạn", "咳": "khái",
    "啦": "lạp", "哇": "oa", "混": "hỗn", "滴": "tích", "赚": "trám", "搭": "đáp", "爽": "sảng",
    "档": "đáng", "杆": "can", "予": "dữ", "咨": "tư", "泥": "nê", "踩": "thải", "趟": "thảng",
    "佛": "phật", "账": "trướng", "轨": "quỹ", "扑": "phác", "磨": "ma", "洁": "khiết", "串": "xuyến",
    "践": "tiễn", "晓": "hiểu", "纠": "củ", "渡": "độ", "拐": "quải", "洪": "hồng", "聘": "sính",
    "捕": "bổ", "铅": "diên", "栏": "lan",
})

# Từ mới của đề cương 2025
HANVIET_OVERRIDES.update({
    "洲": "châu", "椎": "chùy", "侄": "điệt", "蝴": "hồ", "激": "kích", "漱": "thấu", "甥": "sanh", "璨": "xán", "璀": "thôi", "簸": "bá", "矗": "súc", "淳": "thuần", "喷": "phún", "嚏": "đế", "梭": "toa", "钢": "cương", "疙": "ngật", "瘩": "đáp", "耘": "vân", "骼": "cách", "夯": "hãng", "暨": "kỵ", "煎": "tiên", "肴": "hào", "侥": "nghiêu", "湛": "trạm", "抉": "quyết", "莅": "lị", "聆": "linh", "腼": "miễn", "腆": "điến", "茉": "mạt", "莉": "lị", "螃": "bàng", "蟹": "giải", "跷": "khiêu", "惬": "khiếp", "锲": "khiết", "睐": "lãi", "眶": "khuông", "帚": "trửu", "扫": "tảo", "邃": "thúy", "檐": "diêm", "疵": "tì", "轴": "trục", "揠": "yết", "紊": "vặn", "淤": "ứ", "帷": "duy", "幄": "ác", "熨": "uất", "粕": "phách", "蹋": "đạp", "辗": "triển", "蛀": "chú", "茁": "truất", "嚣": "hiêu", "憨": "hàm",
})

# HSK 7–9: chữ thiếu âm hoặc bị lấy âm Nôm
HANVIET_OVERRIDES.update({
    "哦": "nga", "哎": "ai", "唉": "ai", "勒": "lặc", "嘿": "hắc", "尴": "giam", "尬": "giới",
    "耍": "sái", "钥": "thược", "匙": "thi", "邦": "bang", "甩": "suất", "涂": "đồ", "瓦": "ngõa",
    "瞎": "hạt", "署": "thự", "痕": "ngân", "溃": "hội", "涯": "nhai", "催": "thôi", "捏": "niết",
    "擅": "thiện", "晃": "hoảng", "戳": "trạc", "撼": "hám", "厦": "hạ", "霉": "môi", "歪": "oai",
    "幢": "tràng", "翘": "kiều", "绎": "dịch", "肪": "phương", "沾": "triêm", "捞": "lao",
    "睁": "tranh", "拦": "lan", "槽": "tào", "愚": "ngu", "惕": "dịch", "苗": "miêu", "誓": "thệ",
    "瞄": "miêu", "泣": "khấp", "捅": "thống", "艾": "ngải", "搅": "giảo", "罕": "hãn", "毯": "thảm",
    "摊": "than", "哄": "hống", "沮": "trở", "炖": "đôn", "蹦": "bính", "枕": "chẩm", "厢": "sương",
    "豹": "báo", "熏": "huân", "痒": "dương", "崭": "tiệm", "涌": "dũng", "耽": "đam", "剥": "bác",
    "吩": "phân", "咐": "phó", "缚": "phược", "垮": "khoa", "睹": "đổ", "兑": "đoái", "悦": "duyệt",
    "蜡": "lạp", "扛": "giang", "篷": "bồng", "颤": "chiến", "剖": "phẫu", "挪": "na", "郁": "uất",
    "渗": "sấm", "卜": "bặc", "斥": "xích", "抚": "phủ", "鄙": "bỉ", "遮": "già", "琢": "trác",
    "挫": "tỏa", "株": "chu", "框": "khuông", "叭": "bá", "帆": "phàm", "搂": "lâu", "缴": "chước",
    "咽": "yết", "葱": "thông", "浸": "tẩm", "筛": "si", "掺": "sam", "妄": "vọng", "笼": "lung",
    "痰": "đàm", "剔": "thích", "驱": "khu", "崖": "nhai", "拣": "giản", "捍": "hãn", "拎": "linh",
    "鸣": "minh", "扳": "ban", "攒": "toàn", "棘": "cức", "眨": "trát", "撇": "phiết", "惭": "tàm",
    "缸": "cang", "酗": "húc", "卷": "quyển", "圈": "khuyên", "呛": "thương", "阐": "xiển", "槛": "hạm", "姥": "lão", "掠": "lược", "溶": "dung",
    "捣": "đảo", "淹": "yêm", "晤": "ngộ", "嚷": "nhương", "躯": "khu", "瓣": "biện", "泽": "trạch",
    "焚": "phần", "纽": "nữu", "渺": "miểu", "抨": "phanh", "涮": "xoát", "揣": "sủy", "滞": "trệ",
    "囱": "thông", "纺": "phưởng", "溉": "khái", "沼": "chiểu", "栓": "xuyên", "溪": "khê",
    "汹": "hung", "卉": "hủy", "窍": "khiếu", "缔": "đế", "澜": "lan", "莲": "liên", "韵": "vận",
    "畔": "bạn", "巷": "hạng", "仆": "bộc", "屯": "đồn", "哆": "đa", "嗦": "toa", "旭": "húc",
    "涤": "địch", "秉": "bỉnh", "杠": "giang", "芦": "lô", "冈": "cương", "汛": "tấn", "丘": "khâu",
    "磋": "tha", "彬": "bân", "熙": "hi", "咧": "liệt", "屿": "tự", "蒜": "toán", "枣": "tảo",
    "蕾": "lôi", "慑": "nhiếp", "沃": "ốc", "函": "hàm", "旷": "khoáng", "哺": "bộ", "臊": "tao",
    "锦": "cẩm", "矢": "thỉ", "酣": "hàm", "萍": "bình", "炊": "xuy", "筋": "cân", "狭": "hiệp",
    "峡": "hiệp", "锯": "cứ", "稽": "kê", "赎": "thục", "捂": "ngộ", "嫂": "tẩu", "膛": "thang",
    "腥": "tinh", "缀": "xuyết", "抠": "khu", "饵": "nhị", "缅": "miến", "毙": "tễ", "媲": "bễ",
    "烘": "hồng", "拢": "lũng", "挟": "hiệp", "牡": "mẫu", "庸": "dung", "蕴": "uẩn", "拄": "trụ",
    "舶": "bạc", "兢": "căng", "攘": "nhương", "贾": "giả", "嫦": "hằng", "丝": "ti", "艘": "tao",
    "汰": "thải", "辐": "bức", "颇": "phả", "凑": "thấu", "煎": "tiễn", "咙": "lung", "遥": "dao",
    "捧": "phủng", "碌": "lục", "妨": "phương", "腹": "phúc", "嗽": "thấu", "惫": "bại", "铝": "lữ",
    "龟": "quy", "敷": "phu", "挠": "nạo", "痹": "tý", "粪": "phẩn", "贩": "phán", "蹭": "thặng",
    "丛": "tùng", "锐": "nhuệ", "廓": "khuếch", "炭": "thán", "颓": "đồi", "沛": "bái", "竿": "can",
    "耻": "sỉ", "桶": "dũng", "潦": "lạo", "讶": "nhạ", "绑": "bảng", "芯": "tâm", "膀": "bàng",
    "逗": "đậu", "纤": "tiêm", "胳": "cách", "膊": "bác", "镑": "bảng", "摧": "tồi", "阱": "tỉnh",
    "翅": "sí", "啃": "khẳng", "瘫": "than", "痪": "hoán", "佣": "dong", "钞": "sao", "鲨": "sa",
    "畸": "cơ", "肇": "triệu", "叼": "điêu", "糙": "tháo", "虏": "lỗ", "乒": "binh", "乓": "bàng",
    "凹": "ao", "紊": "văn", "踹": "sủy", "瞩": "chúc", "酝": "uấn", "跤": "giao", "匀": "quân",
    "伺": "tứ", "洽": "hiệp", "凸": "đột", "聋": "lung", "畴": "trù", "腻": "nị", "巅": "điên",
    "唬": "hổ", "闸": "áp", "蘸": "trám", "煲": "bảo", "窑": "diêu", "瞅": "thu", "锈": "tú",
    "韧": "nhận", "蔼": "ái", "侃": "khản", "阂": "ngại", "靶": "bá", "缤": "tân", "竣": "thuân",
    "耸": "tủng", "吭": "hàng", "砌": "thế", "絮": "nhứ", "盹": "độn", "俘": "phu", "损": "tổn", "跑": "bào", "较": "giảo",
    "撇": "phiết", "姨": "di", "惭": "tàm", "呛": "thương", "赎": "thục", "缘": "duyên", "跤": "giao", "匀": "quân",
    "阐": "xiển", "蒜": "toán", "槛": "hạm", "催": "thôi", "伺": "tứ", "洽": "hiệp", "姥": "lão", "凸": "đột",
    "丝": "ti", "聋": "lung", "畴": "trù", "抚": "phủ", "缸": "cang", "酗": "húc", "卷": "quyển", "圈": "khuyên", "伞": "tản", "愈": "dũ",
})


VN_TONE = {"́": "sac", "̀": "huyen", "̉": "hoi", "̃": "nga", "̣": "nang"}
TONE_PREF = {1: ["ngang", "sac"], 2: ["huyen", "sac", "nang"], 3: ["hoi", "nga", "sac"],
             4: ["nang", "nga", "sac", "hoi"], 5: []}


def vn_tone(s):
    for c in unicodedata.normalize("NFD", s):
        if c in VN_TONE:
            return VN_TONE[c]
    return "ngang"


def mandarin_tone(syl):
    m = re.search(r"([1-5])$", syl)
    if m:
        return int(m.group(1))
    for c in unicodedata.normalize("NFD", syl):
        if c in "̄́̌̀":
            return {"̄": 1, "́": 2, "̌": 3, "̀": 4}[c]
    return 5


def best_reading(readings, tone):
    """Chọn âm Hán Việt hợp nhất với thanh điệu tiếng Phổ thông (tương ứng lịch sử)."""
    if not readings:
        return ""
    pref = TONE_PREF.get(tone, [])

    def pref_for(r):
        # Thượng thanh / khứ thanh: phụ âm vang (m, n, l, v, d, gi, ng, nh) -> ngã / nặng.
        sonorant = r.startswith(("m", "n", "l", "v", "d", "gi"))
        if tone == 3 and sonorant:
            return ["nga", "hoi", "nang"]
        if tone == 4:
            return ["nang", "nga", "sac"] if sonorant else ["sac", "nang", "nga", "hoi"]
        return pref

    return min(enumerate(readings), key=lambda x: (
        pref_for(x[1]).index(vn_tone(x[1])) if vn_tone(x[1]) in pref_for(x[1]) else 9, x[0]))[1]
    return min(enumerate(readings), key=lambda x: (pref.index(vn_tone(x[1])) if vn_tone(x[1]) in pref else 9, x[0]))[1]


BAD_SENSE = ("surname", "variant of", "old variant", "used in", "see ", "abbr.", "japanese variant")


def pick_form(w, mandarin):
    forms = w["f"]
    if len(forms) == 1:
        return forms[0]

    def score(f):
        y = f["i"]["y"].lower().replace(" ", "")
        ms = f.get("m", [])
        bad = sum(1 for m in ms if m.lower().startswith(BAD_SENSE))
        s = 0
        if len(w["s"]) == 1 and mandarin.get(w["s"]) == y:
            s -= 100
        if f["i"]["y"][:1].isupper():
            s += 20  # tên riêng
        s += 10 * bad - len(ms)
        return s

    return min(forms, key=score)


def read_tsv_bz2(path):
    with bz2.open(path, "rt", encoding="utf-8") as f:
        for line in f:
            yield line.rstrip("\n").split("\t")


# ---------------------------------------------------------------- dựng

def load_curated_words():
    """words_*.tsv: chữ giản thể <TAB> Hán Việt <TAB> nghĩa ngắn <TAB> câu ví dụ <TAB> dịch [<TAB> pinyin sửa].
    Cột để trống = giữ dữ liệu tự động; Hán Việt "-" = không hiển thị."""
    out = {}
    if not os.path.isdir(CURATED_DIR):
        return out
    for fn in sorted(os.listdir(CURATED_DIR)):
        if not (fn.startswith("words_") and fn.endswith(".tsv")):
            continue
        for ln, line in enumerate(open(os.path.join(CURATED_DIR, fn), encoding="utf-8"), 1):
            line = line.rstrip("\n\r")
            if not line.strip() or line.startswith("#"):
                continue
            # File sau (words_z_*.tsv) chỉ ghi đè những cột có nội dung.
            cols = (line.split("	") + [""] * 6)[:6]
            k, hv, m, ez, ev, py = (c.strip() for c in cols)
            if ez and not ev:
                print(f"  CẢNH BÁO {fn}:{ln}: câu ví dụ thiếu bản dịch")
            new = dict(hanviet=hv, meaning=m, ex_zh=ez, ex_vi=ev, pinyin=py)
            old = out.get(k)
            out[k] = {f: v or old[f] for f, v in new.items()} if old else new
    return out


def load_curated_examples():
    """examples_*.tsv: chữ giản thể <TAB> câu ví dụ (các từ cách nhau bởi dấu cách) <TAB> dịch.
    Câu ví dụ bổ sung, hiện sau câu ví dụ trong words_*.tsv."""
    out = defaultdict(list)
    if not os.path.isdir(CURATED_DIR):
        return out
    for fn in sorted(os.listdir(CURATED_DIR)):
        if not (fn.startswith("examples_") and fn.endswith(".tsv")):
            continue
        for ln, line in enumerate(open(os.path.join(CURATED_DIR, fn), encoding="utf-8"), 1):
            line = line.rstrip("\n\r")
            if not line.strip() or line.startswith("#"):
                continue
            cols = [c.strip() for c in line.split("\t")]
            if len(cols) < 3 or not cols[1] or not cols[2]:
                print(f"  CẢNH BÁO {fn}:{ln}: thiếu cột")
                continue
            out[cols[0]].append((cols[1], cols[2]))
    return out


def load_syllabus():
    """Đề cương mới: {từ: (cấp, thứ tự, pinyin, từ loại)}; từ có nhiều âm / nhiều cấp lấy cấp thấp nhất."""
    out = {}
    for x in csv.DictReader(open(os.path.join(SYLLABUS_DIR, "words.csv"), encoding="utf-8-sig")):
        w = re.sub(r"\d", "", x["词语"])  # 本1, 点2: chữ số đánh dấu nghĩa
        out.setdefault(w, (SYLLABUS_LEVEL[x["级别"][0]], len(out), x["拼音"].split("/")[0], []))[3].extend(syllabus_codes(x["词性"]))
    return out


def load_char_levels(fn):
    return {x["汉字"]: SYLLABUS_LEVEL[x["级别"][0]]
            for x in csv.DictReader(open(os.path.join(SYLLABUS_DIR, fn), encoding="utf-8-sig"))}


def main_traditional(cv):
    """Chữ giản thể → chữ phồn thể thường gặp nhất trong từ điển, cho từ mà từ điển không có."""
    n = defaultdict(Counter)
    for trad, simp, _, _ in cv:
        for t, s in zip(trad, simp):
            n[s][t] += 1
    return {s: c.most_common(1)[0][0] for s, c in n.items()}


def load_theme_lessons():
    """lessons.txt → {cấp: [(tên chặng, tên bài, [từ])]}"""
    out, level, unit = defaultdict(list), 0, ""
    for line in open(os.path.join(CURATED_DIR, "lessons.txt"), encoding="utf-8"):
        line = line.strip()
        if line.startswith("= "):
            level = int(line[2:])
        elif line.startswith("## "):
            unit = line[3:]
        elif line and not line.startswith("#"):
            title, ws = line.split(":", 1)
            out[level].append((unit, title.strip(), ws.split()))
    return out


def search_text(*parts):
    """Bỏ dấu tiếng Việt, chữ thường, mỗi từ có dấu cách hai bên: "Học tập" → " hoc tap "."""
    t = unicodedata.normalize("NFD", " ".join(parts).lower().replace("đ", "d"))
    t = "".join(c for c in t if not unicodedata.combining(c))
    return " " + " ".join(re.findall(r"[a-z0-9]+", t)) + " "


def main(raw):
    print("Đọc CVDICT…")
    cv = load_cvdict(os.path.join(raw, "CVDICT.u8"))
    by_simp = defaultdict(list)
    for trad, simp, pin, defs in cv:
        by_simp[simp].append((trad, pin, defs))

    print("Đọc Unihan…")
    viet, mandarin, trad_variant = load_unihan(os.path.join(raw, "unihan"))
    print("Đọc Hán Việt (Wiktionary)…")
    wikt, wikt_loose = load_wiktionary_hanviet(os.path.join(raw, "kaikki-vi.jsonl"))
    print(f"  {len(wikt)} chữ có âm Hán Việt từ Wiktionary")

    def readings_of(ch, trad_ch=None):
        """Danh sách âm Hán Việt, Wiktionary trước, Unihan sau."""
        group = [ch, trad_ch] + trad_variant.get(ch, [])
        for src in (wikt, viet, wikt_loose):
            for c in group:
                if c and src.get(c):
                    return list(src[c])
        return []

    def han_viet_char(ch, trad_ch=None, tone=None, syl=None):
        if syl and ch in POLY_HV:
            opts = POLY_HV[ch]
            k = re.sub(r"[^a-z1-5]", "", syl.lower().replace("u:", "v").replace("ü", "v"))
            hit = opts.get(k) or opts.get(re.sub(r"\d", "", k))
            if hit:
                return hit
        if HANVIET_OVERRIDES.get(ch):
            return HANVIET_OVERRIDES[ch]
        rs = readings_of(ch, trad_ch)
        if tone is None:
            tone = mandarin_tone(mandarin.get(ch, ""))
        return best_reading(rs, tone)

    print("Đọc HSK…")
    syllabus = load_syllabus()
    hsk = json.load(open(os.path.join(raw, "complete.min.json"), encoding="utf-8"))
    by_word = {}
    for w in hsk:
        by_word.setdefault(w["s"], w)
    old_list = [w["s"] for w in by_word.values() if any(l.startswith("n") for l in w.get("l", []))]
    todo = list(syllabus) + [s for s in old_list if s not in syllabus]
    # Từ của lộ trình Đi làm chưa có ở hai nguồn trên: vào cấp EXTRA_LEVEL, thành các bài sau cùng để không xê dịch bài cũ.
    work_units, seen = load_work_units(), set(todo)
    work_new = [(g, [w for w in ws if w not in seen]) for g, ws in work_units]
    curated = load_curated_words()
    todo += [w for _, ws in work_new for w in ws]
    trad_char = main_traditional(cv)
    words = []
    for simp in todo:
        syl = syllabus.get(simp)
        w = by_word.get(simp)
        if w is None:
            # Từ mới chưa có trong complete-hsk-vocabulary: lấy từ CVDICT, khớp pinyin đề cương.
            c = by_simp.get(simp, [])
            want_py = syl[2] if syl else curated[simp]["pinyin"]
            c = [x for x in c if plain(x[1]) == plain(want_py)] or c
            low = [x for x in c if x[1][:1].islower()] or c
            trad, pin = (low[0][0], low[0][1]) if low else ("".join(trad_char.get(x, x) for x in simp), want_py)
            form = {"i": {"n": pin, "y": " ".join(numeric_to_marks(x) for x in pin.split())}, "t": trad, "m": []}
            w = {"s": simp, "f": [form]}
        else:
            form = pick_form(w, mandarin)
        num = form["i"]["n"]
        y = form["i"]["y"]
        if re.search(r"\d", y):
            y = re.sub(r"r5\b", "r", y)
            y = " ".join(numeric_to_marks(s) if re.search(r"\d", s) else s for s in y.split())
        y = re.sub(r" r$", "r", y)
        # Nghĩa tiếng Việt: ưu tiên mục CVDICT có cùng pinyin.
        cands = by_simp.get(w["s"], [])
        key = numeric_key(num)
        match = [c for c in cands if numeric_key(c[1]) == key] or [
            c for c in cands if plain(c[1]) == plain(num)] or cands
        trad = form.get("t") or w["s"]

        def entry_score(c):
            ctrad, cpin, cdefs = c
            bad = sum(1 for d in cdefs if d.lower().startswith(VARIANT_PREFIX + ("họ ", "họ;")) or d.lower() == "họ")
            sc = 10 * bad / max(1, len(cdefs))
            if cpin[:1].isupper():
                sc += 8  # tên riêng / họ
            if ctrad != trad:
                sc += 4  # dị thể
            return sc - min(len(cdefs), 6) * 0.2

        ranked = sorted(match, key=entry_score)
        chosen = [c for c in ranked if entry_score(c) < 4][:2] or ranked[:1]
        meaning_vi = clean_defs([d for c in chosen for d in c[2]]) if match else ""
        hv = []
        syls = num.split()
        for i, ch in enumerate(w["s"]):
            if HAN_RE.match(ch):
                tone = mandarin_tone(syls[i]) if len(syls) == len(w["s"]) else None
                r = han_viet_char(ch, trad[i] if i < len(trad) else None, tone,
                                  syls[i] if len(syls) == len(w["s"]) else None)
                if r:
                    hv.append(r)
        y = y.replace("u:", "ü")
        words.append(dict(
            simplified=w["s"], traditional=trad, pinyin=y, pinyinPlain=plain(num),
            hanViet=" ".join(hv), meaningVi=meaning_vi,
            meaningEn="; ".join(form.get("m", [])[:4]), tags=w.get("p", []), pos=syl[3] if syl else [],
            level=syl[0] if syl else EXTRA_LEVEL, freq=w.get("q") or 0, num=num,
        ))

    # Thứ tự giáo trình: HSK 1–3 theo chủ đề (lessons.txt); cấp cao hơn chia vòng và chủ đề (topic_lessons.py).
    themes = load_theme_lessons()
    topic_names, topic_of = load_topics()
    topic_id = {k: i for i, (k, _) in enumerate(topic_names, 1)}
    lost = [f'{w["simplified"]}({w["level"]})' for w in words if (w["level"], w["simplified"]) not in topic_of]
    if lost:
        sys.exit(f"LỖI topics.tsv: chưa có chủ đề cho {lost}")
    for w in words:
        topic = topic_of[w["level"], w["simplified"]]
        w["topic"] = topic_id[topic]
        w["pos"] = word_class(w["simplified"], w["level"] < EXTRA_LEVEL, w["pos"], w["tags"], topic == TIME_TOPIC)
    is_work = {w for _, ws in work_new for w in ws}
    work_word = {w["simplified"]: w for w in words if w["simplified"] in is_work}
    by_level = defaultdict(list)
    for w in words:
        if w["simplified"] not in is_work:
            by_level[w["level"]].append(w)
    words, lessons = [], []
    for level in sorted(by_level):
        ws = by_level[level]
        if level in themes:
            idx = {w["simplified"]: w for w in ws}
            listed = [x for _, _, group in themes[level] for x in group]
            if sorted(listed) != sorted(idx):
                sys.exit(f"LỖI lessons.txt cấp {level}: thiếu {set(idx) - set(listed)}, thừa {set(listed) - set(idx)}, "
                         f"trùng {[x for x in set(listed) if listed.count(x) > 1]}")
            groups = [(unit, title, [idx[x] for x in group]) for unit, title, group in themes[level]]
        else:
            known = sorted((w for w in ws if w["freq"]), key=lambda x: (x["freq"], len(x["simplified"])))
            unknown = [w for w in ws if not w["freq"]]
            # Từ chưa có số liệu độ thông dụng: rải đều trong cấp.
            step = (len(known) + len(unknown)) / (len(unknown) + 1)
            for i, w in enumerate(unknown):
                known.insert(round((i + 1) * step), w)
            groups = topic_lessons(level, known, lambda w: topic_of[level, w["simplified"]], topic_names)
        if level == EXTRA_LEVEL:
            for g, ws in work_new:
                parts = split_even(ws, max(1, round(len(ws) / 12)))
                for i, part in enumerate(parts, 1):
                    groups.append(("Vòng 4 · Đi làm", g + (f" {i}" if len(parts) > 1 else ""), [work_word[x] for x in part]))
        order = 0
        units = []
        for ln, (unit, title, group) in enumerate(groups, 1):
            if unit and unit not in units:
                units.append(unit)
            unit_no = units.index(unit) + 1
            lessons.append(dict(level=level, lesson=ln, unitNo=unit_no, unit=unit, title=title, wordCount=len(group),
                                words=group))
            for w in group:
                words.append(w)
                w["id"], w["orderInLevel"], w["lesson"] = len(words), order, ln
                order += 1
    per_level = Counter(w["level"] for w in words)
    missing_vi = sum(1 for w in words if not w["meaningVi"])
    print(f"  {len(words)} từ; thiếu nghĩa tiếng Việt: {missing_vi}; theo cấp: {dict(per_level)}")

    # ---- Nội dung biên soạn tay (tools/curated/words_*.tsv): ghi đè Hán Việt, nghĩa, thêm câu ví dụ dễ.
    word_by_simp = {w["simplified"]: w for w in words}
    unknown = [k for k in curated if k not in word_by_simp]
    if unknown:
        print(f"  CẢNH BÁO: {len(unknown)} từ biên soạn không có trong HSK: {unknown[:20]}")
    for k, c in curated.items():
        w = word_by_simp.get(k)
        if not w:
            continue
        if c["hanviet"]:
            w["hanViet"] = "" if c["hanviet"] == "-" else c["hanviet"]
        if c["meaning"]:
            w["meaningVi"] = c["meaning"]
        if c["pinyin"]:
            w["pinyin"] = c["pinyin"]
            w["num"] = c["pinyin"]
            w["pinyinPlain"] = plain(c["pinyin"])
    print(f"  {len(curated)} từ đã biên soạn tay")

    for w in words:
        w["searchText"] = search_text(w["hanViet"], w["meaningVi"])

    # ---- Phân tách câu để sinh pinyin cho câu ví dụ
    reading = {}
    proper_only = {}
    for trad, simp, pin, defs in cv:
        reading.setdefault(simp, pin)
        proper_only[simp] = proper_only.get(simp, True) and pin[:1].isupper()
    for ch, m in mandarin.items():
        reading[ch] = m  # cách đọc phổ biến nhất của chữ đơn (đã có dấu)
    for w in words:
        reading[w["simplified"]] = w["num"]
    max_len = 6

    PUNCT = {"，": ",", "。": ".", "？": "?", "！": "!", "：": ":", "；": ";", "、": ",",
             "“": "\"", "”": "\"", "（": "(", "）": ")", "…": "…", "—": "—"}

    def join_syl(syls):
        """Nối âm tiết thành một từ, thêm dấu cách âm trước a/e/o (fǎn'ér, dá'àn)."""
        out = ""
        for x in syls:
            if out and x and unicodedata.normalize("NFD", x)[0] in "aeo":
                out += "'"
            out += x
        return out

    # Từ thường bị từ điển ghi hoa (tên riêng trùng chữ) → viết thường
    NOT_PROPER = {"西方", "东方", "中医", "西医", "京剧", "国会", "华人", "大雪", "小雪", "山上", "美元",
                  "日元", "欧元", "英镑", "周末", "上帝"} | {"周" + d for d in "一二三四五六日天"}         | {"星期" + d for d in "一二三四五六日天"}         | {m + "月" for m in ["一", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二"]}
    # Tên riêng chỉ có trong CVDICT, dễ "nuốt" nhầm hai từ thường (路面上都是 → 上都)
    FUNC_CHARS = set("的了上下里都在是和与家这那也就着过把被给对向从到个们")
    NO_SEG = {"镇海", "上都", "里加", "美的", "家公"}

    def seg_pinyin(s):
        out, i = [], 0
        toks, at = [], {}  # các từ đã tách; at[vị trí từ] = vị trí pinyin của từ một chữ
        while i < len(s):
            ch = s[i]
            if not HAN_RE.match(ch):
                p = PUNCT.get(ch, ch)
                if p.strip():
                    # nối chữ số / chữ cái liền nhau (1500, CD)
                    if out and p.isascii() and p.isalnum() and i > 0 and s[i - 1].isascii() and s[i - 1].isalnum():
                        out[-1] += p
                    else:
                        out.append(p)
                        toks.append(ch)
                i += 1
                continue
            for L in range(min(max_len, len(s) - i), 0, -1):
                seg = s[i:i + L]
                if L > 1 and seg not in word_by_simp and (seg in NO_SEG or (
                        proper_only.get(seg) and set(seg) & FUNC_CHARS)):
                    continue
                if seg in reading:
                    r = reading[seg]
                    if re.search(r"[1-5]", r):
                        r = numeric_to_marks(r)
                    proper = L > 1 and r[:1].isupper() and seg not in NOT_PROPER and (
                        seg in word_by_simp or proper_only.get(seg))
                    if proper:
                        # Tên riêng: viết hoa, tách theo từng phần viết hoa (Běijīng Dàxué)
                        syl = r.split()
                        r2 = syl[0]
                        for x in syl[1:]:
                            r2 += (" " + x) if x[:1].isupper() else x
                        out.append(r2)
                    else:
                        out.append(join_syl(r.lower().split()))
                    if L == 1:
                        at[len(toks)] = len(out) - 1
                    toks.append(seg)
                    i += L
                    break
            else:
                out.append(ch)
                toks.append(ch)
                i += 1
        for k, o in at.items():
            r = polyphones.fix(toks, k) if len(toks) > 1 else None
            if r:
                out[o] = r
        return out

    def join_pinyin(parts):
        out, open_q, pending = [], False, ""
        for p in parts:
            if p == "\"":
                if open_q and out:
                    out[-1] += p          # ngoặc đóng dính vào chữ trước
                else:
                    pending = p           # ngoặc mở dính vào chữ sau
                open_q = not open_q
                continue
            p = pending + p
            pending = ""
            if out and p and p[0] in ",.?!:;…)":
                out[-1] += p
            else:
                out.append(p)
        if pending:
            out.append(pending)
        text = " ".join(out)
        # Viết hoa đầu câu, kể cả câu thứ hai trở đi.
        return re.sub(r'(^|[.!?]["”)]? )(["“(]?)(\w)', lambda m: m[1] + m[2] + m[3].upper(), text)

    def sentence_pinyin(s):
        return join_pinyin(seg_pinyin(s))

    def token_pinyin(t, toks=None, k=0):
        """Pinyin của một token (một từ) trong câu biên soạn; `字|pīnyīn` = chỉ định cách đọc."""
        if "|" in t:
            t, py = t.split("|", 1)
            return t, [py.replace("_", " ")]  # `小明|Xiǎo_Míng`: "_" = dấu cách trong pinyin
        if len(t) == 1 and toks:
            r = polyphones.fix(toks, k)
            if r:
                return t, [r]
        sp = seg_pinyin(t)
        # 儿化: 早点儿 → zǎodiǎnr
        if len(t) > 1 and t.endswith("儿") and len(sp) > 1 and sp[-1] == "ér":
            sp = sp[:-2] + [sp[-2] + "r"]
        # Một token chữ Hán = một từ: viết liền (试试 → shìshì, 孩子们 → háizimen)
        if len(sp) > 1 and all(HAN_RE.match(c) for c in t) and not any(" " in x for x in sp):
            sp = [join_syl([x.lower() if j else x for j, x in enumerate(sp)])]
        return t, sp

    def curated_sentence(raw_zh):
        """Câu biên soạn: các từ cách nhau bởi dấu cách, `字|pīnyīn` để chỉ định cách đọc.
        Trả về (câu có dấu cách giữa các từ, pinyin)."""
        toks, parts = [], []
        plain_toks = [t.split("|", 1)[0] for t in raw_zh.split()]
        for k, t in enumerate(raw_zh.split()):
            t, sp = token_pinyin(t, plain_toks, k)
            parts.extend(sp)
            toks.append(t)
        return " ".join(toks), join_pinyin(parts)

    def curated_tokens(raw_zh):
        """[[từ, pinyin], …] cho bài đọc; dấu câu có pinyin rỗng."""
        out = []
        plain_toks = [t.split("|", 1)[0] for t in raw_zh.split()]
        for k, t in enumerate(raw_zh.split()):
            t, sp = token_pinyin(t, plain_toks, k)
            han = any(HAN_RE.match(c) for c in t)
            out.append([t, " ".join(sp) if han else ""])
        return out

    # ---- Câu ví dụ (Tatoeba)
    print("Đọc câu ví dụ Tatoeba…")
    trad_only = set()
    simp_chars = set("".join(by_simp.keys()))
    for trad, simp, pin, defs in cv:
        for a, b in zip(trad, simp):
            if a != b and a not in simp_chars:
                trad_only.add(a)
    cmn = {}
    for row in read_tsv_bz2(os.path.join(raw, "cmn_sentences.tsv.bz2")):
        if len(row) < 3:
            continue
        s = row[2].strip()
        if 4 <= len(s) <= 22 and not re.search(r"[A-Za-z]", s) and not (set(s) & trad_only):
            cmn[row[0]] = s
    links = defaultdict(dict)
    vie_ids, eng_ids = set(), set()
    for row in read_tsv_bz2(os.path.join(raw, "cmn-vie_links.tsv.bz2")):
        if row[0] in cmn:
            links[row[0]].setdefault("vi", row[1]); vie_ids.add(row[1])
    for row in read_tsv_bz2(os.path.join(raw, "cmn-eng_links.tsv.bz2")):
        if row[0] in cmn:
            links[row[0]].setdefault("en", row[1]); eng_ids.add(row[1])
    vie = {r[0]: r[2] for r in read_tsv_bz2(os.path.join(raw, "vie_sentences.tsv.bz2")) if r[0] in vie_ids}
    eng = {r[0]: r[2] for r in read_tsv_bz2(os.path.join(raw, "eng_sentences.tsv.bz2")) if r[0] in eng_ids}

    char_level = {}
    for w in words:
        for ch in w["simplified"]:
            char_level[ch] = min(char_level.get(ch, 99), w["level"])
    candidates = defaultdict(list)
    for sid, s in cmn.items():
        l = links.get(sid)
        if not l:
            continue
        if "vi" in l and l["vi"] in vie:
            tr, lang = vie[l["vi"]], "vi"
        elif "en" in l and l["en"] in eng:
            tr, lang = eng[l["en"]], "en"
        else:
            continue
        hard = max((char_level.get(c, 10) for c in s if HAN_RE.match(c)), default=0)
        found = set()
        for i in range(len(s)):
            for L in range(1, 7):
                seg = s[i:i + L]
                if seg in word_by_simp:
                    found.add(seg)
        for seg in found:
            candidates[seg].append((s, tr, lang, hard))

    extra_curated = load_curated_examples()
    unknown = [k for k in extra_curated if k not in word_by_simp]
    if unknown:
        print(f"  CẢNH BÁO: {len(unknown)} từ trong examples_*.tsv không có trong HSK: {unknown[:20]}")
    print(f"  {sum(len(v) for v in extra_curated.values())} câu ví dụ biên soạn thêm")
    # Kho câu biên soạn (đã tách từ): dùng để "mượn" câu cho từ chưa đủ MIN_EXAMPLES câu.
    MIN_EXAMPLES = 2
    own = {}
    pool = defaultdict(dict)  # từ → {câu: dịch}
    def add_pool(zh, vi):
        for t in {x.split("|", 1)[0] for x in zh.split()}:
            if t in word_by_simp:
                pool[t].setdefault(zh, vi)
    for w in words:
        k = w["simplified"]
        cur = curated.get(k)
        own[k] = ([(cur["ex_zh"], cur["ex_vi"])] if cur and cur["ex_zh"] else []) + extra_curated.get(k, [])
        for zh, vi in own[k]:
            add_pool(zh, vi)
    # Từ mới của lộ trình Đi làm lấy câu thứ hai ngay trong hội thoại của lộ trình.
    for zh, vi in work_sentences():
        for t in {x.split("|", 1)[0] for x in zh.split()} & is_work:
            pool[t].setdefault(zh, vi)
    for level in range(1, 8):
        path = os.path.join(CURATED_DIR, f"grammar_{level}.json")
        for it in json.load(open(path, encoding="utf-8")):
            for e in it["examples"]:
                add_pool(e["zh"], e["vi"])

    def sentence_level(zh):
        lv = [word_by_simp[t]["level"] for t in (x.split("|", 1)[0] for x in zh.split()) if t in word_by_simp]
        return max(lv, default=9)

    borrowed_use = defaultdict(int)
    short = []
    examples = []
    def add_example(w, zh, py, tr, lang, seg):
        examples.append(dict(id=len(examples) + 1, wordId=w["id"], zh=zh, pinyin=py, translation=tr, lang=lang, seg=seg))

    for w in words:
        k, lvl = w["simplified"], w["level"]
        sents = list(dict(own[k]).items())
        if len(sents) < MIN_EXAMPLES:
            have = {z.replace(" ", "") for z, _ in sents}
            opts = [(z, v) for z, v in pool[k].items() if z.replace(" ", "") not in have and len(z.split()) >= 3
                    and sentence_level(z) <= max(lvl, 2) + 1]
            opts.sort(key=lambda o: (max(0, sentence_level(o[0]) - lvl), borrowed_use[o[0]], abs(len(o[0].split()) - 7), o[0]))
            for z, v in opts[:MIN_EXAMPLES - len(sents)]:
                borrowed_use[z] += 1
                sents.append((z, v))
        for ez, ev in sents:
            zh, py = curated_sentence(ez)
            add_example(w, zh.replace(" ", ""), py, ev, "vi", zh)
        have = {z.replace(" ", "").split("|")[0] for z, _ in sents}
        cs = [c for c in candidates.get(k, []) if c[0] not in have]
        if sents:
            # Giữ thêm tối đa 1 câu Tatoeba có bản dịch tiếng Việt, đủ dễ.
            cs = sorted((c for c in cs if c[2] == "vi" and c[3] <= lvl + 1), key=lambda c: abs(len(c[0]) - 9))[:1]
        else:
            cs.sort(key=lambda c: (max(0, c[3] - lvl) > 1, c[2] != "vi", max(0, c[3] - lvl), abs(len(c[0]) - 9)))
            cs = list({c[0]: c for c in reversed(cs[:2])}.values())
        for s, tr, lang, _ in cs:
            add_example(w, s, sentence_pinyin(s), tr, lang, "")
        if len(sents) < MIN_EXAMPLES:
            short.append((lvl, k, len(sents)))
    if "--short" in sys.argv:
        for lvl, k, n in short:
            print("THIẾU", lvl, k, n)
    print(f"  {len(short)} từ chưa đủ {MIN_EXAMPLES} câu biên soạn: "
          f"{ {l: sum(1 for x in short if x[0] == l) for l in range(1, 9)} }")
    with_ex = len({e["wordId"] for e in examples})
    print(f"  {len(examples)} câu ví dụ, {with_ex}/{len(words)} từ có ví dụ, "
          f"{sum(1 for e in examples if e['lang'] == 'vi')} câu có bản dịch tiếng Việt")

    # ---- Chữ Hán + nét viết
    print("Đọc nét viết…")
    char_syllabus, char_writing = load_char_levels("chars.csv"), load_char_levels("chars_writing.csv")
    all_chars = sorted({c for w in words for c in w["simplified"] if HAN_RE.match(c)} | set(char_syllabus) | set(char_writing))
    want = set(all_chars)
    strokes = {}
    with open(os.path.join(raw, "graphics.txt"), encoding="utf-8") as f:
        for line in f:
            g = json.loads(line)
            if g["character"] in want:
                strokes[g["character"]] = json.dumps({"s": g["strokes"], "m": g["medians"]},
                                                     separators=(",", ":"))
    single = {w["simplified"]: w["meaningVi"] for w in words if len(w["simplified"]) == 1 and w["meaningVi"]}

    def describe(c):
        """(pinyin, Hán Việt, nghĩa ngắn) của một phần chữ: nghĩa trong giáo trình trước, rồi tới từ điển (bỏ mục họ tên, biến thể)."""
        m = single.get(c, "")
        if not m:
            defs = [d for e in by_simp.get(c, []) for d in e[2]]
            m = next((d for d in (clean_defs([d], 1) for d in defs) if d and not SKIP_PART.search(d)), "")
        m = re.sub(r"\s*\([^)]*\)", "", m).split(";")[0].strip()
        return mandarin.get(c, "").split(",")[0].split(" ")[0], han_viet_char(c) or "", m if len(m) <= 40 else ""

    structure = char_columns(raw, all_chars, describe)
    chars = []
    for c in all_chars:
        cands = by_simp.get(c, [])
        rs = readings_of(c)
        best = han_viet_char(c)
        ordered = ([best] if best else []) + [r for r in rs if r != best]
        chars.append(dict(ch=c, hanViet=", ".join(ordered[:4]),
            pinyin=mandarin.get(c, ""), meaningVi=clean_defs([d for e in cands[:2] for d in e[2]], 3),
            strokes=strokes.get(c, ""), level=char_syllabus.get(c, 0), writeLevel=char_writing.get(c, 0), **structure[c]))
    print(f"  {len(chars)} chữ, {len(strokes)} có dữ liệu nét viết")

    # ---- Từ điển
    dict_rows = []
    for i, (trad, simp, pin, defs) in enumerate(cv, start=1):
        dict_rows.append(dict(id=i, simplified=simp, traditional=trad, pinyin=numeric_to_marks(pin),
                              pinyinPlain=plain(pin), meaningVi=(m := clean_defs(defs, 6)), searchText=search_text(m)))

    # ---- Ngữ pháp (tools/curated/grammar_*.json)
    lessons_per_level = defaultdict(int)
    for l in lessons:
        lessons_per_level[l["level"]] = l["lesson"]
    # id cố định (ghi trong file) vì tiến độ lưu theo id: g:<id>, r:<id>. Mục mới chưa có id được cấp tiếp.
    def load_items(prefix):
        out = []
        for level in sorted(lessons_per_level):
            path = os.path.join(CURATED_DIR, f"{prefix}_{level}.json")
            if os.path.exists(path):
                items = json.load(open(path, encoding="utf-8"))
                out += [(level, i, it, len(items)) for i, it in enumerate(items)]
        used = [it["id"] for _, _, it, _ in out if it.get("id")]
        dup = {x for x in used if used.count(x) > 1}
        if dup:
            sys.exit(f"LỖI {prefix}: id trùng {sorted(dup)}")
        nxt = max(used, default=0) + 1
        for _, _, it, _ in out:
            if not it.get("id"):
                it["id"] = nxt
                nxt += 1
                print(f"  CẢNH BÁO {prefix}: '{it['title']}' chưa có id, tạm cấp {it['id']} — hãy ghi id vào file")
        return out

    def position(level, i, it, g):
        n = lessons_per_level[level]
        return max(1, min(n, it.get("after") or round((i + 1) * n / (g + 1))))

    grammar = []
    for level, i, it, g in load_items("grammar"):
        exs = []
        for e in it["examples"]:
            zh, py = curated_sentence(e["zh"])
            exs.append({"zh": zh, "py": py, "vi": e["vi"]})
        grammar.append(dict(id=it["id"], level=level, afterLesson=position(level, i, it, g), orderNo=i,
                            title=it["title"], pattern=it["pattern"], body=it["body"],
                            examples=json.dumps(exs, ensure_ascii=False)))
    print(f"  {len(grammar)} bài ngữ pháp")

    # ---- Bài đọc (tools/curated/reading_*.json)
    with open(os.path.join(CURATED_DIR, "reading_kinds.tsv"), encoding="utf-8") as f:
        reading_kind = {int(l.split("\t")[0]): l.split("\t")[1] for l in f if l[0] != "#"}
    readings = []
    for level, i, it, g in load_items("reading"):
        body = []
        for para in it["body"]:
            p = {"t": curated_tokens(para["zh"]), "vi": para["vi"]}
            if para.get("sp"):
                p["sp"] = curated_tokens(para["sp"])
            body.append(p)
        qs = []
        for q in it["questions"]:
            if not (0 <= q["a"] < len(q["o"])):
                sys.exit(f"LỖI bài đọc {it['id']}: đáp án ngoài phạm vi")
            qs.append({"q": q["q"], "o": q["o"], "a": q["a"]})
        readings.append(dict(id=it["id"], level=level, afterLesson=position(level, i, it, g), orderNo=i,
                             title=it["title"], titleZh="".join(it["titleZh"].split()),
                             body=json.dumps(body, ensure_ascii=False),
                             questions=json.dumps(qs, ensure_ascii=False), kind=reading_kind[it["id"]]))
    print(f"  {len(readings)} bài đọc")

    topics = [dict(id=topic_id[k], name=n) for k, n in topic_names]
    # ---- Đề thi thử (tools/curated/exam_*.txt); HSK 1–2 có pinyin trên chữ như đề thật.
    exams = []
    for level, no, path in exam_files():
        def show(t):
            return curated_tokens(t) if level <= 2 and HAN_RE.search(t) else t
        sections = parse_exam(path, level * 100 + no, show)
        exams.append(dict(id=level * 100 + no, level=level, no=no,
                          data=json.dumps(sections, ensure_ascii=False, separators=(",", ":"))))
        print(f"  đề HSK {level} số {no}: {count_items(sections)} câu")
    readings_of = defaultdict(set)
    for _, simp, pin, _ in cv:
        if pin[:1].islower():
            readings_of[simp].add(pin.lower())
    audio = pack_audio(words, readings_of, os.path.join(raw, "audio-cmn-src"))
    write_db(words=words, lessons=lessons, examples=examples, chars=chars, dict=dict_rows, grammar=grammar,
             readings=readings, topics=topics, exams=exams, audio=audio,
             radicals=load_radicals(), extras=load_extras(curated_sentence))


def write_db(**tables):
    versions = sorted(int(f[:-5]) for f in os.listdir(SCHEMA_DIR) if f.endswith(".json"))
    schema = json.load(open(os.path.join(SCHEMA_DIR, f"{versions[-1]}.json"), encoding="utf-8"))["database"]
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    if os.path.exists(OUT):
        os.remove(OUT)
    db = sqlite3.connect(OUT)
    for ent in schema["entities"]:
        t = ent["tableName"]
        db.execute(ent["createSql"].replace("${TABLE_NAME}", t))
        for idx in ent.get("indices", []):
            db.execute(idx["createSql"].replace("${TABLE_NAME}", t))
    for q in schema["setupQueries"]:
        db.execute(q)
    db.execute(f"PRAGMA user_version = {schema['version']}")

    def insert(table, rows):
        cols = [f["columnName"] for e in schema["entities"] if e["tableName"] == table for f in e["fields"]]
        db.executemany(f"INSERT INTO {table} ({','.join(cols)}) VALUES ({','.join('?' * len(cols))})",
                       [[r[c] for c in cols] for r in rows])

    for table, rows in tables.items():
        insert(table, rows)
    db.commit()
    db.execute("VACUUM")
    db.close()
    print(f"Đã ghi {OUT} ({os.path.getsize(OUT) / 1e6:.1f} MB)")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main(sys.argv[1])
