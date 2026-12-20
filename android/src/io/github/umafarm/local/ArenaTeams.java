package io.github.umafarm.local;

import android.app.AlertDialog;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import static io.github.umafarm.local.MainActivity.*;

final class ArenaTeams {
    static void show(MainActivity host) {
        java.util.List<ArenaLineup.Pick> pool=new java.util.ArrayList<>();
        for (RunnerCatalog.Entry e : host.runners.owned())
            pool.add(new ArenaLineup.Pick(e.name,e.fullName,host.runners.traits(e.fullName),host.runners.grade(e.fullName)));
        ArenaLineup.Pick[] lineup=ArenaLineup.arrange(pool);
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(1);
        list.setPadding(host.dp(16),0,host.dp(16),host.dp(16));
        scroll.addView(list);
        host.label(list,"从已持有的 "+pool.size()+" 个版本里分配。同角色只用一次，优先填满五组，再比场地、距离、跑法适性和星数。",14,INK,false,8);
        host.label(list,"仅推荐练谁。沙地按一哩估算，适性低于 B 留空。成品分数、技能和实际对手尚未计入。点角色可起草培育计划。",14,MUTED,false,5);
        for (int g=0;g<5;g++) {
            LinearLayout card=ScenarioDialog.tile(host,list,0xffeaf4ee,false);
            host.label(card,ArenaLineup.GROUPS[g],17,GREEN,true,0);
            int fill=0;
            final int group=g;
            for (int index=0;index<3;index++) {
                ArenaLineup.Pick row=lineup[g*3+index];
                if (row==null) continue;
                fill++;
                Button choose=host.button("",INK,WHITE,v->ScenarioDialog.forArena(host,row,group));
                host.runners.display(choose,row.name);
                choose.setText(row.name+"\n"+row.grades(g));
                choose.setTextSize(14);
                card.addView(choose,host.full(6));
            }
            if (fill<3) host.label(card,"还缺 "+(3-fill)+" 匹适合的角色",14,MUTED,false,5);
        }
        new AlertDialog.Builder(host).setTitle("竞技场 · 五组培育建议").setView(scroll).setNegativeButton("返回",null).show();
    }
}
