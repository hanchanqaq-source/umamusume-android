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
    private final int[] artwork={1,0,34,59,58,134,58,96};
    private final int[] loaded=new int[NAMES.length];

    static DailyChecklist read(SharedPreferences p) {
        int old=p.getInt("dailyIndex",-1);
        int mask=old>=0 && old<3 ? 1<<old : 0;
        return new DailyChecklist(p.getInt("jobs",mask),p.getInt("arenaGoal",5),
                p.getInt("jobsDone",0),p.getInt("arenaRounds",0),p.getLong("jobsDay",-1),
                System.currentTimeMillis(),p.getBoolean("arenaLimited",false),false,
                p.getInt("arenaRefills",0),p.getInt("arenaLimitRP",Math.min(999,p.getInt("arenaBudget",0)*(p.getBoolean("arenaLargeJelly",false) ? 5 : 1))));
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

    private android.widget.Button start, inspect;
    private CheckBox share;
    private android.widget.Button legendCheck;
    private int needsChoice(DailyChecklist d) {
        if (d.pending(CLUB) && ClubRequestDialog.selected(host).isEmpty()) return CLUB;
        if (d.pending(LEGEND) && LegendTargetDialog.selected(host).isEmpty()) return LEGEND;
        if (d.pending(REWARD) && (p.getInt("rewardMask",15)&15)==0) return REWARD;
        if (d.pending(SHOP) && SaleDialog.policy(p)==0) return SHOP;
        return -1;
    }

    boolean hasStart() {
        DailyChecklist d=read();
        return needsChoice(d)>=0 || DailyRoutine.runnable(host,p,d);
    }

    void startDaily(boolean beforeTrain) {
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
        LegendTargetDialog.syncGrade(host);
        host.startDailyCapture(beforeTrain ? DailyFrames.BEFORE_TRAIN : DailyFrames.FLOW);
    }

    void build(LinearLayout page) {
        LinearLayout top=host.featureCard(page);
        LinearLayout copy=host.featureHeading(top,"每日安排    /    05:00 更新进度",R.drawable.track);
        summary=host.label(copy,"",21,WHITE,true,5);
        summary.setAccessibilityHeading(true);
        following=host.label(top,"",14,0xffe2fff3,false,6);
        start=host.button("启动日常",INK,MINT,v->startDaily(false));
        LinearLayout run=host.row(top,10);
        LinearLayout.LayoutParams main=host.weighted(0);
        main.weight=1.35f;
        run.addView(start,main);
        inspect=host.button("只识别",INK,WHITE,v->{
            if (!host.canEditScenario()) return;
            if (p.getBoolean("dailyProjection",true)) host.requestProjection(DailyFrames.OBSERVE);
            else host.start("daily_probe");
        });
        inspect.setPadding(host.dp(4),host.dp(6),host.dp(4),host.dp(6));
        run.addView(inspect,host.weighted(6));
        android.widget.Button help=host.button("怎么运行",WHITE,0xff317769,v->guide());
        help.setPadding(host.dp(4),host.dp(6),host.dp(4),host.dp(6));
        run.addView(help,host.weighted(6));
        share=check(top,"系统共享取图 · 推荐",p.getBoolean("dailyProjection",true));
        share.setMinHeight(host.dp(38));
        share.setTextColor(WHITE);
        share.setTextSize(14);
        share.setButtonTintList(android.content.res.ColorStateList.valueOf(MINT));
        share.setOnClickListener(v->{
            if (host.canEditScenario()) p.edit().putBoolean("dailyProjection",share.isChecked()).apply();
            host.render();
        });
        report=host.label(top,"",13,0xffffe4a6,false,3);
        String[] actions={"选道具","选角色","竞技场设置","选商品","任务模板","地点与材料","领取范围","选比赛"};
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
                    if (id==SHOP && on && SaleDialog.policy(p)==0) { host.render();configure(SHOP);return; }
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
            detail.addView(icons[i],host.dp(i==LEGEND ? 46 : 33),host.dp(i==LEGEND ? 51 : 33));
            if (i==LEGEND) icons[i].setOnClickListener(v->configure(LEGEND));
            status[i]=new android.widget.TextView(host);
            status[i].setTextSize(14);
            status[i].setTextColor(MUTED);
            detail.addView(status[i],host.weighted(8));
            records[i]=host.button("",GREEN,0x00000000,v->{if (id!=ARENA) receipt(id);});
            records[i].setMinWidth(0);
            records[i].setPadding(host.dp(5),host.dp(4),host.dp(5),host.dp(4));
            records[i].setMinHeight(host.dp(42));
            records[i].setTextSize(13);
            if (i!=ARENA) detail.addView(records[i]);
            if (i==LEGEND) {
                legendCheck=host.button("",GREEN,PALE,v->{if(host.canEditScenario()) LegendTargetDialog.show(host);});
                legendCheck.setTextSize(14);
                tile.addView(legendCheck,host.full(6));
            }
        }
    }

    private void guide() {
        DailyChecklist d=read();
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        host.label(list,"「只识别」只看当前页，不点击、不翻页、不消费。启动前开启无障碍。推荐勾选系统共享，每次启动按系统提示授权。从转蛋或编组强化页启动时，会核对底部导航，点「主页面」后再进入已勾选的日常。遇到弹窗请先手动关闭。背景可以动。连续两次核对页面和按钮后才操作。90 秒没有进展会停。点悬浮条随时停止。",14,INK,false,4);
        String[] help={
            "打开「要求道具」，让选中的鞋或锦旗完整可见。核对列表和确认框后尝试发送一次。",
            "打开每日传奇目标对手。第一次核对头像、奖励和参赛按钮后，再次启动可尝试用现有券参赛。持有数请打开该版本碎片详情核对。已够或满星跳过参赛。",
            "从主页进入队伍竞技场，沿用原队，选第三位对手。默认不带道具，每轮核对消耗 1 RP。自动开缩短版，查看五场总表，回到竞技场才计一轮。",
            "按需选购时请滑动商品列表，助手只勾可识别的目标，由你结账。全部购买会自动全选和兑换，含屏外商品，可能用完普通金币。",
            "打开任务模板，可从活动或限定页翻页识别，也可手动加入多条任务。领奖在「任务与邮箱」设置。",
            "按三组颜色选地点和材料，点完成保存。需在游戏里手动派遣。",
            "逐页打开已选的任务或礼物盒。识别到「全部領取」后，每页尝试一次。",
            "在游戏里选好比赛和张数。赛事、持有券、消耗和略过按钮都符合才尝试一次。不会买券。"};
        for (int i:ORDER) {
            host.label(list,NAMES[i]+" · "+(!d.selected(i) ? "已关闭" : d.complete(i) ? "今日已完成" :
                    i==EVENT || i==TOUR ? "手动" : i==LEGEND && LegendTargetDialog.approved(host)==null ? "首次核对" : i==SHOP && SaleDialog.policy(p)==0 ? "未授权" : "已开启"),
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
            case EVENT: new MissionDialog(host);break;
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
            case ARENA:return d.arenaStatus()+(d.rounds>0 && !d.limited ? " · 已打 "+d.rounds+" 轮" : "")+
                    "\n缩短版 · "+(p.getBoolean("arenaItemsEnabled",false) ? itemNames(p.getInt("arenaItems",1)) : "不使用道具");
            case RACE:
                int n=p.getInt("dailyTickets",0);
                return (p.getBoolean("dailySupport",false) ? "支援 Pt · 木星盃" : "金币 · 月光賞")+
                        (n==0 ? " · 全部现有券" : " · 最多 "+n+" 次");
            case SHOP:return SaleItems.summary(SaleDialog.policy(p));
            case EVENT:return MissionDialog.summary(p,d);
            case TOUR:return TourDialog.summary(host);
            default:return RewardDialog.summary(p);
        }
    }

    void render(DailyChecklist d,boolean idle) {
        share.setEnabled(idle);
        inspect.setEnabled(idle);
        share.setChecked(p.getBoolean("dailyProjection",true));
        update(summary,d.greeting());
        update(following,d.following());
        start.setEnabled(idle && d.next()>=0);
        start.setAlpha(start.isEnabled() ? 1f : .55f);
        String message=p.getLong("dailyReportDay",-1)==d.day ? p.getString("dailyReport","") : "";
        int missing=needsChoice(d);
        String[] prompts={"先选一种鞋或锦旗","先选角色版本","","先选择商品或全部购买","","","先选领取范围",""};
        if (missing<0 && !DailyRoutine.runnable(host,p,d) && d.next()>=0) {
            update(start,d.pending(TOUR) ? "查看巡演安排" : d.pending(EVENT) ? "查看活动目标" : "核对今日记录");
        } else update(start,idle ? "启动日常" : "任务进行中");
        String tip=missing>=0 ? prompts[missing]+"，点启动可补选。" :
                share.isChecked() ? "启动时授权共享，再打开对应游戏页。" : "用无障碍截图。黑屏时请改用系统共享。";
        if (d.pending(SHOP) && SaleDialog.policy(p)==SaleItems.ALL) tip+="\n金币全买含屏外商品，可能花完余额。";
        if (!message.isEmpty()) tip+="\n上次 · "+message;
        update(report,tip);
        for (int i : ORDER) {
            boolean on=d.selected(i);
            config[i].setEnabled(idle);
            enabled[i].setEnabled(idle);
            enabled[i].setChecked(on);
            if (i==SHOP) update(enabled[i],SaleDialog.policy(p)==SaleItems.ALL ? "特卖 · 全部购买" : "限时特卖");
            enabled[i].setTextColor(on ? INK : MUTED);
            config[i].setTextColor(on ? GREEN : MUTED);
            ((android.view.View)status[i].getParent()).setVisibility(on ? 0 : 8);
            if (i==LEGEND) legendCheck.setVisibility(on && !LegendTargetDialog.selected(host).isEmpty() ? 0 : 8);
            if (!on) continue;
            int icon=artwork[i];
            if (i==CLUB) {
                int choice=TourPlan.icon(ClubRequestDialog.selected(host));
                if (choice>0) icon=choice;
            } else if (i==RACE) icon=p.getBoolean("dailySupport",false) ? 110 : 59;
            icons[i].setVisibility(i==CLUB && ClubRequestDialog.selected(host).isEmpty() ? 8 : 0);
            if (i==LEGEND) {
                legendCheck.setEnabled(idle);
                update(legendCheck,LegendTargetDialog.needsReview(host) ? "核对刚才的角色和报酬" :
                        LegendTargetDialog.approved(host)!=null ? "已记住版本 · 管理自动参赛" : "首次核对 · 怎么记住角色");
                host.runners.dailyPortrait(LegendTargetDialog.selected(host),icons[i]);
                icons[i].setEnabled(idle);
            } else if (loaded[i]!=icon) {
                loaded[i]=icon;
                icons[i].setImageDrawable(ItemIcons.get(host,icon,33));
            }
            boolean sent=i==LEGEND && p.getLong("legendAttemptDay",-1)==d.day || (i==CLUB && p.getLong("requestedDay",-1)==d.day) || (i==RACE && p.getLong("ticketsDay",-1)==d.day);
            String prefix=d.complete(i) ? "今日已完成 · " : sent ? "已尝试，请核对 · " : "";
            update(status[i],prefix+description(i,d));
            if (i!=ARENA) update(records[i],d.complete(i) ? "撤销" : "记完成");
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

    private static String itemNames(int mask) {
        java.util.ArrayList<String> names=new java.util.ArrayList<>();
        for(int i=0;i<ArenaRound.ITEMS.length;i++) if ((mask&1<<i)!=0) names.add(ArenaRound.ITEMS[i]);
        return String.join("、",names);
    }

    static int[][] arenaIcons(android.content.Context c,int mask) {
        int[][] images=new int[5][];
        for(int i=0;i<5;i++) if ((mask&1<<i)!=0) {
            try(java.io.InputStream in=c.getAssets().open("items/"+(116+i)+".png")) {
                android.graphics.Bitmap b=android.graphics.BitmapFactory.decodeStream(in);
                if (b==null) continue;
                android.graphics.Bitmap tile=android.graphics.Bitmap.createScaledBitmap(b,120,120,true);
                images[i]=new int[14400];
                tile.getPixels(images[i],0,120,0,0,120,120);
                if (tile!=b) tile.recycle();
                b.recycle();
            } catch (java.io.IOException absent) { /* refuse to select an unknown item */ }
        }
        return images;
    }

    private void arena() {
        DailyChecklist d=read();
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        host.label(list,"现有队伍  ·  自动开启缩短版",16,GREEN,true,5);
        host.label(list,"选第三位对手，快进到五场总表。平时只打现有 RP，用完就停。",14,MUTED,false,5);
        CheckBox use=check(list,"使用比赛道具",p.getBoolean("arenaItemsEnabled",false));
        LinearLayout picker=new LinearLayout(host);
        picker.setOrientation(1);
        list.addView(picker,host.full(0));
        picker.setVisibility(use.isChecked()?0:8);
        use.setOnCheckedChangeListener((v,on)->picker.setVisibility(on?0:8));
        host.label(picker,"每轮各用 1 个，最多选两种。天气、闸位各限一种。缺少选定道具时暂停参赛。",13,MUTED,false,3);
        int[] mask={p.getInt("arenaItems",1)};
        android.widget.Button[] choices=new android.widget.Button[5];
        Runnable display=()->{
            for(int i=0;i<5;i++) {
                boolean on=(mask[0]&1<<i)!=0;
                android.widget.Button b=choices[i];
                b.setText(ArenaRound.ITEMS[i]+(on?"    ✓":""));
                b.setSelected(on);
                b.setTextColor(on ? WHITE : INK);
                b.setBackground(host.shape(on ? GREEN : PALE,12));
            }
        };
        for (int i=0;i<5;i++) {
            int id=i;
            choices[i]=host.button("",GREEN,PALE,v->{
                int m=mask[0]^(1<<id);
                if ((m&6)==6) m&=~(1<<(3-id));
                if ((m&24)==24) m&=~(1<<(7-id));
                if (!ArenaRound.validItems(m)) {host.message("只能带两件，请先取消一件");return;}
                mask[0]=m;
                display.run();
            });
            ItemIcons.decorate(host,choices[i],116+i,34);
            picker.addView(choices[i],host.full(5));
        }
        display.run();
        CheckBox limited=check(list,"活动模式",d.limited);
        host.label(list,"活动模式可限制轮数。只有另勾小果冻并设上限，才允许补 RP。",14,MUTED,false,4);
        LinearLayout extra=new LinearLayout(host);
        extra.setOrientation(1);
        list.addView(extra,host.full(8));
        LinearLayout limits=host.row(extra,0);
        EditText goal=number(limits,"最多打几轮",d.goal,0);
        EditText budget=number(limits,"每日最多补 RP",d.budget,10);
        CheckBox jelly=check(extra,"允许使用胡蘿蔔果凍（小）",p.getBoolean("arenaUseSmall",false));
        host.label(extra,"每个补 1 RP。今日已预留 "+d.refills+" 个。填 0 不补，不用宝石。只在核对到单个小果冻确认页时尝试。",14,MUTED,false,4);
        extra.setVisibility(d.limited ? 0 : 8);
        limited.setOnCheckedChangeListener((v,on)->extra.setVisibility(on ? 0 : 8));
        host.label(list,"想换队员？在「培育」查看适合的距离和技能。",13,MUTED,false,10);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("竞技场设置").setView(scroll)
                .setPositiveButton("保存",null).setNegativeButton("取消",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int target=limited.isChecked() ? number(goal,1) : d.goal;
            int cap=limited.isChecked() ? number(budget,0) : d.budget;
            if (target<0 || cap<0 || !current(d)) return;
            if (use.isChecked() && (mask[0]==0 || !ArenaRound.validItems(mask[0]))) {host.message("请先选好比赛道具");return;}
            if (use.isChecked()) {
                int[][] refs=arenaIcons(host,mask[0]);
                for(int i=0;i<5;i++) if ((mask[0]&1<<i)!=0 && refs[i]==null) {host.message("缺少该道具的核对图，请取消选择");return;}
            }
            today(d).putBoolean("arenaItemsEnabled",use.isChecked()).putInt("arenaItems",mask[0]==0 ? 1 : mask[0])
                    .putBoolean("arenaUseSmall",limited.isChecked() && jelly.isChecked() && cap>0)
                    .putBoolean("arenaLimited",limited.isChecked()).putBoolean("arenaEmpty",false)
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

    static String legend(MainActivity host) {
        String name=LegendTargetDialog.selected(host);
        return name.isEmpty() ? "请选择目标角色" : name+"\n"+ShardDialog.summary(host,name);
    }
}
