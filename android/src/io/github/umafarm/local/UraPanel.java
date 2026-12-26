package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import static io.github.umafarm.local.MainActivity.*;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A dedicated page for the only full-career pilot. No shared settings with general takeover. */
final class UraPanel {
    private static final String[] STAT={"速度","耐力","力量","毅力","智力"};
    private final MainActivity h;
    private final SharedPreferences p;
    private final LinearLayout pilot,other,custom,controls;
    private final TextView why,summary,rule,end,legend,stage,recap,live,scope;
    private final UraChart chart;
    private final Button go,history,minus,plus,copy;
    private final Strip path,mode,stats,pace,focus,rest,risk;
    private boolean usePilot=true;
    private int index=1,shown=-1;
    private UraPolicy recommended;
    private UraSettings settings;
    private String latest="";

    private final class Strip {
        final Button[] buttons;
        int selected=-1;
        Strip(LinearLayout parent,String[] labels,int margin,IntConsumer choose) {
            LinearLayout row=h.row(parent,margin);
            row.setBackground(h.shape(0xffd8eee8,14));
            int pad=h.dp(3);
            row.setPadding(pad,pad,pad,pad);
            buttons=new Button[labels.length];
            for(int i=0;i<buttons.length;i++) {
                int at=i;
                Button b=h.button(labels[i],INK,PALE,v->choose.accept(at));
                b.setMinWidth(0);b.setMinimumWidth(0);b.setTextSize(14);
                b.setPadding(h.dp(2),h.dp(6),h.dp(2),h.dp(6));
                b.setMinHeight(h.dp(41));b.setMinimumHeight(h.dp(41));
                row.addView(b,h.weighted(i==0?0:2));buttons[i]=b;
            }
        }
        void show(int value,boolean editable) {
            for(int i=0;i<buttons.length;i++) {
                Button b=buttons[i];
                if(selected!=value) {
                    b.setSelected(i==value);
                    b.setTextColor(i==value?WHITE:INK);
                    b.setBackground(i==value?h.theme.tile(RaceTheme.TRAIN,true,11):h.shape(0,11));
                }
                b.setEnabled(editable);
            }
            selected=value;
        }
    }
    private LinearLayout stack(LinearLayout parent) {
        LinearLayout box=new LinearLayout(h);
        box.setOrientation(LinearLayout.VERTICAL);
        parent.addView(box,h.full(0));
        return box;
    }
    UraPanel(MainActivity h,LinearLayout page,Runnable start) {
        this.h=h;
        p=h.getSharedPreferences(UraSession.HISTORY,0);
        path=new Strip(page,new String[]{"小栗帽 · 普通 URA","已保存的计划"},10,i->select(i==0));
        pilot=stack(page);other=stack(page);
        LinearLayout hero=h.card(pilot,WHITE);
        h.theme.heading(hero,RaceTheme.TRAIN,"种马  ·  普通 URA","小栗帽［星光躍動］");
        LinearLayout guide=h.theme.body(hero);
        LinearLayout top=h.row(guide,0);
        ImageView portrait=new ImageView(h);
        h.runners.dailyPortrait("小栗帽［星光躍動］",portrait);
        top.addView(portrait,h.dp(45),h.dp(49));
        LinearLayout info=new LinearLayout(h);
        info.setOrientation(LinearLayout.VERTICAL);
        top.addView(info,h.weighted(9));
        h.label(info,"草地一哩 · 前列   主耐力，副智力",14,INK,true,0);
        live=h.label(info,"",13,MUTED,false,3);
        go=h.action("启动普通 URA · 15 TP",RaceTheme.TRAIN,true,v->start.run());
        go.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_play,0,0,0);
        go.setPadding(h.dp(14),0,h.dp(32),0);
        guide.addView(go,h.full(9));
        LinearLayout panel=h.card(pilot,WHITE);
        h.label(panel,"怎么练",18,INK,true,0);
        mode=new Strip(panel,new String[]{"自动调优","自己调 DIY"},9,this::changeMode);
        why=h.label(panel,"",15,GREEN,true,10);
        summary=h.label(panel,"",14,MUTED,false,5);
        LinearLayout curve=h.card(pilot,WHITE);
        h.label(curve,"属性目标",18,INK,true,0);
        h.label(curve,"点一项看进度。越往右越接近结算，线越高代表目标越高。",13,MUTED,false,4);
        stats=new Strip(curve,STAT,10,i->{index=i;draw();});
        end=h.label(curve,"",17,INK,true,12);
        controls=h.row(curve,6);
        minus=h.button("减 50",GREEN,PALE,v->adjust(-50));
        plus=h.button("加 50",GREEN,PALE,v->adjust(50));
        controls.addView(minus,h.weighted(0));controls.addView(plus,h.weighted(8));
        chart=new UraChart(h);
        curve.addView(chart,-1,h.dp(138));
        legend=h.label(curve,"",13,MUTED,false,4);
        stage=h.label(curve,"",14,INK,true,8);
        h.label(curve,"落后目标时，助手会优先补这项。曲线按约 66 次训练和休息估算，实际值也受比赛和事件影响。",13,MUTED,false,5);
        curve.addView(h.button("A、SS、UF 怎么看？",GREEN,PALE,v->guide()),h.full(10));
        custom=stack(curve);
        h.label(custom,"什么时候多练",15,INK,true,14);
        pace=new Strip(custom,new String[]{"正常","偏前期","偏后期"},6,i->set(0,i));
        h.label(custom,"改节奏会移动中间的线，五项最终目标不变。",13,MUTED,false,5);
        h.label(custom,"同等条件优先练",15,INK,true,12);
        focus=new Strip(custom,new String[]{"均衡","耐力","智力"},6,i->set(1,i));
        h.label(custom,"体力低于多少就休息",15,INK,true,12);
        rest=new Strip(custom,new String[]{"40% · 正常","50% · 早点休息"},6,i->set(2,i==0?40:50));
        h.label(custom,"能接受的最高训练失败率",15,INK,true,12);
        risk=new Strip(custom,new String[]{"0%","3%","5%"},6,i->set(3,new int[]{0,3,5}[i]));
        rule=h.label(custom,"",14,GREEN,true,9);
        copy=h.button("把自动推荐复制到 DIY",GREEN,PALE,v->save(recommended));
        custom.addView(copy,h.full(9));
        LinearLayout detail=h.card(pilot,WHITE);
        h.label(detail,"双亲、支援和技能",17,INK,true,0);
        h.label(detail,"马库推荐耐力三星和前列、一哩白因子组合。实际开局沿用相性◎的双亲。支援卡从现有整套里选，优先 2 速、2 耐、1 力、1 智。",14,MUTED,false,6);
        detail.addView(h.button("查看推荐双亲与 9 项目标技能",GREEN,PALE,v->lineup()),h.full(9));
        LinearLayout result=h.card(pilot,WHITE);
        h.label(result,"上局结果",17,INK,true,0);
        recap=h.label(result,"",14,MUTED,false,6);
        history=h.button("最近五局 · 看学会了什么",GREEN,PALE,v->history());
        result.addView(history,h.full(8));
        scope=h.label(pilot,"",13,MUTED,false,10);
        select(true);
    }
    LinearLayout saved() {return other;}
    boolean automaticPage() {return usePilot;}
    void select(boolean ura) {
        usePilot=ura;
        pilot.setVisibility(ura?View.VISIBLE:View.GONE);
        other.setVisibility(ura?View.GONE:View.VISIBLE);
        path.show(ura?0:1,true);
    }
    private boolean locked() {return !h.canEditScenario() || p.getBoolean("started",false);}
    private void changeMode(int value) {
        if(locked()) return;
        if(value==1 && !p.contains("myGoal0")) UraSettings.save(p,recommended);
        else p.edit().putBoolean("autoTune",value==0).apply();
        draw();
    }
    private void save(UraPolicy policy) {
        if(locked()) return;
        UraSettings.save(p,policy);draw();
    }
    private static int[] goals(UraPolicy a) {
        int[] result=new int[5];for(int i=0;i<5;i++) result[i]=a.goal(i);return result;
    }
    private void adjust(int amount) {
        UraPolicy a=settings.policy;
        int[] next=goals(a);next[index]+=amount;
        save(a.withGoals(next,a.pace));
    }
    private void set(int field,int value) {
        UraPolicy a=settings.policy;
        save(UraPolicy.of(field==1?value:a.focus,field==2?value:a.rest,field==3?value:a.risk)
                .withGoals(goals(a),field==0?value:a.pace));
    }
    private boolean lastLock;
    void render(boolean choosing,boolean connected,boolean running,int actions,String status,String saved) {
        boolean started=p.getBoolean("started",false);
        go.setEnabled(choosing && connected);
        go.setAlpha(go.isEnabled()?1f:.7f);
        update(go,running?"正在育成 · 已执行 "+actions+" 步":started?"继续本局 · 不重复开局":"启动普通 URA · 15 TP");
        update(live,running?status:started?"保留原设置，请先恢复游戏里的本局。":"仅一局 · 自然 TP · 不补体、不重抽");
        update(scope,"独立使用普通 URA，不执行日常。另一个入口保留「"+saved+"」计划。");
        int done=p.getInt("finished",0);
        boolean lock=started || !choosing;
        if(settings==null || shown!=done || lastLock!=lock) {
            lastLock=lock;shown=done;
            latest=done==0?"":p.getString("round"+((done-1)%5),"");
            chart.history(latest);
            recommended=UraPolicy.automatic(UraSettings.recent(p));
            history.setVisibility(done>0?View.VISIBLE:View.GONE);
            UraRecap last=new UraRecap(latest);
            List<UraRecap> automatic=new ArrayList<>();
            for(int i=done-1;i>=Math.max(0,done-5);i--) {
                String row=p.getString("round"+i%5,"");
                if(!row.isEmpty() && p.getBoolean("roundAuto"+i%5,!row.contains("\n练法 · 自己设置")))
                    automatic.add(i==done-1?last:new UraRecap(row));
            }
            update(recap,done==0?"结算后显示本体耐力三星与目标技能白因子。":last.title+
                    "\n蓝因子　"+last.blue+"\n目标白　"+last.targets+"\n\n"+UraRecap.goals(automatic));
            draw();
        }
    }
    private void draw() {
        settings=UraSettings.read(p);
        boolean edit=!locked(),auto=settings.auto;
        UraPolicy a=settings.policy;
        mode.show(auto?0:1,edit);stats.show(index,true);
        update(why,settings.why);
        update(summary,auto?a.summary():"选属性后点「加 50」或「减 50」。下方可改训练节奏和风险，改动自动保存。");
        controls.setVisibility(auto?View.GONE:View.VISIBLE);
        custom.setVisibility(auto?View.GONE:View.VISIBLE);
        pace.show(a.pace,edit);focus.show(a.focus,edit);rest.show(a.rest==40?0:1,edit);
        risk.show(a.risk==0?0:a.risk==3?1:2,edit);
        plus.setEnabled(edit && a.goal(index)<1700);minus.setEnabled(edit && a.goal(index)>300);
        copy.setEnabled(edit);
        update(rule,a.summary());
        int goal=a.goal(index);
        String diff=goal==recommended.goal(index)?"同推荐":(goal>recommended.goal(index)?"比推荐高 ":"比推荐低 ")+Math.abs(goal-recommended.goal(index));
        update(end,STAT[index]+"目标  "+goal+"  "+UraRank.stat(goal)+(auto?"":"   ·   "+diff));
        chart.plot(index,recommended,a);
        boolean changed=!auto && (a.pace!=recommended.pace || goal!=recommended.goal(index));
        update(legend,"绿线 · "+(auto?"推荐目标":"我的目标")+(changed?"   灰虚线 · 自动推荐":"")+
                (chart.last()<0?"":"   橙线 · "+chart.lastLabel()));
        update(stage,"前期 "+a.target(index,25)+"    中期 "+a.target(index,50)+"    后期 "+a.target(index,75)+
                (goal>1400?"\n可能超过这局的属性上限，请以游戏显示为准。":""));
    }
    private void guide() {
        show("属性等级和整马评分",UraRank.guide()+
                "\n\n比如耐力 1100 是这项属性达到 SS。整马评分还看其他属性和学会的技能。"+
                "\n\n想要三星蓝，先把目标属性练到 600 以上，有余力再冲 1100。最终属性种类和星数有随机性。"+
                "\n\nTP 是开局消耗，训练体力只影响局中的休息和失败率。提高属性目标不会增加开局 TP。",null);
    }
    private void lineup() {
        show("前列一哩 · 双亲与技能",UraLineup.suggest(h.hall)+
                "\n\n这是本机马库的配对建议。开局沿用游戏里相性◎的双亲，不会自动换入这两匹。同名时请按评分、本体蓝因子和技能白因子核对。实际编组见本局记录。"+
                "\n\n支援卡比较已存的完整牌组，兼顾耐力、目标技能提示和等级。未核实的卡不计技能加分。跨组搭配只作建议，不覆盖你的编组。"+
                "\n\n前列优先\n"+SkillPlan.CORE[1]+"\n\n一哩优先\n"+SkillPlan.distance(2)+
                "\n\n通用\n彎道靈巧○、直線靈巧、豎起尾巴"+
                "\n\n赛前优先保证续航，技能点有余才补其他技能。只有结算时读到的技能白因子才计入育种结果。",null);
    }
    private void history() {
        List<String> labels=new ArrayList<>(),traces=new ArrayList<>();
        int done=p.getInt("finished",0);
        for(int i=done-1;i>=Math.max(0,done-5);i--) {
            String entry=p.getString("round"+i%5,"");
            if(entry.isEmpty())continue;
            UraRecap r=new UraRecap(entry);
            labels.add(entry.substring(0,Math.min(entry.length(),11))+"    "+r.title+"\n蓝因子 · "+r.blue+
                    "\n目标白 · "+r.targets+(r.staminaThree && r.goalWhite?"　双目标达成":""));
            traces.add(entry);
        }
        new AlertDialog.Builder(h).setTitle("小栗帽 · 普通 URA")
            .setItems(labels.toArray(new String[0]),(d,i)->{
                String entry=traces.get(i);
                UraRecap r=new UraRecap(entry);
                show(r.title,(r.strategy.isEmpty()?"":r.strategy+"\n\n")+r.choices+
                        "\n\n蓝因子　"+r.blue+"\n\n学会的目标技能\n"+r.learned+
                        "\n\n结算时的目标白因子\n"+r.targets+
                        "\n\n学到技能仍可能没有对应的白因子。"+
                        (r.lineup.isEmpty()?"":"\n\n本局双亲和支援卡\n"+r.lineup)+
                        (r.scans.isEmpty()?"":"\n\n两次学习时看到的目标\n"+r.scans),
                        ()->show("本局记录",UraReview.forDisplay(entry),null));
            }).setPositiveButton("关闭",null).show();
    }
    private void show(String title,String body,Runnable more) {
        ScrollView scroll=new ScrollView(h);
        TextView t=new TextView(h);t.setText(body);t.setTextSize(15);t.setTextColor(INK);
        t.setTextIsSelectable(true);t.setLineSpacing(h.dp(3),1f);
        t.setPadding(h.dp(22),h.dp(14),h.dp(22),h.dp(14));
        scroll.addView(t,-1,WRAP_CONTENT);
        AlertDialog.Builder b=new AlertDialog.Builder(h).setTitle(title).setView(scroll).setPositiveButton("知道了",null);
        if(more!=null)b.setNeutralButton("原始记录",(d,i)->more.run());
        b.show();
    }
}
