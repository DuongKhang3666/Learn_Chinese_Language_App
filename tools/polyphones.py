# -*- coding: utf-8 -*-
"""Chọn âm đọc của chữ nhiều âm khi nó đứng một mình thành một từ trong câu (只 zhǐ/zhī, 长 cháng/zhǎng, 得 de/děi/dé…).

fix(tokens, i) trả về âm đúng theo từ đứng trước/sau, hoặc None nếu giữ âm mặc định.
Trường hợp quá riêng thì ghi thẳng trong câu biên soạn: `字|pīnyīn` (cách đó được ưu tiên).
"""
import re

NUM = re.compile(r"^[一二三四五六七八九十百千万两几半多0-9]+$")
PRON = {"我", "你", "您", "他", "她", "它", "我们", "你们", "他们", "她们", "咱们", "大家"}
PUNCT = set("，。！？；：、“”…（）,.!?;:")
END = PUNCT | {"$", "了", "吗", "吧", "呢"}


def _has(tokens, i, words, n=5):
    """Có từ nào trong `words` ở n từ sau vị trí i (dừng ở dấu câu)."""
    for t in tokens[i + 1:i + 1 + n]:
        if t in PUNCT:
            return False
        if t in words:
            return True
    return False


def _before(tokens, i, words, n=4):
    for t in reversed(tokens[max(0, i - n):i]):
        if t in PUNCT:
            return False
        if t in words:
            return True
    return False


EVENTS = {"雨", "大雨", "暴雨", "阵雨", "小雨", "大雪", "雪", "瑞雪", "冰雹", "风暴", "暴风雨", "暴风骤雨", "台风", "战争", "战役",
          "战斗", "大火", "火", "火灾", "车祸", "事故", "灾难", "大病", "病", "官司", "诉讼", "风波", "纠纷", "瘟疫", "危机", "浩劫",
          "悲剧", "梦", "屠杀", "地震", "洪水", "革命", "争吵", "误会", "空欢喜", "龙卷风"}
CROPS = {"花", "树", "菜", "蔬菜", "玉米", "小麦", "水稻", "棉花", "茶", "地", "田", "种子", "西红柿", "果树", "苹果树", "桃树",
         "水果", "草", "葡萄", "豆子", "粮食", "庄稼"}
AS = {"评", "评选", "选", "当选", "推选", "聘", "分", "划分", "转化", "提升", "提拔", "晋升", "任命", "提名", "确诊", "归结", "公认",
      "改", "译", "翻译", "变", "看作", "尊", "视", "定", "合", "成", "化", "命名", "改名", "称", "以", "被"}
SICK = {"感冒", "流感", "癌症", "肺癌", "肺炎", "病", "重病", "糖尿病", "抑郁症", "气管炎", "奖", "大奖", "一等奖", "奖学金", "冠军", "亚军",
        "金牌", "银牌", "铜牌", "第一", "第二", "第三", "满分", "急性"}


