#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成动作库扩充数据（assets/exercise_extras.json）与索引（tools/exercises_index.json）。

数据来源（均为 MIT 许可的「数据/说明文本」，不含任何 Gym visual 媒体）：
- hasaneyldrm/exercises-dataset: 动作名称、分类、肌群、器械、10 语说明（含中文）
- wangmuerxiao/exercises-dataset-zh: 中文动作名称映射 name_zh.json

用法：
  python tools/build_exercise_extras.py --source-hasan <exercises.json> --source-names <name_zh.json>
"""
import argparse
import json
import os
import re
import sys
import unicodedata

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
DEFAULT_OUT = os.path.join(ROOT, "app", "src", "main", "assets", "exercise_extras.json")
DEFAULT_INDEX = os.path.join(HERE, "exercises_index.json")

CATEGORY_ORDER = ["手臂", "腿部", "胸", "背", "肩", "核心", "全身", "有氧", "爆发力", "拉伸"]

EQUIP_ZH = {
    "body weight": "自重", "dumbbell": "哑铃", "cable": "绳索", "barbell": "杠铃",
    "leverage machine": "器械", "band": "弹力带", "smith machine": "史密斯机",
    "kettlebell": "壶铃", "weighted": "负重", "stability ball": "稳定球",
    "ez barbell": "曲杆", "assisted": "辅助", "sled machine": "倒蹬机",
    "medicine ball": "药球", "rope": "绳索", "roller": "泡沫轴",
    "resistance band": "弹力带", "bosu ball": "波速球", "olympic barbell": "杠铃",
    "wheel roller": "健腹轮", "upper body ergometer": "手摇车", "skierg machine": "滑雪机",
    "hammer": "大锤", "stationary bike": "健身车", "tire": "轮胎", "trap bar": "六角杠铃",
    "elliptical machine": "椭圆机", "stepmill machine": "爬楼机",
}

TARGET_REGION = {
    "abs": "abs", "abdominals": "abs", "obliques": "abs", "core": "abs",
    "hip flexors": "abs", "serratus anterior": "abs", "lower abs": "abs",
    "pectorals": "chest", "chest": "chest", "upper chest": "chest",
    "biceps": "biceps", "brachialis": "biceps", "triceps": "triceps",
    "forearms": "forearms", "wrist flexors": "forearms", "wrist extensors": "forearms",
    "wrists": "forearms", "hands": "forearms", "grip muscles": "forearms",
    "glutes": "glutes", "abductors": "glutes",
    "delts": "shoulders", "deltoids": "shoulders", "rear deltoids": "shoulders",
    "rotator cuff": "shoulders",
    "lats": "lats", "latissimus dorsi": "lats", "back": "lats",
    "upper back": "traps", "rhomboids": "traps", "trapezius": "traps", "traps": "traps",
    "levator scapulae": "traps", "neck": "traps", "sternocleidomastoid": "traps",
    "lower back": "lower_back", "spine": "lower_back",
    "calves": "calves", "soleus": "calves", "ankles": "calves", "feet": "calves",
    "shins": "calves", "ankle stabilizers": "calves",
    "quads": "quads", "quadriceps": "quads", "adductors": "quads", "inner thighs": "quads",
    "groin": "quads", "hamstrings": "hamstrings",
    "cardiovascular system": "quads",
}
TARGET_ZH = {
    "abs": "腹肌", "abdominals": "腹肌", "obliques": "腹斜肌", "core": "核心",
    "hip flexors": "髋屈肌", "serratus anterior": "前锯肌", "lower abs": "下腹",
    "pectorals": "胸肌", "chest": "胸肌", "upper chest": "上胸",
    "biceps": "肱二头肌", "brachialis": "肱肌", "triceps": "肱三头肌",
    "forearms": "前臂", "wrist flexors": "腕屈肌", "wrist extensors": "腕伸肌",
    "wrists": "手腕", "hands": "手部", "grip muscles": "握力肌群",
    "glutes": "臀大肌", "abductors": "臀外展肌",
    "delts": "三角肌", "deltoids": "三角肌", "rear deltoids": "三角肌后束",
    "rotator cuff": "肩袖",
    "lats": "背阔肌", "latissimus dorsi": "背阔肌", "back": "背部",
    "upper back": "上背", "rhomboids": "菱形肌", "trapezius": "斜方肌", "traps": "斜方肌",
    "levator scapulae": "肩胛提肌", "neck": "颈部", "sternocleidomastoid": "胸锁乳突肌",
    "lower back": "下背", "spine": "竖脊肌",
    "calves": "小腿", "soleus": "比目鱼肌", "ankles": "踝部", "feet": "足部",
    "shins": "胫骨前肌", "ankle stabilizers": "踝稳定肌",
    "quads": "股四头肌", "quadriceps": "股四头肌", "adductors": "大腿内收肌",
    "inner thighs": "大腿内侧", "groin": "腹股沟", "hamstrings": "腘绳肌",
    "cardiovascular system": "心肺",
}
REGION_ZH = {
    "chest": "胸肌", "shoulders": "肩部", "abs": "腹肌", "biceps": "肱二头肌",
    "forearms": "前臂", "quads": "股四头肌", "traps": "斜方肌", "lats": "背阔肌",
    "triceps": "肱三头肌", "lower_back": "下背", "glutes": "臀大肌",
    "hamstrings": "腘绳肌", "calves": "腓肠肌",
}
BODY_PART_ZH = {
    "upper arms": "手臂", "upper legs": "腿部", "back": "背", "waist": "核心",
    "chest": "胸", "shoulders": "肩", "lower legs": "腿部", "lower arms": "手臂",
    "cardio": "有氧", "neck": "肩",
}
BODY_PART_REGION = {
    "upper arms": "biceps", "upper legs": "quads", "back": "lats", "waist": "abs",
    "chest": "chest", "shoulders": "shoulders", "lower legs": "calves",
    "lower arms": "forearms", "cardio": "quads", "neck": "traps",
}


def norm_key(s):
    s = unicodedata.normalize("NFKC", s or "").lower()
    return re.sub(r"[\s\-_·•()（）\[\]【】/、,，.。:：+＋]+", "", s)


def clean_zh_name(s):
    s = unicodedata.normalize("NFKC", s or "")
    s = s.replace("（", "(").replace("）", ")")
    s = re.sub(r"\s+", " ", s).strip()
    s = s.replace("过a 凳", "凳上").replace("过a凳", "凳上").replace(" a 凳", "凳上")
    s = s.replace("带手 ", "双手").replace("带手", "双手")
    s = s.replace("在膝盖", "跪姿")
    prev = None
    while prev != s:
        prev = s
        s = re.sub(r"([\u4e00-\u9fff])\s+([\u4e00-\u9fff])", r"\1\2", s)
        s = re.sub(r"([A-Za-z0-9])\s+([\u4e00-\u9fff])", r"\1\2", s)
        s = re.sub(r"([\u4e00-\u9fff])\s+([A-Za-z0-9])", r"\1\2", s)
    s = s.replace(" 版本 ", "版本").replace("版本 ", "版本")
    s = re.sub(r"\s+", " ", s).strip()
    return s


def target_region(token):
    t = (token or "").lower().strip()
    return TARGET_REGION.get(t)


def stretch_like(name, zh):
    n = name.lower()
    return ("stretch" in n or "mobility" in n or "yoga" in n or "pose" in n
            or "拉伸" in zh or "放松" in zh)


EXPLOSIVE_PATTERNS = [
    r"\bburpee", r"\bjump squat", r"\bsquat jump", r"\bbox jump", r"\bbroad jump",
    r"\bjump lunge", r"\bjumping lunge", r"\bjump", r"\bhop", r"\bleap", r"\bsprint",
    r"\bpower clean", r"\bsnatch", r"\bclean and jerk", r"\bthruster", r"\bplyo",
    r"\bclap", r"\bpush press", r"\bjerk\b", r"\bslam", r"\bbattling ropes", r"\bbattle ropes",
    r"\bskater", r"\bhigh knees",
]


def explosive_like(name):
    n = name.lower()
    if "jump rope" in n or "jumping jack" in n or "rope skipping" in n:
        return False
    return any(re.search(p, n) for p in EXPLOSIVE_PATTERNS)


def fullbody_like(name):
    n = name.lower()
    return any(p in n for p in [
        "turkish get-up", "thruster", "farmer", "farmers", "sled push", "sled pull",
        "tire flip", "man maker", "devil press", "wall ball", "clean and", "wood chop",
        "sledge hammer", "battling ropes", "battle ropes",
    ])


def style_for(name, body_part, category):
    n = name.lower()
    def has(p):
        return re.search(p, n) is not None
    if has(r"leg curl|knee curl|lying leg curl"):
        return "LEG_EXT"
    if has(r"wrist"):
        return "WRIST"
    if has(r"triceps|skull|pushdown|kickback|tricep|overhead extension|arm extension"):
        return "TRICEP"
    if has(r"biceps|curl"):
        return "CURL"
    if has(r"lunge|split squat|step[- ]?up|stepups"):
        return "LUNGE"
    if has(r"squat|leg press|hack squat"):
        return "SQUAT"
    if has(r"push[- ]?up"):
        return "PUSHUP"
    if has(r"pulldown|pull[- ]?down|lat pull"):
        return "PULLDOWN"
    if has(r"pull[- ]?up|chin[- ]?up|chinup|pullup"):
        return "PULLUP"
    if has(r"bench press|chest press|fly|flye|pec deck|floor press"):
        return "BENCH"
    if has(r"shoulder press|overhead press|military press|arnold press|push press|jerk\b"):
        return "PRESS"
    if has(r"\brow"):
        return "ROW"
    if has(r"lateral raise|front raise|rear raise|side raise|\braise\b|fly"):
        return "RAISE"
    if has(r"shrug"):
        return "SHRUG"
    if has(r"plank"):
        return "PLANK"
    if has(r"crunch|sit[- ]?up|abdominal|situp|v[- ]?up|leg raise"):
        return "CRUNCH"
    if has(r"hip thrust|bridge|glute kickback"):
        return "HIPTHRUST"
    if has(r"\bcalf\b|calves"):
        return "CALF"
    if has(r"elliptical|cross trainer"):
        return "ELLIPTICAL"
    if has(r"treadmill|\brun\b|running|jog|sprint|walking|walk\b"):
        return "RUN"
    if has(r"jump rope|skipping|rope"):
        return "ROPE"
    if has(r"bike|cycling|bicycle|stationary"):
        return "BIKE"
    if has(r"burpee"):
        return "BURPEE"
    if has(r"deadlift|swing|\bclean\b|snatch"):
        return "SWING"
    if has(r"\bjump|\bhop|\bleap"):
        return "JUMP"
    if has(r"stretch|yoga|mobility|pose"):
        return "STRETCH"
    if has(r"foam|roll"):
        return "ROLL"
    if has(r"swim"):
        return "SWIM"
    if has(r"\bdip\b|dips"):
        return "TRICEP"
    # 依据部位兜底
    fallback = {
        "手臂": "CURL", "腿部": "SQUAT", "胸": "BENCH", "背": "ROW", "肩": "PRESS",
        "核心": "CRUNCH", "有氧": "RUN", "爆发力": "JUMP", "拉伸": "STRETCH", "全身": "SWING",
    }
    return fallback.get(category, "CURL")


def field_mode_for(name, equip, category):
    n = name.lower()
    # 握力器/握力训练：记录的是 kg 力度，不是次数
    if re.search(r"gripper|hand squeeze|hand grip|grip strength|grip squeeze|crush grip|finger gripper", n):
        return "FORCE_KG", "", 0
    if category == "拉伸" or stretch_like(name, ""):
        return "DURATION", "秒", 5
    if category == "有氧" or re.search(
            r"\b(run|running|jog|jogging|walking|walk|sprint|cycling|bike|bicycle|elliptical|treadmill|stepmill|skierg|rower|jump rope|rope skipping|skipping)\b", n):
        return "DURATION", "分钟", 1
    if re.search(r"plank|wall sit|isometric|dead hang|\bhold\b|l-sit|hollow body|side bridge|bear crawl|bird dog", n):
        return "DURATION", "秒", 5
    if re.search(r"farmer|farmers|carry|suitcase walk", n):
        return "WEIGHT_DURATION", "分钟", 1
    if equip == "rope" or re.search(r"battle ropes|battling ropes", n):
        return "DURATION", "秒", 5
    if equip in ("body weight", "band", "resistance band", "assisted", "stability ball",
                 "bosu ball", "wheel roller", "roller"):
        return "REPS", "", 0
    if equip in ("dumbbell", "barbell", "ez barbell", "olympic barbell", "kettlebell", "cable",
                 "leverage machine", "smith machine", "medicine ball", "weighted", "sled machine",
                 "trap bar", "hammer", "tire"):
        return "WEIGHT_REPS", "", 0
    if equip in ("upper body ergometer", "skierg machine", "stepmill machine"):
        return "DURATION", "分钟", 1
    return "REPS", "", 0


def equipment_list(value):
    if isinstance(value, list):
        return [str(v) for v in value]
    if value is None:
        return []
    return [str(value)]


def build_extras(hasan, name_zh, builtins):
    builtin_norm = {norm_key(n) for _, n in builtins}
    seen = set()
    extras = []
    index = []
    for x in hasan:
        en = x.get("name") or ""
        zh0 = name_zh.get(en)
        if not zh0:
            continue
        zh = clean_zh_name(zh0)
        if not zh:
            continue
        key = norm_key(zh)
        if key in builtin_norm or key in seen:
            continue
        seen.add(key)

        body = (x.get("body_part") or x.get("category") or "").strip().lower()
        target = (x.get("target") or "").strip().lower()
        equip0 = equipment_list(x.get("equipment"))
        equip = equip0[0].lower() if equip0 else "body weight"
        equip_zh = EQUIP_ZH.get(equip, equip0[0] if equip0 else "自重")

        primary = target_region(target) or BODY_PART_REGION.get(body, "abs")

        # 分类
        if stretch_like(en, zh):
            category = "拉伸"
        elif explosive_like(en):
            category = "爆发力"
        elif body == "cardio":
            category = "有氧"
        elif fullbody_like(en):
            category = "全身"
        else:
            category = BODY_PART_ZH.get(body, "全身")

        # 次级肌群
        sec = []
        tokens = []
        mg = x.get("muscle_group")
        if isinstance(mg, list):
            tokens += [str(v).lower() for v in mg]
        elif mg:
            tokens.append(str(mg).lower())
        for s in x.get("secondary_muscles") or []:
            tokens.append(str(s).lower())
        for t in tokens:
            r = target_region(t)
            if r and r != primary and r not in sec:
                sec.append(r)
        sec = sec[:3]

        # 子类
        if category == "拉伸":
            sub = REGION_ZH.get(primary, "全身") + "拉伸"
        elif category == "有氧":
            sub = "心肺"
        elif category == "爆发力":
            sub = "全身爆发" if len(sec) >= 2 else (REGION_ZH.get(primary, "全身") + "爆发")
        elif category == "全身":
            sub = "全身综合"
        else:
            sub = REGION_ZH.get(primary, "综合")

        # 肌群展示
        names = []
        if target in TARGET_ZH:
            names.append(TARGET_ZH[target])
        for t in tokens:
            z = TARGET_ZH.get(t)
            if z and z not in names:
                names.append(z)
            if len(names) >= 4:
                break
        if not names:
            names = [REGION_ZH.get(primary, "综合")]
        targets = "、".join(names)

        mode, dur_unit, dur_step = field_mode_for(en, equip, category)
        style = style_for(en, body, category)
        variant = sum(ord(c) for c in en) % 5
        explosive = category == "爆发力"

        tips = (x.get("instructions") or {})
        if isinstance(tips, dict):
            tips = tips.get("zh") or tips.get("en") or ""
        tips = re.sub(r"\s+", " ", str(tips)).strip()
        if not tips:
            tips = "保持动作稳定，控制节奏，避免借力，以目标肌群发力为主。"
        if len(tips) > 180:
            tips = tips[:176].rstrip("，。；;,. ") + "…"

        src_id = str(x.get("id") or len(extras) + 1).zfill(4)
        eid = "hz_" + src_id
        entry = {
            "id": eid, "name": zh, "category": category, "subGroup": sub,
            "targetMuscles": targets, "equipment": equip_zh, "tips": tips,
            "fieldMode": mode, "style": style, "variant": variant,
            "explosive": explosive, "durationUnit": dur_unit, "durationStep": dur_step,
            "primary": primary, "secondary": sec,
        }
        extras.append(entry)
        index.append({"id": eid, "name": zh, "nameEn": en, "target": target,
                      "bodyPart": body, "equipment": equip, "category": category,
                      "mode": mode, "sourceId": str(x.get("id") or "")})
    extras.sort(key=lambda e: (CATEGORY_ORDER.index(e["category"]) if e["category"] in CATEGORY_ORDER else 99,
                               e["subGroup"], e["name"]))
    return extras, index


def builtin_entries():
    src = os.path.join(ROOT, "app", "src", "main", "java", "com", "diettrainstar", "app", "data", "ExerciseCatalog.java")
    text = open(src, encoding="utf-8").read()
    pairs = re.findall(r'\b(?:wr|reps|dur|wd)\("([^"]+)",\s*"([^"]+)"', text)
    return pairs


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--source-hasan", default=os.path.join(HERE, "datasets", "exercises.json"))
    ap.add_argument("--source-names", default=os.path.join(HERE, "datasets", "name_zh.json"))
    ap.add_argument("--out", default=DEFAULT_OUT)
    ap.add_argument("--index-out", default=DEFAULT_INDEX)
    ap.add_argument("--limit", type=int, default=0)
    args = ap.parse_args()

    with open(args.source_hasan, encoding="utf-8") as f:
        hasan = json.load(f)
    with open(args.source_names, encoding="utf-8") as f:
        name_zh = json.load(f)
    builtins = builtin_entries()
    extras, index = build_extras(hasan, name_zh, builtins)
    if args.limit > 0:
        extras = extras[:args.limit]
        keep = {e["id"] for e in extras}
        index = [i for i in index if i["id"] in keep]

    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    root = {
        "version": 1,
        "metadata": {
            "dataSource": "hasaneyldrm/exercises-dataset (MIT) + wangmuerxiao/exercises-dataset-zh (MIT data; media excluded)",
            "builtinCount": len(builtins),
            "extraCount": len(extras),
        },
        "extras": extras,
    }
    with open(args.out, "w", encoding="utf-8") as f:
        json.dump(root, f, ensure_ascii=False, separators=(",", ":"))
    with open(args.index_out, "w", encoding="utf-8") as f:
        json.dump({"builtins": [{"id": i, "name": n} for i, n in builtins], "extras": index}, f, ensure_ascii=False, indent=1)

    from collections import Counter
    print("builtins", len(builtins), "extras", len(extras), "total", len(builtins) + len(extras))
    print("categories", Counter(e["category"] for e in extras))
    print("modes", Counter(e["fieldMode"] for e in extras))
    print("equipment", Counter(e["equipment"] for e in extras).most_common(12))
    print("sample extras:")
    for e in extras[:8]:
        print(" ", e["id"], e["name"], "|", e["category"], "/", e["subGroup"], "|", e["fieldMode"], e["equipment"], "|", e["targetMuscles"])
    print("grip extras:", [(e["id"], e["name"], e["fieldMode"], e["equipment"]) for e in extras if e["fieldMode"] == "FORCE_KG"][:10])
    print("out", args.out, os.path.getsize(args.out), "bytes")
    print("index", args.index_out)


if __name__ == "__main__":
    main()
