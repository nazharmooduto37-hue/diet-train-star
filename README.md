# 饮食训练星 · Android 应用

> 打开就拍、拍完就记；一组一计时，练完看见进步。

**v1.1.0 更新**：模糊食物会追问确认并由 AI 重新估算（同时给出蛋白质/脂肪/碳水）；握力器改为 kg 力度记录；进步可视改为按大肌群分类的三线折线图 + 分肌肉趋势；动作库扩充到 **1,414 个动作**，并为 **215 个动作**加入许可清晰的真实演示素材（Everkinetic 线稿、CDC 动作 GIF、Wikimedia Commons GIF），其余动作继续使用原创程序化示意动画。

## 交付物

| 项目 | 内容 |
| --- | --- |
| 可安装 APK | [dist/DietTrainStar-v1.1.0.apk](dist/DietTrainStar-v1.1.0.apk) |
| 应用名称 | 饮食训练星 |
| 包名 / 版本 | `com.diettrainstar.app` / `1.1.0`（versionCode 2） |
| 体积 | 5,078,582 字节（约 4.84 MB，含离线动作数据与演示素材；无第三方 SDK） |
| 支持系统 | Android 8.0+（minSdk 26），targetSdk / compileSdk 35（Android 15） |
| 签名 | APK Signature Scheme v2 + v3；发布 APK 使用本地测试密钥签名（密钥不公开） |
| SHA-256 | `8C3B84AC155EE1307EC1BA52000B609ECFA119787B31F180E00C1F72AE62AB09` |
| 证书 SHA-256 | `0c174f80e2c27cdc2bbaef25b4a601eb4df77d9fda2e27f5e27d2aa9e23ed9d5` |
| GitHub | https://github.com/nazharmooduto37-hue/diet-train-star |

安装：

```powershell
adb install -r diet_train_star\dist\DietTrainStar-v1.1.0.apk
```

也可以把 APK 发到手机，在“允许安装未知来源应用”后直接点开安装。无需登录、无广告、无社交、无商城。

> APK 内不包含任何 DeepSeek 密钥。首次拍照识别前，请在应用右上角“设置”里填写自己的 DeepSeek 密钥（默认官方接口 `https://api.deepseek.com/chat/completions`，模型 `deepseek-flash`，支持图像输入）。密钥只保存在本机。

## 快速使用

1. **饮食（默认首页）**：首次打开只请求相机权限；允许后直接看到实时取景，取景卡片上只有一个大快门。未配置密钥时点快门会弹出“先配置 DeepSeek 密钥”的底部提示，可直接进入设置。
2. **拍照识别**：点快门 → 分析期间快门禁用，不会重复入账 → 成功后自动加入今日总量并生成记录。
3. **模糊食物确认（新）**：当 AI 发现仅凭照片无法可靠判断关键食物时（例如“鸡蛋 + 豆浆 + 包子还是馒头？”），不会直接入账，而是弹出“需要确认一下”面板：
   - 显示 AI 的简短问题、2–5 个候选选项，以及当前暂估热量/蛋白/脂肪/碳水；
   - 用户可点选一个候选，也可以直接在输入框里说明（例如“是猪肉包子、豆浆无糖”）；
   - 点“交给 AI 重新计算”后，应用会把**原图 + 上一轮结果 + 用户澄清**发回 DeepSeek 重新识别；
   - 如果还有其他关键歧义会继续追问；确认完成后自动入账。
   - 关闭面板时照片会保留，取景卡片左上角显示“待确认 · 照片已保留 · 点此继续”。