def fix(tokens, i):
    t = tokens[i]
    p = tokens[i - 1] if i else "^"
    n = tokens[i + 1] if i + 1 < len(tokens) else "$"
    pnum = bool(NUM.match(p)) or p in {"这", "那", "哪", "每", "第一", "多少"}

    if t == "只":
        verb = {"是", "有", "能", "会", "要", "在", "想", "剩", "剩下", "用", "吃", "喝", "说", "好", "知道", "需", "需要", "够", "卖", "收", "看"}
        return "zhī" if pnum and n not in verb else "zhǐ"
    if t == "长":
        if p.endswith("馆"):
            return "zhǎng"
        if n in {"得", "出", "出来", "高", "满", "蛀牙", "大", "着", "白头发", "痘", "胖", "虫", "叶子", "长", "什么"}:
            return "zhǎng"
        return "zhǎng" if p in {"长", "会", "容易", "又长"} and n in END else None
    if t == "行":
        return "háng" if (NUM.match(p) and p != "半") or p in {"这", "哪", "那"} and n not in {"，", "。", "吗", "？", "！"} else None
    if t == "得":
        if n == "的" and p in PRON | {"所"}:
            return "dé"
        if n == "$" and p == "^":
            return None
        if n in {"了", "过", "茶"} or n in SICK:
            return "dé" if n != "了" or p in PRON or i == 0 or _has(tokens, i, SICK) else None
            return "dé"
        if p in {"不", "别"} and n in {"，", "。", "$", "不"}:
            return "dé"
        if p in PRON | {"就", "还", "总", "可", "都", "只", "非", "必", "也", "前", "一定", "，", "^", "今天", "明天"}:
            return "děi"
        return None
    if t == "种":
        if (n in {"了", "着", "满", "地", "的", "树", "出", "种子", "过", "在", "上"} and not pnum) or n in CROPS and not pnum:
            return "zhòng"
        if n in CROPS and p in {"里"}:
            return "zhòng"
        return None
    if t == "为":
        if p == "“":
            return None
        if p in AS or (p == "成绩") is False and _before(tokens, i, {"以", "被评", "称", "称呼", "尊称", "叫", "加", "添加", "列", "视"}, 6) \
                and p not in {"，"}:
            return "wéi"
        return "wéi" if n in {"止", "主", "例", "生", "“", "准"} else None
    if t == "着":
        return "zháo" if p == "睡" or (p in {"找", "点", "猜", "够"} and n in END) else None
    if t == "干":
        if p in {"没", "太", "很", "拧", "烘", "绞", "晾", "晒", "吹", "擦", "哭", "喝", "又", "口", "不"} and n in END | {"又"}:
            return "gān"
        return "gān" if p in {"胶水", "衣服", "头发", "河", "嘴"} else None
    if t == "背":
        return "bēi" if n in {"着", "上", "起", "包", "书包", "了"} and p not in {"马", "牛", "乌龟", "大象"} else None
    if t == "数":
        return "shǔ" if n in {"一下", "数", "一", "到", "着", "星星", "钱", "了", "不"} and not NUM.match(p) and p != "个" or p == "数" or n == "数" else None
    if t == "倒":
        fall = {"摔", "昏", "病", "晕", "跌", "推", "撞", "打", "绊", "累", "压", "吹", "拉", "滑", "醉", "前", "往前", "都", "刮", "不"}
        return "dǎo" if n in {"时差", "塌", "闭"} or p in fall and (n in END or p not in {"都", "不"}) else None
    if t == "切":
        return "qiè" if n in {"勿", "忌", "记"} else None
    if t == "量":
        return "liáng" if n in {"一下", "体温", "血压", "了", "身高", "尺寸", "他", "一", "量"} and p not in {"大", "数"} else None
    if t == "空":
        if n == "着" and p != "^":
            return "kòng"
        return "kòng" if p in {"有", "没", "没有", "抽", "有没有"} and n in END else ("kòng" if n in {"床位", "座位", "房间", "位"} else None)
    if t == "处":
        return "chǔ" if n in {"得", "不"} and p in PRON | {"难"} else None
    if t == "调":
        return "tiáo" if n in {"小", "大", "高", "低", "一下", "好", "成", "整"} else None
    if t == "应":
        return "yìng" if n in {"邀", "约", "邀请"} else None
    if t == "转":
        return "zhuàn" if p in {"太阳", "地球", "原地", "团团", "着", "圈"} or n in {"圈", "一圈", "个不停"} or (n == "了" and p == "原地") else None
    if t == "结":
        return "jiē" if n == "满" or n in {"果子", "果实", "果"} else None
    if t == "系":
        return "jì" if n in {"好", "着", "上", "安全带", "鞋带", "领带"} or p in {"请", "紧"} or _has(tokens, i, {"安全带", "鞋带", "领带", "围巾"}, 4) else None
    if t == "中":
        return "zhòng" if n in {"了", "奖", "毒", "计"} and p in {"打", "电脑", "猜", "彩票", "没", "又", "击", "你", "我", "他", "射"} else None
    if t == "卡":
        return "qiǎ" if p in {"刺", "鱼刺"} or n == "住" else None
    if t == "盛":
        return "shèng" if p in {"正", "最", "很"} else None
    if t == "缝":
        return "féng" if n in {"扣子", "衣服", "了", "好", "一"} or p in PRON else None
    if t == "划":
        return "huá" if n == "龙舟" or _has(tokens, i, {"桨", "船", "小船"}, 4) else None
    if t == "吐":
        return "tù" if p in {"，", "想", "就", "又", "喝"} and n in END else None
    if t == "晕":
        return "yùn" if n in {"车", "船", "机"} else None
    if t == "挨":
        return "ái" if n in {"了", "打", "骂", "饿", "批评", "训"} else None
    if t == "拧":
        return "nǐng" if n in {"紧", "开", "上", "松"} else None
    if t == "撒":
        return "sǎ" if n not in {"谎", "手", "娇"} else None
    if t == "钉":
        return "dìng" if n in {"了", "钉子", "在", "上", "扣子"} or p == "钉子" else None
    if t == "炸":
        return "zhá" if n in {"鸡", "鸡腿", "鸡翅", "薯条", "鱼", "了"} and not _before(tokens, i, {"炸弹", "桥", "敌人"}, 4) else None
    if t == "哦":
        return "ò"
    if t in {"啊", "呀"} and t == "啊" and i and p not in PUNCT | {"^"}:
        return "a"
    if t == "晃":
        return "huàng" if n in {"手", "桌子", "着", "头", "来"} or (p == "了") else None
    if t == "待":
        return "dāi" if p == "一" or n in {"了", "在", "着", "三", "两", "一", "几", "一会儿", "多久", "到"} and p not in {"对"} else None
    if t == "觉":
        return None if p in {"不", "知", "自"} else "jiào"
    if t == "乐":
        return "yuè" if p in {"爵士", "摇滚", "民", "音"} else None
    if t == "闷":
        return "mēn" if not _before(tokens, i, {"心里", "心", "心情"}, 5) else None
    if t == "奔":
        return "bèn" if n == "着" else None
    if t == "场":
        return "cháng" if pnum and _has(tokens, i, EVENTS, 6) or (NUM.match(p) and n in EVENTS) else None
    if t == "打":
        return "dá" if NUM.match(p) and n in {"鸡蛋", "啤酒", "铅笔", "袜子"} else None
    if t == "薄":
        return "báo"
    if t == "扎":
        return "zhā"
    if t == "难":
        return "nàn" if p in {"遇", "落", "逃"} else None
    if t == "空儿":
        return "kòngr"
    return None
