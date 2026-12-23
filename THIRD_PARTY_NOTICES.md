# 第三方数据与素材许可 / Third-Party Notices

《饮食训练星》包含三类第三方内容：动作元数据与中文说明（MIT）、公开演示素材（CC BY-SA / 公共领域）、以及本项目原创内容。动作详情页会展示该动作所用素材的作者、许可与来源链接；完整清单见 [assets/exercise_media/ATTRIBUTION.md](app/src/main/assets/exercise_media/ATTRIBUTION.md)。

## 1. 动作元数据与说明文本

- **hasaneyldrm/exercises-dataset** — https://github.com/hasaneyldrm/exercises-dataset  
  Used: exercise names, categories, body parts, target/synergist muscles, equipment, English/Chinese instruction texts.  
  License: MIT (data/code/instruction text only; the repository's media is **not** used).
- **wangmuerxiao/exercises-dataset-zh** — https://github.com/wangmuerxiao/exercises-dataset-zh  
  Used: Chinese exercise-name mapping `data/name_zh.json` (1,318 entries).  
  License: MIT (data only; all images/GIFs from that repository are **not** used).

```
MIT License

Copyright (c) 2026 Hasan Emir Yıldırım

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation and data files (the "Software"),
to deal in the Software without restriction, including without limitation the
rights to use, copy, modify, merge, publish, distribute, sublicense, and/or
sell copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

Note: The source repositories' LICENSE files include a **media exception**; their media (images/GIFs, © Gym visual) is not covered by MIT and has **not** been copied into this project. The Chinese name mapping added by the fork is part of its MIT-licensed data.

## 2. 公开动作演示素材

### 2.1 Everkinetic 线稿动作演示

- Source: Wikimedia Commons, files by **Everkinetic** (e.g. `File:Biceps-curl-1.png` / `-2.png`, `File:Bench-press-1.png` / `-2.png` and other paired start/end line drawings).
- License: **Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0)** — https://creativecommons.org/licenses/by-sa/3.0/
- Used: start/end frames downloaded from Wikimedia Commons, resized to 480×360 JPEG pairs and played as a looping two-frame animation. No alteration of the exercise meaning.
- Attribution: **Everkinetic — CC BY-SA 3.0 — via Wikimedia Commons**. The app shows this credit on every exercise detail page that uses these drawings; exact source file links are listed in `assets/exercise_media/ATTRIBUTION.md`.
- ShareAlike: the adapted frame assets in `assets/exercise_media/ev_*` remain available under CC BY-SA 3.0.

### 2.2 CDC “Strength Training for Older Adults” 动作 GIF

- Source: U.S. Centers for Disease Control and Prevention (CDC) animations, via Wikimedia Commons (files named `*-CDC strength training for older adults.gif`).
- License: **Public Domain** (work of the U.S. federal government).
- Used: selected GIF frames extracted, resized to 480×360 JPEGs and played back as a looping frame animation.
- Attribution: **CDC (Centers for Disease Control and Prevention) — Public Domain — via Wikimedia Commons**.

### 2.3 Wikimedia Commons 真实动作 GIF

- `File:Burpees.gif` — license **CC BY-SA 4.0**, author credit as recorded in the build manifest and `ATTRIBUTION.md`.
- License: https://creativecommons.org/licenses/by-sa/4.0/
- Used: up to 8 frames extracted, resized to 480×360 JPEGs and played back as a looping animation.

No media from Gym visual, exercisedb.dev, wger.de, or other sources without a clear reusable license is included.

## 3. 本项目原创内容

- 本版本动作库**不包含任何应用自编动作**：全部 1,314 个动作的名称、分类、分类标签、目标肌群、器械与动作说明均来自第 1 节列出的 MIT 专业动作数据集（仅做了字段映射、去重与中文名整理）。
- 没有匹配到公开素材的动作使用本项目原创的程序化简化示意动画（Canvas 绘制），来源：饮食训练星原创绘制，许可 **CC BY 4.0** — https://creativecommons.org/licenses/by/4.0/
- 其余应用代码、界面、图标为本项目原创。

## 4. 数据与说明

- 所有训练能力值（耐力/肌肉力/爆发力）与饮食宏量营养值均为简化估算，仅用于个人记录与趋势观察，不构成医疗、营养或训练处方建议。