4. **蛋白质 / 脂肪 / 碳水**：每项食物和每条记录都给出粗略的克数；今日累计卡片、历史详情同步显示当日总量。数值由 AI 估算（缺失时按热量做中性比例兜底），在“编辑 / 补充食物”中可手动修改。
5. **动作记录**：底部切到“动作记录”。共 **1,414 个动作**，首次进入展示动作库；搜索、部位与器械筛选；点任一动作进入“动画 + 详情 + 记录区 + 本次汇总 + 最近记录”同页。列表每次渲染 60 个动作，底部有“显示更多动作”，避免一次创建 1,400 行造成卡顿。
6. **握力器（新）**：握力器相关动作只显示“握力（kg 力度）”字段，不显示次数/时长；保存后以“本次最大握力 / 平均每组 / 最佳单组 / 历史最佳最大握力”汇总，最近记录显示“45 kg 握力”。内置“握力器挤压”、扩充动作“杠杆机握力器手”“负重站姿手挤压”均采用 kg 力度。
7. **间歇计时**：点大表盘/大按钮开始；计时中再点一下立即归零，无弹窗无二次确认；右上角改 60/90/120 或自定义 5–3600 秒；底部两个开关：提示音（默认开）、记录后自动间歇（默认关）；锁屏与后台继续计时，结束震动 + 三声可关闭提示音。
8. **进步可视（新）**：用折线图展示，不再使用人体轮廓：顶部按 **手臂 / 肩颈 / 胸部 / 背部 / 躯干 / 臀部 / 腿部** 七大肌群切换；每个大肌群卡片包含三条折线（蓝=耐力、黄=肌肉力、红=爆发力，0–100）；下方“分肌肉趋势”为组内每一块具体肌肉各显示当前三项数值和独立三线折线。没有训练数据的肌群/肌肉只显示空状态，不绘制虚构折线。

## 功能实现细节

### 饮食与 DeepSeek 识别

- Camera2 实时取景 + `ImageReader` 拍摄 JPEG；显式应用 EXIF Orientation，缩略图与模型输入方向一致。
- DeepSeek 官方 Chat Completions（OpenAI 兼容）+ `deepseek-flash` + base64 图像输入 + JSON 输出 + `thinking: disabled`。
- 系统提示要求逐项输出：`name / portion / kcal_low / kcal_high / kcal_conservative / protein_g / fat_g / carbs_g`，以及 `needs_clarification / clarify_question / clarify_options / confidence / note`。
- **折中保守**（客户端二次校验，不直接信任模型总计）：每项 `low ≤ high`；保守值上限为 `low + 40% × (high-low)`（中间偏低），模型给高了会被压回；总热量由客户端逐项求和。
- **追问协议**：当 `needs_clarification=true`，`FoodPage` 不写入记录，保留照片并弹出 `FoodClarifySheet`；用户回答后调用 `DeepSeekClient.recalculate`，请求消息为：system → 首轮原图/文本 → assistant（上一轮原始 JSON）→ user（用户澄清 + 重新估算指令）。客户端不保存模型原始对话以外的隐私数据。
- **宏量营养**：`protein_g / fat_g / carbs_g` 解析为整数克；若模型漏填，客户端按“蛋白 18% 热量 / 脂肪 28% / 碳水 54%”做中性兜底；记录、今日累计、历史详情都可用，编辑/补充食物时可直接改克数。
- 识别失败、非食物、401/402/429/5xx/超时等不写入记录；照片保留在 `files/food_photos/` 并显示“照片已保留 · 重试”提示；配置类错误（401/404 等）带“去配置”。
- 自然日：`Store.ensureDay()` 按本地 `LocalDate.now()` 封存旧日至昨日；前台 0 点定时器 + 15 秒轮询 + 启动/恢复补封存。历史按日期查看。
- 今日建议：`FoodAdvisor` 基于当天记录生成 1–3 条中性建议；少于 3 条时先说明信息不足；不做医疗诊断。

### 动作库、记录与演示素材

**规模**

- 内置 122 个精编动作（原创分类、动作要点、肌肉映射、栏目式示意动画）+ 1,292 个从 MIT 许可数据集扩充的动作，共 **1,414 个**（去重后）。
- 数据来源（仅数据/说明文本，不含源仓库媒体）：
  - `hasaneyldrm/exercises-dataset`（MIT）：分类、部位、目标/协同肌群、器械、中文说明；
  - `wangmuerxiao/exercises-dataset-zh`（MIT 数据）：1,318 条中文动作名称映射。
