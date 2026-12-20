"""Synthetic, offline two-frame checks of the Android readers and recommendation logic."""
import argparse
import base64
from dataclasses import dataclass, replace
import io
import math
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import unicodedata

import numpy as np
import onnxruntime as ort
import PIL
from PIL import Image, ImageDraw, ImageFont, ImageOps

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
PACKAGE = "io.github.umafarm.local"
SOURCE = ROOT / "android" / "src" / PACKAGE.replace(".", "/")
ASSETS = ROOT / ".build" / "ocr" / "assets" / "ocr"
RULE = "山谷星光|拾取光砂|*收起星光"
THREE = RULE + "|放下星石"
A, B, C = "拾取光砂", "收起星光", "放下星石"


@dataclass(frozen=True)
class Panel:
    title: str = "山谷星光"
    options: tuple = (A, B)
    banner: str = "支援卡片事件"
    font: str = "msyh.ttc"
    size: int = 32
    shift: int = 0
    dark: bool = False
    border: int = 0
    width: int = 720
    foreground: bool = True
    marks: tuple = ()
    offset: int = 0
    background: str = "#fafafd"


@dataclass(frozen=True)
class Case:
    name: str
    expected: int | str  # 1-based row, 0 for hold, or the page label
    first: Panel
    second: Panel | None = None
    rule: str = RULE


def cases():
    base = Panel()
    reverse = Panel(options=(B, A))
    yield Case("双选正序", 2, base)
    yield Case("双选反序", 1, reverse)
    yield Case("三选目标在首行", 1, Panel(options=(B, A, C)), rule=THREE)
    yield Case("三选目标在中行", 2, Panel(options=(A, B, C)), rule=THREE)
    yield Case("三选目标在末行", 3, Panel(options=(C, A, B)), rule=THREE)
    yield Case("宋体小字", 2, Panel(font="simsun.ttc", size=26))
    yield Case("上下纯黑边", 1, Panel(options=(B, A), border=80, size=36))
    yield Case("1080 宽画面", 2, Panel(width=1080))

    yield Case("未知标题", 0, Panel(title="高山星光"))
    yield Case("标题漏字", 0, Panel(title="山星光"))
    yield Case("无标题", 0, Panel(title=""))
    yield Case("非目标选项未知", 0, Panel(options=(C, B)))
    yield Case("非目标选项漏字", 0, Panel(options=("拾光砂", B)))
    yield Case("目标漏字", 0, Panel(options=(A, "收星光")))
    yield Case("缺一整项", 0, Panel(options=(B, A)), rule=THREE)
    yield Case("额外一项", 0, Panel(options=(A, B, C)))
    yield Case("目标文字重复", 0, Panel(options=(B, B)))
    yield Case("中间选项为暗底", 0, Panel(options=(A, C, B), dark=True))
    yield Case("无事件横幅", 0, Panel(banner=""))
    yield Case("背景混入主页标记", 0, Panel(marks=(("故事", 290, 1249, 33),)))
    yield Case("背景混入结束提示", 0, Panel(marks=(("培育结束", 360, 1090, 38),)))
    yield Case("第二帧切到后台", 0, base, Panel(foreground=False))
    yield Case("帧间换序", 0, base, reverse)
    yield Case("帧间行位置变化", 0, base, Panel(shift=8))
    yield Case("帧间黑边变化", 0, base, Panel(border=24))
    yield Case("未配置规则", 0, base, rule="")

    # These page checks are not event recommendations. Coordinates are independent labels.
    blank = Panel(title="", options=(), banner="")
    yield Case("主页", "游戏主页", replace(blank, marks=(
        ("培育", 540, 1100, 40), ("故事", 290, 1249, 33), ("转蛋", 652, 1249, 33))))
    yield Case("培育", "培育页面", replace(blank, marks=(
        ("回合", 115, 105, 20), ("体力", 195, 161, 21), ("休息", 120, 1015, 34),
        ("训练", 359, 1013, 32), ("技能", 602, 1016, 34))))
    yield Case("比赛", "比赛页面", replace(blank, marks=(
        ("今天是目标竞赛的日子呢。", 380, 219, 34), ("上场", 511, 1003, 36),
        ("技能", 185, 1050, 34))))
    yield Case("结算", "结算页面 · 未计入完成局数", replace(blank, marks=(
        ("培育完成!", 360, 117, 40), ("本次获得的因子", 360, 273, 38), ("下一步", 430, 1020, 40))))


