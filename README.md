![育成助手 UmaFarm · 原创看板角色与赛场](docs/images/umafarm-key-visual.png)

<p align="center">
  <a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#每日安排"><img width="24%" alt="日常指南" src="docs/images/daily.svg"></a><a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#计划双亲和支援卡"><img width="24%" alt="培育指南" src="docs/images/training.svg"></a><a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#试用种马筛选"><img width="24%" alt="种马指南" src="docs/images/breeding.svg"></a><a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#对比两种取帧方式"><img width="24%" alt="工具指南" src="docs/images/tools.svg"></a>
</p>

<p align="center">
  <strong><a href="https://github.com/hanchanqaq-source/umamusume-android/tree/codex/v0.6">V0.6 源码</a></strong>　·　<a href="https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md">使用指南</a>　·　<a href="#构建与验证">本地构建</a>
</p>

**育成助手**是繁中服《赛马娘》的非官方 Android 工具。想先跑日常、挑双亲，还是试配支援卡？点上方图标即可查看操作指南。助手在本机识别画面，无需联网或 Root，游戏仍需联网。

> 本文介绍的开发版在 **[`codex/v0.6`](https://github.com/hanchanqaq-source/umamusume-android/tree/codex/v0.6)**，默认分支 `main` 保留早期原型。

<details>
<summary><strong>四个入口分别能做什么？</strong></summary>

| 页&nbsp;面 | 可以做什么 |
| :--- | :--- |
| **[日&nbsp;常](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#每日安排)** | 保存竞技场、社团、每日竞赛和领奖等偏好。选「只做一项」保留其他勾选。 |
| **[培&nbsp;育](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#计划双亲和支援卡)** | 按角色、跑法和目标选剧本、排赛程，用本地名单试配双亲与六张支援卡。 |
| **[种&nbsp;马](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#试用种马筛选)** | 按本体蓝星、家族合计和目标技能比较候选。收藏标记和 TP 重抽由你决定。 |
| **[工&nbsp;具](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#对比两种取帧方式)** | 测试读屏速度，查阅离线攻略、事件笔记和暂停记录。 |

</details>

## 初次见面，先试「只识别」

1. 使用 **Android 11 及以上**设备。建议先在「工具 → 本机运行检查」用示例图自测。实测环境为 MuMu Android 12，游戏画面为 720 × 1280 竖屏。
2. 开启助手的无障碍服务，让游戏停在主页。回助手点「**只识别**」，按提示授权读屏。可选时仅共享游戏。此步骤不会点按游戏。
3. 查看「运行说明」，核对目标和资源用量。试跑可选「**只做一项**」，日常安排确认后再选「启动日常」。点悬浮条可停止。

**执行会改变游戏进度。** 每日传奇首次需要本人核对角色版本。特卖按需选购须手动结账，开启「全部购买」会自动兑换整店，可能耗尽普通金币。提交后若没有看到结果，请先在游戏内核对。

## 实测进度

- **日常**　一次实机测试从转蛋页启动，助手检查了六组日常，全程无人接管。未找到独立活动页，已跳过该页。全国巡演仍需手动派遣。
- **每日传奇**　角色版本待本人核对，本轮未用券，助手继续其他日常。自动报名和赛后流程只在离线回放中验证过。
- **普通 URA**　小栗帽独立试跑两局均有人工接续。该入口使用固定剧本，不读取你保存的培育计划。暂未验收无人值守连养。

[实测记录](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#复验与下一步) · [个人名单](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/V0.6.md#头像选马) · [剧本](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/SCENARIOS.md) · [历战](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/STRATEGY.md)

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

公开源码 [`d7cd5b2`](https://github.com/hanchanqaq-source/umamusume-android/commit/d7cd5b25c6d5b89cfa435d9bf6545c38cd26c59f) 已通过 29 条合成样例及 72 组 JVM 测试。测试范围为本地规则和合成输入，联网操作结果见上方实测记录。

[验证脚本](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/tools/check_android.py) · [合成输入](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/research/contract_cases.json) · [事件判断](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/android/src/io/github/umafarm/local/EventPolicy.java) · [任务排程](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/android/src/io/github/umafarm/local/TaskPlan.java)

</details>

[需求](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/ANDROID.md) · [路线图](https://github.com/hanchanqaq-source/umamusume-android/blob/codex/v0.6/docs/ROADMAP.md) · [同类调研](docs/research/自动养马与赛事竞猜调研.md) · [早期记录](https://github.com/hanchanqaq-source/umamusume-android/blob/86955d36270bb91335b23fcb1e22fb764ad798ce/README.md)

---

<sub>UmaFarm 独立开发，与游戏官方无关联。封面看板角色为本项目原创设计，插画由 AI 生成，未使用游戏立绘。</sub>