- 分类：手臂、腿部、胸、背、肩、核心、全身、有氧、爆发力、拉伸；在子肌群内再细分，并保留“全部器械 / 自重 / 哑铃 / 杠铃 / 壶铃 / 器械 / 绳索 / 弹力带 / 其他”筛选。
- 字段模式自动判断：`WEIGHT_REPS`（重量+次数）、`REPS`（次数）、`DURATION`（时长，分钟或秒）、`WEIGHT_DURATION`（重量+时长）、`FORCE_KG`（握力 kg）。
- 保存一组后自动汇总：本次训练容量、组数、总次数、最佳组、最大重量、平均每组、历史最佳、近 8 场趋势柱状图；支持单组删除与 4.5 秒撤销。
- 预填上次的重量/次数/时长；同一动作间隔 ≤2 小时视为同一场训练。

**演示素材（离线内置）**

- 共 **215 个动作** 使用 **138 套、363 帧** 的真实演示素材，约 4.8 MB，全部离线：
  - **Everkinetic 线稿动作**（Wikimedia Commons，CC BY-SA 3.0）：成对起始/峰值图，480×360 JPEG 两帧，按起/止姿态循环（不做半透明叠加，避免鬼影）。覆盖卧推、弯举、划船、下拉、腿屈伸、提踵、侧平举等常见动作；
  - **CDC “Strength Training for Older Adults”**（Public Domain）：动作 GIF 逐帧提取（最多 8 帧），包括握力、深蹲、弓步、推胸、肩上推、腿屈伸、提踵、上背拉伸等；
  - **Wikimedia Commons 真实 GIF**：Burpees.gif（CC BY-SA 4.0）等。
- 其余 1,199 个动作使用本项目原创的程序化简化示意动画（Canvas 绘制，CC BY 4.0）补位。
- 每个动作详情页显示：顶部“开源演示 · 许可”或“离线动画 · CC BY 4.0”徽标；演示素材作者、许可与素材来源页地址。完整清单见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 与 [assets/exercise_media/ATTRIBUTION.md](app/src/main/assets/exercise_media/ATTRIBUTION.md)。
- **未使用** Gym visual、exercisedb.dev、wger.de 等限制再分发的 GIF 资源；源数据集的媒体例外条款已遵守。
- 动画控件 `ExerciseAnimView` 同时支持“真实帧序列”（两帧线稿直接切换、3 帧以上 GIF 帧做交叉淡入淡出）和“原创示意动画”；只在动作详情可见且应用在前台时播放，离页暂停省电。

### 进步可视（v1.1 折线图）

- 大肌群分类：手臂（肱二头肌、肱三头肌、前臂）、肩颈（肩部、斜方肌）、胸部（胸肌）、背部（背阔肌、下背）、躯干（腹肌）、臀部（臀大肌）、腿部（股四头肌、腘绳肌、腓肠肌）。
- `ProgressCalculator.computeHistory()` 按训练日期回放全部组数，得到每个肌肉区域在每天结束时的三项累计水平（0–100，饱和函数 `100 × (1 - e^(-raw/1.3))`）。图表只显示最近 12 个有训练的日期；无记录时显示空状态。
- 大肌群折线：组内肌肉水平求平均（未训练肌肉按 0 计入），横轴日期、纵轴 0–100；三条线固定为蓝=耐力、黄=肌肉力、红=爆发力，并同时显示当前三项数值。
- 分肌肉卡片：同一肌肉的三条折线独立累计，显示“当前三项值”和近 7 天变化；至少 1 个数据点会显示圆点，2 个以上才会形成折线。
- 数据模型：耐力来自偏高次数/有氧/计时/持续收缩；肌肉力来自中等次数与负重/容量；爆发力来自低次数高负荷、爆发动作；握力器按 kg 力度折算。主区域权重 1.0，次要区域 0.45。
- 无数据不填充、不虚构折线；无手动滑块。

### 底部导航与页面状态

