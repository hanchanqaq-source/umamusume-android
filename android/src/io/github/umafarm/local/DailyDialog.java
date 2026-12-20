package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import static io.github.umafarm.local.MainActivity.*;
import static io.github.umafarm.local.DailyChecklist.*;

final class DailyDialog {
    private final MainActivity host;
    private final SharedPreferences p;

    DailyDialog(MainActivity host) {
        this.host = host;
        p = host.getSharedPreferences("plan",0);
    }

    private final CheckBox[] enabled=new CheckBox[NAMES.length];
    private final android.widget.TextView[] status=new android.widget.TextView[NAMES.length];
    private final android.widget.Button[] records=new android.widget.Button[NAMES.length];
    private android.widget.TextView summary, report, following;
    private final android.widget.Button[] config=new android.widget.Button[NAMES.length];
    private final android.widget.ImageView[] icons=new android.widget.ImageView[NAMES.length];
    private final int[] artwork={1,168,34,59,58,134,58,96};
    private final int[] loaded=new int[NAMES.length];

    static DailyChecklist read(SharedPreferences p) {
        int old=p.getInt("dailyIndex",-1);
        int mask=old>=0 && old<3 ? 1<<old : 0;
        return new DailyChecklist(p.getInt("jobs",mask),p.getInt("arenaGoal",5),
                p.getInt("jobsDone",0),p.getInt("arenaRounds",0),p.getLong("jobsDay",-1),
                System.currentTimeMillis(),p.getBoolean("arenaLimited",false),false,
                0,p.getInt("arenaLimitRP",Math.min(999,p.getInt("arenaBudget",0)*(p.getBoolean("arenaLargeJelly",false) ? 5 : 1))));
    }

    DailyChecklist read() { return read(p); }

    private SharedPreferences.Editor today(DailyChecklist d) {
        return p.edit().putLong("jobsDay",d.day).putInt("jobsDone",d.done).putInt("arenaRounds",d.rounds)
                .putBoolean("arenaEmpty",d.empty).putInt("arenaRefills",d.refills);
    }

    private boolean current(DailyChecklist d) {
        if (host.canEditScenario() && d.day==read().day) return true;
        host.message("日期或运行状态已变，请重新打开");
        return false;
    }

    void completed(int i,boolean value,long day) {
        DailyChecklist d=read();
        if (day!=d.day || !current(d) || !d.selected(i) || i==ARENA) return;
        today(d).putInt("jobsDone",value ? d.done | (1<<i) : d.done & ~(1<<i)).apply();
        host.render();
    }

    private android.widget.Button start;
    private int needsChoice(DailyChecklist d) {
        if (d.pending(CLUB) && ClubRequestDialog.selected(host).isEmpty()) return CLUB;
        if (d.pending(LEGEND) && LegendTargetDialog.selected(host).isEmpty()) return LEGEND;
        if (d.pending(REWARD) && (p.getInt("rewardMask",15)&15)==0) return REWARD;
        if (d.pending(SHOP) && !p.getBoolean("shopAllCoins",false)) return SHOP;
        return -1;
    }

    boolean hasStart() {
        DailyChecklist d=read();
        return needsChoice(d)>=0 || DailyRoutine.runnable(host,p,d);
    }

    void startDaily() {
        if (!host.canEditScenario()) return;
        DailyChecklist d=read();
        if (d.next()<0) {host.message(d.mask==0 ? "先勾选想做的日常" : "今天没有未完成的项目");return;}
        int missing=needsChoice(d);
        if (missing>=0) { configure(missing);return; }
        if (!DailyRoutine.runnable(host,p,d)) {
            if (d.pending(SHOP)) configure(SHOP);
            else if (d.pending(TOUR)) configure(TOUR);
            else if (d.pending(EVENT)) configure(EVENT);
            else host.message("本日请求或参赛已尝试，不重复提交。请核对后点「记完成」。");
            return;
        }
        host.start("daily_flow");
    }

