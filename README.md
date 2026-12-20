# 育成助手 · Android

繁中服赛马娘的安卓离线识别与排程原型。目标是在手机、平板或模拟器上配置日常和练马，由设备本地完成画面判断。

**[先读开发需求与验收标准](docs/ANDROID.md)**　·　[调研笔记](docs/research/自动养马与赛事竞猜调研.md)　·　[合成用例](docs/research/contract_cases.json)　·　[OCR 构建说明](android/OCR.md)

[V0.1 至 V1.0 版本表](docs/ROADMAP.md) · [V0.2 操作说明和测试报告](docs/V0.2.md)

当前为 **[0.6.0-dev 开发版](docs/V0.6.md)**。可按距离和跑法保存种马筛选条件，手填结算结果后查看收藏图标与 TP 重抽建议。重抽建议默认关闭。助手不会自动标记、重抽或启动下一局。

底部固定「日常」「培育」「种马」「工具」四页。「培育」默认列出所有本机图鉴版本，确认持有后可选进计划，须先准备[个人离线名单](docs/V0.6.md#头像选马)。在「培育计划」试排[剧本、赛程、双亲与支援卡](docs/SCENARIOS.md)。在「种马」整理手填马库、查看标记建议和筛选模板，在「工具」测速、查资料和看日志。

**巅峰杯单场快进尚不可依赖。** [V0.5 的游戏前台测试](docs/V0.5.md)停在首次点按前。V0.6 的日常任务、活动翻页、只读检查和名单扫描已支持系统共享。MuMu 实测通过的是队伍竞技场的缩短版快进。「工具 → 本机运行检查」会在本地用示例图检查识别和拦截，过程不访问游戏。巅峰杯比赛请手动完成。

首页「启动日常」按八个开关检查任务，缺选项时先补选。点「怎么运行」可查看哪些步骤需要自己操作。先让繁中服停在 720 × 1280 全屏主页，点「只识别」可验证取图。点「启动日常」后按系统提示共享屏幕。助手连续核对两帧，能从主页进入队伍竞技场。其他项目可能需打开对应页面。特卖可按需勾选、手动结账。单独启用全部购买会自动兑换整店，可能耗尽普通金币。活动支持模板、单页读取和限次翻页。每日传奇显示所选头像。全国巡演三组不能共用同一地点。详见[每日安排和运行限制](docs/V0.6.md#每日安排)。

「培育」可先启动日常，返回助手后再继续已开局培育。本局跑法与传给后代的技能分开选，支持跨跑法模板、剧本技能与固有继承目标。双亲和六槽支援卡可用本地候选试配。高级设置含两套预设。离线攻略、个人补充、自动执行规则分别保存。

种马页「图标代表什么」说明 15 种图标和无设定。种马按目标技能、同属性蓝星和本体蓝星排序，显示逐项分数和图标建议。大赛主力及替补单独保护。成品马库、双亲与支援卡依赖手工录入，不会自动打标或清理。

普通单局继续由玩家操作并逐步核对，因子和保存分别确认。见 [V0.4 使用和验证](docs/V0.4.md)、[按目标挑选剧本](docs/SCENARIOS.md)、[巅峰杯回合与技能策略](docs/STRATEGY.md)。[V0.3 离线库](docs/V0.3.md)默认空库，仓库未附实机截图或个人资料包。

## 当前进度

| 模块 | 已有实现 | 尚待确认 |
| --- | --- | --- |
| [排程](android/src/io/github/umafarm/local/TaskPlan.java) | 日常一次、练马 N 局、组合顺序、暂停恢复、结算回执去重 | 界面接入、真实日常完成信号与稳定的结算编号 |
| [种马筛选](android/src/io/github/umafarm/local/BreedingPolicy.java) | 16 组用途独立保存，区分本体和家族蓝星，核对本体红因子及目标白因子，按预算提示是否考虑重抽 | 手动输入结算结果，未自动读因子、收藏或选择亲本 |
| [连续识别测速](android/src/io/github/umafarm/local/FrameProbe.java) | 可分别测试无障碍截图和系统屏幕共享，每次最多 8 帧，只读 | 日常已在一台 MuMu 验证，其他设备和训练页面待验 |
| [事件判断](android/src/io/github/umafarm/local/EventPolicy.java) | 双帧核对标题、完整选项、位置和上下文。唯一规则给建议，未匹配时可显示同名离线攻略，冲突暂停 | 尚未将查表文字自动转换为收益或点按 |
| [历战复盘](android/src/io/github/umafarm/local/CareerReviewDialog.java) | 自填当前五维、目标、剩余回合和体力。三个加权示例，另有四个原皮小栗帽事件按属性缺口比较 | 只读复盘，未保存为计划或接入整局执行 |
| [巅峰杯快进](android/src/io/github/umafarm/local/RaceFlow.java) | 设计范围为 720 × 1280 全屏、已手动报名的单场比赛，最多点按 6 次 | 前台运行未通过，需排查首次取帧与页面核对 |
| [事件读图](android/src/io/github/umafarm/local/EventReader.java) | 留空尝试繁中双选，支持本地样本和未核实笔记。浅底区域可手动标注 | 需继续验证繁中字典缺字、不同衣装、三选和遮挡 |
| [日常](android/src/io/github/umafarm/local/DailyRoutine.java) | 现有队伍、自然 RP、默认缩短版、可选比赛道具、限定任务翻页。支持按页核对社团、竞赛、传奇、特卖、领奖 | 竞技场和限定列表已做前台测试。补 RP、实际用道具、传奇参赛、特卖交易和其他日常的连续执行仍待验 |
| [画幅](android/src/io/github/umafarm/local/GameViewport.java)与[连续采样](android/src/io/github/umafarm/local/EventSequence.java) | 核对居中游戏区、会话、时效、序号和尺寸 | 真实设备黑边、分辨率和响应时间待验证 |
| [页面分类](android/src/io/github/umafarm/local/ScreenClassifier.java)与[核对](android/src/io/github/umafarm/local/ScreenReview.java) | 只读模式接入无障碍截图，冲突或缺项时停止 | 部分区域来自合成布局估计，待用繁中实机图校准 |
| [现有安卓端](android/src/io/github/umafarm/local/MainActivity.java) | 普通单局只读核对、有限的回合操作、独立的游戏自主培育入口 | 日常与普通单局实测待完成，不支持无人值守连跑 |

页面核对完成即停止，结果不会触发点按。现有执行模式会改变游戏进度。阅读需求和离线测试无需安装游戏、开启无障碍、登录账号或使用真实资源。

## 离线验证记录

本版通过 29 条 Python 合成样例和 51 套 JVM 测试。见 [V0.6 筛选示例与取帧对照](docs/V0.6.md)及 [V0.5 目标复盘与单场快进](docs/V0.5.md)。下表保留此前版本的记录。

| 复验项 | 结果 | 适用范围 |
| --- | --- | --- |
| Python 需求样例 | 29/29 通过 | 排程 13 条、事件 16 条，使用合成输入 |
| EventPolicyTest | 16 条对应样例与 24 条补充用例通过 | 唯一匹配、选项换序、裁剪变化、上下文、缺项、拒绝重复使用同一观测对象 |
| TaskPlanTest | 通过 | 组合顺序、暂停恢复、同一计划内按稳定回执编号去重、损坏快照拒绝恢复 |
| EventLinesTest | 9/9 通过 | 合成像素行，含深色选项、裁切和多余选项。未检验文字模型准确率 |
| EventSequenceTest | 80 项断言通过 | 检查时间、帧序、会话和中断恢复，输入为合成观测 |
| GameViewportTest | 31 个样例通过 | 等比及居中纯黑边、偏移、图标干扰、横屏和异常尺寸，使用合成像素 |
| EventRuleTest | 10 项通过 | 自选目标、换行、缺项和重复选项 |
| ScreenClassifierTest | 221 项断言通过 | 字段丢失、错位、冲突、结束确认和繁简字形 |
| ScreenReviewTest | 35 项断言通过 | 只读结果、过期、变动、重复帧和无选项规则 |
| LibraryTest | 合成测试通过 | 四类资料、重名、字段校验、双帧冲突、升级和损坏回退 |
| V0.4 单局 | 122 项合成检查 | 模拟回执，完整单局尚待验收 |
| V0.3 安卓构建 | 16 个 Java 文件、APK 签名及对齐检查通过 | 包含离线 OCR，未安装到设备 |
| V0.3 合成图回放 | 30 组回归和 22 组留出样例均通过 | 在桌面运行本地 OCR，两组合计 16 个应建议样例，未误推 |

不同测试之间存在相同输入，结果不累加。合成图回放结果、已知限制与实机检查顺序见 [V0.2 历史报告](docs/V0.2.md)。

## 先验证规则

在仓库根目录使用 Python 3 和 JDK 17。设置 JAVA_HOME 或将 java 和 javac 加入 PATH。脚本只使用标准库与合成数据，使用临时目录编译并依次运行所有 JVM 测试。

```sh
python3 tools/check_android.py
```

Python 校验需求样例。Java 测试直接调用安卓端的规则类，包含反例和进度恢复。二者均不依赖安卓 SDK，不会启动游戏。执行这条命令不会自动创建云端任务。

## 构建安卓原型

目标设备为 Android 11 及以上，支持 arm64-v8a 和 x86_64。当前打包脚本在 Windows x64 上运行。首次准备工具和依赖需要网络，助手本身不申请联网权限。请先阅读 [Android SDK 条款](https://developer.android.com/studio/terms)。

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe build_android.py --setup
.\.venv\Scripts\python.exe android\prepare_ocr.py
.\.venv\Scripts\python.exe build_android.py
```

产物在 `dist/UmaFarm-android.apk`。新机器首次打包会生成本地测试签名。保留原签名才能覆盖更新同一安装。不要提交签名、设备文件或真实游戏画面。依赖来源和随包声明见 [OCR 说明](android/OCR.md)。
