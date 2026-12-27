![育成助手 UmaFarm · 戴着金色菱形额饰的小栗帽在草地赛场冲刺](docs/images/umafarm-key-visual.png)

<p align="center">
  <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#每日安排"><img width="23%" alt="日常指南" src="docs/images/daily.svg"></a> <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#计划双亲和支援卡"><img width="23%" alt="培育指南" src="docs/images/training.svg"></a> <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#试用种马筛选"><img width="23%" alt="种马指南" src="docs/images/breeding.svg"></a> <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#对比两种取帧方式"><img width="23%" alt="工具指南" src="docs/images/tools.svg"></a>
</p>

<p align="center">
  <strong><a href="https://github.com/hanchanqaq-source/umamusume-android/tree/codex/v0.6">V0.6 源码</a></strong>　·　<a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md">使用指南</a>　·　<a href="#构建与验证">本地构建</a>
</p>

**育成助手**是繁中服《赛马娘》的非官方 Android 工具。可以安排日常、制定培育计划、比较种马和支援卡。画面识别在本机完成，免 Root，游戏需联网。

> [!WARNING]
> **个人开发，仅供个人使用。** 本项目与《赛马娘》官方无关。请遵守游戏及平台规则。即使免 Root，使用第三方工具也可能导致账号受限或封禁。
>
> 本工具按现状提供，不保证识别准确、运行稳定或账号安全。使用者自行决定是否使用并承担相关风险。在适用法律允许的范围内，开发者对因使用或无法使用本工具造成的封号、误操作、资源损耗、数据丢失等后果不承担责任。

> 体验新版请选 **[`codex/v0.6`](https://github.com/hanchanqaq-source/umamusume-android/tree/codex/v0.6)** 分支。`main` 保留早期原型。

<details>
<summary><strong>四个入口分别能做什么？</strong></summary>

| 页&nbsp;面 | 可以做什么 |
| :--- | :--- |
| **[日&nbsp;常](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#每日安排)** | 保存竞技场、社团、每日竞赛和领奖等偏好。选「只做一项」保留其他勾选。 |
| **[培&nbsp;育](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#计划双亲和支援卡)** | 按角色、跑法和目标选剧本、排赛程，用本地名单试配双亲与六张支援卡。 |
| **[种&nbsp;马](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#试用种马筛选)** | 按本体蓝星、家族合计和目标技能比较候选。收藏标记和 TP 重抽由你决定。 |
| **[工&nbsp;具](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#对比两种取帧方式)** | 测试读屏速度，查阅离线攻略、事件笔记和暂停记录。 |

</details>

## 第一次用，先试「只识别」

1. 使用 **Android 11 及以上**设备。建议先在「工具 → 本机运行检查」用示例图自测。实测环境为 MuMu Android 12，游戏画面为 720 × 1280 竖屏。
2. 开启助手的无障碍服务，让游戏停在主页。回助手点「**只识别**」，按提示授权读屏。可选时仅共享游戏。此步骤不会点按游戏。
3. 查看「运行说明」，核对目标和资源用量。试跑可选「**只做一项**」，日常安排确认后再选「启动日常」。点悬浮条可停止。

**执行会改变游戏进度。** 每日传奇首次需要本人核对角色版本。特卖按需选购须手动结账，开启「全部购买」会自动兑换整店，可能耗尽普通金币。提交后若没有看到结果，请先在游戏内核对。

## 实测进度

- **日常**　最近一次分段测试跑完了五场竞技场，更新助手后接着领完任务和邮箱奖励。特卖当天未开放，全国巡演仍需手动派遣。
- **每日传奇**　本人核对对手版本并允许当天参赛一次后，助手自动选择参赛马娘、报名并拿到第一名。
- **小栗帽 · 普通 URA**　最近一局在开局前暂停三次，更新后从支援编组页接续。开局后自动完成 12 场比赛、学习技能并结算回主页，约 24 分钟。新版中段训练策略仅做了离线对照，尚未验证连续培育。

[实测记录](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#本次实机范围) · [个人名单](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#头像选马) · [剧本](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/SCENARIOS.md) · [历战](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/STRATEGY.md)

## 构建与验证

新建本地副本可用下面两行命令。已有 `codex/v0.6` 工作目录时，直接展开所需步骤。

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

公开源码 [`2baa3fe`](https://github.com/hanchanqaq-source/umamusume-android/commit/2baa3fee81e39f9bd32e63d33f15082b593366a9) 已通过 29 条合成样例及 82 组 JVM 测试。测试范围为本地规则和合成输入，联网操作结果见上方实测记录。

[验证脚本](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/tools/check_android.py) · [合成输入](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/research/contract_cases.json) · [事件判断](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/android/src/io/github/umafarm/local/EventPolicy.java) · [任务排程](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/android/src/io/github/umafarm/local/TaskPlan.java)

</details>

[需求](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/ANDROID.md) · [路线图](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/ROADMAP.md) · [同类调研](docs/research/自动养马与赛事竞猜调研.md) · [早期记录](https://github.com/hanchanqaq-source/umamusume-android/blob/86955d36270bb91335b23fcb1e22fb764ad798ce/README.md)

---

<sub>UmaFarm 独立开发，与游戏官方无关联。封面是 AI 绘制的小栗帽同人插画，未使用游戏立绘。</sub>
