package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import java.util.ArrayList;
import static io.github.umafarm.local.RewardPolicy.*;

final class RewardDialog {
    private static ArrayList<String> chosen(SharedPreferences prefs) {
        int mask=prefs.getInt("rewardMask",15);
        ArrayList<String> result=new ArrayList<>();
        for (int i=0;i<NAMES.length;i++) if ((mask & (1<<i))!=0) result.add(NAMES[i]);
        return result;
    }

    static String summary(SharedPreferences prefs) {
        ArrayList<String> rows=chosen(prefs);
        if (rows.size()==NAMES.length) return "全领 · 每日、限定、邮箱、活动";
        return rows.isEmpty() ? "选择允许领取的任务和礼物" : String.join(" · ",rows);
    }

    static void settings(MainActivity host) {
        SharedPreferences prefs=host.getSharedPreferences("plan",0);
        int[] mask={prefs.getInt("rewardMask",15)};
        boolean[] flags=new boolean[NAMES.length];
        for (int i=0;i<flags.length;i++) flags[i]=(mask[0]&(1<<i))!=0;
        new AlertDialog.Builder(host).setTitle("领取范围 · 默认全领")
                .setMultiChoiceItems(NAMES,flags,(b,i,on)->mask[0]=on ? mask[0]|(1<<i) : mask[0]&~(1<<i))
                .setPositiveButton("保存",(b,w)->{
                    if (host.canEditScenario()) {prefs.edit().putInt("rewardMask",mask[0]).apply();host.render();}
                }).setNegativeButton("取消",null).show();
    }

}
