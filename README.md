![育成助手 UmaFarm · 戴着金色菱形额饰的小栗帽在草地赛场冲刺](docs/images/umafarm-key-visual.png)

<p align="center">
  <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#每日安排"><img width="23%" alt="日常指南" src="docs/images/daily.svg"></a> <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#计划双亲和支援卡"><img width="23%" alt="培育指南" src="docs/images/training.svg"></a> <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#试用种马筛选"><img width="23%" alt="种马指南" src="docs/images/breeding.svg"></a> <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#对比两种取帧方式"><img width="23%" alt="工具指南" src="docs/images/tools.svg"></a>
</p>

<p align="center">
  <strong><a href="#构建与验证">构建 APK</a></strong> · <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#页面概览">使用指南</a> · <a href="https://github.com/hanchanqaq-source/umamusume-android/issues/new?template=feedback.yml">反馈问题</a> · <a href="https://github.com/hanchanqaq-source/umamusume-android/issues/new?template=suggestion.yml">提建议</a>
</p>

**育成助手 UmaFarm** 是我为《赛马娘》繁中服开发的非官方 Android 工具。可以安排日常、试配双亲和支援卡、复盘单局培育。画面在本机识别，游戏仍需联网。

**从 [`codex/v0.6`](https://github.com/hanchanqaq-source/umamusume-android/tree/codex/v0.6) 开始。** 这里提供开发版源码，APK 需自行构建。默认分支 `main` 保留早期原型。

> [!WARNING]
> **个人开发，仅供个人使用，风险自负。** 请遵守游戏和平台规则。即使免 Root，也可能因使用第三方工具被限制账号或封号。执行前请核对消耗，全程看护。

## 第一次用，先试「只识别」

1. **不进游戏也能自测。** 在 Android 11 或更高版本上打开「工具 → 本机运行检查 → 检查日常识别」，先看示例图的结果。实测环境为 MuMu Android 12，竖屏 720 × 1280。
2. **核对真实画面。** 开启助手的无障碍服务，让游戏停在主页。回到「日常」点「只识别」，按系统提示授权本次读屏。若系统支持，选择仅共享游戏。这一步不会点按游戏。
3. **决定是否执行。** 先看「运行说明」。**「只做一项」会实际操作游戏**，其余勾选会保留。确认整份安排后再点「启动日常」。运行时点悬浮条可停止。

每日传奇首次参赛需本人核对角色版本。特卖按需选购要手动结账，开启「全部购买」可能耗尽普通金币。**提交后没看到结果，先回游戏核对，别重复提交。** [查看中断后的处理方式](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#上一项已提交时如何接续)

## 实测进度

| 场景 | 实际进度 |
| --- | --- |
| [日常](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#此前的实测) | 竞技场、社团和每日竞赛有接续记录。[特卖](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#活动期间的赛道特卖与分批领取)和传奇选马有人工接手，后续项目单独启动过。**一次启动跑完全部勾选项仍待验证。** |
| [培育](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#单局培育实测) | 特别周机械剧本有一局从主页启动，授权读屏后全程无人接手，结算后回到主页。小栗帽自动选亲在开局前暂停两次，修复后接续。 |
| [配队](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#一键配队的离线模拟) | 竞技场配队只给建议，换人仍需自己操作。 |
| [种马](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#试用种马筛选) | 可按因子筛选。收藏和 TP 重抽由你决定，不会自动连养。 |

[准备个人名单](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#头像选马) · [双亲与支援卡](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#计划双亲和支援卡) · [剧本资料](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/SCENARIOS.md) · [历战策略](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/STRATEGY.md)

## 哪一步让你停下来了？

[反馈问题](https://github.com/hanchanqaq-source/umamusume-android/issues/new?template=feedback.yml) · [分享体验或提建议](https://github.com/hanchanqaq-source/umamusume-android/issues/new?template=suggestion.yml) · [查看已有反馈](https://github.com/hanchanqaq-source/umamusume-android/issues)

告诉我从哪一页开始、勾了什么、最后看到哪句提示就很有帮助。也欢迎说说哪些步骤好用、哪些还要来回切页。**Issue 公开可见，只写脱敏文字即可。** 请勿贴账号、训练员 ID、马库、截图、日志或配置。涉及消耗时无需再跑一遍。

## 构建与验证

已有 `codex/v0.6` 工作目录可直接展开下方步骤。首次获取源码请指定分支。

```sh
git clone -b codex/v0.6 https://github.com/hanchanqaq-source/umamusume-android.git
cd umamusume-android
```

<details>
<summary><strong>构建 APK</strong>　Windows x64 · Python 3.12</summary>

首次准备 Android SDK 和本地识别模型需要联网。先阅读 [Android SDK 条款](https://developer.android.com/studio/terms) 与 [OCR 依赖和许可](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/android/OCR.md)，在 PowerShell 中运行以下命令。

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe build_android.py --setup
.\.venv\Scripts\python.exe -B -X utf8 android\prepare_ocr.py
.\.venv\Scripts\python.exe build_android.py
```

通用包生成在 `dist/UmaFarm-android.apk`，支持 `arm64-v8a` 和 `x86_64`。单架构打包可在最后一行加 `--abi x86_64` 或 `--abi arm64-v8a`。覆盖安装需保留原测试签名。个人名单、实机截图与签名请留在本机。

</details>

<details>
<summary><strong>离线验证规则</strong>　Python 3 · JDK 17</summary>

将 `JAVA_HOME` 指向 JDK 17，或把 `java` 和 `javac` 加入 `PATH`。无需安卓 SDK、模拟器或游戏账号。

```sh
python tools/check_android.py
```

这个脚本检查本地规则与合成样例。另有[单局培育压力测试](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#离线压力测试)，可用虚构输入复查训练选择和等待超时。两者都不连接游戏。

[验证脚本](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/tools/check_android.py) · [合成输入](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/research/contract_cases.json) · [事件判断](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/android/src/io/github/umafarm/local/EventPolicy.java) · [任务排程](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/android/src/io/github/umafarm/local/TaskPlan.java)

</details>

[需求](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/ANDROID.md) · [路线图](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/ROADMAP.md) · [同类调研](docs/research/自动养马与赛事竞猜调研.md) · [早期记录](https://github.com/hanchanqaq-source/umamusume-android/blob/86955d36270bb91335b23fcb1e22fb764ad798ce/README.md)

<details>
<summary>个人使用与免责声明</summary>

本工具按现状提供，不保证识别准确、运行稳定或账号安全。使用者自行决定是否使用并承担相关风险。在适用法律允许的范围内，开发者对因使用或无法使用本工具造成的封号、误操作、资源损耗、数据丢失等后果不承担责任。法律规定不得免除的责任除外。

</details>

---

<sub>UmaFarm 独立开发，与游戏官方无关联。封面是 AI 绘制的小栗帽同人插画，未使用游戏立绘。</sub>