    void build(LinearLayout page) {
        LinearLayout top=host.featureCard(page);
        LinearLayout copy=host.featureHeading(top,"每日安排    /    05:00 更新进度",R.drawable.track);
        summary=host.label(copy,"",21,WHITE,true,5);
        summary.setAccessibilityHeading(true);
        following=host.label(top,"",14,0xffe2fff3,false,6);
        start=host.button("启动日常",INK,MINT,v->startDaily());
        LinearLayout run=host.row(top,10);
        LinearLayout.LayoutParams main=host.weighted(0);
        main.weight=1.7f;
        run.addView(start,main);
        run.addView(host.button("怎么运行",WHITE,0xff317769,v->guide()),host.weighted(8));
        report=host.label(top,"",13,0xffffe4a6,false,6);
        String[] actions={"选道具","选角色","活动模式","购买设置","设目标","地点与材料","领取范围","选比赛"};
        for (int i : ORDER) {
            LinearLayout tile=host.card(page,WHITE);
            tile.setPadding(host.dp(13),host.dp(9),host.dp(13),host.dp(9));
            ((LinearLayout.LayoutParams)tile.getLayoutParams()).topMargin=host.dp(9);
            final int id=i;
            LinearLayout line=host.row(tile,0);
            CheckBox toggle=enabled[i]=new CheckBox(host);
            toggle.setText(NAMES[i]);
            toggle.setTextColor(INK);
            toggle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            toggle.setTextSize(16);
            toggle.setMinHeight(host.dp(46));
            line.addView(toggle,host.weighted(0));
            toggle.setOnClickListener(v->{
                if (host.canEditScenario()) {
                    int mask=read().mask;
                    boolean on=toggle.isChecked();
                    SharedPreferences.Editor edit=p.edit().putInt("jobs",on ? mask | (1<<id) : mask & ~(1<<id));
                    if (id==SHOP) edit.putBoolean("shopAllCoins",on);
                    edit.apply();
                }
                host.render();
            });
            config[i]=host.button(actions[i],GREEN,PALE,v->configure(id));
            config[i].setTextSize(14);
            config[i].setMinHeight(host.dp(42));
            line.addView(config[i]);
            LinearLayout detail=host.row(tile,4);
            icons[i]=new android.widget.ImageView(host);
            detail.addView(icons[i],host.dp(33),host.dp(33));
            status[i]=new android.widget.TextView(host);
            status[i].setTextSize(14);
            status[i].setTextColor(MUTED);
            detail.addView(status[i],host.weighted(8));
            records[i]=host.button("",GREEN,0x00000000,v->{if (id==ARENA) ArenaTeams.show(host);else receipt(id);});
            records[i].setMinWidth(0);
            records[i].setPadding(host.dp(5),host.dp(4),host.dp(5),host.dp(4));
            records[i].setMinHeight(host.dp(42));
            records[i].setTextSize(13);
            detail.addView(records[i]);
        }
    }

    private void guide() {
        DailyChecklist d=read();
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        host.label(list,"启动前开启无障碍。启动会切到游戏，需自己打开对应页面。助手最多等待 90 秒，连续两次看清才会操作。点悬浮条可停止。",14,INK,false,4);
        String[] help={
            "打开「要求道具」，让选中的鞋或锦旗完整可见。核对列表和确认框后尝试发送一次。",
            "打开对应版本的碎片详情。只读持有数，显示升星还差多少。挑战需自己打。",
            "自己报名并进入第 5 场。助手只尝试点「觀看結果」。活动模式记录上限，补 RP 由你决定。",
            "先在购买设置开启金币全买，打开未勾选的特卖列表顶部。可能花完普通金币，不使用宝石。",
            "在助手记录目标，自己完成。活动领奖可在「任务与邮箱」中开启。",
            "按三组颜色选地点和材料，点完成保存。需在游戏里手动派遣。",
            "逐页打开已选的任务或礼物盒。识别到「全部領取」后，每页尝试一次。",
            "在游戏里选好比赛和张数。赛事、持有券、消耗和略过按钮都符合才尝试一次。不会买券。"};
        for (int i:ORDER) {
            host.label(list,NAMES[i]+" · "+(!d.selected(i) ? "已关闭" : d.complete(i) ? "今日已完成" :
                    i==EVENT || i==TOUR ? "手动" : i==LEGEND ? "只读" : i==SHOP && !p.getBoolean("shopAllCoins",false) ? "未授权" : "已开启"),
                    15,d.selected(i) ? GREEN : MUTED,true,13);
            host.label(list,help[i],14,MUTED,false,3);
        }
        host.label(list,"试用阶段请核对实际结果。点按后未识别到回执，需手动记完成。每天 05:00 只重置当日进度。",14,INK,true,16);
        new AlertDialog.Builder(host).setTitle("日常怎么运行").setView(scroll).setNegativeButton("返回",null).show();
    }

