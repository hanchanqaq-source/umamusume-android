# 安卓只读识别的合成画面回放

每条用例有一个预先标注的答案和一对单独绘制的画面。脚本仅在内存中绘图、运行本地模型、核对 Java 返回的页面或建议行号。全程无需设备、游戏、账号或网络，不保存图片，不执行点击。

## 复跑

从仓库根目录运行。已验证环境为 Windows、Python 3.12、Pillow 13.0.0、NumPy 2.5.5、ONNX Runtime 1.32.0 CPU 和 JDK 17。需要系统字体 `msyh.ttc` 和 `simsun.ttc`。JDK 可由 `JAVA_HOME`、`.build/jdk-17` 或 `PATH` 提供。

默认模型和字典为 `.build/ocr/assets/ocr/` 中的 `rec.onnx` 和 `keys.txt`，准备方式见 [OCR 说明](../../android/OCR.md)。也可用 `--assets` 指定已有的本地目录。回放脚本不会自动安装依赖或下载文件。

```powershell
.\.venv\Scripts\python.exe -B -X utf8 tools\replay\replay.py
.\.venv\Scripts\python.exe -B -X utf8 tools\replay\replay.py --holdout
```

第一条命令复跑回归组。第二条仅运行预先写好的留出组，使用不同事件、字形、偏移、浅色背景和画幅组合。报告时分组列出，首次运行留出组后再据此改代码，应保留首次结果并另备新样本。加 `--verbose` 可查看每次识别到的非空原文及阈值过滤前的置信度。

| 数据组 | 应建议 | 应暂停 | 普通页面 |
| --- | ---: | ---: | ---: |
| 回归 | 8 | 18 | 4 |
| 留出 | 8 | 10 | 4 |

统计单位为一次两帧核对。首帧已拒绝时，第二张图不会触发新的判定。应建议组按正确行、主动暂停、错误行分别统计。应暂停组单列误推。误识别成普通页面等其他响应另列。普通页面单独核对主页、培育、比赛和结算。任何答案不符合标注时返回非零退出码。

## 验证范围

- 直接编译应用的 `ScreenReader`、`ScreenClassifier`、`ScreenReview`、`GameViewport`、`EventReader`、`EventLines`、`EventRule`、`EventSequence` 和 `EventPolicy`。Java 使用 `EventReader.EXAMPLE_REGIONS` 确定标题和全选项区，分行后分别向外留 4 和 7 像素识别，判断两次读数是否一致。测试端只向 JVM 提供规则、画面和模拟前台状态，预期行号留在 Python 端。
- `graphics/` 以桌面位图实现读像素、裁剪和缩放。`Replay.java` 中的 `Ocr` 通过标准流把 Java 指定的像素传给 Python。Python 对照应用 `Ocr.readEvent` 实现等比缩放到高 48、宽至多 1280、按 8 对齐且最小宽 320、BGR 归一化、右补零、CTC 解码、0.92 置信度门槛和 NFKC 规范化。模型字典顺序按模型元数据校验。
- 字体版本、桌面缩放算法及 Android 端 ONNX Runtime 可能产生不同读数。前台状态、帧戳和时间是模拟输入。未覆盖 Android 截屏、实际设备时延、真实游戏布局、应用点击或完成局数。结果只描述这些合成用例。
