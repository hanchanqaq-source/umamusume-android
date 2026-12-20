package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import java.util.ArrayList;
import static io.github.umafarm.local.RewardPolicy.*;

final class RewardDialog {
    private static ArrayList<String> chosen(SharedPreferences prefs) {
        int mask=prefs.getInt("rewardMask",0);
        ArrayList<String> result=new ArrayList<>();
        for (int i=0;i<NAMES.length;i++) if ((mask & (1<<i))!=0) result.add(NAMES[i]);
        return result;
    }

    static String summary(SharedPreferences prefs) {
        ArrayList<String> rows=chosen(prefs);
        return rows.isEmpty() ? "选择允许领取的任务和礼物" : String.join(" · ",rows);
    }

    static void settings(MainActivity host) {
        SharedPreferences prefs=host.getSharedPreferences("plan",0);
        int[] mask={prefs.getInt("rewardMask",0)};
        boolean[] flags=new boolean[NAMES.length];
        for (int i=0;i<flags.length;i++) flags[i]=(mask[0]&(1<<i))!=0;
        new AlertDialog.Builder(host).setTitle("允许领取的页面")
                .setMultiChoiceItems(NAMES,flags,(b,i,on)->mask[0]=on ? mask[0]|(1<<i) : mask[0]&~(1<<i))
                .setPositiveButton("保存",(b,w)->{
                    if (host.canEditScenario()) {prefs.edit().putInt("rewardMask",mask[0]).apply();host.render();}
                }).setNegativeButton("取消",null).show();
    }

    static void launch(MainActivity host) {
        SharedPreferences prefs=host.getSharedPreferences("plan",0);
        ArrayList<String> rows=chosen(prefs);
        if (rows.isEmpty()) {settings(host);return;}
        new AlertDialog.Builder(host).setTitle("你已打开哪个领奖页？")
                .setItems(rows.toArray(new String[0]),(d,i)->{
                    String label=rows.get(i);
                    String mode=MODES[java.util.Arrays.asList(NAMES).indexOf(label)];
                    new AlertDialog.Builder(host).setTitle(label+" · 领取测试")
                            .setMessage("请先在游戏里打开对应页。仅支持 720 × 1280。两次读到相同标题、目标页和全部领取按钮后，自动点一次，可能领走该页全部奖励。不会切页、转移或消费。此功能还没经过游戏实测，请留意结果。")
                            .setNegativeButton("取消",null).setPositiveButton("确认领取一次",(b,w)->{
                                if (enabled(mode,prefs.getInt("rewardMask",0))) host.start(mode);
                            }).show();
                }).setNegativeButton("返回",null).show();
    }
}
