package io.github.umafarm.local;

import io.github.umafarm.local.ScreenClassifier.Page;
import static io.github.umafarm.local.ScreenClassifier.Page.*;

/** One foreground service session. Each call consumes at most one independent review.
 * No gesture targets or automatic retries. The operator confirms the action between pairs. */
final class Ordinary {
    final ClockPolicy clocks;
    private final int minimum, ceiling;
    private final String target;
    private Page last, beforeSkills, lastNonEvent;
    private String previousTitle;
    private long stamp = -1;
    private int turns;
    private boolean factors, terminal;
    private int lastEnergy;
    private String action = "初始页面";
    private String pending = "普通培育 · 请先核对编组";
    int steps;

    static int[] crop(String text) {
        if (text.isEmpty()) return null;
        String[] parts = text.split("[,，]", -1);
        if (parts.length != 4) throw new IllegalArgumentException();
        int[] box = new int[4];
        for (int i = 0; i < 4; i++) {
            String value = parts[i].trim();
            if (!value.matches("[0-9]{1,4}")) throw new IllegalArgumentException();
            box[i] = Integer.parseInt(value);
        }
        if (box[2] > 720 || box[3] > 1280 || box[2]-box[0] < 40 || box[3]-box[1] < 26)
            throw new IllegalArgumentException();
        return box;
    }

    Ordinary() { this(40, 5, "速度"); }
    Ordinary(int minimum, int ceiling, String target) {
        this(minimum,ceiling,target,new ClockPolicy());
    }
    Ordinary(int minimum, int ceiling, String target, ClockPolicy clocks) {
        this.clocks = clocks;
        this.minimum = minimum;
        this.ceiling = ceiling;
        this.target = target;
    }

    boolean done() { return terminal; }
    boolean needsFactors() { return last == RESULT && !factors && !terminal; }
    boolean needsSaveConfirmation() { return last == SAVED && !terminal; }
    String confirmSaved() {
        if (!needsSaveConfirmation()) return "暂停 · 缺少保存完成证据";
        return end("成功 · 普通培育一局已复核保存并人工确认");
    }
    String status() {
        if (last == EVENT && !terminal) return "事件 · 仅在原页面未变化时参考刚才的双帧结果";
        return pending;
    }

    private String end(String result) {
        if (!terminal) pending = result + " · 已核对 " + steps + " 步";
        terminal = true;
        return pending;
    }

    String cancel() { return end("已取消 · 未计完成"); }
    String fail() { return end("失败 · 手动报告资源不足或培育失败"); }

    String confirmFactors() {
        if (!needsFactors()) return "暂停 · 尚无待核对因子";
        factors = true;
        action = "保存";
        return advance("因子已人工核对，请手动保存，另核对保存完成页");
    }

    private String advance(String next) {
        steps++;
        pending = next;
        return "第 " + steps + " 步已核对 · 只读，需手动确认 · " + next;
    }