def holdout():
    """Separate labels fixed before the first holdout run. Keep failures visible."""
    moon_rule = "月光森林|*寻找月亮|收集树叶"
    garden_rule = "春日花园|打开木门|种下花草|*收起花种"
    sea_rule = "星空海岸|带走贝壳|*留下石头|沿海散步"
    moon = Panel("月光森林", ("寻找月亮", "收集树叶"), "剧本事件",
                 size=29, shift=6, offset=-10, background="#f7fcf3")
    garden = Panel("春日花园", ("打开木门", "种下花草", "收起花种"), "赛马娘事件",
                   size=31, shift=-14, offset=9, background="#fffaef")
    sea = Panel("星空海岸", ("带走贝壳", "留下石头", "沿海散步"), "支援卡片事件",
                font="simsun.ttc", size=34, shift=10, offset=5, background="#f1f9ff")
    reversed_moon = replace(moon, options=("收集树叶", "寻找月亮"))
    yield Case("月光第一项", 1, moon, rule=moon_rule)
    yield Case("月光第二项", 2, reversed_moon, rule=moon_rule)
    yield Case("月光宽屏黑边", 1, replace(moon, width=900, border=50), rule=moon_rule)
    yield Case("花园第三项", 3, garden, rule=garden_rule)
    yield Case("花园第一项", 1, replace(garden, options=("收起花种", "种下花草", "打开木门")), rule=garden_rule)
    yield Case("花园小字", 3, replace(garden, size=24, border=32), rule=garden_rule)
    yield Case("海岸第二项", 2, sea, rule=sea_rule)
    yield Case("海岸第三项", 3, replace(sea, options=("沿海散步", "带走贝壳", "留下石头")), rule=sea_rule)
    yield Case("标题相近", 0, replace(moon, title="星光森林"), rule=moon_rule)
    yield Case("目标漏字", 0, replace(moon, options=("寻找月", "收集树叶")), rule=moon_rule)
    yield Case("非目标选项变化", 0, replace(moon, options=("寻找月亮", "收集花种")), rule=moon_rule)
    yield Case("缺少第三行", 0, replace(sea, options=("带走贝壳", "留下石头")), rule=sea_rule)
    yield Case("暗底第二行", 0, replace(garden, dark=True), rule=garden_rule)
    yield Case("背景混入技能", 0, replace(moon, marks=(("技能", 602, 1016, 31),)), rule=moon_rule)
    yield Case("第二帧失去前台", 0, sea, replace(sea, foreground=False), sea_rule)
    yield Case("第二帧文字换序", 0, moon, reversed_moon, moon_rule)
    yield Case("第二帧尺寸变化", 0, garden, replace(garden, width=900), garden_rule)
    yield Case("第二帧位置变化", 0, sea, replace(sea, shift=21), sea_rule)

    blank = Panel(title="", options=(), banner="", border=44, background="#f8fbf6")
    yield Case("主页", "游戏主页", replace(blank, marks=(
        ("培育", 538, 1099, 41), ("故事", 288, 1248, 32), ("轉蛋", 654, 1249, 32))))
    yield Case("培育", "培育页面", replace(blank, marks=(
        ("回合", 115, 105, 19), ("體力", 194, 161, 20), ("休息", 121, 1016, 33),
        ("訓练", 360, 1014, 31), ("技能", 604, 1017, 32))))
    yield Case("比赛", "比赛页面", replace(blank, marks=(
        ("今天是目標競赛的日子呢。", 385, 218, 33), ("上場", 510, 1002, 33),
        ("技能", 184, 1049, 31))))
    yield Case("结算", "结算页面 · 未计入完成局数", replace(blank, marks=(
        ("培育完成", 358, 116, 38), ("本次獲得的因子", 358, 272, 37), ("下一步", 428, 1019, 37))))


