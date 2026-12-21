# Android 本地文字识别

在项目根目录使用 Python 3.12 执行下面的命令。已有项目虚拟环境和依赖时，只运行最后一行即可。

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -B -X utf8 android\prepare_ocr.py
```

首次准备会从 Maven Central 读取 Android AAR，从 PaddlePaddle 官方存储读取 PP-OCRv6 Small 识别模型和字典，并从 Microsoft 官方仓库和 Apache 官网读取许可文本。脚本逐项校验 SHA-256，校验失败时停止。缓存文件保存在 `.build/ocr/`，校验通过后可以离线重建。基础 PP-OCRv4 模型来自当前 Python 环境中的 `rapidocr-onnxruntime==1.4.4`，手机运行时无需 Python 或网络。

| 构建输入 | 用法 |
| --- | --- |
| `.build/ocr/classes.jar` | 加入 Java 编译类路径，并交给 D8 转换为 DEX。 |
| `.build/ocr/jni/<abi>/*.so` | 放进 APK 的 `lib/<abi>/`，保留两个库。支持 `arm64-v8a` 与 `x86_64`。准备时检查了 ELF 加载段的 16 KiB 对齐。 |
| `.build/ocr/assets/ocr/` | 放进 APK 的 `assets/ocr/`。打包 `rec.onnx`、`keys.txt`、`caption.onnx`、`caption.txt` 和 `det.onnx`。固定区域直接读字。日常连续未命中时按需加载 PP-OCRv4 检测模型寻找提示文字，限制识别行数，识别原文仅在内存中处理。 |
| `.build/ocr/assets/licenses/` | 随 APK 原样保留许可、第三方声明和来源说明。 |

默认运行 `python build_android.py` 生成两种架构的通用包。可在构建命令后加 `--abi x86_64` 或 `--abi arm64-v8a` 生成匹配设备的独立 APK。模型、功能和测试签名相同。升级过旧构建环境时，请先更新依赖并重新执行上面的准备命令。

## 接入与限制

在工作线程创建并复用一个 `Ocr(context)` 实例，结束时调用 `close()`。输入应为普通软件位图。如果无障碍服务拿到的是硬件位图，先把整帧复制为 `ARGB_8888` 软件位图，再交给识别器。调用方负责释放截图。

- `read(screen, left, top, right, bottom)` 读取单行水平文字。坐标按 720×1280 竖屏给定，右、下边界不包含在内。截图应先排除黑边和系统栏。方法按实际宽高缩放坐标，越界或空区域返回空串。
- `readCaption(...)` 按需载入 PP-OCRv6 Small，用于日常菜单、赛事名称和部分道具文字。它与基础识别器分别缓存完全相同的像素区，最低平均分为 0.92。票数仍走原有识别器，核对格式、赛道、上一步和扣除前后的数量。
- `readNumber(...)` 接受数字、带前导加号的整数或整数百分比，保留符号。读不清时返回空串，调用方应当按未知处理。需要限制数值范围或指定单位的场景，应再次校验。
- `EventReader` 只适合手工校准的 9∶16 浅色面板。按 720×1280 标注两行 `左,上,右,下`，第一行框住标题，第二行框住所有选项。要求文字四周至少留 7 像素，选项中心间隔至少 65 像素。混有大面积深色行的选区会被整体拒绝。每行使用两次不同留白的裁剪，`readEvent(...)` 的平均分须分别达到 0.92 且结果一致。示例坐标仅供合成图使用。
- `GameViewport` 仅接受全宽、宽至少 720 像素、恰好为 9∶16 的游戏区。等距上下黑边须逐像素为不透明纯黑。过暗边缘可能被拒绝，画面内的覆盖物仍需单独核验。只读事件模块先裁切再缩放，使用 720×1280 下的行位置，并单独比较裁剪偏移。
- `EventSequence` 需要采集端给出会话编号、帧序号、同一单调时钟的采集与核验时间，以及缩放前游戏区的宽高。失焦或读取失败也须报告。只有前后台标志、时效、帧序和尺寸符合条件时，才把两份观测交给 `EventPolicy`。即使两次识别结果相同，也可能有系统性误读或框选漏项。尚未接入实机连续采集。
- 单行识别直接裁剪目标区域，无需运行检测模型。输入按比例缩放到高 48 像素，宽度上限 1280，使用 BGR 三通道归一化，右侧补零。CTC 解码保留空白标记隔开的重复字，执行 NFKC 归一化并去除空白。文字置信度均值低于 0.80、数字低于 0.88 时返回空串。置信度是模型分数，不能当作准确率。
- 模型可能混用繁简字，也可能把按钮图标识别成文字。裁剪框应尽量仅含一行目标文字。数字不全、画面变动或关键标志冲突时，应暂停相应操作。

## 第三方来源

- [ONNX Runtime Android 1.23.2](https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.23.2/) 由 Microsoft Corporation 提供，采用 [MIT 许可证](https://github.com/microsoft/onnxruntime/blob/v1.23.2/LICENSE)。[同版本第三方声明](https://github.com/microsoft/onnxruntime/blob/v1.23.2/ThirdPartyNotices.txt) 随附。
- 中文 PP-OCRv4 模型和字典源自 [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR/blob/main/LICENSE)，由 PaddlePaddle 作者提供。ONNX 文件来自 RapidAI 的 [rapidocr-onnxruntime 1.4.4](https://pypi.org/project/rapidocr-onnxruntime/1.4.4/)。两项目均采用 [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)。保留原始模型权重，从识别模型元数据提取 6,623 个字典项。运行时在首尾分别加入 CTC 空白标记和空格。
- [PP-OCRv6 Small 官方 ONNX 模型](https://huggingface.co/PaddlePaddle/PP-OCRv6_small_rec_onnx)由 PaddlePaddle 作者提供，Apache-2.0。保留权重原文件，按 inference.yml 顺序提取 18,708 个字典项。