    void configure(int i) {
        if (!host.canEditScenario()) { host.message("请先结束当前任务");return; }
        switch(i) {
            case CLUB: ClubRequestDialog.show(host);break;
            case LEGEND: LegendTargetDialog.choose(host);break;
            case ARENA: arena();break;
            case EVENT: activity();break;
            case TOUR: TourDialog.show(host);break;
            case SHOP: host.shopOptions();break;
            case REWARD: RewardDialog.settings(host);break;
            case RACE: race();break;
        }
    }

    private void receipt(int i) {
        DailyChecklist d=read();
        boolean undo=d.complete(i);
        String[] done={"已发布请求","已完成挑战","","已完成特卖","已领活动奖励","已安排巡演","已领取所选奖励","已跑完竞赛"};
        new AlertDialog.Builder(host).setTitle(NAMES[i]+" · "+(undo ? "撤销今天的记录？" : "已经在游戏中完成？"))
                .setMessage(undo ? "今天会重新显示这项，游戏进度保持不变。" :
                        "仅在游戏里确实完成后登记。登记后今天将跳过这项，误记可随时撤销。")
                .setNegativeButton("返回",null).setPositiveButton(undo ? "恢复这项" : done[i],
                        (b,w)->completed(i,!undo,d.day)).show();
    }

    String description(int i,DailyChecklist d) {
        switch(i) {
            case CLUB:return ClubRequestDialog.summary(host);
            case LEGEND:return legend(host);
            case ARENA:return d.arenaStatus();
            case RACE:
                int n=p.getInt("dailyTickets",0);
                return (p.getBoolean("dailySupport",false) ? "支援 Pt · 木星盃" : "金币 · 月光賞")+
                        (n==0 ? " · 全部现有券" : " · 最多 "+n+" 次");
            case SHOP:return p.getBoolean("shopAllCoins",false) ? "普通金币整店购买，可能用尽余额" : "自动购买已关闭";
            case EVENT:
                String name=p.getString("eventMission","");
                int goal=p.getInt("eventGoal",0);
                int count=p.getLong("eventDay",-1)==d.day ? p.getInt("eventCount",0) : 0;
                return (name.isEmpty() ? "先看活动条件，再安排培育和领奖" : name) +
                        (goal==0 ? "" : count>=goal ? " · 可核对奖励" : " · 还差 "+(goal-count)+" 局")+
                        (p.getBoolean("eventSpecial",false) ? " · 特殊任务仅提示" : "");
            case TOUR:return TourDialog.summary(host);
            default:return RewardDialog.summary(p);
        }
    }

