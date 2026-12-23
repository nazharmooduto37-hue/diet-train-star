# 饮食训练星 · Android 应用

> 打开就拍、拍完就记；一组一计时，练完看见进步。

**v1.2.0**：动作库清理为**纯专业动作库**——删除全部应用自编的 122 个动作，只保留来自公开专业动作数据集的 **1,314 个动作**（含中文名称、肌群、器械与专业动作说明）。上一版的模糊食物追问、蛋白质/脂肪/碳水、握力器 kg 力度、大肌群折线进步可视全部保留。

## 交付物

| 项目 | 内容 |
| --- | --- |
| 可安装 APK | [dist/DietTrainStar-v1.2.0.apk](dist/DietTrainStar-v1.2.0.apk) |
| 应用名称 | 饮食训练星 |
| 包名 / 版本 | `com.diettrainstar.app` / `1.2.0`（versionCode 3） |
| 体积 | 4,586,816 字节（约 4.37 MB，含 1,314 条动作数据与离线演示素材；无第三方 SDK） |
| 支持系统 | Android 8.0+（minSdk 26），targetSdk / compileSdk 35（Android 15） |
| 签名 | APK Signature Scheme v2 + v3；本地测试密钥签名（密钥不公开） |
| SHA-256 | `B8F7CBC969ED1C61A12BB266D8E658CD0D7734FE71EB35B6FD3671C6C5430919` |
| 证书 SHA-256 | `0c174f80e2c27cdc2bbaef25b4a601eb4df77d9fda2e27f5e27d2aa9e23ed9d5` |
| GitHub | https://github.com/nazharmooduto37-hue/diet-train-star |

安装：

```powershell
adb install -r diet_train_star\dist\DietTrainStar-v1.2.0.apk
```

也可把 APK 发到手机，在“允许安装未知来源应用”后直接点开安装。无需登录、无广告、无社交、无商城。

> APK 内不包含任何 DeepSeek 密钥。首次拍照识别前，在右上角“设置”填写自己的 DeepSeek 密钥（默认 `https://api.deepseek.com/chat/completions`，模型 `deepseek-flash`，支持图像输入）。密钥只保存在本机。

## 本次改动（v1.2.0）

- **删除全部 122 个应用自编动作**及对应的内置动作定义；动作库代码中不再有任何手写动作条目。
- 重新从公开专业数据集生成完整动作库：**1,314 个动作**（去重后），每条都保留专业来源的英文名称、中文名称、身体部位、目标/协同肌群、器械、中文动作说明。
- 动作库数量分布：手臂 323、腿部 228、背 188、核心 165、胸 152、肩 130、拉伸 60、爆发力 45、有氧 19、全身 4。
- 详情页新增“动作数据”来源行，明确标注 `hasaneyldrm/exercises-dataset（MIT）` 与中文名来源 `wangmuerxiao/exercises-dataset-zh（MIT 数据）`。
- 演示素材同步迁移：**197 个专业动作**保留许可清晰的真实演示素材，共 **129 套、319 帧 JPEG**（约 4.3 MB，全部离线）。删除仅属于旧自编动作的 9 套素材；旧动作的素材迁移到对应专业动作（例如 杠铃卧推/深蹲/硬拉/划船、高位下拉、俯卧撑、引体向上、握力器动作等）。
- 握力动作现在由专业库条目承担：`杠杆机握力器手`（hz_2288）与 `负重站姿手挤压`（hz_0854）均使用 `FORCE_KG`（kg 力度）模式；CDC 握力演示素材已迁移到这两个动作。
- 其余 1,117 个动作没有公开演示素材，继续使用项目原创的程序化示意动画（CC BY 4.0）补位；这不属于动作条目本身。
- 已清空旧自编动作的媒体清单，未引用的素材目录从 APK 中移除。

## 快速使用

1. **饮食（默认首页）**：首次打开只请求相机权限；允许后直接实时取景，卡片上只有一个大快门。未配置密钥时点快门弹出“先配置 DeepSeek 密钥”的底部提示，可直接进入设置。
2. **拍照识别**：点快门后分析期间快门禁用，不会重复入账；成功后自动计入今日并生成记录。
3. **模糊食物确认**：当 AI 发现仅凭照片无法可靠判断关键食物时（例如“鸡蛋 + 豆浆 + 包子还是馒头？”），不会直接入账，而是弹出“需要确认一下”：
   - 显示问题、候选选项（如“包子 / 馒头”）和当前暂估热量/蛋白质/脂肪/碳水；
   - 可点选候选，也可直接输入实际情况（如“猪肉包子、豆浆无糖”）；
   - 点“交给 AI 重新计算”，应用将原图 + 上一轮结果 + 用户澄清发回 DeepSeek 重新识别；
   - 仍有其他关键歧义会继续追问；确认完成后自动入账；
   - 关闭面板时保留照片，取景左上角显示“待确认 · 照片已保留 · 点此继续”。