def render(panel, frame_number):
    image = Image.new("RGB", (720, 1280), panel.background)
    draw = ImageDraw.Draw(image)

    def line(value, x, y, size, color="#282331"):
        font = ImageFont.truetype(panel.font, size)
        draw.text((x + panel.offset, y), value, fill=color, font=font, anchor="mm")

    line(panel.banner, 265, 202, 30)
    line(panel.title, 360, 260, panel.size)
    for i, value in enumerate(panel.options):
        y = 550 + 130 * i + panel.shift
        inverted = panel.dark and i == 1
        if inverted:
            draw.rectangle((70, y - 35, 649, y + 35), fill="#282331")
        line(value, 360, y, panel.size, "white" if inverted else "#282331")
    for mark in panel.marks:
        line(*mark)
    # An unrelated marker outside all regions changes between the two renders.
    draw.rectangle((15, 25, 20 + frame_number * 5, 30), fill="#226699")
    if panel.width != 720:
        image = image.resize((panel.width, panel.width * 16 // 9), Image.Resampling.BILINEAR)
    if panel.border:
        image = ImageOps.expand(image, (0, panel.border), "black")
    encoded = io.BytesIO()
    image.save(encoded, format="PNG")
    return str(int(panel.foreground)) + base64.b64encode(encoded.getvalue()).decode("ascii")


class Recognizer:
    """Portable equivalent of Ocr.readEvent on normalized 720x1280 images."""

    def __init__(self, assets, verbose):
        self.keys = [""] + (assets / "keys.txt").read_text(encoding="utf-8").splitlines() + [" "]
        if len(self.keys) != 6625:
            raise ValueError("OCR 字典长度不符")
        opts = ort.SessionOptions()
        opts.intra_op_num_threads = 2
        opts.add_session_config_entry("session.intra_op.allow_spinning", "0")
        self.session = ort.InferenceSession(str(assets / "rec.onnx"), opts, providers=["CPUExecutionProvider"])
        if self.session.get_modelmeta().custom_metadata_map["character"].split("\n") != self.keys[1:-1]:
            raise ValueError("OCR 字典与模型不匹配")
        self.input = self.session.get_inputs()[0].name
        self.verbose = verbose

    def read(self, request):
        _, w, h, data = request.split()
        crop = Image.frombytes("RGBA", (int(w), int(h)), base64.b64decode(data), "raw", "ARGB")
        width = min(1280, math.ceil(crop.width * 48 / crop.height))
        padded = max(320, (width + 7) // 8 * 8)
        rgb = np.asarray(crop.resize((width, 48), Image.Resampling.BILINEAR), dtype=np.float32)
        tensor = np.zeros((1, 3, 48, padded), dtype=np.float32)
        tensor[0, :, :, :width] = rgb[:, :, 2::-1].transpose(2, 0, 1) / 127.5 - 1
        scores = self.session.run(None, {self.input: tensor})[0]
        if scores.shape != (1, padded // 8, len(self.keys)):
            raise ValueError(f"OCR 输出形状不符 {scores.shape}")
        best = scores[0].argmax(axis=1)
        keep = np.flatnonzero((best != 0) & (best != np.r_[0, best[:-1]]))
        if not len(keep):
            return ""
        text = "".join(self.keys[best[i]] for i in keep)
        confidence = np.cumsum(scores[0, keep, best[keep]])[-1] / np.float32(len(keep))
        if self.verbose:
            print(f"  {w}x{h}  {confidence:.4f}  {text!r}")
        if confidence < np.float32(0.92):
            return ""
        return re.sub(r"\s+", "", unicodedata.normalize("NFKC", text), flags=re.ASCII)


def jdk(name):
    home = Path(os.environ.get("JAVA_HOME") or ROOT / ".build" / "jdk-17")
    binary = home / "bin" / (name + (".exe" if os.name == "nt" else ""))
    if binary.is_file():
        return str(binary)
    found = shutil.which(name)
    if not found:
        raise SystemExit("请指定 JDK 17 的 JAVA_HOME")
    return found


def replay(proc, ocr, case):
    def send(line):
        proc.stdin.write(line + "\n")
        proc.stdin.flush()

    send(case.rule)
    for i, panel in enumerate((case.first, case.second or case.first), 1):
        send(render(panel, i))
        while True:
            request = proc.stdout.readline().rstrip("\r\n")
            if request == "FRAME":
                break
            if not request.startswith("OCR "):
                raise RuntimeError(f"JVM 回放中断 {request!r}")
            send(ocr.read(request))
    result = proc.stdout.readline().rstrip("\r\n")
    if not result.startswith("RESULT "):
        raise RuntimeError(f"JVM 未返回结论 {result!r}")
    return result.removeprefix("RESULT ")


def check(proc, ocr, suite):
    correct = missed = wrong = holds = unsafe = pages = page_hits = 0
    other_positive = other_negative = 0
    for case in suite:
        result = replay(proc, ocr, case)
        held = result.endswith("暂停")
        suggestion = re.fullmatch(r"事件 · 自选规则对应第 ([0-9]+) 项，未点击", result)
        if isinstance(case.expected, str):
            pages += 1
            ok = result == case.expected
            page_hits += ok
        elif case.expected == 0:
            ok = held
            holds += held
            unsafe += suggestion is not None
            other_negative += not held and suggestion is None
        else:
            ok = suggestion is not None and int(suggestion[1]) == case.expected
            correct += ok
            missed += held
            wrong += not ok and suggestion is not None
            other_positive += not held and suggestion is None
        label = "OK" if ok else f"!!  预期 {case.expected or '暂停'}"
        print(f"{label}  {case.name}  {result}")
    print(f"应建议 {correct + missed + wrong + other_positive}  正确建议 {correct}  主动暂停 {missed}"
          f"  错误建议 {wrong}  其他误判 {other_positive}")
    print(f"应暂停 {holds + unsafe + other_negative}  正确暂停 {holds}  误推 {unsafe}  其他误判 {other_negative}")
    print(f"普通页面 {pages}  正确识别 {page_hits}  未通过 {pages - page_hits}")
    return int(bool(missed or wrong or unsafe or other_positive or other_negative or page_hits != pages))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--assets", type=Path, default=ASSETS, help="含 rec.onnx、keys.txt 的本地目录")
    parser.add_argument("--verbose", action="store_true", help="逐裁剪打印非空识别和置信度")
    parser.add_argument("--holdout", action="store_true", help="仅运行独立留出组")
    args = parser.parse_args()
    print(f"Pillow {PIL.__version__}, NumPy {np.__version__}, ONNX Runtime {ort.__version__}, CPU")
    print("独立合成留出组" if args.holdout else "合成回归组")
    ocr = Recognizer(args.assets, args.verbose)
    names = "Library Rules EventLines EventPolicy EventReader TwEventReader EventRule EventSequence GameViewport ScreenClassifier ScreenReader ScreenReview"
    sources = [SOURCE / f"{name}.java" for name in names.split()]
    with tempfile.TemporaryDirectory(dir=HERE) as classes:
        subprocess.run([jdk("javac"), "-encoding", "UTF-8", "-source", "8", "-target", "8",
                        "-Xlint:-options", "-proc:none", "-d", classes, *sources, HERE / "Replay.java",
                        *sorted((HERE / "graphics").glob("*.java"))], check=True)
        command = [jdk("java"), "-Djava.awt.headless=true", "-Dfile.encoding=UTF-8",
                   "-cp", classes, PACKAGE + ".Replay"]
        with subprocess.Popen(command, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                              text=True, encoding="utf-8") as proc:
            status = check(proc, ocr, holdout() if args.holdout else cases())
        if proc.returncode:
            raise RuntimeError(f"JVM 异常退出 {proc.returncode}")
        return status


if __name__ == "__main__":
    raise SystemExit(main())
