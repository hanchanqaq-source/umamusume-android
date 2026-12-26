package io.github.umafarm.local;

import android.app.AlertDialog;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import io.github.umafarm.local.ArenaLineup.Pick;
import static io.github.umafarm.local.MainActivity.*;

final class ArenaTeams {
    private static final String[] NOTES={
        "短距离先看起跑和加速，核对技能所需的直线、弯道和跑法。",
        "一哩兼顾中盘速度与末段加速，留意发动时的位置条件。",
        "中距离看中盘能否跟上，再查终盘加速和耐力。",
        "长距离要再看耐力与回复技能。马库快照没有体力预估，别只看评价分。",
        "沙地按一哩估算。先核对实际距离，再查沙地与一哩技能。"};

    static void show(MainActivity host) {
        show(host,false);
    }

    static List<Pick> pool(MainActivity host,String rows) {
        return host.hall.competition(rows,host.getSharedPreferences("arena_roles",0).getAll());
    }

    private static void tag(MainActivity host,int g,Pick p,AlertDialog overview,AlertDialog options) {
        android.content.SharedPreferences marks=host.getSharedPreferences("arena_roles",0);
        String key=HallBook.raceKey(p);
        String[] labels={"优先上场  ·  大赛主力","缺人补位  ·  大赛替补","恢复原有设置"};
        new AlertDialog.Builder(host).setTitle(p.serial+"  ·  "+p.role+"  ·  "+ArenaLineup.GROUPS[g])
                .setItems(labels,(which,i)->{
                    if (i==2) marks.edit().remove(key).apply();
                    else marks.edit().putString(key,(i==0?"3:":"4:")+g).apply();
                    if (options!=null) options.dismiss();
                    if (overview!=null) overview.dismiss();
                    show(host);
                }).setNegativeButton("取消",null).show();
    }

