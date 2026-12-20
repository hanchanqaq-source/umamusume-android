package io.github.umafarm.local;

import android.app.AlertDialog;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import static io.github.umafarm.local.MainActivity.*;

final class ArenaTeams {
    static void show(MainActivity host) {
        java.util.List<ArenaLineup.Pick> pool=new java.util.ArrayList<>();
        pool.addAll(host.hall.pool());
        if (pool.isEmpty()) for (RunnerCatalog.Entry e : host.runners.owned())
            pool.add(new ArenaLineup.Pick(e.name,e.fullName,host.runners.traits(e.fullName),host.runners.grade(e.fullName)));
        new AlertDialog.Builder(host).setTitle(host.hall.entries.isEmpty() ? "竞技场 · 想练哪个项目？" : "竞技场 · 殿堂配队建议")
                .setItems(ArenaLineup.GROUPS,(d,g)->candidates(host,pool,g))
                .setNegativeButton("返回",null).show();
    }

    private static void candidates(MainActivity host,java.util.List<ArenaLineup.Pick> pool,int g) {
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(1);
        list.setPadding(host.dp(16),0,host.dp(16),host.dp(16));
        scroll.addView(list);
        boolean trained=!host.hall.entries.isEmpty();
        ArenaLineup.Pick[] team=ArenaLineup.arrange(pool);
        java.util.List<ArenaLineup.Pick> starters=java.util.Arrays.asList(team).subList(g*3,g*3+3);
        host.label(list,trained ? "五组一起排，同角色只上一次。按成品评分、适性和已学技能试配，点击可另起培育计划。游戏阵容不变。" :
                "按已拥有版本的初始适性排序，场地、距离和跑法至少 B。点头像起草培育计划，保留游戏现有编组。",14,MUTED,false,8);
        int distance=g==4 ? 1 : g;
        host.label(list,(g==4 ? "沙地按一哩估算，先确认赛道。\n" : "")+
                "距离技能 · "+SkillPlan.distance(1<<distance),15,GREEN,true,8);
        pool.removeIf(row->row.score(g)==0);
        pool.sort((a,b)->{
            int first=Boolean.compare(starters.contains(b),starters.contains(a));
            return trained && first!=0 ? first : Integer.compare(b.score(g),a.score(g));
        });
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle(ArenaLineup.GROUPS[g]+" · 选马与技能")
                .setView(scroll).setNegativeButton("返回",null).setNeutralButton("换项目",(d,w)->show(host)).create();
        for (ArenaLineup.Pick row:pool) {
            LinearLayout card=ScenarioDialog.tile(host,list,0xffeaf4ee,false);
            Button choose=host.button("",INK,WHITE,v->{
                if (host.canEditScenario()) {dialog.dismiss();ScenarioDialog.forArena(host,row,g);}
            });
            host.runners.display(choose,row.name);
            choose.setText((trained ? (starters.contains(row) ? "首选" : "备选")+" · "+row.serial+" · "+row.rating+" 分\n" : "")+
                    row.name+"\n"+row.grades(g)+(trained ? "\n已学技能匹配 "+row.matches(g)+" 项" : ""));
            choose.setTextSize(14);
            card.addView(choose,host.full(0));
            host.label(card,SkillPlan.CORE[row.style()],14,GREEN,true,7);
            host.label(card,SkillPlan.NOTES[row.style()],13,MUTED,false,3);
        }
        if (pool.isEmpty()) host.label(list,"暂无合适候选。可先更新持有名单或换个项目。",14,MUTED,false,8);
        dialog.show();
    }
}
