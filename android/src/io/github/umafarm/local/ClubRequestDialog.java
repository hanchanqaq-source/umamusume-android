package io.github.umafarm.local;

import android.content.Context;
import java.util.List;

/** Choose one exact item. The retired inventory and sorting preferences are left untouched. */
final class ClubRequestDialog {
    static String selected(Context context) {
        String item=context.getSharedPreferences("club_request",0).getString("preferred","").trim();
        return valid(item) ? item : "";
    }

    static boolean valid(String item) {
        return !TourPlan.DREAM.equals(item) && TourPlan.icon(item)>0;
    }

    static String summary(MainActivity host) {
        String item=selected(host);
        return item.isEmpty() ? "选一种运动鞋或锦旗" : item+" · 每天最多请求一次";
    }

    static void show(MainActivity host) {
        List<String> names=TourPlan.items();
        names.remove(TourPlan.DREAM);
        String old=selected(host);
        java.util.List<String> labels=new java.util.ArrayList<>();
        int[] ids=new int[names.size()];
        for (String name : names) {
            ids[labels.size()]=TourPlan.icon(name);
            labels.add(name.equals(old) ? "✓  "+name : name);
        }
        ItemIcons.choose(host,"社团 · 选择请求道具",labels,ids,index->{
            if (!host.canEditScenario()) return;
            host.getSharedPreferences("club_request",0).edit().putString("preferred",names.get(index)).apply();
            host.render();
        });
    }
}
