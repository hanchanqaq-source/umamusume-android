package io.github.umafarm.local;

import android.app.AlertDialog;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static io.github.umafarm.local.ClimaxStrategy.*;

/** Read-only, local comparison. A replay cannot start, advance, or confirm a game session. */
final class CareerReviewDialog {
    private CareerReviewDialog() {}

    static void show(MainActivity host) {
        android.content.SharedPreferences saved=host.getSharedPreferences("plan",0);
        TrainingProfile profile=MainActivity.profile(saved);
        ScrollView scroll = new ScrollView(host);
        LinearLayout panel = new LinearLayout(host);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(host.dp(20), host.dp(4), host.dp(20), host.dp(14));
        scroll.addView(panel);
        host.label(panel, profile.weights.length==0 ? "巅峰杯 · 前列 · 目标进度" : "计划缺口 · 附巅峰杯示例", 17, MainActivity.GREEN, true, 0);
        host.label(panel, "上排填当前值，下排填目标值。初始为五项 SS 的复盘示例，不会操作游戏。", 14, MainActivity.MUTED, false, 6);
        EditText[] inputs = new EditText[5];
        EditText[] targets = new EditText[5];
        int[] example = {171,172,182,103,117};
        LinearLayout line = new LinearLayout(host);
        panel.addView(line, host.full(8));
        for (int i=0; i<5; i++) {
            LinearLayout col = new LinearLayout(host);
            col.setOrientation(LinearLayout.VERTICAL);
            line.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            String stat = ScenarioGuide.STATS[i];
            host.label(col, stat, 13, MainActivity.MUTED, false, 0);
            EditText e = inputs[i] = new EditText(host);
            e.setTextSize(14);
            e.setSingleLine(true);
            e.setInputType(InputType.TYPE_CLASS_NUMBER);
            e.setContentDescription("当前" + stat);
            e.setSelectAllOnFocus(true);
            e.setText(String.valueOf(example[i]));
            col.addView(e,host.full(0));
            EditText t = targets[i] = new EditText(host);
            t.setTextSize(14);
            t.setSingleLine(true);
            t.setInputType(InputType.TYPE_CLASS_NUMBER);
            t.setContentDescription("目标" + stat);
            t.setSelectAllOnFocus(true);
            t.setText("1100");
            t.setTextColor(MainActivity.GREEN);
            col.addView(t,host.full(0));
        }
        CheckBox noGuts = new CheckBox(host);
        noGuts.setText("双速度卡、无毅力卡，优先补毅力");
        noGuts.setTextColor(MainActivity.INK);
        noGuts.setChecked(true);
        panel.addView(noGuts,host.full(6));
        LinearLayout energyRow = new LinearLayout(host);
        panel.addView(energyRow,host.full(4));
        EditText energy = amount(host, energyRow, "体力", 30);
        EditText cap = amount(host, energyRow, "体力上限", 108);
        EditText turns = amount(host, energyRow, "剩余回合", 60);
        CheckBox next = new CheckBox(host);
        next.setText("下一回合计划参赛");
        next.setTextColor(MainActivity.INK);
        next.setChecked(true);
        panel.addView(next,host.full(4));
        TextView result = new TextView(host);
        result.setTextSize(15);
        result.setTextColor(MainActivity.INK);
        result.setLineSpacing(host.dp(3),1);
        Runnable compute = () -> {
            int[] current = new int[5];
            int[] goals = new int[5];
            for (int i=0; i<5; i++) {
                try {
                    current[i] = Integer.parseInt(inputs[i].getText().toString());
                    if (current[i] < 0 || current[i] > 9999) throw new NumberFormatException();
                } catch (NumberFormatException ex) {
                    inputs[i].setError("请输入 0 到 9999 的整数");
                    result.setText("补全五维后再比较");
                    return;
                }
                try {
                    goals[i] = Integer.parseInt(targets[i].getText().toString());
                    if (goals[i] < 1 || goals[i] > 9999) throw new NumberFormatException();
                } catch (NumberFormatException ex) {
                    targets[i].setError("请输入 1 到 9999 的整数");
                    result.setText("补全目标后再比较");
                    return;
                }
            }
            int remaining;
            try {
                remaining = Integer.parseInt(turns.getText().toString());
                if (remaining < 0 || remaining > 100) throw new NumberFormatException();
            } catch (NumberFormatException invalid) {
                result.setText("剩余回合请填 0 到 100 的整数");
                return;
            }
            try {
                int value = Integer.parseInt(energy.getText().toString());
                int max = Integer.parseInt(cap.getText().toString());
                if (max < 100 || max > 120 || value < 0 || value > max) throw new NumberFormatException();
                result.setText(GoalCurve.summary(current,goals,remaining)+profile.review(current,goals,remaining)
                        + (remaining == 0 ? "" : replay(current,goals,noGuts.isChecked(),value,max,next.isChecked())));
            } catch (NumberFormatException invalid) {
                result.setText("体力上限请填 100 到 120，当前体力介于 0 和上限之间");
            }
        };
        panel.addView(host.button("比较选项", 0xffffffff, MainActivity.GREEN, v -> compute.run()),host.full(6));
        panel.addView(result, host.full(12));
        compute.run();
        host.label(panel, "支援卡与赛程", 16, MainActivity.GREEN, true, 16);
        host.label(panel, "中山庆典 · 两个选项都加羁绊时，按后续赛场选提示。皋月赏和有马纪念在中山，宝冢纪念通常在阪神，先核对实际赛场。\n\n神鹰 · 法国菜事件有多种结果。需要体力时考虑稳妥回复，优先速度与提示时再选有波动的分支。", 14, MainActivity.INK, false, 6);
        host.label(panel, "技能点何时用", 16, MainActivity.GREEN, true, 14);
        host.label(panel, "带「燦爛」目白拉茉奴智力卡时，已学的速度技能每项可给该卡增加 4% 训练效果，上限 20%。若仍有多次训练，先看折扣高且后续赛程能用的速度技能。加速、回复、同一技能升级须另行核对。",
                14, MainActivity.INK, false, 6);
        host.label(panel, "能稳定过关就等灵感降价。重要比赛前有明确短板时，只补当前赛道和前列能用的技能。收官按剩余点数、含前置的总价和目标白因子排序。", 14, MainActivity.INK, false, 6);
        new AlertDialog.Builder(host).setTitle(RunnerCatalog.title(RunnerNames.presets()[0])).setView(scroll)
                .setNegativeButton("关闭",null).show();
    }