    String receive(ScreenReview review) {
        if (terminal) return "本局已结束";
        Page p = review.verifiedPage();
        if (p == UNKNOWN || review.startStamp() <= stamp) return "暂停 · 未复核或旧帧";
        stamp = review.endStamp();
        if (p == SHORTAGE) return end("失败 · 资源不足，禁止补充");
        if (p == LOST) return end("失败 · 未达成目标");
        String receipt = p == SKILLS ? "进入技能页" : action;
        String next;
        if (last == SAVED) return "暂停 · 等待本人确认保存";
        if (last == RESULT) {
            if (!factors || p != SAVED) return "暂停 · 需独立因子确认及保存完成证据";
            last = SAVED;
            return advance("已读到保存完成标记，请手动确认本局确已保存");
        }
        if (last == null || last == HOME) {
            if (last == null && p == HOME) next = "主页 · 手动进入普通培育编组";
            else if (p == TEAM) next = "编组 · 核对角色、继承、支援和自然 TP，足够才手动普通开局";
            else return "暂停 · 先核对普通培育编组";
        } else {
            if (last == TEAM && p != CAREER && p != EVENT)
                return "暂停 · 开局后先核对回合或事件";
            switch (p) {
                case PREVIEW:
                case CAREER:
                    String[] fields = review.marks().split("[|]", -1);
                    int n = fields.length;
                    if (n < 3 || !fields[n-2].matches("[1-9][0-9]?") ||
                            !fields[n-1].matches("0|[1-9][0-9]?|100"))
                        return "暂停 · 回合或体力读数不完整";
                    int left = Integer.parseInt(fields[n-2]);
                    int energy = Integer.parseInt(fields[n-1]);
                    if (p == PREVIEW) {
                        if (last != CAREER || left != turns || energy != lastEnergy)
                            return "暂停 · 预览与回合不符";
                        int risk = Rules.risk(fields[0]);
                        if (!Rules.canCommit(left,energy,minimum,risk,ceiling))
                            return "暂停 · 风险或体力不符合设定，请返回手动处理";
                        next = "失败率 " + risk + "% · 手动核实已选" + target + "后才可确认训练";
                        receipt = "查看训练预览";
                        break;
                    }
                    if ((last == CAREER || last == PREVIEW) && left != turns - 1)
                        return "暂停 · 未见下一回合，请核对事件或比赛";
                    if (last == SKILLS && (beforeSkills != CAREER || left != turns))
                        return "暂停 · 请返回原回合";
                    turns = left;
                    lastEnergy = energy;
                    next = "余 " + left + " 回合 · 体力 " + energy + "% · ";
                    action = left == 1 ? "目标日安排" : energy < minimum ? "休息" : "训练";
                    if (left == 1) next += "临近目标，请核对赛程";
                    else if (energy < minimum) next += "低于体力线，建议休息";
                    else next += "预览" + target + "训练，框选完整失败率行复核（上限 " + ceiling + "%）";
                    next += "；也可先核对技能";
                    break;
                case EVENT:
                    if (last == SKILLS || (last == EVENT && previousTitle.equals(review.eventFrame().title())))
                        return "暂停 · 需核对新事件";
                    previousTitle = review.eventFrame().title();
                    next = review.suggestion() + " · 选择后核对后续页面";
                    break;
                case RACE:
                    if (last == RACE || (last == SKILLS && beforeSkills != RACE))
                        return "暂停 · 比赛未推进";
                    next = "目标比赛入口 · 核对条件、跑法和技能后手动上场，赛后复核。" +
                            (clocks.enabled() ? "失利且能重赛时，先核对本局闹钟。" : "本局未启用闹钟。");
                    break;
                case SKILLS:
                    if (last != CAREER && last != RACE) return "暂停 · 技能入口不符";
                    beforeSkills = last;
                    next = "技能 · 核对适性和技能点，点数不足则跳过，返回原页复核";
                    break;
                case RESULT:
                    if (turns == 0) return "暂停 · 缺少培育回合记录";
                    if (lastNonEvent != RACE) return "暂停 · 无法确认本次比赛与结算的衔接，请复核比赛页";
                    next = "结算 · 请单独核对本次因子，尚未保存";
                    break;
                default: return "暂停 · 未收到预期页面";
            }
        }
        switch (p) {
            case HOME: action = "进入编组"; break;
            case TEAM: action = "普通开局"; break;
            case CAREER: break;
            case PREVIEW: action = "训练"; break;
            case EVENT: action = "事件选择"; break;
            case SKILLS: action = "技能处理并返回"; break;
            case RACE: action = "比赛后续核对"; break;
            case RESULT: action = "因子核对"; break;
            default: throw new IllegalStateException();
        }
        // Only verified events can intervene between a race entry and its result.
        if (p != EVENT) lastNonEvent = p;
        last = p;
        return receipt + " · " + advance(next);
    }
}