4. **蛋白质 / 脂肪 / 碳水**：每项食物和每条记录都给出粗略克数；今日累计、历史详情同步显示。AI 缺失时按热量做中性比例兜底；编辑/补充食物可手动修改克数。
5. **动作记录**：底部切到“动作记录”。共 **1,314 个专业动作**；搜索、部位与器械筛选；点任一动作进入“动画 + 详情 + 记录区 + 本次汇总 + 最近记录”同页。每次渲染 60 个动作，底部“显示更多动作”，避免一次创建上千行造成卡顿。
6. **握力器**：握力相关专业动作只显示“握力（kg 力度）”字段，不显示次数/时长；汇总为本次最大握力 / 平均每组 / 最佳单组 / 历史最佳最大握力。
7. **间歇计时**：点大表盘/大按钮开始；计时中再点一下立即归零；右上角改 60/90/120 或自定义 5–3600 秒；底部提示音（默认开）与记录后自动间歇（默认关）；锁屏/后台继续计时，结束震动 + 三声可关闭提示音。
8. **进步可视**：按 **手臂 / 肩颈 / 胸部 / 背部 / 躯干 / 臀部 / 腿部** 七大肌群分类的三线折线图；下方“分肌肉趋势”为每块具体肌肉显示当前数值、近 7 天变化与独立折线。无数据时仅显示空状态，不绘制虚构折线。

## 功能实现细节

### 饮食与 DeepSeek 识别

- Camera2 实时取景 + `ImageReader` 拍摄 JPEG；显式应用 EXIF Orientation，缩略图与模型输入方向一致。
- DeepSeek 官方 Chat Completions（OpenAI 兼容）+ `deepseek-flash` + base64 图像输入 + JSON 输出 + `thinking: disabled`。
- 系统提示要求逐项输出 `name / portion / kcal_low / kcal_high / kcal_conservative / protein_g / fat_g / carbs_g / needs_clarification / clarify_question / clarify_options / confidence / note`。
- **折中保守**客户端二次校验：每项 `low ≤ high`；保守值上限 `low + 40% × (high-low)`；总热量由客户端逐项求和。
- **追问协议**：`needs_clarification=true` 时不写记录、保留照片并弹出 `FoodClarifySheet`；用户回答后调用 `DeepSeekClient.recalculate`，消息顺序为 system → 首轮原图/文本 → assistant（上一轮原始 JSON）→ user（用户澄清 + 重新估算指令）。
- **宏量营养**：`protein_g / fat_g / carbs_g` 解析为整数克；模型漏填时按“蛋白 18% 热量 / 脂肪 28% / 碳水 54%”兜底；记录、今日累计、历史均可显示；编辑/补充食物可直接改克数。
- 识别失败、非食物、401/402/429/5xx/超时等不写入记录；照片保留，界面显示重试；配置类错误带“去配置”。
- 自然日按本地 00:00 划分；前台 0 点定时器 + 15 秒轮询 + 启动/恢复补封存；历史按日期查看。
- 今日建议由 `FoodAdvisor` 生成 1–3 条中性建议；少于 3 条先说明信息不足。

### 专业动作库与记录

- **全部动作来自公开专业数据集，不含应用自编动作**：
  - `hasaneyldrm/exercises-dataset`（MIT）：动作名称、分类、部位、目标/协同肌群、器械、中文动作说明；
  - `wangmuerxiao/exercises-dataset-zh`（MIT 数据）：中文动作名称映射 `name_zh.json`；
  - 源数据集的媒体（© Gym visual）不在 MIT 覆盖范围，已全部排除，未包含在 APK 与仓库中。
- 1,314 条动作按部位 / 子肌群分类，保留 10 个大类与器械筛选（全部器械 / 自重 / 哑铃 / 杠铃 / 壶铃 / 器械 / 绳索 / 弹力带 / 其他）。
- 字段模式自动判断：`WEIGHT_REPS`（重量+次数）、`REPS`（次数）、`DURATION`（时长，分钟或秒）、`WEIGHT_DURATION`（重量+时长）、`FORCE_KG`（握力 kg）。
- 同动作间隔 ≤2 小时视为同一场训练；保存一组后自动汇总本次容量、组数、总次数、最佳组、最大重量、历史最佳、近 8 场趋势柱状图；单组可删除并 4.5 秒撤销。
- 自动预填上次的重量/次数/时长；连续保存多组；异步加载 872 KB 的 `exercise_catalog.json`，避免静态初始化方法过大。

