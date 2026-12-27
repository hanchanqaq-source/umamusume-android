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
    private final TextView why,summary,rule,end,legend,stage,recap,live,scope,pause,receipt;
    private final UraChart chart;
    private final Button go,history,minus,plus,copy,change;
    private final TextView heading,role,growth;
    private final ImageView portrait;
    private final Strip path,course,mode,stats,pace,focus,rest,risk;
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
        path=new Strip(page,new String[]{"单局培育","已保存的计划"},10,i->select(i==0));
        pilot=stack(page);other=stack(page);
        LinearLayout hero=h.card(pilot,WHITE);
        heading=h.theme.heading(hero,RaceTheme.TRAIN,"种马  ·  耐力与技能因子","");
        LinearLayout guide=h.theme.body(hero);
        LinearLayout top=h.row(guide,0);
        portrait=new ImageView(h);
        portrait.setOnClickListener(v->chooseRunner());
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(portrait,h.dp(45),h.dp(49));
        LinearLayout info=new LinearLayout(h);
        info.setOrientation(LinearLayout.VERTICAL);
        top.addView(info,h.weighted(9));
        role=h.label(info,"",14,INK,true,0);
        growth=h.label(info,"",12,MUTED,false,3);
        change=h.button("换马",GREEN,PALE,v->chooseRunner());
        top.addView(change,h.dp(68),h.dp(40));
        course=new Strip(guide,new String[]{"普通 URA","机械 · 试跑"},8,this::chooseScenario);
        live=h.label(guide,"",13,MUTED,false,7);
        go=h.action("启动普通 URA",RaceTheme.TRAIN,true,v->start.run());
        go.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_play,0,0,0);
        go.setPadding(h.dp(14),0,h.dp(32),0);
        guide.addView(go,h.full(9));
        pause=h.label(guide,"",13,0xff805016,false,10);
        pause.setBackground(h.shape(0xfffff3da,12));
        pause.setPadding(h.dp(12),h.dp(9),h.dp(12),h.dp(9));
        pause.setVisibility(View.GONE);
        receipt=h.label(guide,"",13,GREEN,true,9);
        receipt.setBackground(h.shape(PALE,12));
        receipt.setPadding(h.dp(12),h.dp(9),h.dp(12),h.dp(9));
        receipt.setLineSpacing(h.dp(3),1f);
        receipt.setOnClickListener(v->{
            if(!latest.isEmpty())showRound(latest,new UraRecap(latest,settings.profile));
        });
        receipt.setVisibility(View.GONE);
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
        h.label(detail,"自动模式从本人马库配双亲，优先耐力三星和前列技能。开局核对相性◎。从完整牌组中优先选 2 速、2 耐、1 力、1 智。",14,MUTED,false,6);
        detail.addView(h.button("查看推荐双亲与 9 项目标技能",GREEN,PALE,v->lineup()),h.full(9));
        LinearLayout result=h.card(pilot,WHITE);
        h.label(result,"这匹马的近期结果",17,INK,true,0);
        recap=h.label(result,"",14,MUTED,false,6);
        history=h.button("最近五局 · 看学会了什么",GREEN,PALE,v->history());
        result.addView(history,h.full(8));
        result.addView(h.button("按角色和剧本比较自动局",GREEN,PALE,v->compare()),h.full(8));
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
    private void chooseScenario(int option) {
        if(locked())return;
        UraScenario next=option==0?UraScenario.NORMAL:UraScenario.MECHA;
        if(next==UraSettings.scenario(p))return;
        p.edit().putString("scenario",next.id).apply();
        refresh(UraSettings.selected(p),p.getInt("finished",0),false);
    }
    private void chooseRunner() {
        if(locked())return;
        ScrollView scroll=new ScrollView(h);
        LinearLayout list=new LinearLayout(h);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(h.dp(16),h.dp(10),h.dp(16),h.dp(12));
        scroll.addView(list,-1,WRAP_CONTENT);
        h.label(list,"以游戏里可选的衣装为准。换马后会切换目标技能和自动曲线，DIY 数值保留。新角色的专属目标仍在测试。",13,MUTED,false,0);
        AlertDialog dialog=new AlertDialog.Builder(h).setTitle(UraScenario.display(UraSettings.scenario(p))+" · 选择种马")
                .setView(scroll).setNegativeButton("取消",null).create();
        for(UraProfile profile:UraProfile.values()) {
            boolean current=profile==UraSettings.selected(p);
            LinearLayout row=h.row(list,9);
            row.setPadding(h.dp(9),h.dp(9),h.dp(9),h.dp(9));
            row.setBackground(h.shape(current?0xffd8eee8:0xfff4f6f6,13));
            row.setGravity(Gravity.CENTER_VERTICAL);
            ImageView face=new ImageView(h);
            h.runners.dailyPortrait(profile.label(),face);
            row.addView(face,h.dp(45),h.dp(49));
            LinearLayout info=new LinearLayout(h);
            info.setOrientation(LinearLayout.VERTICAL);
            row.addView(info,h.weighted(9));
            h.label(info,profile.label(),15,current?GREEN:INK,true,0);
            h.label(info,"前列"+profile.distance+" · "+profile.bonus,12,MUTED,false,4);
            // h.label normally fills its parent. In a horizontal row that
            // starves the weighted text column and wraps it one glyph at a time.
            if(current) {
                TextView badge=h.label(row,"已选",11,GREEN,true,0);
                LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT);
                bp.setMarginStart(h.dp(4));
                badge.setLayoutParams(bp);
                badge.setSingleLine(true);
                badge.setGravity(Gravity.CENTER);
                badge.setPadding(h.dp(6),h.dp(4),h.dp(6),h.dp(4));
                badge.setBackground(h.shape(0xfff6fffc,8));
                row.setSelected(true);
            }
            row.setOnClickListener(v->{
                if(!locked()) {
                    p.edit().putString("edition",profile.id).apply();
                    shown=-1;
                    refresh(profile,p.getInt("finished",0),false);
                }
                dialog.dismiss();
            });
        }
        dialog.show();
    }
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
        UraProfile profile=UraSettings.selected(p);
        UraScenario scenario=UraSettings.scenario(p);
        String name=UraScenario.display(scenario);
        go.setEnabled(choosing && connected && profile!=null && scenario!=null);
        go.setAlpha(go.isEnabled()?1f:.7f);
        update(go,running?"正在育成 · 已执行 "+actions+" 步":started?"继续本局 · 不重复开局":"启动"+name);
        String key=UraProgress.scope(profile,scenario,started,p.getLong("sent",0));
        String note=!running && !key.isEmpty() && key.equals(p.getString("pauseScope",""))?
                p.getString("pauseReason",""):"";
        update(pause,note);
        pause.setVisibility(note.isEmpty()?View.GONE:View.VISIBLE);
        update(live,running?status:started?"本局已锁定"+name+"，请先回到游戏存档。":
                (scenario==UraScenario.MECHA?"机械仍在实测，遇到未识别的调整页会暂停。\n":"")+
                "单局 15 或 30 TP · 不自动补体或重抽");
        update(scope,"本局使用"+name+"，不执行日常。另一个入口保留「"+saved+"」计划。");
        int done=p.getInt("finished",0);
        boolean lock=started || !choosing;
        if(settings==null || settings.profile!=profile || settings.scenario!=scenario || shown!=done || lastLock!=lock)
            refresh(profile,done,lock);
        receipt.setVisibility(choosing && !running && !started && note.isEmpty() && receipt.length()>0?
                View.VISIBLE:View.GONE);
    }
    private void refresh(UraProfile profile,int done,boolean lock) {
            lastLock=lock;shown=done;
            UraScenario scenario=UraSettings.scenario(p);
            course.show(scenario==null?-1:scenario.ordinal(),!lock);
            change.setEnabled(!lock);portrait.setEnabled(!lock);
            update(heading,profile==null?"请重新选择角色":profile.label());
            update(role,profile==null?"角色待核对":"前列"+profile.distance+" · 主耐力");
            update(growth,profile==null?"":profile.bonus);
            h.runners.dailyPortrait(profile==null?"":profile.label(),portrait);
            recommended=profile==null?UraPolicy.DEFAULT:profile.automatic(UraSettings.recent(p,profile),scenario);
            history.setVisibility(done>0?View.VISIBLE:View.GONE);
            latest="";
            List<UraRecap> automatic=new ArrayList<>();
            for(int i=done-1;i>=Math.max(0,done-5);i--) {
                if(profile==null || UraSettings.edition(p,i%5)!=profile || UraSettings.round(p,i%5)!=scenario)continue;
                String row=p.getString("round"+i%5,"");
                if(latest.isEmpty())latest=row;
                if(!row.isEmpty() && p.getBoolean("roundAuto"+i%5,!row.contains("\n练法 · 自己设置")))
                    automatic.add(new UraRecap(row,profile));
            }
            chart.history(latest);
            UraRecap last=new UraRecap(latest,profile);
            int slot=(done-1)%5;
            boolean newest=done>0 && profile!=null && scenario!=null &&
                    UraSettings.edition(p,slot)==profile && UraSettings.round(p,slot)==scenario &&
                    latest.equals(p.getString("round"+slot,""));
            update(receipt,newest?last.receipt():"");
            update(recap,latest.isEmpty()?"最近五局中还没有这匹马在该剧本的结算。":last.title+
                    "\n蓝因子　"+last.blue+"\n目标白　"+last.targets+"\n\n"+UraRecap.goals(automatic));
            draw();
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
        UraProfile profile=UraSettings.selected(p);
        if(profile==null)return;
        show("前列"+profile.distance+" · 双亲与技能",UraLineup.suggest(h.hall,profile)+
                "\n\n自动模式从选马页核对角色后，在本人列表按评分找人，核对衣装、本体蓝因子和目标白因子，不租借。列表需关闭筛选和显示因子，按登记日期升序。没有可核对的推荐组合或排序不符时优先保留原相性◎编组。更换后缺回执会在扣 TP 前暂停。DIY 沿用原编组规则。"+
                "\n\n支援卡比较已存的完整牌组，兼顾耐力、目标技能提示和等级。整组隐藏等级时，只接受六张均能核实卡名和版本的满突 SSR，确认页再核对一次。满突不等于满级。跨组搭配只作建议，不覆盖你的编组。"+
                "\n\n前列优先\n"+SkillPlan.CORE[1]+"\n\n"+profile.distance+"优先\n"+SkillPlan.distance(profile.mask)+
                "\n\n通用\n彎道靈巧○、直線靈巧、豎起尾巴"+
                "\n\n赛前优先保证续航，技能点有余才补其他技能。只有结算时读到的技能白因子才计入育种结果。",null);
    }
    private void compare() {
        StringBuilder text=new StringBuilder();
        for(UraProfile profile:UraProfile.values())for(UraScenario scenario:UraScenario.values()) {
            UraSeries series=new UraSeries(profile,UraSettings.series(p,profile,scenario),scenario);
            if(series.n==0)continue;
            text.append(profile.label()).append(" · ").append(scenario.label).append(" · 前列").append(profile.distance)
                .append('\n').append(series.detail()).append("\n\n");
        }
        if(text.length()==0)text.append("还没有自动局的结算。\n\n");
        text.append("每个衣装在每个剧本分别保留最近 ").append(UraSeries.LIMIT)
            .append(" 局自动记录。用时从确认开局到返回主页，包含暂停和接管，超过一天的记录不算用时。\n\n")
            .append("目标白只算结算时读到的技能白因子。各角色的目标技能可能不同，少量样本不能说明出货率。");
        show("分角色和剧本对比",text.toString(),null);
    }
    private void history() {
        List<String> labels=new ArrayList<>(),traces=new ArrayList<>();
        List<UraRecap> recaps=new ArrayList<>();
        int done=p.getInt("finished",0);
        for(int i=done-1;i>=Math.max(0,done-5);i--) {
            String entry=p.getString("round"+i%5,"");
            if(entry.isEmpty())continue;
            UraProfile profile=UraSettings.edition(p,i%5);
            UraRecap r=new UraRecap(entry,profile);
            recaps.add(r);
            labels.add((profile==null?"角色待核对":profile.label())+" · "+UraScenario.display(UraSettings.round(p,i%5))+
                    " · "+entry.substring(0,Math.min(entry.length(),11))+"\n"+r.title+"\n蓝因子 · "+r.blue+
                    (r.red.isEmpty()?"":"　红 · "+r.red)+"\n目标白 · "+r.targets+(r.staminaThree && r.goalWhite?"　双目标达成":""));
            traces.add(entry);
        }
        new AlertDialog.Builder(h).setTitle("单局培育 · 最近五局")
            .setItems(labels.toArray(new String[0]),(d,i)->showRound(traces.get(i),recaps.get(i)))
            .setPositiveButton("关闭",null).show();
    }
    private void showRound(String entry,UraRecap r) {
        show(r.title,(r.timing.isEmpty()?"":r.timing+"\n\n")+
                        (r.strategy.isEmpty()?"":r.strategy+"\n\n")+r.choices+
                        "\n\n蓝因子　"+r.blue+
                        (r.red.isEmpty()?"":"\n红因子　"+r.red+
                                (r.red.endsWith("3 星")?"\n可按适性另行复核，不计入耐力三星和目标白。":""))+
                        "\n\n学会的目标技能\n"+r.learned+
                        "\n\n结算时的目标白因子\n"+r.targets+
                        (r.other.isEmpty()?"":"\n\n其他适配技能白因子（不计入目标）\n"+r.other)+
                        "\n\n学到技能仍可能没有对应的白因子。"+
                        (r.lineup.isEmpty()?"":"\n\n本局双亲和支援卡\n"+r.lineup)+
                        (r.scans.isEmpty()?"":"\n\n技能计划与回查\n"+r.scans),
                        ()->show("本局记录",UraReview.forDisplay(entry),null));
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