    void render(DailyChecklist d,boolean idle) {
        update(summary,d.greeting());
        update(following,d.following());
        start.setEnabled(idle && d.next()>=0);
        start.setAlpha(start.isEnabled() ? 1f : .55f);
        String message=p.getLong("dailyReportDay",-1)==d.day ? p.getString("dailyReport","") : "";
        int missing=needsChoice(d);
        String[] prompts={"先选一种鞋或锦旗","先选角色版本","","请设置是否用金币购买","","","先选领取范围",""};
        if (missing<0 && !DailyRoutine.runnable(host,p,d) && d.next()>=0) {
            update(start,d.pending(TOUR) ? "查看巡演安排" : d.pending(EVENT) ? "查看活动目标" : "核对今日记录");
        } else update(start,idle ? "启动日常" : "任务进行中");
        update(report,missing>=0 ? prompts[missing]+"，点启动可补选。" :
                message.isEmpty() ? "请打开对应游戏页。巡演派遣和活动目标需手动完成。" : "上次 · "+message);
        for (int i : ORDER) {
            boolean on=d.selected(i);
            config[i].setEnabled(idle);
            enabled[i].setEnabled(idle);
            enabled[i].setChecked(on);
            if (i==SHOP) update(enabled[i],on && !p.getBoolean("shopAllCoins",false) ? "限时特卖 · 未授权" : "特卖 · 金币全买");
            enabled[i].setTextColor(on ? INK : MUTED);
            config[i].setTextColor(on ? GREEN : MUTED);
            ((android.view.View)status[i].getParent()).setVisibility(on ? 0 : 8);
            if (!on) continue;
            int icon=artwork[i];
            if (i==CLUB) {
                int choice=TourPlan.icon(ClubRequestDialog.selected(host));
                if (choice>0) icon=choice;
            } else if (i==RACE) icon=p.getBoolean("dailySupport",false) ? 110 : 59;
            icons[i].setVisibility(i==CLUB && ClubRequestDialog.selected(host).isEmpty() ? 8 : 0);
            if (loaded[i]!=icon) {
                loaded[i]=icon;
                icons[i].setImageDrawable(ItemIcons.get(host,icon,33));
            }
            boolean sent=(i==CLUB && p.getLong("requestedDay",-1)==d.day) || (i==RACE && p.getLong("ticketsDay",-1)==d.day);
            String prefix=d.complete(i) ? "今日已完成 · " : sent ? "已尝试，请核对 · " : "";
            update(status[i],prefix+description(i,d));
            update(records[i],i==ARENA ? "五组配队" : d.complete(i) ? "撤销" : "记完成");
            records[i].setEnabled(idle);
        }
    }

    private LinearLayout form(ScrollView scroll) {
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(host.dp(18),0,host.dp(18),host.dp(12));
        scroll.addView(list);
        return list;
    }

    private CheckBox check(LinearLayout box, String title, boolean checked) {
        CheckBox c = new CheckBox(host);
        c.setText(title);
        c.setTextColor(INK);
        c.setTextSize(16);
        c.setChecked(checked);
        c.setMinHeight(host.dp(44));
        box.addView(c,host.full(0));
        return c;
    }

    private EditText number(LinearLayout line,String label,int value,int margin) {
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        line.addView(col,host.weighted(margin));
        host.label(col,label,14,MUTED,false,0);
        EditText e = new EditText(host);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setSelectAllOnFocus(true);
        e.setContentDescription(label);
        e.setText(String.valueOf(value));
        col.addView(e,host.full(0));
        return e;
    }

    private int number(EditText field,int min) {
        int value=StableFilter.number(field.getText().toString());
        if (value<min) {field.setError("请填 "+min+" 到 999");return -1;}
        return value;
    }

