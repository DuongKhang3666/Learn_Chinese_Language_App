"""Từ loại của từ vựng: cột 词性 của đề cương HSK mới, chia nhỏ thêm để lọc trong app.

Mã (cột `words.pos`, cách nhau dấu phẩy, loại chính đứng trước). Tên hiển thị ở data/Browse.kt và web/src/data/browse.ts:
  n danh từ · t từ chỉ thời gian · f phương hướng, nơi chốn · v động từ · o động từ năng nguyện · a tính từ · d phó từ
  r đại từ · m số từ · q lượng từ · p giới từ · c liên từ · u trợ từ · e thán từ, tượng thanh · k tiền tố, hậu tố
  i thành ngữ, cụm bốn chữ · l cụm từ
"""
import re

SYLLABUS = {"名": "n", "动": "v", "形": "a", "副": "d", "代": "r", "量": "q", "介": "p", "连": "c", "助": "u",
            "叹": "e", "数": "m", "拟声": "e", "数量": "m", "前缀": "k", "后缀": "k"}
# Nhãn tự động của complete-hsk-vocabulary, chỉ dùng cho từ ngoài đề cương.
AUTO = {"n": "n", "nr": "n", "nz": "n", "ns": "n", "nt": "n", "t": "t", "tg": "t", "f": "f", "s": "f", "v": "v", "vn": "v",
        "a": "a", "an": "a", "z": "a", "b": "a", "ad": "d", "d": "d", "r": "r", "m": "m", "mq": "m", "q": "q", "qv": "q",
        "qt": "q", "p": "p", "c": "c", "cc": "c", "u": "u", "y": "u", "e": "e", "o": "e", "k": "k", "h": "k"}

MODAL = set("能 能够 会 可以 可 应 应该 应当 该 要 想 愿意 愿 肯 敢 得".split())
TIME_TOPIC = "time"  # khoá trong topics.tsv
PLACE = set("左右 以内 尽头 一旁 跟前".split())        # nằm trong chủ đề thời gian - số lượng nhưng chỉ vị trí
NOT_SPECIAL = set("万一 东西 顶 一面 太空 一块儿".split())  # nhãn t/f/s không đúng nghĩa thường dùng
# Từ không có từ loại trong nguồn nào: mặc định bốn chữ là thành ngữ, còn lại là cụm từ. Các từ này thì rõ loại hơn.
FIXED = {w: c for c, ws in {
    "n": """人工智能 社会主义 资本主义 知识分子 通货膨胀 高新技术 新陈代谢 十字路口 中华民族 公共汽车 电子邮件 改革开放
        槽 汁 车展 兔 洋 猴 公积金 半场 形 颈部 瓷 寿司 水产品 茅台 华语 外企 儒家 公益性 聋人 大腕儿 笑话儿 兜儿 沐浴露
        茅台酒 红酒 茶馆儿 名牌儿 彩霞 芦花 括弧 造纸术 工商界 微博 微信 点击率 取款机 一卡通 儒学 中国画 禅杖 画儿 报亭 胡同儿
        工牌 工号 早班 考勤 加班费 白班 病假 事假 年假 流水线 异响 安全帽 耳塞 灭火器 单子 质检 不良品 划痕 纸箱 半成品 叉车 货架 工资条 基本工资 社保 室友 电费 供应商 报价 报价单 起订量 总价 模具 尾款 交期 天数 售后 单号 会议室 复印机""",
    "v": """毫无 不准 不算 不予 时隔 致力于 找出 穿上 出汗 下楼 做生意 赶不上 得益于 不值 治学 接听 乔装 侃大山 出主意 受过
        着眼于 隔开 见过 指着 用得着 用不着 顾不上 随大溜
        入职 交班 扣钱 换班 倒班 轮班 停机 漏油 漏水 冒烟 领料 缺料 返工 盘点 入库 出库 搬运 补发 到账 续签 讲价 开模 订货 转账 盖章 发货 交货 空运 陆运 报关 清关 收货 签收 验货 破损 退货 换货 接机""",
    "a": "不合格 不同 常见 常用 有害 原有 不耐烦 多云 优 贪玩儿 有劲儿 不服气 难以想象",
    "d": "只能 能否 从不 由此 毫不 不经意 却是 事实上 不一定 好不容易 迄今为止 一个劲儿 面对面",
    "t": "近年来 多年来 元宵节 清明节 下周 下个月 那时候 不一会儿 从今以后", "f": "零下 海内外 一路上 表面上",
    "r": "为什么 此次", "m": "极少数 一下儿 有一些 有一点儿", "c": "如果说", "u": "与否",
    "l": """不好意思 无论如何 总而言之 诸如此类 一路平安 说老实话 闹着玩儿 不怎么样 这样一来 由此看来 有两下子 意料之外""",
}.items() for w in ws.split()}


def syllabus_codes(text):
    return [SYLLABUS[p] for p in re.split(r"[、（）()\s]", text) if p in SYLLABUS]


def word_class(word, in_syllabus, official, auto, is_time_topic):
    """official: mã từ đề cương; auto: nhãn tự động; is_time_topic: từ thuộc chủ đề Thời gian, số lượng."""
    if word in FIXED:
        return FIXED[word]
    out = list(official)
    if not out and not in_syllabus:
        # "vn", "an", "ad" chỉ là cách dùng phụ của động từ / tính từ cùng dòng.
        tags = [t for t in auto if not (t == "vn" and "v" in auto or t in ("an", "ad") and "a" in auto)]
        out = [AUTO[t] for t in tags[:2] if t in AUTO]
    if "n" in out and word not in NOT_SPECIAL and set(auto) & {"t", "f", "s"}:
        code = "t" if word not in PLACE and (is_time_topic or "t" in auto) else "f"
        out = [code if c == "n" else c for c in out]
    if word in MODAL:
        out.insert(0, "o")
    if not out:
        out = ["i" if len(word) == 4 else "l"]
    return ",".join(dict.fromkeys(out))