- 自绘 `SegmentedNavView` + `SwipePager`：点击标签、左右滑动页面、按住底部滑块拖动均跟手，松手平滑吸附并有轻触感。
- 四页常驻不销毁；动作筛选/搜索/滚动位置、上次动作、计时状态、进步页当前大肌群保持；应用冷启动默认饮食页（通知进入计时页除外）。
- 饮食页不在前台时释放相机，回页/恢复前台自动重新取景；识别/重算进行中不因切页中断。

### 间歇计时

- 大表盘即按钮；待机点一下开始；计时中再点立即归零；右上角 60/90/120/自定义；底部提示音/自动间歇开关。
- 前台服务 + `PARTIAL_WAKE_LOCK` + AlarmManager 精确闹钟 + 主线程定时器；`elapsedRealtime` 计时，锁屏/后台不中断。
- 结束：`VibrationAttributes.USAGE_ALARM` 震动（后台仍生效）+ 三声 `ToneGenerator`（可关）；通知切换到“休息结束”。
- 首次开始若为 Android 13+ 且未授权通知，会请求 `POST_NOTIFICATIONS`，允许或拒绝都照常开始。

## 验收记录

以下 v1.1.0 新功能均在 Android 15（API 35）x86_64 模拟器上实测；v1.0.0 已验证的相机/识别失败重试/删除撤销/跨日封存/历史/计时锁屏/导航手势等模块代码未改动并随新 APK 保留。

| 场景 | 结果 | 现象 |
| --- | --- | --- |
| 全新安装 v1.1.0 | 通过 | 只请求相机权限；允许后进入饮食页；动作库显示“共 1414 个动作”；首次打开含 1,414 条动作数据无崩溃。 |
| 正常识别 + 蛋白质/脂肪/碳水 | 通过 | mock 返回米饭+番茄炒蛋+清炒西兰花；今日 574 kcal；宏量营养行显示“蛋白 约 24g · 脂肪 约 25g · 碳水 约 63g · AI 粗略估算”；记录卡片同步显示宏量值。 |
| 模糊食物追问 | 通过 | mock 返回“鸡蛋 + 豆浆 + 包子/馒头”不确定场景：不自动入账；弹出“需要确认一下”，显示“图中的主食是包子还是馒头？”及候选“包子 / 馒头”，同时显示暂估 412 kcal、蛋白 21g、脂肪 15g、碳水 51g。 |
| 选择候选并 AI 重算 | 通过 | 点选“包子”后点“交给 AI 重新计算”：请求带原图、上一轮结果与澄清；最终入账“鸡蛋、豆浆、猪肉包子”408 kcal，蛋白 22g、脂肪 19g、碳水 40g；自动关闭弹层。 |
| 手动输入并 AI 重算 | 通过 | 在输入框输入“mantou”提交，AI 重算为“鸡蛋、豆浆、馒头”392 kcal，蛋白 20g、脂肪 10g、碳水 56g；今日累计 800 kcal，宏量合计蛋白 42g、脂肪 29g、碳水 96g。 |
| 关闭追问后保留照片 | 通过 | 关闭确认面板后取景左上角出现“待确认 · 照片已保留 · 点此继续”；点它可以重新识别并重新弹出确认面板。 |
| 编辑宏量营养 | 通过 | 编辑记录时显示蛋白质/脂肪/碳水三个输入框并预填原值；改蛋白质后保存，记录标记“已修改”。 |
| 握力器 kg 模式 | 通过 | 打开“握力器挤压”：只有“握力（kg 力度）”一个字段，默认 30，按钮为“保存这一组 · 30 kg 握力”；无次数/时长。保存后显示本次最大握力 30 kg、平均每组 30 kg、最佳单组 30 kg、历史最佳 30 kg；没有容量/次数。之后在 12/22 记录 45 kg 亦正常。 |
| 进步可视大肌群分类 | 通过 | 顶部为手臂/肩颈/胸部/背部/躯干/臀部/腿部 7 个横向滚动分类；切换胸部时空状态无折线；切回手臂显示 12/20、12/21、12/22 三个训练日的三线折线（当前 24/27/7），组内按平均值。 |
| 分肌肉折线 | 通过 | 肱三头肌显示 3 个日期三条折线（当前 32/43/5）及近 7 天变化；前臂显示 12/22 单日点与当前 39/39/16；肱二头肌无记录时显示空状态，不画线。 |
| 动作库扩充 | 通过 | 头部显示“共 1414 个动作”；部位筛选“胸”得到 157 个；列表按子肌群分组并分页（每页 60，底部“显示更多动作”）。 |
| 真实演示素材显示 | 通过 | 握力器挤压详情显示 CDC 手部握力演示图，“开源演示 · 公共领域”、CDC 署名与来源链接；哑铃卧推显示 Everkinetic 杠铃卧推线稿，标注“Everkinetic · CC BY-SA 3.0 · Wikimedia Commons”，两帧循环。 |
| 原功能回归 | 通过 | APK 构建成功、验签 v2+v3 通过；饮食页、动作记录、进步可视、底部导航在 v1.1.0 均正常打开；数据文件与旧版兼容（旧记录宏量默认 0）。 |

