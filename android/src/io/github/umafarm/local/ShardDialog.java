package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import static io.github.umafarm.local.MainActivity.*;

final class ShardDialog {
    private static SharedPreferences prefs(MainActivity host) {
        return host.getSharedPreferences("legend_shards",0);
    }
    static String summary(MainActivity host,String name) {
        SharedPreferences p=prefs(host);
        int held=p.getInt("have."+name,-1), stars=host.runners.grade(name);
        int goal=p.getInt("stars."+name,-1)==stars ? p.getInt("goal."+name,0) : 0;
        return ShardCount.describe(held,stars,goal);
    }

    static void show(MainActivity host,String name) {
        SharedPreferences p=prefs(host);
        int stars=host.runners.grade(name);
        int old=p.getInt("have."+name,-1);
        int aim=p.getInt("stars."+name,-1)==stars ? p.getInt("goal."+name,0) : 0;
        if (aim==0) aim=ShardCount.next(stars);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(1);
        list.setPadding(host.dp(18),0,host.dp(18),host.dp(10));
        host.label(list,name,17,INK,true,6);
        host.label(list,(stars>0 ? "本机 "+stars+" 星" : "尚未确认持有")+" · "+summary(host,name),15,GREEN,true,6);
        host.label(list,"当前持有的碎片（未知可留空）",14,MUTED,false,10);
        EditText have=new EditText(host);
        have.setInputType(InputType.TYPE_CLASS_NUMBER);
        have.setHint("实际持有数");
        have.setSelectAllOnFocus(true);
        if (old>=0) have.setText(String.valueOf(old));
        list.addView(have);
        DailyScanDialog.controls(host,list,DailyScanDialog.SHARDS,have);
        EditText goal=new EditText(host);
        if (stars!=5) {
            host.label(list,stars>0 ? "升到 "+(stars+1)+" 星所需碎片" : "解锁或收集目标",14,MUTED,false,6);
            goal.setInputType(InputType.TYPE_CLASS_NUMBER);
            goal.setHint("以游戏所示为准");
            goal.setSelectAllOnFocus(true);
            if (aim>0) goal.setText(String.valueOf(aim));
            list.addView(goal);
        }
        host.label(list,"按角色版本分别保存。升星后请更新星数和余量。读取竞赛样本不会改变库存。",14,MUTED,false,6);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("每日传奇 · 碎片进度").setView(list)
                .setNegativeButton("稍后填",null).setPositiveButton("保存数量",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            if (!host.canEditScenario()) return;
            String a=have.getText().toString().trim(), b=goal.getText().toString().trim();
            if (!a.matches("[0-9]{0,6}")) {have.setError("最多 6 位");return;}
            if (!b.matches("[0-9]{0,6}") || !b.isEmpty() && Integer.parseInt(b)==0) {goal.setError("请填正整数或留空");return;}
            p.edit().putInt("have."+name,a.isEmpty() ? -1 : Integer.parseInt(a))
                    .putInt("goal."+name,b.isEmpty() ? 0 : Integer.parseInt(b)).putInt("stars."+name,stars).apply();
            dialog.dismiss();
            host.message(summary(host,name));
            host.render();
        });
    }
}