    private static EditText amount(MainActivity host, LinearLayout row, String title, int value) {
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
        host.label(col,title,13,MainActivity.MUTED,false,0);
        EditText box = new EditText(host);
        box.setInputType(InputType.TYPE_CLASS_NUMBER);
        box.setSelectAllOnFocus(true);
        box.setText(Integer.toString(value));
        box.setContentDescription(title);
        col.addView(box, host.full(0));
        return box;
    }

    private static String replay(int[] stats, int[] goals, boolean noGuts, int energy, int cap, boolean raceNext) {
        Config config = new Config(Goal.RACE_WHITE,goals);
        config.catchUpWeight = 4;
        // Only the five stats differ across these event options.
        config.statWeights = new int[]{1,1,1,noGuts ? 3 : 1,1};
        State state = new State(RunnerNames.presets()[0],100,0,0,stats,new int[]{0});
        return "\n\n黄昏时分决一胜负 · " + describe(recoveryOrGuts(config,stats,energy,cap,raceNext))
                + "\n赛前体力低于 35 时提高回复权重。溢出的体力不计分。"
                + "\n\n晚餐事件 · " + compare(config,state,0,3)
                + "\n舞蹈练习 · " + compare(config,state,2,0)
                + "\n\n以上三项按目标缺口分档，无毅力卡时可额外加权。分数只用于比较同个事件。"
                + "\n\n以下仅按五维缺口和有效增量比较，不加支援卡权重。\n"
                + GoalCurve.eventReview(stats,goals);
    }

    private static String compare(Config c, State s, int first, int second) {
        return describe(rank(c,s,2,event(first),event(second)));
    }

    private static String describe(Report report) {
        if (report.best == null) return "收益持平，手动取舍";
        Candidate a = report.best, b = report.ranked.get(1);
        return "建议" + a.name + "（" + a.score + " 分）\n另一项为" + b.name + "（" + b.score + " 分）";
    }

    private static Option event(int index) {
        int[] add = new int[5];
        add[index] = 10;
        return new Option(Kind.EVENT,ScenarioGuide.STATS[index]+" +10",add,0,0,0,new int[]{0});
    }
}
