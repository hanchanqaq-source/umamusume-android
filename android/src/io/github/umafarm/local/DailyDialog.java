package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import static io.github.umafarm.local.MainActivity.*;

final class DailyDialog {
    private final MainActivity host;
    private final SharedPreferences p;

    DailyDialog(MainActivity host) {
        this.host = host;
        p = host.getSharedPreferences("plan",0);
    }

    DailyChecklist read() {
        int old = p.getInt("dailyIndex",0);
        return new DailyChecklist(p.getInt("jobs",old >= 0 && old < 3 ? 1 << old : 1),
                p.getInt("arenaGoal",1),p.getInt("jobsDone",0),p.getInt("arenaRounds",0),
                p.getLong("jobsDay",-1),System.currentTimeMillis());
    }

    private CheckBox check(LinearLayout box, String title, boolean checked) {
        CheckBox c = new CheckBox(host);
        c.setText(title);
        c.setTextColor(INK);
        c.setTextSize(16);
        c.setChecked(checked);
        c.setMinHeight(host.dp(44));
        box.addView(c,host.full(0));
        return c;
    }

    private EditText number(LinearLayout line,String label,int value,int margin) {
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        line.addView(col,host.weighted(margin));
        host.label(col,label,14,MUTED,false,0);
        EditText e = new EditText(host);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setSelectAllOnFocus(true);
        e.setContentDescription(label);
        e.setText(String.valueOf(value));
        col.addView(e,host.full(0));
        return e;
    }

    void show(Runnable refresh) {
        DailyChecklist plan = read();
        ScrollView scroll = new ScrollView(host);
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(host.dp(16),0,host.dp(16),host.dp(12));
        scroll.addView(list);
        host.label(list,"勾选想做的任务，完成后手动记进度。每天台服 05:00 清零，保留目标。",14,MUTED,false,6);
        LinearLayout arena = ScenarioDialog.tile(host,list,0xffe9f6ef,false);
        CheckBox includeArena = check(arena,"竞技场",plan.selected(2));
        LinearLayout numbers = new LinearLayout(host);
        arena.addView(numbers,host.full(0));
        EditText goal = number(numbers,"目标次数",plan.goal,0);
        EditText rounds = number(numbers,"今天已打",plan.rounds,10);
        host.label(arena,"一次指一轮对战。助手只快进已报名的第 5 场。",13,MUTED,false,3);
        CheckBox[] include = new CheckBox[2], done = new CheckBox[2];
        for (int i=0; i<2; i++) {
            LinearLayout card = ScenarioDialog.tile(host,list,0xfff2f6f4,false);
            include[i] = check(card,i==0 ? "社团道具请求" : "每日传奇",plan.selected(i));
            host.label(card,i==0 ? ClubRequestDialog.summary(host) : legend(host),14,GREEN,true,0);
            done[i] = check(card,i==0 ? "今天已发布" : "今天已挑战",plan.complete(i));
        }
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("日常清单与进度")
                .setView(scroll).setPositiveButton("保存清单",null).setNegativeButton("取消",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!host.canEditScenario() || plan.day != read().day) {
                Toast.makeText(host,"已换日或有任务运行，请稍后重开",Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                return;
            }
            int aim = StableFilter.number(goal.getText().toString());
            int count = StableFilter.number(rounds.getText().toString());
            if (aim < 1 || aim > 99) { goal.setError("请填 1 到 99 次"); return; }
            if (count < 0 || count > 99) { rounds.setError("请填 0 到 99 次"); return; }
            int mask = includeArena.isChecked() ? 4 : 0, finished = 0;
            for (int i=0; i<2; i++) {
                if (include[i].isChecked()) mask |= 1 << i;
                if (done[i].isChecked()) finished |= 1 << i;
            }
            p.edit().putInt("jobs",mask).putInt("arenaGoal",aim).putInt("arenaRounds",count)
                    .putInt("jobsDone",finished).putLong("jobsDay",plan.day).apply();
            dialog.dismiss();
            refresh.run();
        });
    }

    static String legend(MainActivity host) {
        String name = LegendTargetDialog.selected(host);
        return name.isEmpty() ? "尚未选择碎片" : name + (LegendTargetDialog.ready(host) ? " · 已核对" : " · 待核对");
    }
}
