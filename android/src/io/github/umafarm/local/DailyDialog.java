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
    private final android.widget.Button[] run=new android.widget.Button[NAMES.length];
    private android.widget.TextView summary, report, following;
    private final android.widget.Button[] config=new android.widget.Button[NAMES.length];
    private final android.widget.ImageView[] icons=new android.widget.ImageView[NAMES.length];
    private final int[] artwork={1,168,34,59,58,134,97};
    private final int[] loaded=new int[NAMES.length];

    static DailyChecklist read(SharedPreferences p) {
        int old=p.getInt("dailyIndex",-1);
        int mask=old>=0 && old<3 ? 1<<old : 0;
        return new DailyChecklist(p.getInt("jobs",mask),p.getInt("arenaGoal",5),
                p.getInt("jobsDone",0),p.getInt("arenaRounds",0),p.getLong("jobsDay",-1),
                System.currentTimeMillis(),p.getBoolean("arenaLimited",false),p.getBoolean("arenaEmpty",false),
                p.getInt("arenaRefills",0),p.getInt("arenaBudget",0));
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

    void build(LinearLayout page) {
        LinearLayout top=host.card(page,0xff173f36);
        android.graphics.drawable.GradientDrawable bg=(android.graphics.drawable.GradientDrawable)top.getBackground();
        bg.setColors(new int[]{0xff123d35,0xff116751});
        bg.setOrientation(android.graphics.drawable.GradientDrawable.Orientation.TL_BR);
        LinearLayout title=host.row(top,0);
        LinearLayout copy=new LinearLayout(host);
        copy.setOrientation(1);
        title.addView(copy,host.weighted(0));
        host.label(copy,"每日安排    /    05:00 更新进度",12,MINT,true,0);
        summary=host.label(copy,"",21,WHITE,true,5);
        android.widget.ImageView flag=new android.widget.ImageView(host);
        flag.setImageResource(R.drawable.track);
        title.addView(flag,host.dp(59),host.dp(56));
        following=host.label(top,"",14,0xffe2fff3,false,6);
        report=host.label(top,"",14,0xffffdf97,false,8);
        String[] actions={"选道具","选碎片","次数与补充","兑换说明","设目标","地点与材料","选奖励"};
        String[] go={"读取库存","核对碎片","快进第 5 场","只读检查","去培育","选路线","领取测试"};
        for (int i : ORDER) {
            LinearLayout tile=host.card(page,WHITE);
            tile.setPadding(host.dp(13),host.dp(10),host.dp(13),host.dp(10));
            LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)tile.getLayoutParams();
            lp.topMargin=host.dp(10);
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
                    p.edit().putInt("jobs",toggle.isChecked() ? mask | (1<<id) : mask & ~(1<<id)).apply();
                }
                host.render();
            });
            config[i]=host.button(actions[i],GREEN,PALE,v->configure(id));
            config[i].setTextSize(14);
            config[i].setMinHeight(host.dp(42));
            line.addView(config[i]);
            LinearLayout detail=host.row(tile,3);
            icons[i]=new android.widget.ImageView(host);
            detail.addView(icons[i],host.dp(37),host.dp(37));
            status[i]=new android.widget.TextView(host);
            status[i].setTextSize(14);
            status[i].setTextColor(MUTED);
            detail.addView(status[i],host.weighted(9));
            LinearLayout buttons=host.row(tile,8);
            run[i]=host.button(go[i],WHITE,GREEN,v->host.launchJob(id));
            buttons.addView(run[i],host.weighted(0));
            records[i]=host.button("",GREEN,PALE,v->{if (id==ARENA) ArenaTeams.show(host);else receipt(id);});
            buttons.addView(records[i],host.weighted(8));
            for (android.widget.Button b : new android.widget.Button[]{run[i],records[i]}) {
                b.setMinHeight(host.dp(44));
                b.setTextSize(14);
            }
        }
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
        }
    }

    private void receipt(int i) {
        DailyChecklist d=read();
        boolean undo=d.complete(i);
        String[] done={"已发布请求","已完成挑战","","已看完特卖","已领活动奖励","已安排巡演","已领取所选奖励"};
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
            case SHOP:return "仅检查当前店。花金币兑换需另行确认。";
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
        String message=p.getString("dailyReport","");
        report.setVisibility(message.isEmpty() ? 8 : 0);
        update(report,message.isEmpty() ? "" : "上次结果 · "+message);
        for (int i : ORDER) {
            boolean on=d.selected(i);
            config[i].setEnabled(idle);
            enabled[i].setEnabled(idle);
            enabled[i].setChecked(on);
            enabled[i].setTextColor(on ? INK : MUTED);
            config[i].setTextColor(on ? GREEN : MUTED);
            ((android.view.View)status[i].getParent()).setVisibility(on ? 0 : 8);
            if (on) {
                int icon=artwork[i];
                if (i==CLUB) {
                    String name=host.getSharedPreferences("club_request",0).getString("preferred","");
                    if (TourPlan.icon(name)>0) icon=TourPlan.icon(name);
                } else if (i==ARENA && d.limited && p.getBoolean("arenaLargeJelly",false)) icon=35;
                if (loaded[i]!=icon) {
                    loaded[i]=icon;
                    icons[i].setImageDrawable(ItemIcons.get(host,icon,37));
                }
                update(status[i],(d.complete(i) ? "已完成 · " : "")+description(i,d));
            }
            if (i==ARENA) update(run[i],d.canRefill() ? "补充提示" : "快进第 5 场");
            if (i==LEGEND) update(run[i],LegendTargetDialog.ready(host) ? "比对碎片" : "核对样本");
            run[i].setVisibility(d.pending(i) && i!=TOUR ? 0 : 8);
            run[i].setEnabled(idle);
            update(records[i],i==ARENA ? "五组配队" : d.complete(i) ? "撤销记录" : "登记完成");
            records[i].setEnabled(idle);
            ((android.view.View)records[i].getParent()).setVisibility(on ? 0 : 8);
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

    private static final String[] JELLY={"胡蘿蔔果凍（小） · 恢复 1 RP","胡蘿蔔果凍 · 恢复 5 RP"};

    private void arena() {
        DailyChecklist d=read();
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        host.label(list,"默认不补 RP。用完后勾选下方暂停，恢复后取消勾选。当前只快进已报名的第 5 场，不自动报名或补充。",14,MUTED,false,6);
        LinearLayout today=ScenarioDialog.tile(host,list,PALE,false);
        LinearLayout progress=host.row(today,4);
        EditText rounds=number(progress,"今天已打几轮",d.rounds,0);
        EditText used=number(progress,"已手动补充几次",d.refills,10);
        CheckBox empty=check(today,"RP 已用完，等待恢复",d.empty);
        CheckBox limited=check(list,"活动模式 · 设置轮数和补充上限",d.limited);
        LinearLayout limits=host.row(list,4);
        EditText goal=number(limits,"最多打几轮",d.goal,0);
        EditText budget=number(limits,"最多补几次",d.budget,10);
        int[] item={p.getBoolean("arenaLargeJelly",false) ? 1 : 0};
        android.widget.Button jelly=host.button(JELLY[item[0]]+" ▾",GREEN,PALE,null);
        list.addView(jelly,host.full(4));
        ItemIcons.decorate(host,jelly,item[0]==0 ? 34 : 35,32);
        jelly.setOnClickListener(v->ItemIcons.choose(host,"每次手动补充 1 个",java.util.Arrays.asList(JELLY),
                new int[]{34,35},i->{
                    item[0]=i;
                    jelly.setText(JELLY[i]+" ▾");
                    ItemIcons.decorate(host,jelly,i==0 ? 34 : 35,32);
                }));
        limits.setVisibility(d.limited ? 0 : 8);
        jelly.setVisibility(d.limited ? 0 : 8);
        limited.setOnCheckedChangeListener((v,on)->{limits.setVisibility(on ? 0 : 8);jelly.setVisibility(on ? 0 : 8);});
        host.label(list,"上限含今天已打的轮数。补充填 0 就不补。允许补充时，RP 用完后可点提示，10 秒未确认就取消。",14,MUTED,false,8);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("竞技场 · 今日进度").setView(scroll)
                .setPositiveButton("保存",null).setNegativeButton("返回",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int count=number(rounds,0), n=number(used,0);
            int target=limited.isChecked() ? number(goal,1) : d.goal;
            int cap=limited.isChecked() ? number(budget,0) : d.budget;
            if (count<0 || n<0 || target<0 || cap<0 || !current(d)) return;
            today(d).putBoolean("arenaLargeJelly",item[0]==1).putBoolean("arenaLimited",limited.isChecked()).putBoolean("arenaEmpty",empty.isChecked())
                    .putInt("arenaGoal",target).putInt("arenaBudget",cap).putInt("arenaRounds",count)
                    .putInt("arenaRefills",n).apply();
            dialog.dismiss();
            host.render();
            if (read().canRefill()) refill();
        });
    }

    void refill() {
        DailyChecklist d=read();
        if (!d.canRefill() || !current(d)) return;
        AlertDialog prompt=new AlertDialog.Builder(host).setTitle("要手动补充 1 次 RP 吗？")
                .setMessage(JELLY[p.getBoolean("arenaLargeJelly",false) ? 1 : 0]+"。今天还可补 "+(d.budget-d.refills)+" 次。请在游戏里手动使用道具。倒计时结束自动取消，助手不会消费。")
                .setPositiveButton("我去手动补充",(b,w)->host.message("补好后点「记录进度」，更新次数并取消 RP 已用完。"))
                .setNegativeButton("暂不补充",null).show();
        android.os.CountDownTimer timer=new android.os.CountDownTimer(10000,500) {
            public void onTick(long left) {prompt.getButton(-2).setText("取消 ("+((left+999)/1000)+"s)");}
            public void onFinish() {if (prompt.isShowing()) prompt.dismiss();}
        };
        prompt.setOnDismissListener(b->timer.cancel());
        timer.start();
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
        return name.isEmpty() ? "尚未选择碎片" : name+" · "+ShardDialog.summary(host,name)+
                (LegendTargetDialog.ready(host) ? " · 已核对" : " · 待核对");
    }
}