### 演示素材与来源

- 197 个专业动作使用真实素材（129 套、319 帧，480×360 JPEG，约 4.3 MB）：
  - **Everkinetic 线稿动作**（Wikimedia Commons，CC BY-SA 3.0）：起始/峰值成对图，两帧按起/止姿态直接切换（不做半透明叠加，避免鬼影）；覆盖卧推、弯举、划船、下拉、腿伸展、提踵、侧平举、俯卧撑、引体向上等；
  - **CDC “Strength Training for Older Adults”**（Public Domain）：动作 GIF 逐帧提取（最多 8 帧）；含握力、深蹲、弓步、推胸、腿上举、提踵、上背拉伸等；
  - **Wikimedia Commons 真实 GIF**：`Burpees.gif`（CC BY-SA 4.0）等。
- 其余 1,117 个动作使用原创程序化示意动画（Canvas，CC BY 4.0）补位。
- 每个动作详情页显示“开源演示 · 许可”或“离线动画 · CC BY 4.0”徽标、演示素材署名/许可/来源页、动作数据来源行。
- 动画控件 `ExerciseAnimView` 同时支持真实帧序列（2 帧直接切换；≥3 帧交叉淡入淡出）与原创示意动画；只在详情可见且应用前台时播放。
- **未使用** Gym visual / exercisedb.dev / wger.de 等限制再分发媒体。素材许可与逐项来源见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 与 [assets/exercise_media/ATTRIBUTION.md](app/src/main/assets/exercise_media/ATTRIBUTION.md)。

### 进步可视（折线图）

- 大肌群：手臂（肱二头肌、肱三头肌、前臂）、肩颈（肩部、斜方肌）、胸部（胸肌）、背部（背阔肌、下背）、躯干（腹肌）、臀部（臀大肌）、腿部（股四头肌、腘绳肌、腓肠肌）。
- `ProgressCalculator.computeHistory()` 按训练日期回放全部组数，得到每个肌肉区域每天结束时的三项累计水平（0–100，`100 × (1 - e^(-raw/1.3))`）；只显示最近 12 个有训练的日期；无数据为空状态。
- 大肌群折线为组内肌肉的平均（未训练肌肉按 0 计）；分肌肉卡片为每块肌肉独立折线；蓝=耐力、黄=肌肉力、红=爆发力，同时显示文字和数值。
- 数据模型：耐力来自偏高次数/有氧/计时；肌肉力来自中等次数与负重/容量；爆发力来自低次数高负荷、爆发动作；握力器按 kg 力度折算。主区域权重 1.0，次要区域 0.45。无手动滑块。

### 底部导航与页面状态

- 自绘 `SegmentedNavView` + `SwipePager`：点击标签、左右滑动页面、按住滑块拖动均跟手，松手平滑吸附并有轻触感。
- 四页常驻不销毁；动作筛选/搜索/滚动位置、上次动作、计时状态、进步页当前大肌群保持；冷启动默认饮食页（通知进入计时页除外）。
- 饮食页不在前台时释放相机，回页/恢复前台自动重新取景；识别/重算进行中不因切页中断。

### 间歇计时

- 大表盘即按钮；待机点一下开始；计时中再点立即归零；右上角 60/90/120/自定义；底部提示音/自动间歇开关。
- 前台服务 + `PARTIAL_WAKE_LOCK` + AlarmManager 精确闹钟 + 主线程定时器；`elapsedRealtime` 计时，锁屏/后台不中断。
- 结束使用 `VibrationAttributes.USAGE_ALARM` 震动 + 三声 `ToneGenerator`（可关）；通知切换为“休息结束”。
- 首次开始若为 Android 13+ 且未授权通知，会请求 `POST_NOTIFICATIONS`，允许或拒绝都照常开始。

## 验收记录

以下为本版本实测（Android 15 / API 35 x86_64 模拟器，v1.2.0 APK 覆盖安装）：

