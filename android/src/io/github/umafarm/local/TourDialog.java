package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import static io.github.umafarm.local.MainActivity.*;

final class TourDialog {
    static String summary(MainActivity host) {
        SharedPreferences p=host.getSharedPreferences("plan",0);
        java.util.List<String> choices=new java.util.ArrayList<>();
        for (int i=1;i<=3;i++) if (p.contains("tour"+i)) choices.add(i+" · "+p.getString("tour"+i,""));
        return choices.isEmpty() ? "按缺少的材料查找巡演地点" : String.join("\n",choices);
    }

    static void show(MainActivity host) {
        ScrollView scroll=new ScrollView(host);
        LinearLayout box=new LinearLayout(host);
        box.setOrientation(1);
        box.setPadding(host.dp(16),0,host.dp(16),host.dp(16));
        scroll.addView(box);
        android.widget.TextView chosen=host.label(box,summary(host),15,GREEN,true,4);
        android.widget.RadioGroup slots=new android.widget.RadioGroup(host);
        slots.setOrientation(0);
        for (int i=1;i<=3;i++) {
            android.widget.RadioButton option=new android.widget.RadioButton(host);
            option.setText("第 "+i+" 组");
            option.setId(android.view.View.generateViewId());
            slots.addView(option,host.weighted(0));
        }
        slots.check(slots.getChildAt(0).getId());
        box.addView(slots,host.full(6));
        SharedPreferences p=host.getSharedPreferences("plan",0);
        host.label(box,"按材料筛地点，或直接点地点选材料。奖励以游戏展示为准。只存路线，不派遣或消耗 TP。",14,MUTED,false,6);
        String[] filter={""};
        Button pick=host.button("全部材料 ▾",WHITE,GREEN,null);
        box.addView(pick,host.full(8));
        LinearLayout routes=new LinearLayout(host);
        routes.setOrientation(1);
        box.addView(routes,host.full(4));
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("全国巡演").setView(scroll)
                .setNegativeButton("完成",null).setNeutralButton("清空本组",null).show();
        dialog.getButton(-3).setOnClickListener(v->{
            if (!host.canEditScenario()) return;
            int slot=1+slots.indexOfChild(slots.findViewById(slots.getCheckedRadioButtonId()));
            p.edit().remove("tour"+slot).apply();
            chosen.setText(summary(host));
        });
        Runnable refresh=()->{
            routes.removeAllViews();
            pick.setText(filter[0].isEmpty() ? "全部材料 ▾" : filter[0]+" ▾");
            for (int i=0;i<TourPlan.SITES.length;i++) {
                java.util.List<String> items=TourPlan.rewards(i);
                if (!filter[0].isEmpty() && !items.contains(filter[0])) continue;
                String site=TourPlan.SITES[i];
                LinearLayout tile=ScenarioDialog.tile(host,routes,0xffeef6f2,false);
                host.label(tile,site,17,INK,true,0);
                host.label(tile,String.join(" · ",items),14,MUTED,false,4);
                tile.setClickable(true);
                tile.setOnClickListener(v->new AlertDialog.Builder(host).setTitle(site+" · 选择材料")
                        .setItems(items.toArray(new String[0]),(b,w)->{
                            if (!host.canEditScenario()) return;
                            int slot=1+slots.indexOfChild(slots.findViewById(slots.getCheckedRadioButtonId()));
                            p.edit().putString("tour"+slot,site+" · "+items.get(w)).apply();
                            chosen.setText(summary(host));
                            scroll.scrollTo(0,0);
                            host.message("已保存第 "+slot+" 组");
                            host.render();
                        }).setNegativeButton("返回",null).show());
            }
            scroll.scrollTo(0,0);
        };
        pick.setOnClickListener(v->{
            java.util.List<String> all=TourPlan.items();
            all.add(0,"全部材料");
            new AlertDialog.Builder(host).setTitle("想收集什么？").setItems(all.toArray(new String[0]),(b,w)->{
                filter[0]=w==0 ? "" : all.get(w);
                refresh.run();
            }).show();
        });
        refresh.run();
    }
}