    private void arena() {
        DailyChecklist d=read();
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        CheckBox limited=check(list,"活动模式",d.limited);
        host.label(list,"平时只用自然 RP，不补充。活动期间可设轮数和补充提醒。",14,MUTED,false,6);
        LinearLayout extra=new LinearLayout(host);
        extra.setOrientation(1);
        list.addView(extra,host.full(8));
        LinearLayout limits=host.row(extra,0);
        EditText goal=number(limits,"最多打几轮",d.goal,0);
        EditText budget=number(limits,"最多补多少 RP",d.budget,10);
        host.label(extra,"填 0 就不补。补充需自己使用果冻。",14,MUTED,false,4);
        extra.setVisibility(d.limited ? 0 : 8);
        limited.setOnCheckedChangeListener((v,on)->extra.setVisibility(on ? 0 : 8));
        host.label(list,"目前能快进已报名的第 5 场。需要手动报名，不后台刷分。",13,MUTED,false,10);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("竞技场").setView(scroll)
                .setPositiveButton("保存",null).setNegativeButton("取消",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int target=limited.isChecked() ? number(goal,1) : d.goal;
            int cap=limited.isChecked() ? number(budget,0) : d.budget;
            if (target<0 || cap<0 || !current(d)) return;
            today(d).putBoolean("arenaLimited",limited.isChecked()).putBoolean("arenaEmpty",false)
                    .putInt("arenaGoal",target).putInt("arenaLimitRP",cap).apply();
            dialog.dismiss();
            host.render();
        });
    }

    private void race() {
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        boolean[] support={p.getBoolean("dailySupport",false)};
        android.widget.Button coins=host.button("",GREEN,PALE,null);
        android.widget.Button points=host.button("",GREEN,PALE,null);
        list.addView(coins,host.full(8));list.addView(points,host.full(8));
        ItemIcons.decorate(host,coins,59,38);ItemIcons.decorate(host,points,110,38);
        Runnable show=()->{
            for (int i=0;i<2;i++) {
                boolean active=support[0]==(i==1);
                android.widget.Button button=i==0 ? coins : points;
                button.setText((i==0 ? "金币  ·  月光賞" : "支援 Pt  ·  木星盃")+(active ? "   ✓" : ""));
                button.setBackground(host.shape(active ? GREEN : PALE,12));
                button.setTextColor(active ? WHITE : INK);
                button.setSelected(active);
            }
        };
        coins.setOnClickListener(v->{support[0]=false;show.run();});
        points.setOnClickListener(v->{support[0]=true;show.run();});
        show.run();
        int old=p.getInt("dailyTickets",0);
        CheckBox all=check(list,"用完现有每日竞赛券",old==0);
        LinearLayout limits=host.row(list,0);
        EditText amount=number(limits,"本次最多打几次",Math.max(1,old),0);
        limits.setVisibility(old==0 ? 8 : 0);
        all.setOnCheckedChangeListener((v,on)->limits.setVisibility(on ? 8 : 0));
        host.label(list,"按现有票数取较小值。请在游戏里选好赛事和张数，核对一致才尝试略过。绝不购票。",14,MUTED,false,6);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("每日竞赛").setView(scroll)
                .setPositiveButton("保存",null).setNegativeButton("取消",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int n=all.isChecked() ? 0 : number(amount,1);
            if (n<0 || !host.canEditScenario()) return;
            p.edit().putBoolean("dailySupport",support[0]).putInt("dailyTickets",n).apply();
            dialog.dismiss();
            host.render();
        });
    }

    private void activity() {
        DailyChecklist d=read();
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        host.label(list,"先填活动条件，在培育页选马、选剧本。回这里记进度，再核对并领取奖励。",14,MUTED,false,6);
        EditText name=new EditText(host);
        name.setHint("活动名和任务要求");
        name.setText(p.getString("eventMission",""));
        list.addView(name,host.full(6));
        LinearLayout counts=host.row(list,6);
        EditText goal=number(counts,"每日培育目标",p.getInt("eventGoal",0),0);
        EditText done=number(counts,"今天已完成",p.getLong("eventDay",-1)==d.day ? p.getInt("eventCount",0) : 0,10);
        DailyScanDialog.controls(host,list,DailyScanDialog.TASKS,name);
        CheckBox special=check(list,"提醒检查特殊任务",p.getBoolean("eventSpecial",false));
        host.label(list,"填 0 不限局数。先保存开关再读任务。涉及转移的任务只显示提醒，不会操作马娘。",14,MUTED,false,4);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("活动任务 · 每日计划").setView(scroll)
                .setPositiveButton("保存",null).setNegativeButton("返回",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int aim=number(goal,0), n=number(done,0);
            if (aim<0 || n<0 || !current(d)) return;
            p.edit().putString("eventMission",name.getText().toString().trim()).putBoolean("eventSpecial",special.isChecked())
                    .putLong("eventDay",d.day).putInt("eventGoal",aim).putInt("eventCount",n).apply();
            dialog.dismiss();
            host.render();
        });
    }

    static String legend(MainActivity host) {
        String name=LegendTargetDialog.selected(host);
        return name.isEmpty() ? "请选择目标角色" : name+"\n"+ShardDialog.summary(host,name);
    }
}