| 场景 | 结果 | 现象 |
| --- | --- | --- |
| 纯专业动作库 | 通过 | 动作库头部显示“共 1314 个动作”；全量 JSON 仅来自 MIT 专业数据集，`selfAuthoredActions: 0`；源码 `ExerciseCatalog` 中无任何手写动作条目。 |
| 专业动作详情 | 通过 | 打开“俯卧撑”：显示专业动作说明、动作数据来源（hasaneyldrm / wangmuerxiao MIT）、Everkinetic 线稿演示素材（CC BY-SA 3.0）与来源页；动作分类/肌群/器械/字段正常。 |
| 展示素材迁移 | 通过 | 原属于旧自编动作的素材迁移到对应专业动作（如 握力器 → hz_2288 杠杆机握力器手 / hz_0854 负重站姿手挤压；杠铃卧推 → hz_0025；深蹲 → hz_0043；硬拉 → hz_0032）；共 197 个动作带真实素材，129 套、319 帧。 |
| 握力 kg 模式（专业库） | 通过 | `杠杆机握力器手`（hz_2288）与 `负重站姿手挤压`（hz_0854）的 `fieldMode` 均为 `FORCE_KG`；详情沿用 v1.1 已实测的 kg 力度字段与汇总逻辑（只有握力 kg，无次数/时长）。 |
| v1.1 功能保留 | 通过 | 模糊食物确认弹层、候选选择/手动输入 + AI 重算、蛋白质/脂肪/碳水显示与编辑、大肌群折线图与分肌肉折线，代码与资源随 v1.2.0 保留；构建与安装正常。 |
| 构建与资源路径 | 通过 | 新 APK 4,586,816 字节；`assets/exercise_catalog.json` 872,973 字节；`assets/exercise_media.json` 197 个条目；APK 内无旧 `exercise_extras.json`，无未引用素材。 |
| 旧数据兼容 | 说明 | 旧版本中记录的自编动作 ID（如 `dumbbell_bench_press`）在新库中不存在，相关孤立记录不会在动作详情/进度中显示；新记录全部对应专业动作。 |

> 说明：v1.1.0 已实测的模糊食物追问、宏量营养编辑、握力统计、折线图切换与分肌肉显示等功能在 v1.2.0 中未改动逻辑；本次重点验证了动作库来源清理、数量、素材迁移与 apk 构建。

## 隐私与数据

- 饮食记录（含宏量）、动作记录、封存日、待重试照片路径、计时偏好、API 密钥仅保存在应用私有存储（`SharedPreferences` + `files/food_photos/`）；不登录、不上传云端、无广告/统计 SDK。
- `allowBackup="false"`；除相机与通知权限外，不请求定位、通讯录、存储、麦克风等权限。
- 仅在用户点击快门/确认重算时把压缩后的图片发送到设置中的 API 地址（默认 DeepSeek 官方 HTTPS 接口）。
- 动作数据、演示素材全部离线内置；只有用户主动测试连接或识别时才联网。

## 工程结构

```
diet_train_star/
├─ dist/DietTrainStar-v1.2.0.apk       # 可直接安装的最终 APK（4.37 MB）
├─ README.md / THIRD_PARTY_NOTICES.md
├─ .gitignore
├─ screenshots/                        # 最终版本截图
├─ app/src/main/
│  ├─ AndroidManifest.xml
│  ├─ assets/
│  │  ├─ exercise_catalog.json         # 1,314 个专业动作（约 0.87 MB，无自编动作）
│  │  ├─ exercise_media.json           # 197 个动作 / 129 套素材的署名与来源
│  │  └─ exercise_media/               # 319 帧离线 JPEG + ATTRIBUTION.md
│  ├─ res/
│  └─ java/com/diettrainstar/app/
│     ├─ App.java / MainActivity.java
│     ├─ data/   Models, Store, ExerciseCatalog（纯资源载入，无手写动作）
│     ├─ ai/     DeepSeekClient（识别/追问重算/宏量折算）
│     ├─ camera/ CameraController
│     ├─ timer/  TimerService, TimerAlarmReceiver
│     ├─ ui/     FoodPage, FoodClarifySheet, FoodEditSheet, HistorySheet,
│     │          ExercisePage, ExerciseAnimView, ProgressPage, LineChartView,
│     │          TimerPage, SettingsSheet, SwipePager, SegmentedNavView, ...
│     └─ util/   Dates, FoodAdvisor, ProgressCalculator（含 History）, BitmapUtils
└─ tools/
   ├─ build.ps1                       # aapt2 + javac + d8 + jar(assets) + zipalign + apksigner
   ├─ build_exercise_catalog.py       # 由 MIT 专业数据集生成 exercise_catalog.json
   ├─ build_exercise_media.py         # 下载许可清晰的公开素材并生成 JPEG 帧
   ├─ mock_deepseek.py                # 本地联调 mock（food/ambiguous/...）
   ├─ exercises_index.json            # 1,314 个动作索引（builtins 为空）
   ├─ wger/{cdc_files,lineart_matches}.json
   ├─ adb_tap.py / ui_dump.py
   └─ mock_mode.txt
```

