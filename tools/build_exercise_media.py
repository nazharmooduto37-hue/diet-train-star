#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""下载并离线化许可清晰的公开动作演示素材。

素材来源：
- Wikimedia Commons 上 Everkinetic 线稿动作图（成对起/止帧，CC BY-SA 3.0）
- 美国 CDC “Strength Training for Older Adults” 动作 GIF（公共领域）
- Wikimedia Commons 的 Burpees.gif（CC BY-SA 4.0）

只使用以上许可清晰的素材；不使用 Gym visual / exercisedb 等限制再分发的 GIF。
输出：
  app/src/main/assets/exercise_media/<mediaId>/0.jpg ...
  app/src/main/assets/exercise_media.json
  app/src/main/assets/exercise_media/ATTRIBUTION.md
用法：python tools/build_exercise_media.py --debug
"""
import argparse
import concurrent.futures
import hashlib
import io
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor, as_completed

from PIL import Image, ImageSequence

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
MEDIA_DIR = os.path.join(ASSETS, "exercise_media")
CACHE = os.path.join(HERE, "media_cache")
INDEX_PATH = os.path.join(HERE, "exercises_index.json")
WGER_DIR = os.path.join(HERE, "wger")
OUT_MANIFEST = os.path.join(ASSETS, "exercise_media.json")
UA = "DietTrainStar-media-builder/1.1 (https://github.com/nazharmooduto37-hue/diet-train-star; local offline fixture)"

# 手工把内置动作对应到 Everkinetic 线稿对（成对帧）
BUILTIN_EV = {
    "barbell_curl": "Standing-biceps-curl",
    "alt_dumbbell_curl": "Alternate-bicep-curl",
    "hammer_curl": "Bicep-hammer-curl",
    "concentration_curl": "Concentration-curls",
    "preacher_curl": "Preacher-curl",
    "incline_curl": "Incline-biceps-curl",
    "reverse_curl": "Biceps-curl-reverse",
    "cable_curl": "High-cable-curls",
    "spider_curl": "Spider-curl",
    "rope_pushdown": "Triceps-pushdown-with-rope",
    "skull_crusher": "Lying-triceps-extension",
    "overhead_tricep_ext": "Seated-overhead-triceps-extension",
    "single_overhead_cable": "Standing-one-arm-triceps-extension",
    "dumbbell_kickback": "Triceps-kickback",
    "parallel_bar_dip": "Tricep-dips",
    "close_pushup": "Close-triceps-pushup",
    "bench_dip": "Bench-dips",
    "seated_leg_curl": "Seated-leg-curl",
    "barbell_hip_thrust": "Bridge",
    "glute_bridge": "Bridge",
    "seated_calf_raise": "Seated-calf-raise",
    "donkey_calf_raise": "Donkey-calf-raises",
    "barbell_bench_press": "Bench-press",
    "dumbbell_bench_press": "Dumbbell-bench-press",
    "incline_dumbbell_press": "Dumbbell-incline-bench-press",
    "dumbbell_fly": "Dumbbell-flys",
    "cable_crossover": "Cable-crossover",
    "pushup": "Push-up",
    "lat_pulldown": "Wide-grip-lat-pull-down",
    "pullup": "Chin-ups",
    "barbell_row": "Reverse-grip-bent-over-rows",
    "seated_cable_row": "Cable-seated-rows",
    "tbar_row": "T-bar-row",
    "straight_arm_pulldown": "Straight-arm-push-down",
    "inverted_row": "Body-row",
    "back_extension": "Hyperextensions",
    "seated_dumbbell_press": "Dumbbell-shoulder-press",
    "arnold_press": "Arnold-press",
    "lateral_raise": "Dumbbell-lateral-raises",
    "front_raise": "Dumbbell-front-raises",
    "barbell_shrug": "Barbell-shrugs",
    "side_plank": "Side-plank",
    "ab_wheel": "Ab-rollout",
    "conventional_deadlift": "Dead-lifts",
    "romanian_deadlift": "Romanian-deadlift",
    "donkey_calf_raise": "Donkey-calf-raises",
    "glute_bridge": "Bridge",
    "barbell_squat": "Squats",
}

# 用 CDC 公共领域 GIF / Wikimedia GIF 覆盖（真实多帧动画）
CDC_BUILTIN = {
    "crunch": "Abdominal curl",
    "machine_chest_press": "Chest press",
    "chest_shoulder_stretch": "Chest stretch",
    "grip_squeezer": "Grip strength",
    "hip_abduction": "Hip abduction",
    "leg_extension": "Knee extension",
    "dumbbell_lunge": "Lunge",
    "overhead_press": "Overhead press",
    "barbell_squat": "Squat",
    "standing_calf_raise": "Toe stand",
}
CDC_EXTRA = {
    "hz_0294": "Biceps curl",           # 哑铃肱二头肌弯举
    "hz_0586": "Knee curl",             # 杠杆机仰卧腿弯举
    "hz_1511": "Hamstring stretch",     # 腘绳肌拉伸
    "hz_3147": "Pelvic tilt",           # 骨盆倾斜
    "hz_1564": "Quad stretch",          # 中级髋屈肌和股四头肌拉伸
    "hz_0431": "Step up",               # 哑铃登阶
    "hz_0120": "Upward row",            # 杠铃直立划船
    "hz_0659": "Wallpushup",            # 俯卧撑（墙）
    "hz_1365": "Backstretch",           # 上背拉伸
}
COMMONS_EXTRA = {
    "burpee": "File:Burpees.gif",
    "stationary_bike": "File:Man on an Exercise Bike GIF Animation Loop.gif",
    "treadmill_run": "File:Man on a Treadmill GIF Animation Loop.gif",
}


def http_get(url, timeout=60, retries=4):
    last = None
    for i in range(retries):
        try:
            req = urllib.request.Request(url, headers={
                "User-Agent": UA,
                "Accept": "image/png,image/gif,image/jpeg,*/*;q=0.8",
            })
            with urllib.request.urlopen(req, timeout=timeout) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            last = e
            if e.code == 429:
                retry_after = 25
                try:
                    retry_after = int(e.headers.get("Retry-After", "25"))
                except Exception:
                    retry_after = 25
                wait = max(15, min(90, retry_after))
                print("429 rate limited, sleeping %ds..." % wait, flush=True)
                time.sleep(wait)
                continue
            time.sleep(2 + i * 2)
        except Exception as e:
            last = e
            time.sleep(2 + i * 2)
    raise RuntimeError("download failed %s: %s" % (url, last))


def fetch_job(key, urls):
    """并行下载一个素材文件并写入缓存，返回 (key, cache_path 或 None, error)。"""
    safe = re.sub(r"[^A-Za-z0-9_.-]+", "_", key)[:160]
    path = os.path.join(CACHE, safe)
    if os.path.exists(path) and os.path.getsize(path) > 800:
        return key, path, None
    last = None
    for url in urls:
        if not url:
            continue
        try:
            data = http_get(url, timeout=60, retries=3)
            if len(data) < 800:
                raise RuntimeError("too small: %d" % len(data))
            tmp = path + ".part"
            with open(tmp, "wb") as f:
                f.write(data)
            os.replace(tmp, path)
            time.sleep(0.8)
            return key, path, None
        except Exception as e:
            last = e
    return key, None, str(last)[:160]


def commons_api(params):
    url = "https://commons.wikimedia.org/w/api.php?" + urllib.parse.urlencode(params)
    for i in range(5):
        try:
            data = http_get(url, timeout=90, retries=2)
            return json.loads(data.decode("utf-8"))
        except Exception as e:
            print("commons api retry", repr(e)[:100])
            time.sleep(4 + i * 3)
    return {}


def _imageinfo_chunk(chunk):
    out = {}
    d = commons_api({
        "action": "query", "titles": "|".join(chunk), "prop": "imageinfo",
        "iiprop": "url|extmetadata|size", "format": "json",
    })
    for p in d.get("query", {}).get("pages", {}).values():
        if "imageinfo" not in p:
            continue
        ii = p["imageinfo"][0]
        md = ii.get("extmetadata", {})
        out[p["title"]] = {
            "url": ii.get("url", "").split("?")[0],
            "width": ii.get("width"), "height": ii.get("height"),
            "license": md.get("LicenseShortName", {}).get("value", ""),
            "artist": strip_html(md.get("Artist", {}).get("value", "")),
            "description": strip_html(md.get("ImageDescription", {}).get("value", "")),
        }
    return out


def imageinfo(titles):
    """批量获取 Commons 文件 URL 与 extmetadata（并发）。"""
    chunks = [titles[i:i + 40] for i in range(0, len(titles), 40)]
    out = {}
    with ThreadPoolExecutor(max_workers=4) as ex:
        for res in ex.map(_imageinfo_chunk, chunks):
            out.update(res)
    return out


def strip_html(s):
    s = re.sub(r"<[^>]+>", "", s or "")
    s = s.replace("&amp;", "&").replace("&quot;", '"').replace("&#39;", "'")
    return re.sub(r"\s+", " ", s).strip()


def norm_tokens(s):
    s = s.lower()
    s = re.sub(r"\([^)]*\)", "", s)
    s = re.sub(r"[^a-z0-9]+", " ", s).strip()
    return tuple(s.split())


def jaccard(a, b):
    A, B = set(a), set(b)
    if not A or not B:
        return 0.0
    return len(A & B) / len(A | B)


def slug(s):
    return re.sub(r"[^a-z0-9]+", "_", s.lower()).strip("_") or "x"


def clean_name(s):
    s = re.sub(r"[^A-Za-z0-9]+", "_", s).strip("_")
    return s or "media"


def load_pairs():
    m = json.load(open(os.path.join(WGER_DIR, "lineart_matches.json"), encoding="utf-8"))
    pairs = [p for p in m["pairs"]]
    by_base = {p["base"]: p for p in pairs}
    by_norm = defaultdict(list)
    for p in pairs:
        by_norm[norm_tokens(p["base"])].append(p)
    return pairs, by_base, by_norm


def assign_media():
    idx = json.load(open(INDEX_PATH, encoding="utf-8"))
    extras = idx["extras"]
    builtins = idx["builtins"]
    pairs, by_base, by_norm = load_pairs()

    # pair_base -> list of (exercise id, score, name)
    assign = defaultdict(list)
    for eid, base in BUILTIN_EV.items():
        if base in by_base:
            assign[base].append((eid, 1.0, eid, "builtin"))
        else:
            print("WARN missing pair for builtin", eid, base)

    for x in extras:
        t = norm_tokens(x["nameEn"])
        best = None
        best_score = 0.0
        # 精确优先
        for p in by_norm.get(t, []):
            best = p
            best_score = 1.0
            break
        if best is None:
            for p in pairs:
                s = jaccard(t, norm_tokens(p["base"]))
                if s > best_score:
                    best_score = s
                    best = p
        if best is not None and best_score >= 0.65:
            assign[best["base"]].append((x["id"], best_score, x["name"], "extra"))

    # 每个动作只保留最高分素材；每个素材最多给 4 个近似动作使用
    chosen = {}
    for base, lst in assign.items():
        lst.sort(key=lambda z: -z[1])
        kept = 0
        for eid, score, name, kind in lst:
            if eid in chosen:
                continue
            if kind == "extra" and kept >= 4:
                break
            chosen[eid] = ("ev", base, score)
            if kind == "extra":
                kept += 1

    # CDC / 真实 GIF 覆盖（更接近真实动作，优先）
    cdc = json.load(open(os.path.join(WGER_DIR, "cdc_files.json"), encoding="utf-8"))
    cdc_by_key = {title.split("File:")[1].split("-CDC")[0]: (title, url, lic, w, h) for title, lic, w, h, url in cdc}
    for eid, key in list(CDC_BUILTIN.items()) + list(CDC_EXTRA.items()):
        if key in cdc_by_key:
            chosen[eid] = ("cdc", key, 1.0)
        else:
            print("WARN missing CDC", key)

    # Commons 真实 GIF
    for eid, title in COMMONS_EXTRA.items():
        chosen[eid] = ("commons", title, 1.0)

    return chosen


def fit_frame(im, size=(480, 360)):
    im = im.convert("RGBA")
    bg = Image.new("RGBA", im.size, (255, 255, 255, 255))
    bg.alpha_composite(im)
    im = bg.convert("RGB")
    w, h = im.size
    scale = min(size[0] / w, size[1] / h)
    nw, nh = max(1, int(round(w * scale))), max(1, int(round(h * scale)))
    im = im.resize((nw, nh), Image.LANCZOS)
    canvas = Image.new("RGB", size, (255, 255, 255))
    canvas.paste(im, ((size[0] - nw) // 2, (size[1] - nh) // 2))
    return canvas


def extract_frames(raw, max_frames=8):
    im = Image.open(io.BytesIO(raw))
    n = getattr(im, "n_frames", 1)
    frames = []
    if n <= 1:
        return [fit_frame(im)]
    if n <= max_frames:
        idxs = list(range(n))
    else:
        idxs = sorted(set(round(i * (n - 1) / (max_frames - 1)) for i in range(max_frames)))
    for i in range(n):
        if i in idxs:
            try:
                im.seek(i)
                frames.append(fit_frame(im.convert("RGBA")))
            except Exception:
                pass
    if not frames:
        im.seek(0)
        frames.append(fit_frame(im))
    return frames


def save_frames(media_id, images):
    d = os.path.join(MEDIA_DIR, media_id)
    os.makedirs(d, exist_ok=True)
    for i, im in enumerate(images):
        im.save(os.path.join(d, "%d.jpg" % i), "JPEG", quality=84, optimize=True)
    return len(images)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--debug", action="store_true")
    args = ap.parse_args()
    os.makedirs(CACHE, exist_ok=True)
    if os.path.isdir(MEDIA_DIR):
        import shutil
        shutil.rmtree(MEDIA_DIR)
    os.makedirs(MEDIA_DIR, exist_ok=True)

    chosen = assign_media()
    pairs, by_base, _ = load_pairs()
    idx = json.load(open(INDEX_PATH, encoding="utf-8"))
    names = {x["id"]: x["name"] for x in idx["extras"]}
    names.update({x["id"]: x["name"] for x in idx["builtins"]})

    # 需要下载的 Commons 标题
    ev_bases = sorted({v[1] for v in chosen.values() if v[0] == "ev"})
    commons_titles = set()
    for base in ev_bases:
        for f in by_base[base]["files"]:
            commons_titles.add("File:" + f)
    for eid, v in chosen.items():
        if v[0] == "commons":
            commons_titles.add(v[1])
    # 只为 CDC 取元数据（cdc_files 已有 URL）
    print("exercises with media (assigned):", len(chosen), "| EV bases:", len(ev_bases), "| commons files:", len(commons_titles))
    info = imageinfo(sorted(commons_titles)) if commons_titles else {}
    print("fetched commons info:", len(info), flush=True)

    manifest = {}
    attribution = []
    failed = []

    # ---------- 并行下载全部需要的原始素材到缓存 ----------
    cdc = json.load(open(os.path.join(WGER_DIR, "cdc_files.json"), encoding="utf-8"))
    cdc_by_key = {title.split("File:")[1].split("-CDC")[0]: (title, url) for title, lic, w, h, url in cdc}
    jobs = []
    for base in ev_bases:
        files = by_base[base]["files"]
        for i, f in enumerate(files):
            inf = info.get("File:" + f, {})
            special = "https://commons.wikimedia.org/wiki/Special:FilePath/" + urllib.parse.quote(f)
            jobs.append(("EV::%s::%d" % (base, i), [inf.get("url", ""), special]))
    for key in sorted(set(v[1] for v in chosen.values() if v[0] == "cdc")):
        if key in cdc_by_key:
            jobs.append(("CDC::" + key, [cdc_by_key[key][1]]))
    for eid, title in COMMONS_EXTRA.items():
        inf = info.get(title, {})
        special = "https://commons.wikimedia.org/wiki/Special:FilePath/" + urllib.parse.quote(title.split(":", 1)[1])
        jobs.append(("GIF::" + title, [inf.get("url", ""), special]))

    results = {}
    print("downloading", len(jobs), "files with 2 workers + rate-limit backoff (cached)...", flush=True)
    with ThreadPoolExecutor(max_workers=2) as ex:
        futs = [ex.submit(fetch_job, key, urls) for key, urls in jobs]
        done = 0
        for fu in as_completed(futs):
            key, path, err = fu.result()
            results[key] = path
            done += 1
            if err:
                print("DL FAIL", key, err, flush=True)
            elif done % 20 == 0:
                print("downloaded", done, "/", len(jobs), flush=True)
    print("download finished", sum(1 for p in results.values() if p), "/", len(jobs), flush=True)

    # ---------- Everkinetic 两帧线稿 ----------
    for base in ev_bases:
        p = by_base[base]
        media_id = "ev_" + slug(base)
        files = p["files"]
        try:
            frames = []
            for i, f in enumerate(files):
                path = results.get("EV::%s::%d" % (base, i))
                if not path:
                    raise RuntimeError("frame %d not downloaded" % i)
                with open(path, "rb") as fh:
                    raw = fh.read()
                im = Image.open(io.BytesIO(raw))
                im.seek(0)
                frames.append(fit_frame(im))
            n = save_frames(media_id, frames)
        except Exception as e:
            print("EV FAIL", base, repr(e)[:160], flush=True)
            failed.append((base, str(e)[:120]))
            continue
        credit = "Everkinetic · CC BY-SA 3.0 · Wikimedia Commons"
        src = "https://commons.wikimedia.org/wiki/File:" + urllib.parse.quote(files[0].replace(" ", "_"))
        for eid, v in chosen.items():
            if v[0] == "ev" and v[1] == base:
                manifest[eid] = {
                    "mediaId": media_id, "frames": n, "credit": credit,
                    "license": "CC BY-SA 3.0", "licenseUrl": "https://creativecommons.org/licenses/by-sa/3.0/",
                    "sourceUrl": src, "title": base,
                }
        attribution.append((media_id, base, "Everkinetic", "CC BY-SA 3.0", src, files))

    # ---------- CDC 公共领域 GIF ----------
    for title, lic, w, h, url in cdc:
        key = title.split("File:")[1].split("-CDC")[0]
        eids = [e for e, v in chosen.items() if v[0] == "cdc" and v[1] == key]
        if not eids:
            continue
        media_id = "cdc_" + slug(key)
        try:
            path = results.get("CDC::" + key)
            if not path:
                raise RuntimeError("gif not downloaded")
            raw = open(path, "rb").read()
            frames = extract_frames(raw, max_frames=8)
            n = save_frames(media_id, frames)
        except Exception as e:
            print("CDC FAIL", key, repr(e)[:160], flush=True)
            failed.append((key, str(e)[:120]))
            continue
        credit = "CDC · Public domain · Wikimedia Commons"
        src = "https://commons.wikimedia.org/wiki/" + urllib.parse.quote(title.replace(" ", "_"))
        for eid in eids:
            manifest[eid] = {
                "mediaId": media_id, "frames": n, "credit": credit,
                "license": "Public domain", "licenseUrl": "https://www.cdc.gov/",
                "sourceUrl": src, "title": key,
            }
        attribution.append((media_id, key, "CDC (Centers for Disease Control and Prevention)", "Public domain", src, []))

    # ---------- Commons 真实 GIF ----------
    for eid, title in COMMONS_EXTRA.items():
        inf = info.get(title, {})
        media_id = "wm_" + slug(os.path.splitext(title.split(":", 1)[1])[0])
        try:
            path = results.get("GIF::" + title)
            if not path:
                raise RuntimeError("gif not downloaded")
            raw = open(path, "rb").read()
            frames = extract_frames(raw, max_frames=8)
            n = save_frames(media_id, frames)
        except Exception as e:
            print("GIF FAIL", title, repr(e)[:160], flush=True)
            failed.append((title, str(e)[:120]))
            continue
        lic = inf.get("license") or "CC BY-SA 4.0"
        artist = inf.get("artist") or "Wikimedia Commons contributor"
        credit = artist + " · " + lic + " · Wikimedia Commons"
        src = "https://commons.wikimedia.org/wiki/" + urllib.parse.quote(title.replace(" ", "_"))
        manifest[eid] = {
            "mediaId": media_id, "frames": n, "credit": credit,
            "license": lic, "licenseUrl": "https://creativecommons.org/licenses/by-sa/4.0/",
            "sourceUrl": src, "title": title,
        }
        attribution.append((media_id, title, artist, lic, src, []))

    # 写入 manifest（按动作 id 排序）
    os.makedirs(ASSETS, exist_ok=True)
    manifest_sorted = {k: manifest[k] for k in sorted(manifest)}
    with open(OUT_MANIFEST, "w", encoding="utf-8") as f:
        json.dump({"version": 1, "items": manifest_sorted}, f, ensure_ascii=False, indent=1)

    # 归属清单（同时放进 assets，应用内可显示来源；仓库 README 也可引用）
    md = ["# 动作演示素材来源与许可 / Exercise Media Attribution", "",
          "本目录的演示素材来自以下明确许可的公开来源；其余动作使用本项目原创程序化示意动画（CC BY 4.0）。",
          "所有素材已被离线裁切/缩放为 JPEG 帧序列，供应用内无网络循环播放。", ""]
    md += ["## 总结", "",
           "- Everkinetic 线稿动作演示（起/止成对帧）：© Everkinetic，CC BY-SA 3.0，来自 Wikimedia Commons。",
           "- CDC（美国疾病控制与预防中心）“Strength Training for Older Adults”动作 GIF：Public Domain，来自 Wikimedia Commons。",
           "- Wikimedia Commons 贡献者真实动作 GIF：按其文件页标注的 CC BY-SA 4.0 等许可使用。",
           "- 动作元数据（名称、肌群、器械、中文说明）来自 hasaneyldrm/exercises-dataset（MIT）与 wangmuerxiao/exercises-dataset-zh（MIT 数据，不含其媒体）。", "",
           "## 逐项清单", "",
           "| mediaId | 动作/文件 | 作者/来源 | 许可 | 来源页 |", "| --- | --- | --- | --- | --- |"]
    for mid, title, artist, lic, src, files in attribution:
        md.append("| `%s` | %s | %s | %s | %s |" % (mid, title.replace("|", "/"), artist.replace("|", "/"), lic, src))
    md += ["", "## 许可链接", "",
           "- CC BY-SA 3.0: https://creativecommons.org/licenses/by-sa/3.0/",
           "- CC BY-SA 4.0: https://creativecommons.org/licenses/by-sa/4.0/",
           "- Public Domain: https://creativecommons.org/publicdomain/mark/1.0/",
           "- MIT (metadata): https://opensource.org/license/mit", ""]
    with open(os.path.join(MEDIA_DIR, "ATTRIBUTION.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(md))

    # 汇总
    total_bytes = 0
    for dp, _, fn in os.walk(MEDIA_DIR):
        for f in fn:
            total_bytes += os.path.getsize(os.path.join(dp, f))
    print("manifest entries:", len(manifest), "| media dirs:", len(os.listdir(MEDIA_DIR)) - 1, "| bytes:", total_bytes, "| failures:", len(failed))
    if args.debug:
        for eid in list(manifest)[:20]:
            print(" ", eid, names.get(eid, "?"), "=>", manifest[eid]["mediaId"], manifest[eid]["frames"])
        for f in failed:
            print("FAILED", f)
    if failed:
        print("failed list:", failed)


if __name__ == "__main__":
    main()