## 隐私与数据

- 饮食记录（含宏量）、动作记录、封存日、待重试照片路径、计时偏好、API 密钥仅保存在应用私有存储（`SharedPreferences` + `files/food_photos/`）；不登录、不上传云端、无广告/统计 SDK。
- `allowBackup="false"`；除相机与通知权限外，不请求定位、通讯录、存储、麦克风等权限。
- 仅在用户点击快门/确认重算时把压缩后的图片发送到设置中的 API 地址（默认 DeepSeek 官方 HTTPS 接口）。
- 动作演示素材与说明文字全部离线内置；只有用户在设置里点“测试连接”或进行识别时才联网。

## 工程结构

```
diet_train_star/
├─ dist/DietTrainStar-v1.1.0.apk       # 可直接安装的最终 APK（4.84 MB）
├─ README.md / THIRD_PARTY_NOTICES.md  # 功能说明与第三方许可
├─ .gitignore
├─ screenshots/                        # 最终版本截图
├─ app/src/main/
│  ├─ AndroidManifest.xml
│  ├─ assets/
│  │  ├─ exercise_extras.json          # 1,292 个扩充动作（约 0.84 MB）
│  │  ├─ exercise_media.json           # 215 个动作的演示素材映射与署名
│  │  └─ exercise_media/               # 138 套、363 帧离线 JPEG + ATTRIBUTION.md
│  ├─ res/
│  └─ java/com/diettrainstar/app/
│     ├─ App.java / MainActivity.java
│     ├─ data/   Models, Store, ExerciseCatalog（122 内置 + 资源载入）
│     ├─ ai/     DeepSeekClient（识别/追问重算/宏量折算）
│     ├─ camera/ CameraController
│     ├─ timer/  TimerService, TimerAlarmReceiver
│     ├─ ui/     FoodPage, FoodClarifySheet, FoodEditSheet, HistorySheet,
│     │          ExercisePage, ExerciseAnimView, ProgressPage, LineChartView,
│     │          TimerPage, SettingsSheet, SwipePager, SegmentedNavView, ...
│     └─ util/   Dates, FoodAdvisor, ProgressCalculator（含 History）, BitmapUtils
└─ tools/
   ├─ build.ps1                       # aapt2 + javac + d8 + jar(assets) + zipalign + apksigner
   ├─ build_exercise_extras.py        # 由 MIT 数据生成 exercise_extras.json / 索引
   ├─ build_exercise_media.py         # 下载许可清晰的公开素材并生成 JPEG 帧
   ├─ mock_deepseek.py                # 本地联调 mock（food/ambiguous/...）
   ├─ exercises_index.json
   ├─ wger/{cdc_files,lineart_matches}.json  # 素材构建用派生索引
   ├─ adb_tap.py / ui_dump.py
   └─ mock_mode.txt
```