## 重新构建

环境：JDK 17–21、Android SDK Platform 35、Build-Tools 35.0.0、Platform-Tools。脚本默认读取 `ANDROID_HOME` / `JAVA_HOME`。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\diet_train_star\tools\build.ps1
```

步骤：`aapt2 compile` → `aapt2 link`（生成 R.java 与资源基线 APK，**不含 -A**）→ `javac --release 11` → `d8 --release --min-api 26` → 复制 dex，并用 jar 以标准 `assets/...` 路径打入全部离线资源 → `zipalign -p 4` → `apksigner sign`（v2+v3，关闭 v4）→ 自动验签，输出 `dist/DietTrainStar-v1.2.0.apk`。

- `aapt2 -A` 在 Windows 上会把素材子目录写成带反斜杠的扁平 ZIP 条目，导致 `AssetManager` 打不开 `exercise_media/...`；脚本因此用 `jar uf` 以正斜杠路径打包 assets。
- 本地签名密钥 `keystore.jks` 不纳入公开仓库；克隆后首次构建若缺少该文件，脚本会调用 JDK `keytool` 生成测试密钥（`alias=diettrain`，口令 `diettrain2026`），也可用 `-KeystorePath` 指定已有密钥。
- 重新生成动作数据（可选）：

```powershell
# 原始 MIT 数据（不入库；脚本从 tools/datasets/ 读取）
# https://raw.githubusercontent.com/hasaneyldrm/exercises-dataset/main/data/exercises.json
# https://raw.githubusercontent.com/wangmuerxiao/exercises-dataset-zh/master/data/name_zh.json
python -X utf8 tools\build_exercise_catalog.py --source-hasan tools\datasets\exercises.json --source-names tools\datasets\name_zh.json
python -u -X utf8 tools\build_exercise_media.py
```

`build_exercise_catalog.py` 不再保留内置动作，生成结果全部来自专业数据集。`build_exercise_media.py` 从 Wikimedia Commons 下载许可清晰的 Everkinetic 线稿、CDC GIF、Commons GIF；下载有 429 退避与 `Retry-After` 处理，缓存到 `tools/media_cache/`。原始 17 MB 数据集、缓存和日志均被 `.gitignore` 忽略。

本地联调 mock：

```powershell
python tools\mock_deepseek.py
# 模拟器设置 → 高级选项 → API 地址改为 http://10.0.2.2:8765/chat/completions
# tools/mock_mode.txt: food（默认）/ ambiguous / ambiguous_baozi / slow / notfood / error401 / error500 / badjson / timeout
```

`network_security_config.xml` 仅允许 `10.0.2.2`、`127.0.0.1`、`localhost` 明文 HTTP；正式使用默认 DeepSeek 官方 HTTPS 地址。

## 已知说明与限制

- 拍照识别与追问重算需要用户自己的 DeepSeek 密钥和网络；未配置时取景、历史、动作库、计时、进步可视全部离线可用。
- 真实 DeepSeek 官方接口按当前文档实现；本机没有真实密钥，识别 / 追问重算 / 失败路径用本地 OpenAI/DeepSeek 兼容 mock 验证。官方如调整模型名或字段，可在“设置 → 高级选项”修改地址/模型。
- 动作库数据来自社区维护的专业公开数据集；中文名称为社区翻译，个别长名称措辞可能不够精炼；动作数据本身不含应用自编条目。
- 1,314 个专业动作中 197 个使用真实公开演示素材，其余使用统一原创示意动画；演示素材为离线 JPEG 帧动画（非在线视频流）。
- 旧版本记录的自编动作数据在新版本中没有对应动作条目，孤立记录不会显示，也不参与进度计算；如需从干净状态开始，可卸载重装（会清除本地数据）。
- 宏量营养、热量与肌肉能力值都是简化估算，用于个人记录与趋势观察，不构成医疗、营养诊断或运动处方建议。
- 部分厂商 ROM 的省电策略可能清理后台服务；本应用使用前台服务 + wake lock + 精确闹钟三重保障，如遇个别机型后台被清，可在系统设置允许后台运行/自启动。
- 发布 APK 使用本地测试密钥；如需上架应用商店，请使用正式发布密钥重新签名。
- 第三方数据与素材许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
