# 育成助手 · Android

繁中服赛马娘的安卓离线识别与排程原型。目标是在手机、平板或模拟器上配置日常和练马，由设备本地完成画面判断。

**[先读开发需求与验收标准](docs/ANDROID.md)**　·　[调研笔记](docs/research/自动养马与赛事竞猜调研.md)　·　[合成用例](docs/research/contract_cases.json)　·　[OCR 构建说明](android/OCR.md)

## 当前进度

| 模块 | 已有实现 | 尚待确认 |
| --- | --- | --- |
| [排程](android/src/io/github/umafarm/local/TaskPlan.java) | 日常一次、练马 N 局、组合顺序、暂停恢复、结算回执去重 | 界面接入、真实日常完成信号与稳定的结算编号 |
| [事件判断](android/src/io/github/umafarm/local/EventPolicy.java) | 比对两份观测、标题、选项、纵坐标与可选上下文。只给出建议 | 真实事件库、游戏前台与连续截图接入 |
| [事件读图](android/src/io/github/umafarm/local/EventReader.java) | 浅底单行字区域分割、两种裁剪结果交叉核对 | 需要手动标注区域。自绘图和真实画面应分开验收 |
| [现有安卓端](android/src/io/github/umafarm/local/MainActivity.java) | 本机识别、有限的回合操作、独立的游戏自主培育入口 | 日常与普通培育全流程尚未打通，不支持无人值守连跑 |

新模块仍在独立验证，尚未挂到无障碍点击流程。现有执行模式会改变游戏进度。阅读需求和离线测试无需安装游戏、开启无障碍、登录账号或使用真实资源。

## 先验证规则

在仓库根目录使用 Python 3 和 JDK 17。以下步骤只使用标准库与合成数据。

```sh
python docs/research/verify_research_contract.py
javac -encoding UTF-8 --release 8 -d build android/src/io/github/umafarm/local/EventPolicy.java android/src/io/github/umafarm/local/TaskPlan.java tests/android/EventPolicyTest.java tests/android/TaskPlanTest.java
java -cp build io.github.umafarm.local.EventPolicyTest
java -cp build io.github.umafarm.local.TaskPlanTest
```

Python 校验需求样例。Java 测试直接调用安卓端的规则类，包含反例和进度恢复。二者均不依赖安卓 SDK，不会启动游戏。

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