> 说明：aapt2 在 Windows 上使用 `-A` 会把素材子目录写成带反斜杠的扁平 ZIP 条目，导致 `AssetManager.open` 找不到 `exercise_media/...`；`build.ps1` 因此用 `jar` 以标准 `assets/...` 正斜杠路径打入素材。此问题已在 v1.1.0 修复并实测。

## 重新构建

环境：JDK 17–21、Android SDK Platform 35、Build-Tools 35.0.0、Platform-Tools。脚本默认读取 `ANDROID_HOME` / `JAVA_HOME`。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\diet_train_star\tools\build.ps1
```

步骤：`aapt2 compile` → `aapt2 link`（生成 R.java 与资源基线 APK，**不含 -A**）→ `javac --release 11` → `d8 --release --min-api 26` → 复制 dex 与 assets（jar 标准路径）→ `zipalign -p 4` → `apksigner sign`（v2+v3，关闭 v4）→ 自动验签并输出到 `dist/DietTrainStar-v1.1.0.apk`。

- 本地签名密钥 `keystore.jks` 不纳入公开仓库；首次在克隆里构建且缺少该文件时，脚本会调用 JDK `keytool` 生成测试密钥（`alias=diettrain`，口令 `diettrain2026`），也可用 `-KeystorePath` 指定已有密钥。
- 素材重新生成（可选）：

```powershell
# 原始 MIT 数据（不入库；脚本默认在 tools/datasets/ 下读取）
# https://raw.githubusercontent.com/hasaneyldrm/exercises-dataset/main/data/exercises.json
# https://raw.githubusercontent.com/wangmuerxiao/exercises-dataset-zh/master/data/name_zh.json
python -X utf8 tools\build_exercise_extras.py --source-hasan tools\datasets\exercises.json --source-names tools\datasets\name_zh.json
python -u -X utf8 tools\build_exercise_media.py
```

`build_exercise_media.py` 会从 Wikimedia Commons 下载许可清晰的 Everkinetic 线稿、CDC GIF、Commons GIF，并缓存到 `tools/media_cache/`；下载有 429 退避与 `Retry-After` 处理。原始 17 MB 数据集、缓存与日志均被 `.gitignore` 忽略。

本地联调 mock：

```powershell
python tools\mock_deepseek.py
# 模拟器设置 → 高级选项 → API 地址改为 http://10.0.2.2:8765/chat/completions
# tools/mock_mode.txt: food（默认）/ ambiguous / ambiguous_baozi / slow / notfood / error401 / error500 / badjson / timeout
```

`network_security_config.xml` 仅允许 `10.0.2.2`、`127.0.0.1`、`localhost` 明文 HTTP；正式使用默认 DeepSeek 官方 HTTPS 地址。

## 已知说明与限制

- 拍照识别与追问重算需要用户自己的 DeepSeek 密钥和网络；未配置时取景、历史、动作库、计时、进步可视全部离线可用。
- 真实 DeepSeek 官方接口按当前文档实现；本机没有真实密钥，识别 / 追问重算 / 失败路径均用本地 OpenAI/DeepSeek 兼容 mock 验证。官方如调整模型名或字段，可在“设置 → 高级选项”修改地址/模型。
- 宏量营养、热量与肌肉能力值都是简化估算，用于个人记录与趋势观察，不构成医疗、营养诊断或运动处方建议。
- 1,414 个动作中 215 个使用真实公开演示素材，其余使用统一原创示意动画；中文扩充动作名称来自 MIT 数据集的社区翻译，个别长名称措辞可能不够精炼，但分类、肌群、器械、说明和字段模式均已整理。
- 动作演示素材为离线 JPEG 帧动画（非在线视频流），需要联网视频的动作播放和社交/商城/课程功能不在本应用范围内。
- 部分厂商 ROM 的省电策略可能清理后台服务；本应用使用前台服务 + wake lock + 精确闹钟三重保障，如遇个别机型后台被清，可在系统设置允许后台运行/自启动。
- 发布 APK 使用本地测试密钥；如需上架应用商店，请使用正式发布密钥重新签名。
- 第三方数据与素材许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。本应用未使用任何 Gym visual / exercisedb.dev 的受限媒体。
