"""独立规格原型单测。仅使用同目录的合成数据，不含设备、识别或点击操作。"""

import json
from collections import Counter
from pathlib import Path


def plan(daily, career, runs):
    """返回任务顺序。两个开关必须为布尔值，次数必须为正整数。"""
    if type(daily) is not bool or type(career) is not bool or not (daily or career):
        return "REJECT"
    if type(runs) is not int or runs < 1:
        return "REJECT"
    return (["daily"] if daily else []) + (["career"] * runs if career else [])


def candidate(catalog, frames):
    """输入相邻两帧。rows 每项为 [原文, 合成纵坐标]，输出行号从 1 起。"""
    if len(frames) != 2:
        return "HOLD"
    observations = []
    for frame in frames:
        if frame.get("foreground") is not True:
            return "HOLD"
        title = frame.get("title")
        rows = frame.get("rows", [])
        labels = [row[0] for row in rows]
        matches = [event for event in catalog
                   if event["title"] == title and Counter(event["options"]) == Counter(labels)]
        if len(matches) != 1:
            return "HOLD"
        target = matches[0]["target"]
        if labels.count(target) != 1:
            return "HOLD"
        index = labels.index(target)
        if len(rows[index]) != 2 or type(rows[index][1]) is not int:
            return "HOLD"
        observations.append((title, labels, index, rows[index][1]))
    if observations[0] != observations[1]:
        return "HOLD"
    return {"status": "WOULD_SELECT", "row": index + 1, "text": target}


def main():
    data = json.loads(Path(__file__).with_name("contract_cases.json").read_text(encoding="utf-8"))
    failures = []
    for case in data["plans"]:
        actual = plan(**case["input"])
        if actual != case["expected"]:
            failures.append((case["name"], case["expected"], actual))
    for case in data["events"]:
        frames = [data["frames"][key] for key in case["pair"]]
        actual = candidate(data["catalog"], frames)
        if actual != case["expected"]:
            failures.append((case["name"], case["expected"], actual))
    plans, events = len(data["plans"]), len(data["events"])
    print(f"独立规格原型单测（合成输入，非实机，无点击） 任务 {plans}，事件 {events}，"
          f"通过 {plans + events - len(failures)}/{plans + events}")
    for name, expected, actual in failures:
        print(f"{name}  预期 {expected!r}  实际 {actual!r}")
    return int(bool(failures))


if __name__ == "__main__":
    raise SystemExit(main())