    private static void show(MainActivity host,boolean saved) {
        RegisteredTeam registration=host.registered;
        final boolean current=saved && registration!=null;
        ArenaForm form=current?host.arenaForm:null;
        List<Pick> pool=pool(host,host.getSharedPreferences("stable_filter",0).getString("rows",""));
        if (pool.isEmpty()) {
            for (RunnerCatalog.Entry e : host.runners.owned())
                pool.add(new Pick(e.name,e.fullName,host.runners.traits(e.fullName),host.runners.grade(e.fullName)));
            new AlertDialog.Builder(host).setTitle("暂无殿堂记录 · 只看培育人选")
                    .setItems(ArenaLineup.GROUPS,(d,g)->candidates(host,pool,g,null,null))
                    .setNegativeButton("返回",null).show();
            return;
        }
        Pick[] team=ArenaLineup.arrange(pool);
        int filled=0;
        for (Pick member:team) if (member!=null) filled++;
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(host.dp(12),0,host.dp(12),host.dp(10));
        scroll.addView(list);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle(current?"已登记阵容  ·  "+registration.total:
                        "配队建议  ·  "+filled+" / 15")
                .setView(scroll).setNegativeButton("关闭",null)
                .setNeutralButton("怎么打？",null).create();
        String date=host.hallModified>0?String.format(Locale.CHINA,"%tF  ·  ",host.hallModified):"";
        if (registration!=null) {
            LinearLayout modes=host.row(list,6);
            modes.addView(host.action("一键配队",RaceTheme.DAILY,!current,v->{
                if (current) {dialog.dismiss();show(host,false);}
            }),host.weighted(0));
            modes.addView(host.action("已登记阵容",RaceTheme.DAILY,current,v->{
                if (!current) {dialog.dismiss();show(host,true);}
            }),host.weighted(6));
        }
        host.label(list,current?"上次游戏核对  ·  "+registration.date:
                "本机快照  ·  "+date+pool.size()+" 条记录",14,INK,true,6);
        host.label(list,current?(form==null?"按游戏里的顺序显示。点头像核对衣装、跑法和个体。重新编组后需更新记录。":
                "这套阵容已核对 "+form.rounds+" 轮。标题显示各组胜率，头像下是个人夺冠次数。点头像看前三名次数。"):
                "已按五组适性和登记用途配队。左侧是建议王牌，点头像看理由。本机建议不会直接换掉游戏里的队伍。",13,MUTED,false,3);
        for (int i=0;i<ArenaLineup.GROUPS.length;i++) {
            final int g=i;
            int page=new int[]{0,1,2,3,0}[i];
            LinearLayout box=host.card(list,RaceTheme.LIGHT[page]);
            box.setPadding(host.dp(5),0,host.dp(5),host.dp(6));
            LinearLayout header=host.row(box,0);
            String stat=form==null?(g==4?" · 按一哩估算":""):
                    "  ·  "+String.format(Locale.CHINA,"%.1f%%",form.wins[g]*100.0/form.rounds);
            TextView title=host.label(header,ArenaLineup.GROUPS[g]+stat,16,RaceTheme.INK[page],true,0);
            title.setAccessibilityHeading(true);
            title.setLayoutParams(host.weighted(6));
            Button more=host.button("备选  ›",RaceTheme.INK[page],0,v->candidates(host,pool,g,team,dialog));
            more.setContentDescription(ArenaLineup.GROUPS[g]+"备选与技能");
            more.setMinWidth(0);more.setMinHeight(host.dp(42));
            more.setTextSize(14);
            header.addView(more);
            LinearLayout group=host.row(box,0);
            group.setBaselineAligned(false);
            for (int j=0;j<3;j++) {
                Pick member=team[3*g+j];
                RegisteredTeam.Slot actual=current?registration.slots[g*3+j]:null;
                LinearLayout cell=new LinearLayout(host);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(host.dp(2),host.dp(6),host.dp(2),host.dp(6));
                LinearLayout.LayoutParams params=host.weighted(j==0?0:4);
                params.height=LinearLayout.LayoutParams.MATCH_PARENT;
                group.addView(cell,params);
                android.graphics.drawable.GradientDrawable bg=host.shape(WHITE,12);
                if (j==0 && (member!=null || current)) bg.setStroke(host.dp(2),0xffffc24c);
                cell.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22083565),bg,null));
                if (member==null && !current) {
                    center(host,cell,"待补位",MUTED,14);
                    center(host,cell,"查看候选",RaceTheme.INK[page],12);
                    cell.setOnClickListener(v->candidates(host,pool,g,team,dialog));
                    continue;
                }
                ImageView icon=new ImageView(host);
                host.runners.dailyPortrait(current?actual.name:member.name,icon);
                cell.addView(icon,host.dp(46),host.dp(50));
                if (current) {
                    center(host,cell,actual.role,INK,13);
                    String detail=actual.candidates.size()==1?String.valueOf(actual.candidates.get(0).rating):"待核对";
                    center(host,cell,(j==0?"★ ":"")+actual.style+" "+detail,RaceTheme.INK[page],12);
                    String races=form==null?"":"夺冠 "+form.first[actual.index]+" 次";
                    if (form!=null) center(host,cell,races,INK,12);
                    cell.setContentDescription(actual.name+" "+actual.style+" "+detail+" "+races+"，查看登记详情");
                    cell.setFocusable(true);
                    cell.setOnClickListener(v->registeredDetail(host,actual));
                    continue;
                }
                center(host,cell,member.role,INK,13);
                String tactic=SkillGroups.NAMES[member.style()];
                center(host,cell,(j==0?"★ ":"")+tactic+" "+member.rating,RaceTheme.INK[page],12);
                if (member.fallback(g)) center(host,cell,"B 适性补位",0xff95430b,12);
                cell.setContentDescription((j==0?"王牌 ":"")+member.name+" "+tactic+" "+member.rating+" 分，查看推荐理由");
                cell.setFocusable(true);
                cell.setOnClickListener(v->explain(host,g,member,dialog));
            }
        }
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->guide(host));
    }

    private static void center(MainActivity host,LinearLayout cell,String value,int color,int size) {
        host.label(cell,value,size,color,true,1).setGravity(Gravity.CENTER);
    }

    private static void registeredDetail(MainActivity host,RegisteredTeam.Slot slot) {
        StringBuilder text=new StringBuilder(slot.gradeSummary).append("\n");
        ArenaForm f=host.arenaForm;
        if (f!=null) {
            int i=slot.index;
            int podium=f.first[i]+f.second[i]+f.third[i];
            text.append("\n本次记录  ·  ").append(f.rounds).append(" 轮\n")
                    .append(ArenaLineup.GROUPS[i/3]).append("组赢了 ").append(f.wins[i/3]).append(" 场\n")
                    .append("这个位置进入前三 ").append(podium).append(" 次\n")
                    .append("冠军 ").append(f.first[i]).append("　亚军 ").append(f.second[i])
                    .append("　季军 ").append(f.third[i]).append("\n");
        }
        if (slot.candidates.size()>1)
            text.append("\n同衣装、同等级的记录不止一条。按位置统计，以下候选都已保护，请在游戏里按评价核对。\n");
        for (Pick p:slot.candidates)
            text.append("\n").append(p.serial).append("  ·  ").append(p.rating).append(" 分  ·  ").append(host.hall.mark(p));
        text.append("\n\n").append(NOTES[slot.index/3]);
        new AlertDialog.Builder(host).setTitle(slot.name).setMessage(text)
                .setPositiveButton("返回阵容",null).show();
    }

    private static void explain(MainActivity host,int g,Pick member,AlertDialog dialog) {
        List<String> skills=member.matchedSkills(g);
        String detail=skills.isEmpty()?"暂无可核对的匹配技能":String.join("、",skills);
        new AlertDialog.Builder(host).setTitle(member.name)
                .setMessage(member.serial+"  ·  评价 "+member.rating+"\n"+member.grades(g)+
                        "\n"+host.hall.mark(member)+(member.raceIcon==3?" · 大赛主力":member.raceIcon==4?" · 大赛替补":"")+
                        (member.fallback(g)?"\n场地或距离为 B，仅在缺人时补位。":"\n场地、距离均为 A 或 S。")+
                        "\n\n匹配已学技能  ·  "+skills.size()+" 项\n"+detail+
                        "\n\n"+NOTES[g]+
                        "\n\n只统计快照里能对上跑法、距离、场地或通用清单的技能，实际发动还要满足比赛条件。\n\n本机标记只影响配队建议和马库保护，不会改变游戏收藏。")
                .setNeutralButton("本机标记",(d,i)->tag(host,g,member,dialog,null))
                .setPositiveButton("返回阵容",null).show();
    }

    private static void guide(MainActivity host) {
        DailyChecklist day=host.jobsEditor.read();
        String settings=host.jobsEditor.description(DailyChecklist.ARENA,day);
        new AlertDialog.Builder(host).setTitle("怎么打竞技场")
                .setMessage("1　按五组手动编组\n在游戏的队伍竞技场编辑队伍。按头像、衣装和评价分找马，再设好每匹的跑法。每组第一位放王牌。沙地按一哩估算。\n\n"+
                        "2　先看适性和技能\n五组同角色只上一次。场地与距离优先 A、S，缺人才用 B，跑法至少 B。再看登记的大赛用途、评价和已学技能。普通收藏标记不代表主力，种马的白因子不计入。\n\n"+
                        "3　回日常参赛\n勾选竞技场，再点「只做一项」选竞技场。助手会使用游戏里已保存的队伍。\n\n"+
                        "当前设置 · "+(day.selected(DailyChecklist.ARENA)?"已勾选":"未勾选")+"\n"+settings)
                .setPositiveButton("返回阵容",null).show();
    }

    private static void candidates(MainActivity host,List<Pick> all,int g,Pick[] team,AlertDialog overview) {
        List<Pick> pool=new ArrayList<>(all);
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(1);
        list.setPadding(host.dp(16),0,host.dp(16),host.dp(16));
        scroll.addView(list);
        boolean trained=team!=null;
        List<Pick> starters=trained?Arrays.asList(team).subList(g*3,g*3+3):java.util.Collections.emptyList();
        host.label(list,trained ? "点头像可起草培育计划。用本机标记把这匹马留给当前组，标记主力或替补后会重排五组。不会修改游戏收藏或实际阵容。" :
                "按已拥有版本的初始适性排序，场地、距离和跑法至少 B。点头像起草培育计划，保留游戏现有编组。",14,MUTED,false,8);
        int distance=g==4 ? 1 : g;
        host.label(list,(g==4 ? "沙地按一哩估算，先确认赛道。\n" : "")+
                "距离技能 · "+SkillPlan.distance(1<<distance),15,GREEN,true,8);
        pool.removeIf(row->row.score(g)==0);
        pool.sort((a,b)->{
            int first=Boolean.compare(starters.contains(b),starters.contains(a));
            return trained && first!=0 ? first : ArenaLineup.compare(a,b,g);
        });
        AlertDialog.Builder builder=new AlertDialog.Builder(host).setTitle(ArenaLineup.GROUPS[g]+" · 选马与技能")
                .setView(scroll).setNegativeButton(trained?"返回阵容":"返回",null);
        if (!trained) builder.setNeutralButton("换项目",(d,w)->show(host));
        AlertDialog dialog=builder.create();
        for (ArenaLineup.Pick row:pool) {
            LinearLayout card=ScenarioDialog.tile(host,list,0xffeaf4ee,false);
            Button choose=host.button("",INK,WHITE,v->{
                if (host.canEditScenario()) {
                    dialog.dismiss();
                    if (overview!=null) overview.dismiss();
                    ScenarioDialog.forArena(host,row,g);
                } else host.message("当前计划已锁定，请结束后再起草。");
            });
            host.runners.display(choose,row.name);
            choose.setText((trained ? (starters.contains(row) ? "首选" : "备选")+" · "+row.serial+" · "+row.rating+" 分\n" : "")+
                    row.name+"\n"+row.grades(g)+(trained ? "\n已学技能匹配 "+row.matches(g)+" 项" : ""));
            choose.setTextSize(14);
            card.addView(choose,host.full(0));
            if (trained) {
                String mark=row.raceIcon==3?"大赛主力":row.raceIcon==4?"大赛替补":"未指定";
                card.addView(host.action("本机标记  ·  "+mark+"  ›",RaceTheme.DAILY,false,
                        v->tag(host,g,row,overview,dialog)),host.full(5));
            }
            if (trained && !starters.contains(row)) {
                for (int i=0;i<team.length;i++) if (team[i]!=null &&
                        ParentPair.key(team[i].role).equals(ParentPair.key(row.role))) {
                    host.label(card,"同角色已排在"+ArenaLineup.GROUPS[i/3]+"，替换时先腾出原位。",13,0xff914619,false,5);
                    break;
                }
            }
            if (trained && row.matches(g)>0)
                host.label(card,"已学匹配 · "+String.join("、",row.matchedSkills(g)),13,INK,false,6);
            host.label(card,SkillPlan.CORE[row.style()],14,GREEN,true,7);
            host.label(card,SkillPlan.NOTES[row.style()],13,MUTED,false,3);
        }
        if (pool.isEmpty()) host.label(list,"暂无合适候选。可先更新持有名单或换个项目。",14,MUTED,false,8);
        dialog.show();
    }
}
