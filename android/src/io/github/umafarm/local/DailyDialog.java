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
        SharedPreferences.Editor save=today(d).putInt("jobsDone",value ? d.done | (1<<i) : d.done & ~(1<<i));
        if (i==REWARD && !value) save.putLong("rewardDay",day).putInt("noRewards",0);
        if (!save.commit()) {host.message("进度未能保存，请重新核对");return;}
        host.render();
    }

    private android.widget.Button start, inspect, one;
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
        int accent=RaceTheme.DAILY,blue=RaceTheme.INK[accent];
        LinearLayout hero=host.card(page,WHITE);
        summary=host.theme.heading(hero,accent,"今日安排  ·  05:00 更新进度","");
        LinearLayout top=host.theme.body(hero);
        following=host.label(top,"",14,INK,true,0);
        start=host.action("启动日常",accent,true,v->startDaily(false));
        LinearLayout run=host.row(top,10);
        LinearLayout.LayoutParams main=host.weighted(0);
        main.weight=1.35f;
        run.addView(start,main);
        one=host.action("只做一项",accent,false,v->singleTask());
        one.setPadding(0,host.dp(6),0,host.dp(6));
        run.addView(one,host.weighted(6));
        inspect=host.action("只识别",accent,false,v->{
            if (!host.canEditScenario()) return;
            if (p.getBoolean("dailyProjection",true)) host.requestProjection(DailyFrames.OBSERVE);
            else host.start("daily_probe");
        });
        inspect.setPadding(host.dp(4),host.dp(6),host.dp(4),host.dp(6));
        run.addView(inspect,host.weighted(6));
        LinearLayout settings=host.row(top,3);
        share=check(settings,"系统连续读屏",p.getBoolean("dailyProjection",true));
        share.setLayoutParams(host.weighted(0));
        android.widget.Button info=host.button("？",blue,0x00000000,v->explainScreen());
        info.setMinWidth(0);info.setMinHeight(host.dp(42));info.setPadding(0,0,0,0);
        info.setContentDescription("系统连续读屏有什么用");
        settings.addView(info,new LinearLayout.LayoutParams(host.dp(44),host.dp(44)));
        android.widget.Button help=host.button("运行说明",blue,0x00000000,v->guide());
        help.setMinHeight(host.dp(40));
        help.setMinWidth(0);help.setTextSize(13);
        help.setPadding(host.dp(8),0,host.dp(3),0);
        settings.addView(help);
        share.setMinHeight(host.dp(38));
        share.setTextColor(INK);
        share.setTextSize(14);
        share.setButtonTintList(android.content.res.ColorStateList.valueOf(blue));
        share.setOnClickListener(v->{
            if (host.canEditScenario()) p.edit().putBoolean("dailyProjection",share.isChecked()).apply();
            host.render();
        });
        report=host.label(top,"",13,0xff84420b,false,2);
        report.setBackground(host.shape(0xfffff4df,11));
        report.setPadding(host.dp(11),host.dp(7),host.dp(11),host.dp(7));
        String[] actions={"选道具","选角色","竞技场设置","选商品","查看活动","地点与材料","领取范围","选比赛"};
        for (int i : new int[]{EVENT,ARENA,CLUB,RACE,LEGEND,SHOP,REWARD,TOUR}) {
            if (i==TOUR) host.label(page,"手动安排",15,MUTED,true,19);
            LinearLayout tile=host.card(page,WHITE);
            tile.setPadding(host.dp(13),host.dp(9),host.dp(13),host.dp(9));
            ((LinearLayout.LayoutParams)tile.getLayoutParams()).topMargin=host.dp(9);
            final int id=i;
            LinearLayout line=host.row(tile,0);
            CheckBox toggle=enabled[i]=new CheckBox(host);
            toggle.setButtonTintList(new android.content.res.ColorStateList(
                    new int[][]{{android.R.attr.state_checked},{}},new int[]{blue,MUTED}));
            toggle.setText(i==EVENT ? "自动识别活动" : NAMES[i]);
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
            config[i]=host.action(actions[i],accent,false,v->configure(id));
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
            records[i]=host.button("",blue,0x00000000,v->{if (id!=ARENA) receipt(id);});
            records[i].setMinWidth(0);
            records[i].setPadding(host.dp(5),host.dp(4),host.dp(5),host.dp(4));
            records[i].setMinHeight(host.dp(42));
            records[i].setTextSize(13);
            if (i!=ARENA) detail.addView(records[i]);
            if (i==ARENA) {
                android.widget.Button team=host.action("一键配队  ·  扫描本机马库",accent,false,v->ArenaTeams.show(host));
                team.setTextSize(14);
                team.setMinHeight(host.dp(42));
                tile.addView(team,host.full(6));
            }
            if (i==LEGEND) {
                legendCheck=host.action("",accent,false,v->{if(host.canEditScenario()) LegendTargetDialog.show(host);});
                legendCheck.setTextSize(14);
                tile.addView(legendCheck,host.full(6));
            }
        }
    }

    private void singleTask() {
        if (!host.canEditScenario()) return;
        DailyChecklist day=read();
        int available=DailyRoutine.mask(host,p,day);
        if (available==0) {host.message("请先勾选任务并设好目标");return;}
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        host.label(list,"按这次选的项目启动，其他勾选和设置都会保留。",14,MUTED,false,6);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("只做一项").setView(scroll)
                .setNegativeButton("取消",null).create();
        for(int i:ORDER) if((available & 1<<i)!=0) {
            final int id=i;
            LinearLayout box=host.card(list,0xfff0f7f4);
            box.setPadding(host.dp(11),host.dp(8),host.dp(11),host.dp(9));
            LinearLayout top=host.row(box,0);
            android.widget.TextView label=host.label(top,NAMES[id],16,INK,true,0);
            label.setLayoutParams(host.weighted(0));
            android.widget.Button go=host.button("启动",WHITE,GREEN,v->{
                if (!current(day) || (DailyRoutine.mask(host,p,read()) & 1<<id)==0) {
                    dialog.dismiss();host.message("任务已更新，请重新选择");return;
                }
                dialog.dismiss();host.startDailyCapture(DailyFrames.ONE+id);
            });
            go.setContentDescription("只启动"+NAMES[id]);
            go.setTextSize(14);go.setMinWidth(host.dp(65));go.setMinHeight(host.dp(42));
            top.addView(go);
            host.label(box,(id==SHOP && SaleDialog.policy(p)==SaleItems.ALL ? "全部购买 · " : "")+description(id,day),14,id==SHOP?0xff914619:MUTED,false,2);
        }
        dialog.show();
    }

    private void explainScreen() {
        String mode=share.isChecked() ? "已开启 · 系统连续读屏" : "已关闭 · 无障碍截图";
        new AlertDialog.Builder(host).setTitle(mode)
                .setMessage("助手靠画面认出游戏页面、按钮和剩余次数。识别在本机完成，不上传画面。\n\n"+
                        "开启后，启动时按安卓提示允许共享画面。若能选单个应用，请选游戏。共享整个屏幕时，其他应用和通知也可能出现在画面里。\n\n"+
                        "关闭后，助手通过无障碍服务逐张截图。遇到黑屏或漏图，建议重新开启。两种方式都需要无障碍服务。\n\n"+
                        "日常启动遇到登录窗口，助手会暂停取图。游戏恢复后继续用本次共享，重新核对两张新图。若仍有重叠，请等游戏回到主页，再点「启动日常」。\n\n"+
                        "「只识别」只报当前页。日常运行时点悬浮条停止，长按可左右换边。")
                .setPositiveButton("知道了",null).show();
    }

    private void guide() {
        DailyChecklist d=read();
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        host.label(list,"启动和停止",15,GREEN,true,4);
        host.label(list,"「启动日常」依次处理已勾选的自动项目。「只做一项」只跑你选的那项。「只识别」只看当前页，不点按。",14,INK,false,4);
        host.label(list,"轻点悬浮条停止，长按左右换边。下次会记住你选的位置。",14,INK,true,5);
        host.label(list,"从哪里开始",15,GREEN,true,13);
        host.label(list,"开启无障碍。推荐使用「系统连续读屏」。标题页会等完整的 TAP TO START。从转蛋或编组强化等页面启动时，助手会核实底部导航，再点「主页面」。",14,MUTED,false,3);
        host.label(list,"误关游戏后回到助手，稍等片刻会自动重开，每轮最多 2 次。轻点悬浮条可取消。已提交但没拿到回执的项目标为待核对。切到其他应用或锁屏不会自动拉回游戏。",14,MUTED,false,3);
        host.label(list,"如果画面停住",15,GREEN,true,13);
        host.label(list,"登录最多等 90 秒，账号和条款由你确认。登录时暂停取图，回到游戏后沿用原共享。首项开始前遇到断帧会尝试重新连接一次。看不清时悬浮条会尝试换边，重新核对两张新图。联网和加载会延长等待，未确认结果不会重复消费。",14,MUTED,false,3);
        String[] help={
            "核对鞋或锦旗后每天最多发一次。自动读取自己的请求卡，未读清时保留待核对记录，能确认大厅就继续后续项目。",
            "按可见角色名和升星提示找对手。首次预览保留至次日 05:00，请在每日传奇核对版本。已授权的版本会核对头像、碎片和赛道，按每日竞赛的选手设置出赛，只用 1 张传奇券，不带道具。",
            "从主页进入队伍竞技场，沿用原队，按你选的第 1、2 或 3 位匹配对手。默认不带道具，每轮核对消耗 1 RP。默认开启缩短版，查看五场总表，回到竞技场才计一轮。",
            "按需选购时请滑动商品列表，助手只勾可识别的目标，由你结账。全部购买会查找主页「限定」标志，进入限时特卖后自动全选和兑换，含屏外商品，可能用完普通金币。",
            "勾选后从主页进入任务，查看限定活动和进度，最多打开 5 组、滑动 4 次。识别结果在「查看活动」。不会直接挑战、开局或领取。",
            "按三组颜色选地点和材料，点完成保存。需在游戏里手动派遣。",
            "自动检查每日和限定任务，再去礼物盒。周年等活动在限定页时请勾选「限定」。只有单独活动页才用「活动」。每页最多领一次，礼物盒请关闭筛选。",
            "按所选目标进入月光賞或木星盃。只跑已通关的 EXTREME，默认按评价降序核对适性。需已开启一并参赛，核对场地、持有、消耗和剩余券，不会买券。"};
        for (int i:ORDER) {
            host.label(list,NAMES[i]+" · "+(!d.selected(i) ? "已关闭" : d.complete(i) ? "今日已完成" :
                    i==TOUR ? "手动" : i==LEGEND && LegendTargetDialog.approved(host)==null ? "首次核对" : i==SHOP && SaleDialog.policy(p)==0 ? "未授权" : "已开启"),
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
        int pending=DailyLedger.open(p,d.day);
        if (i==REWARD && !d.complete(i) && pending>0) {
            String page=RewardPolicy.NAMES[Integer.numberOfTrailingZeros(pending)];
            AlertDialog.Builder receipt=new AlertDialog.Builder(host).setTitle(page+" · 核对上次领取")
                    .setMessage(pending==4 ?
                            "每次最多领取 100 件。如果亲眼看到上批「领取完毕」，但礼物盒还有可领的物品，选「上批已领，继续核对」。重新启动后还会检查列表。只有礼物盒已空才确认整页领完。" :
                            "助手没有拿到完整回执。请先在游戏里确认此页已领完，没领完可自行领取。登记后今天只跳过这一页，其余勾选照常处理。")
                    .setNegativeButton("暂不登记",null).setPositiveButton("确认这页已领完",(b,w)->{
                        if (!current(d) || DailyLedger.open(p,d.day)!=pending) return;
                        if (!DailyLedger.confirm(p,d.day,pending)) {host.message("未能保存，请再次核对");return;}
                        int mask=p.getInt("rewardMask",15)&15;
                        if (mask!=0 && (DailyLedger.checked(p,d.day)&mask)==mask) completed(REWARD,true,d.day);
                        else host.render();
                    });
            if (pending==4 && !DailyLedger.mailClosed(p,d.day))
                receipt.setNeutralButton("上批已领，继续核对",(b,w)->{
                    if (!current(d) || !DailyLedger.closeBatch(p,d.day)) {host.message("记录变化，请重新核对");return;}
                    host.render();
                });
            receipt.show();
            return;
        }
        boolean undo=d.complete(i);
        String[] done={"已发布请求","已完成挑战","","已完成特卖","今天跳过识别","已安排巡演","已领取所选奖励","已跑完竞赛"};
        new AlertDialog.Builder(host).setTitle(NAMES[i]+" · "+(undo ? "撤销今天的记录？" : i==EVENT ? "今天不再识别？" : "已经在游戏中完成？"))
                .setMessage(undo ? "今天会重新显示这项，游戏进度保持不变。" : i==EVENT ? "明天启动日常时会再次识别。其他勾选照常执行。" :
                        "仅在游戏里确实完成后登记。登记后今天将跳过这项，误记可随时撤销。")
                .setNegativeButton("返回",null).setPositiveButton(undo ? "恢复这项" : done[i],
                        (b,w)->completed(i,!undo,d.day)).show();
    }

    String description(int i,DailyChecklist d) {
        switch(i) {
            case CLUB:return ClubRequestDialog.summary(host);
            case LEGEND:return legend(host);
            case ARENA:return d.arenaStatus(p.getBoolean("arenaUseSmall",false),p.getBoolean("arenaAutoSmall",false),
                    p.getLong("arenaPendingSmall",-1)==d.day)+(d.rounds>0 && !d.limited ? " · 已打 "+d.rounds+" 轮" : "")+
                    "\n第"+ArenaRound.slot(p.getInt("arenaOpponent",3))+"位 · "+
                    (p.getBoolean("arenaAutoShort",true)?"自动缩短":"沿用游戏")+" · "+(p.getBoolean("arenaItemsEnabled",false) ? itemNames(p.getInt("arenaItems",1)) : "不使用道具");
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

    private String sequence(int bits,int first) {
        return DailyChecklist.sequence(bits,first,p.getBoolean("dailySupport",false)," → ");
    }

    void render(DailyChecklist d,boolean idle) {
        share.setEnabled(idle);
        inspect.setEnabled(idle);
        share.setChecked(p.getBoolean("dailyProjection",true));
        int available=DailyRoutine.mask(host,p,d);
        one.setEnabled(idle && available!=0);
        one.setAlpha(one.isEnabled()?1f:.55f);
        int first=DailyChecklist.first(available);
        int verify=d.automatic(0) & DailyRoutine.blocked(p,d);
        String[] titles={"先发社团请求","先看每日传奇","先打竞技场","先看限时特卖","先看限定活动","","先领任务和礼物",
                p.getBoolean("dailySupport",false)?"先打木星盃":"先打月光赏"};
        if ((verify & 1<<RACE)!=0) titles[RACE]="先核对上次竞赛";
        if (DailyLedger.open(p,d.day)>0) titles[REWARD]="先核对上次领取";
        String rest=sequence(available,first);
        update(summary,first>=0 ? titles[first] : verify!=0 ? "有记录待核对" :
                d.pending(TOUR) ? "查看手动安排" : d.greeting());
        update(following,!rest.isEmpty() ? "接着做　"+rest : first>=0 ? description(first,d) :
                verify!=0 ? sequence(verify,-1)+"已尝试，今天不再提交" : d.mask==0 ? "勾选要做的项目，设置会保留。" :
                d.next()<0 ? "明天沿用当前设置" : "巡演需单独打开。");
        start.setEnabled(idle && d.next()>=0);
        start.setAlpha(start.isEnabled() ? 1f : .55f);
        String message=p.getLong("dailyReportDay",-1)==d.day ? p.getString("dailyReport","") : "";
        int missing=needsChoice(d);
        String[] prompts={"先选一种鞋或锦旗","先选角色版本","","先选择商品或全部购买","","","先选领取范围",""};
        if (missing<0 && !DailyRoutine.runnable(host,p,d) && d.next()>=0) {
            update(start,d.pending(TOUR) ? "查看巡演安排" : d.pending(EVENT) ? "查看活动目标" : "核对今日记录");
        } else update(start,idle ? "启动日常" : "任务进行中");
        String tip=missing>=0 ? prompts[missing]+"，点启动可补选。" :
                share.isChecked() ? "" : "用无障碍截图。黑屏时请开启系统连续读屏。";
        if (d.pending(SHOP) && SaleDialog.policy(p)==SaleItems.ALL) tip+="\n特卖已选全买，可能用完普通金币。";
        if (!message.isEmpty() && !message.equals("已手动停止")) tip+="\n上次 · "+message;
        if (verify!=0 && first>=0 && !message.contains("\n待核对 · ")) tip+="\n待核对 · "+sequence(verify,-1)+"，不重复提交";
        update(report,tip.trim());
        report.setVisibility(tip.trim().isEmpty()?8:0);
        for (int i : ORDER) {
            boolean on=d.selected(i);
            config[i].setEnabled(idle);
            enabled[i].setEnabled(idle);
            enabled[i].setChecked(on);
            if (i==SHOP) update(enabled[i],SaleDialog.policy(p)==SaleItems.ALL ? "特卖 · 全部购买" : "限时特卖");
            enabled[i].setTextColor(on ? INK : MUTED);
            config[i].setTextColor(on ? RaceTheme.INK[RaceTheme.DAILY] : MUTED);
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
        update(legendCheck,LegendTargetDialog.temporary(host) ? "仅限今日 · 管理参赛" :
                LegendTargetDialog.needsReview(host) ? "核对版本 · 预览保留至 05:00" :
                        LegendTargetDialog.approved(host)!=null ? "已记住版本 · 管理自动参赛" : "首次核对 · 怎么记住角色");
                host.runners.dailyPortrait(LegendTargetDialog.selected(host),icons[i]);
                icons[i].setEnabled(idle);
            } else if (loaded[i]!=icon) {
                loaded[i]=icon;
                icons[i].setImageDrawable(ItemIcons.get(host,icon,33));
            }
            boolean sent=i==LEGEND && p.getLong("legendAttemptDay",-1)==d.day || (i==CLUB && p.getLong("requestedDay",-1)==d.day) || (i==RACE && p.getLong("ticketsDay",-1)==d.day);
            String prefix=d.complete(i) ? "今日已完成 · " : sent ? "已尝试，请核对 · " : "";
            int pending=i==REWARD && !d.complete(i) ? DailyLedger.open(p,d.day) : 0;
            if (i==RACE && sent && !d.complete(i) && DailyLedger.remaining(p,d.day)<0) {
                String old=p.getString("ticketsTarget","");
                prefix=(old.equals("木星盃") || old.equals("月光賞") ? "上次"+old : "旧用券记录")+
                        "待核对，今天不再用券 · ";
            }
            if (pending>0) prefix=RewardPolicy.NAMES[Integer.numberOfTrailingZeros(pending)]+"待核对 · ";
            update(status[i],prefix+description(i,d));
            if (i!=ARENA) update(records[i],d.complete(i) ? "撤销" : pending>0 ? "核对领取" : i==EVENT ? "跳过" : "记完成");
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

    private EditText counter(LinearLayout parent,String title,int value,int min) {
        LinearLayout row=host.row(parent,4);
        android.widget.TextView label=host.label(row,title,14,INK,true,0);
        label.setLayoutParams(host.weighted(0));
        EditText field=new EditText(host);
        field.setContentDescription(title);
        field.setTextSize(16);
        field.setTextColor(GREEN);
        field.setGravity(android.view.Gravity.CENTER);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setSelectAllOnFocus(true);
        field.setText(String.valueOf(value));
        for (int step:new int[]{-1,1}) {
            android.widget.Button change=host.button(step<0 ? "−" : "＋",GREEN,WHITE,v->{
                int old=StableFilter.number(field.getText().toString());
                field.setText(String.valueOf(Math.min(999,Math.max(min,old+step))));
            });
            change.setPadding(0,0,0,0);
            change.setContentDescription((step<0?"减少":"增加")+title);
            row.addView(change,host.dp(40),host.dp(42));
            if (step<0) row.addView(field,host.dp(54),host.dp(46));
        }
        return field;
    }

    private void arena() {
        DailyChecklist d=read();
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        boolean[] limited={d.limited};
        LinearLayout tabs=host.row(list,6);
        tabs.setBackground(host.shape(0xffeff5f2,15));
        tabs.setPadding(host.dp(3),host.dp(3),host.dp(3),host.dp(3));
        android.widget.Button[] modes={host.button("日常模式",INK,PALE,null),host.button("活动模式",INK,PALE,null)};
        android.widget.TextView info=host.label(list,"",14,MUTED,false,8);
        LinearLayout extra=ScenarioDialog.tile(host,list,0xffedf7f2,false);
        EditText goal=counter(extra,"每天最多打几轮",d.goal,1);
        CheckBox jelly=check(extra,"允许用小果冻补 RP",p.getBoolean("arenaUseSmall",false));
        EditText budget=counter(extra,"一天最多用几个",d.budget,0);
        ((android.view.View)budget.getParent()).setVisibility(jelly.isChecked()?0:8);
        CheckBox automatic=check(extra,"RP 用完后自动打开补给并使用",p.getBoolean("arenaAutoSmall",false));
        automatic.setVisibility(jelly.isChecked()?0:8);
        jelly.setOnCheckedChangeListener((v,on)->{
            ((android.view.View)budget.getParent()).setVisibility(on?0:8);
            automatic.setVisibility(on?0:8);
            if (!on) automatic.setChecked(false);
        });
        host.label(extra,"自动补给每次只用 1 个小果冻，填 0 不补。今天已预留 "+d.refills+" 个。手动补给请自行确认数量，回到大厅后继续。",13,MUTED,false,4);
        if (p.getLong("arenaPendingSmall",-1)==d.day)
            host.label(extra,"上次小果冻回执未核实，今天不再自动补给。仍可用自然 RP。",13,0xff95430b,true,4);
        Runnable refresh=()->{
            for(int i=0;i<modes.length;i++) {
                boolean selected=limited[0]==(i==1);
                modes[i].setSelected(selected);
                modes[i].setTextColor(selected?WHITE:INK);
                modes[i].setBackground(host.shape(selected?GREEN:0,12));
            }
            info.setText(limited[0] ? "今天已打 "+d.rounds+" 轮。先用自然 RP，达到上限就停。" :
                    "用完自然 RP 就停。下次启动有 RP 再打。");
            extra.setVisibility(limited[0]?0:8);
        };
        for(int i=0;i<modes.length;i++) {
            boolean event=i==1;
            modes[i].setMinHeight(host.dp(43));
            modes[i].setOnClickListener(v->{limited[0]=event;refresh.run();});
            tabs.addView(modes[i],host.weighted(0));
        }
        refresh.run();
        host.label(list,"选择对手",16,INK,true,13);
        int[] opponent={ArenaRound.slot(p.getInt("arenaOpponent",3))};
        LinearLayout slots=host.row(list,7);
        android.widget.Button[] rows=new android.widget.Button[3];
        Runnable select=()->{
            for(int index=0;index<rows.length;index++) {
                boolean selected=opponent[0]==index+1;
                android.widget.Button b=rows[index];
                b.setSelected(selected);
                b.setTextColor(selected?WHITE:INK);
                b.setBackground(host.shape(selected?GREEN:0xffeff5f2,12));
                b.setText((selected?"✓ ":"")+"第 "+(index+1)+" 位");
            }
        };
        for (int i=0;i<rows.length;i++) {
            int position=i+1;
            android.widget.Button b=rows[i]=host.button("",INK,PALE,v->{opponent[0]=position;select.run();});
            b.setTextSize(14);
            b.setPadding(0,0,0,0);
            b.setMinHeight(host.dp(46));
            slots.addView(b,host.weighted(i==0?0:6));
        }
        select.run();
        host.label(list,"按游戏列表从上到下选择，沿用现有队伍。",13,MUTED,false,6);
        CheckBox shortMode=check(list,"自动开启缩短版",p.getBoolean("arenaAutoShort",true));
        host.label(list,"取消后保留游戏里的开关状态。",13,MUTED,false,0);
        LinearLayout heading=host.row(list,14);
        host.label(heading,"比赛道具",16,INK,true,0).setLayoutParams(host.weighted(0));
        android.widget.TextView count=host.label(heading,"",13,GREEN,true,0);
        count.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        int[] mask={p.getBoolean("arenaItemsEnabled",false) ? p.getInt("arenaItems",1) : 0};
        android.widget.Button[] choices=new android.widget.Button[6];
        Runnable display=()->{
            count.setText(mask[0]==0 ? "不消耗道具" : "已选 "+Integer.bitCount(mask[0])+" / 2");
            for(int i=0;i<6;i++) {
                boolean on=i==0 ? mask[0]==0 : (mask[0]&1<<(i-1))!=0;
                android.widget.Button b=choices[i];
                String name=i==0 ? "不带道具" : ArenaRound.ITEMS[i-1];
                b.setText((on?"✓  ":"")+name);
                b.setSelected(on);
                b.setContentDescription(name+(on?"，已选":"，未选"));
                b.setTextColor(on?GREEN:INK);
                android.graphics.drawable.GradientDrawable bg=host.shape(on?0xffdef6ec:0xfff3f6f5,13);
                if (on) bg.setStroke(host.dp(2),GREEN);
                b.setBackground(bg);
            }
        };
        LinearLayout line=null;
        for(int i=0;i<6;i++) {
            if (i%2==0) line=host.row(list,7);
            int id=i-1;
            android.widget.Button b=choices[i]=host.button("",INK,PALE,v->{
                int m=id<0 ? 0 : mask[0]^(1<<id);
                if ((m&6)==6) m&=~(1<<(3-id));
                if ((m&24)==24) m&=~(1<<(7-id));
                if (!ArenaRound.validItems(m)) {host.message("最多带两件，请先取消一件");return;}
                mask[0]=m;
                display.run();
            });
            b.setAllCaps(false);
            b.setTextSize(13);
            b.setMinHeight(host.dp(72));
            b.setPadding(host.dp(2),host.dp(6),host.dp(2),host.dp(6));
            if (id>=0) b.setCompoundDrawables(null,ItemIcons.get(host,116+id,36),null,null);
            b.setCompoundDrawablePadding(host.dp(3));
            line.addView(b,host.weighted(i%2==0?0:7));
        }
        display.run();
        host.label(list,"每轮各用 1 个。天气、闸位各限一种，缺少道具时暂停。",13,MUTED,false,9);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("竞技场设置").setView(scroll)
                .setPositiveButton("保存",null).setNegativeButton("取消",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int target=limited[0] ? number(goal,1) : d.goal;
            int cap=limited[0] ? number(budget,0) : d.budget;
            if (target<0 || cap<0 || !current(d)) return;
            if (!ArenaRound.validItems(mask[0])) {host.message("请先选好比赛道具");return;}
            if (mask[0]!=0) {
                int[][] refs=arenaIcons(host,mask[0]);
                for(int i=0;i<5;i++) if ((mask[0]&1<<i)!=0 && refs[i]==null) {host.message("缺少该道具的核对图，请取消选择");return;}
            }
            today(d).putBoolean("arenaItemsEnabled",mask[0]!=0).putInt("arenaItems",mask[0]==0 ? p.getInt("arenaItems",1) : mask[0])
                    .putInt("arenaOpponent",opponent[0]).putBoolean("arenaAutoShort",shortMode.isChecked())
                    .putBoolean("arenaUseSmall",limited[0] && jelly.isChecked() && cap>0)
                    .putBoolean("arenaAutoSmall",limited[0] && jelly.isChecked() && cap>0 && automatic.isChecked())
                    .putBoolean("arenaLimited",limited[0]).putBoolean("arenaEmpty",false)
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
        CheckBox high=check(list,"优先高评分选手",p.getBoolean("dailyHighScore",true));
        host.label(list,"每日竞赛和每日传奇共用。切到评价降序，从高分开始查看，最多换选 5 次。草地和本场距离都达到 A 或 S 才出赛。取消后沿用当前选手。",13,MUTED,false,3);
        CheckBox all=check(list,"用完现有每日竞赛券",old==0);
        LinearLayout limits=host.row(list,0);
        EditText amount=number(limits,"本次最多打几次",Math.max(1,old),0);
        limits.setVisibility(old==0 ? 8 : 0);
        all.setOnCheckedChangeListener((v,on)->limits.setVisibility(on ? 8 : 0));
        host.label(list,"只跑已选赛事。使用已通关的 EXTREME。请先开启一并参赛，按现有券和所选次数中较少的数量用券。不会补票或改跑另一场。",14,MUTED,false,6);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("每日竞赛").setView(scroll)
                .setPositiveButton("保存",null).setNegativeButton("取消",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int n=all.isChecked() ? 0 : number(amount,1);
            if (n<0 || !host.canEditScenario()) return;
            p.edit().putBoolean("dailySupport",support[0]).putBoolean("dailyHighScore",high.isChecked()).putInt("dailyTickets",n).apply();
            dialog.dismiss();
            host.render();
        });
    }

    static String legend(MainActivity host) {
        String name=LegendTargetDialog.selected(host);
        return name.isEmpty() ? "请选择目标角色" : name+"\n"+ShardDialog.summary(host,name);
    }
}
