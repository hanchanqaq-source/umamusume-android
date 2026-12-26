package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.*;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import static io.github.umafarm.local.MainActivity.*;
import static io.github.umafarm.local.DailyChecklist.EVENT;

final class MissionDialog {
    private final MainActivity host;
    private final SharedPreferences prefs;
    private final MissionBook book=new MissionBook();
    private final Set<String> marked=new HashSet<>();
    private final Set<String> kept=new HashSet<>();
    private final long day;
    private static Set<String> marks(SharedPreferences p,long day) {
        return EventWindows.marks(p.getStringSet("eventMarked",new HashSet<>()),
                p.getStringSet("eventKept",new HashSet<>()),p.getLong("eventDay",-1)==day);
    }
    private final LinearLayout rows,results;
    private final CheckBox special;
    private final EditText goal,done;
    private final TextView count;
    private final AlertDialog dialog;

    static String summary(SharedPreferences p,DailyChecklist d) {
        MissionBook book=new MissionBook();
        book.merge(p.getString("eventMission",""),p.getBoolean("eventSpecial",false));
        int aim=p.getInt("eventGoal",0);
        int finished=p.getLong("eventDay",-1)==d.day ? p.getInt("eventCount",0) : 0;
        Set<String> done=marks(p,d.day);
        String next="";
        int left=0;
        long now=System.currentTimeMillis();
        for (String s:book.rows()) if (!done.contains(MissionBook.key(s)) && !EventWindows.expired(s,now)) {
            if (next.isEmpty()) next=s;
            left++;
        }
        MissionBook recent=new MissionBook();
        if (p.getLong("autoScanDay",-1)==d.day) recent.merge(p.getString("autoMissions",""),p.getBoolean("eventSpecial",false));
        String label=!recent.items.isEmpty() ? (p.getBoolean("autoScanPartial",false)?"部分待核对 · 已读 ":"今天读到 ")+recent.items.size()+" 条 · 查看进度和做法" :
                p.getLong("autoScanDay",-1)==d.day?"未读到进度 · 待核对":
                book.items.isEmpty() ? "从主页查限定任务 · 只读进度" :
                left==0 ? "没有待办，请核对奖励" : next+(left>1 ? "等 "+left+" 项" : "");
        return label+(aim>0 ? " · 培育 "+finished+" / "+aim+" 局" : "");
    }

    MissionDialog(MainActivity host) {
        this.host=host;
        prefs=host.getSharedPreferences("plan",0);
        day=host.jobsEditor.read().day;
        book.merge(prefs.getString("eventMission",""),true);
        kept.addAll(prefs.getStringSet("eventKept",new HashSet<>()));
        marked.addAll(marks(prefs,day));
        LinearLayout root=new LinearLayout(host);
        root.setOrientation(1);
        root.setPadding(host.dp(15),0,host.dp(15),0);
        ScrollView scroll=new ScrollView(host);
        LinearLayout panel=new LinearLayout(host);
        panel.setOrientation(1);
        scroll.addView(panel);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1f));
        LinearLayout hero=ScenarioDialog.tile(host,panel,0xffe5f5ee,false);
        DailyChecklist currentDay=host.jobsEditor.read();
        host.label(hero,currentDay.pending(EVENT) ? "随日常自动识别" : "单独检查活动",17,GREEN,true,0);
        host.label(hero,"从游戏主页进「任务」看限定活动，读进度和条件。只查活动不会参赛、领奖或花道具。",14,INK,false,5);
        android.widget.Button refresh=host.button("只查活动",WHITE,GREEN,v->runScan());
        hero.addView(refresh,host.full(9));
        hero.addView(host.button("任务模式怎么用？",GREEN,WHITE,v->guide()),host.full(6));
        special=new CheckBox(host);
        special.setText("显示特殊任务 · 只提醒");
        special.setChecked(prefs.getBoolean("eventSpecial",false));
        results=new LinearLayout(host);
        results.setOrientation(1);
        panel.addView(results,host.full(3));
        count=host.label(panel,"",15,INK,true,14);
        rows=new LinearLayout(host);
        rows.setOrientation(1);
        panel.addView(rows,host.full(3));
        LinearLayout add=host.row(panel,7);
        add.addView(host.button("选常用任务",GREEN,PALE,v->templates()),host.weighted(0));
        add.addView(host.button("自己写一条",GREEN,PALE,v->edit("","")),host.weighted(6));
        Button expand=host.button("更多读取方式和计数  ▾",GREEN,0x00000000,null);
        panel.addView(expand,host.full(3));
        LinearLayout more=new LinearLayout(host);
        more.setOrientation(1);
        panel.addView(more,host.full(1));
        more.setVisibility(8);
        expand.setOnClickListener(v->{
            boolean open=more.getVisibility()!=0;
            more.setVisibility(open?0:8);
            expand.setText(open?"收起更多设置  ∧":"更多读取方式和计数  ⌄");
            if(open) scroll.post(()->scroll.smoothScrollTo(0,expand.getTop()));
        });
        host.label(more,"已打开活动页时，可直接读这一屏或连续翻页。",13,MUTED,false,5);
        LinearLayout line=host.row(more,7);
        line.addView(host.button("自动翻页",GREEN,PALE,v->scan(true)),host.weighted(0));
        line.addView(host.button("读当前页",GREEN,PALE,v->scan(false)),host.weighted(6));
        more.addView(host.button("核对刚才的读数",GREEN,PALE,v->review()),host.full(6));
        List<EventWindows.Window> current=EventWindows.active(System.currentTimeMillis());
        if (!current.isEmpty()) more.addView(host.button("台服近期限定 · "+current.size()+" 组可选",GREEN,PALE,v->periods(current)),host.full(7));
        host.label(more,"每日培育进度 · 多条任务可共用一局",14,GREEN,true,12);
        LinearLayout numbers=host.row(more,6);
        goal=number(numbers,"目标局数 · 0 不限",prefs.getInt("eventGoal",0),0);
        done=number(numbers,"今天已完成",prefs.getLong("eventDay",-1)==day ? prefs.getInt("eventCount",0) : 0,8);
        more.addView(special,host.full(8));
        host.label(more,"每天 05:00 重置每日标记与局数。限定任务保留标记。",13,MUTED,false,4);
        special.setOnCheckedChangeListener((v,checked)->draw());
        draw();
        dialog=new AlertDialog.Builder(host).setTitle("活动任务").setView(root)
                .setNegativeButton("取消",null).setPositiveButton("保存",null).show();
        dialog.getButton(-1).setOnClickListener(v->{if (save()) dialog.dismiss();});
    }

    private void guide() {
        new AlertDialog.Builder(host).setTitle("任务模式 · 看进度，再安排")
                .setMessage("1　查限定活动\n点「只查活动」读取进度。也可以勾选日常里的活动识别，让助手在启动时检查。\n\n"+
                        "2　合并同类次数\n例如两条竞技场参赛任务各差 2 次和 5 次，如果两条能同时累计，先按 5 次估算。胜场、分数和指定条件分开看。\n\n"+
                        "3　按需执行\n到日常选择竞技场或每日竞赛。需要养马时，到培育确认剧本和目标。查看进度不会代你开局、加次数或改补给。\n\n"+
                        "4　复查和领奖\n做完再查一次。进度满了还要核对是否可领，领取范围由「任务与邮箱」控制。转籍、购买等只提醒。")
                .setPositiveButton("知道了",null).show();
    }

    private void runScan() {
        if (!FarmService.connected()) {host.message("请先在首页开启无障碍服务");return;}
        DailyChecklist d=host.jobsEditor.read();
        if (!d.pending(EVENT)) {
            new AlertDialog.Builder(host).setTitle("启用自动识别活动？")
                    .setMessage("会保存当前设置并开启活动识别。这次只查活动，以后启动日常时也会检查。可在日常页取消勾选。")
                    .setNegativeButton("取消",null).setPositiveButton("开启并检查",(v,w)->{
                        if (!save()) return;
                        DailyChecklist latest=host.jobsEditor.read();
                        prefs.edit().putInt("jobs",latest.mask|1<<EVENT)
                                .putInt("jobsDone",latest.done&~(1<<EVENT)).apply();
                        host.render();
                        launch();
                    }).show();
        } else if (save()) launch();
    }
    private void launch() {
        dialog.dismiss();
        host.startDailyCapture(DailyFrames.ONE+EVENT);
    }

    private void results() {
        results.removeAllViews();
        MissionBook latest=new MissionBook();
        if (prefs.getLong("autoScanDay",-1)!=day) {
            host.label(results,"今天还没检查。勾选「自动识别活动」后，启动日常就会先查一次。",14,MUTED,false,9);
            return;
        }
        latest.merge(prefs.getString("autoMissions",""),special.isChecked());
        if (latest.items.isEmpty()) {
            host.label(results,"本次没有读到进度。可以打开活动详情，用下方「读当前页」核对。",14,MUTED,false,9);
            return;
        }
        boolean partial=prefs.getBoolean("autoScanPartial",false);
        LinearLayout plan=ScenarioDialog.tile(host,results,partial?0xfffff4df:0xffecf2ff,false);
        host.label(plan,(partial?"只读到部分任务":"今天读到的任务")+"  ·  "+latest.items.size()+" 条",15,INK,true,2);
        host.label(plan,new MissionPlan(latest.rows()).summary(),14,INK,false,5);
        if (partial) host.label(plan,"未读全。打开剩余活动详情，再用「读当前页」复核。",13,0xff914619,true,5);
        for (String row:latest.rows()) {
            int split=row.lastIndexOf("  ");
            String name=split>0?row.substring(0,split):row;
            String progress=split>0?row.substring(split+2):"";
            int type=MissionBook.type(name);
            boolean met=MissionBook.met(row);
            LinearLayout box=ScenarioDialog.tile(host,results,type==8?0xfffff4df:met?0xffe6f7ec:0xfff2f6f9,false);
            host.label(box,MissionBook.TYPES[type]+(type==8?" · 只提醒":met?" · 进度已满":""),13,
                    type==8?0xff914619:met?GREEN:RaceTheme.INK[0],true,2);
            LinearLayout top=host.row(box,0);
            host.label(top,name,14,INK,true,0).setLayoutParams(host.weighted(0));
            if (!progress.isEmpty()) {
                TextView n=host.label(top,progress,13,GREEN,true,0);
                n.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
                n.setMaxWidth(host.dp(115));
                n.setPadding(host.dp(7),0,0,0);
            }
            host.label(box,MissionBook.advice(row),13,MUTED,false,4);
        }
        results.addView(host.button("挑选要跟踪的任务",GREEN,PALE,v->reviewAuto()),host.full(6));
    }

    private void reviewAuto() {
        MissionBook recent=new MissionBook();
        recent.merge(prefs.getString("autoMissions",""),special.isChecked());
        choose(recent);
    }

    private EditText number(LinearLayout parent,String name,int value,int space) {
        LinearLayout col=new LinearLayout(host);
        col.setOrientation(1);
        parent.addView(col,host.weighted(space));
        host.label(col,name,13,MUTED,false,0);
        EditText input=new EditText(host);
        input.setContentDescription(name);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(value));
        input.setSelectAllOnFocus(true);
        col.addView(input,host.full(0));
        return input;
    }

    private boolean save() {
        DailyChecklist d=host.jobsEditor.read();
        if (!host.canEditScenario() || day!=d.day) {host.message("请重新打开活动任务");return false;}
        for (EditText n:new EditText[]{goal,done}) if (!n.getText().toString().matches("[0-9]{1,3}")) {
            n.setError("请填 0 至 999");return false;
        }
        marked.retainAll(book.items.keySet());
        kept.retainAll(book.items.keySet());
        prefs.edit().putStringSet("eventKept",new HashSet<>(kept)).putString("eventMission",book.text()).putStringSet("eventMarked",new HashSet<>(marked))
                .putBoolean("eventSpecial",special.isChecked()).putLong("eventDay",day)
                .putInt("eventGoal",Integer.parseInt(goal.getText().toString()))
                .putInt("eventCount",Integer.parseInt(done.getText().toString())).apply();
        host.render();
        return true;
    }

    private void draw() {
        results();
        rows.removeAllViews();
        int visible=0;
        for (String text:book.rows()) {
            if (!special.isChecked() && DailyText.sensitive(text)) continue;
            visible++;
            String key=MissionBook.key(text);
            boolean checked=marked.contains(key);
            LinearLayout tile=ScenarioDialog.tile(host,rows,checked ? 0xffdef4e7 : 0xffeff5f2,false);
            LinearLayout line=host.row(tile,0);
            CheckBox flag=new CheckBox(host);
            flag.setText(text);
            flag.setTextSize(15);
            flag.setTextColor(INK);
            flag.setChecked(checked);
            flag.setOnClickListener(v->{if (flag.isChecked()) marked.add(key);else marked.remove(key);draw();});
            line.addView(flag,host.weighted(0));
            Button change=host.button("编辑",GREEN,WHITE,v->edit(text,text));
            change.setTextSize(13);
            change.setMinWidth(host.dp(54));
            line.addView(change);
            boolean expired=EventWindows.expired(text,System.currentTimeMillis());
            String tag=kept.contains(key) ? "限定" : "每日";
            host.label(tile,tag+" · "+MissionBook.TYPES[MissionBook.type(text)]+(expired ? " · 已到期" : checked ? " · 已完成" : " · 待完成"),13,GREEN,true,2);
        }
        count.setText(visible==0 ? "自己跟踪的任务" : "已选 "+visible+" 项 · 勾选标记完成");
        if (visible==0) host.label(rows,"需要额外提醒时再添加，留空也能自动识别。",14,MUTED,false,6);
    }

    private void edit(String old,String initial) {
        EditText text=new EditText(host);
        text.setText(initial);
        text.setHint("按游戏里显示的任务填写");
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
        text.setSingleLine();
        LinearLayout box=new LinearLayout(host);
        box.setPadding(host.dp(17),0,host.dp(17),0);
        box.addView(text,host.full(3));
        box.setOrientation(1);
        CheckBox sticky=new CheckBox(host);
        sticky.setText("限定任务 · 换日保留完成标记");
        sticky.setChecked(kept.contains(MissionBook.key(old)));
        box.addView(sticky,host.full(4));
        AlertDialog.Builder b=new AlertDialog.Builder(host).setTitle(old.isEmpty() ? "添加一项" : "编辑任务")
                .setView(box).setNegativeButton("取消",null).setPositiveButton("确定",null);
        if (!old.isEmpty()) b.setNeutralButton("移出计划",(d,w)->{
            book.items.remove(MissionBook.key(old));marked.remove(MissionBook.key(old));kept.remove(MissionBook.key(old));draw();
        });
        AlertDialog editor=b.show();
        editor.getButton(-1).setOnClickListener(v->{
            String value=text.getText().toString().trim();
            String key=MissionBook.key(value),prior=MissionBook.key(old);
            if (key.isEmpty()) {text.setError("请填写任务");return;}
            if (DailyText.sensitive(value) && !special.isChecked()) {text.setError("请先开启特殊任务提醒");return;}
            if (!key.equals(prior) && book.items.containsKey(key)) {text.setError("已有同一条任务");return;}
            if (old.isEmpty() && book.items.size()>=MissionBook.MAX) {text.setError("最多 40 项");return;}
            if (!prior.equals(key)) {book.items.remove(prior);marked.remove(prior);}
            kept.remove(prior);
            if (sticky.isChecked()) kept.add(key);
            book.items.put(key,value);draw();editor.dismiss();
        });
    }

    private void periods(List<EventWindows.Window> list) {
        String[] labels=new String[list.size()];
        boolean[] selected=new boolean[labels.length];
        for(int i=0;i<labels.length;i++) {
            EventWindows.Window w=list.get(i);
            labels[i]=w.name+"\n至 "+w.until()+" · 台服时间";
        }
        new AlertDialog.Builder(host).setTitle("离线日历 · 条件以游戏为准")
                .setMultiChoiceItems(labels,selected,(d,w,on)->selected[w]=on)
                .setPositiveButton("加入提醒",(d,w)->{
                    int added=0;
                    for(int i=0;i<list.size();i++) if (selected[i]) {
                        String name=list.get(i).name;
                        if (EventWindows.expired(name,System.currentTimeMillis())) continue;
                        added+=book.merge(name,false);
                        if (book.items.containsKey(MissionBook.key(name))) kept.add(MissionBook.key(name));
                    }
                    draw();
                    host.message("新增 "+added+" 个限定提醒。保存后生效，具体条件可读屏补充。");
                }).setNegativeButton("返回",null).show();
    }

    private void templates() {
        String[] choices=new String[MissionBook.TYPES.length];
        for (int i=0;i<choices.length;i++) choices[i]=MissionBook.TYPES[i]+
                (i==9 ? " · 其他任务" : "  ·  "+MissionBook.EXAMPLES[i]);
        new AlertDialog.Builder(host).setTitle("常用任务 · 选后可修改")
                .setItems(choices,(d,w)->{
                    if (w==8 && !special.isChecked()) {host.message("需先开启特殊任务提醒");return;}
                    edit("",MissionBook.EXAMPLES[w]);
                }).setNegativeButton("取消",null).show();
    }

    private void scan(boolean pages) {
        if (!host.jobsEditor.read().pending(EVENT)) {host.message("先勾选活动任务，已完成时请先撤销记录");return;}
        new AlertDialog.Builder(host).setTitle(pages ? "自动翻页 · 只滑动" : "读当前页 · 系统共享")
                .setMessage((pages ? "请先打开游戏「任务」中的活动或限定页。两次识别一致才向上滑动，最多 4 次。切换页面或内容重复时停止。不会点任务、领取或消费。" :
                        "手动打开活动任务列表，系统共享只读当前一屏，不会滑动或点按。")+
                        "\n\n会先保存当前设置。读取结束后 2 分钟内回来点「核对刚才的读数」，再选要加入的任务。")
                .setNegativeButton("取消",null).setPositiveButton("保存并读取",(d,w)->{
                    if (!FarmService.connected()) {host.message("请先在首页开启无障碍服务");return;}
                    if (!save()) return;
                    if (pages) host.startDailyCapture(DailyFrames.PAGES);else host.requestProjection(DailyScanDialog.TASKS);
                }).show();
    }

    private void review() {
        MissionBook recent=new MissionBook();
        recent.merge(DailyScanDialog.current(DailyScanDialog.TASKS,host),special.isChecked());
        choose(recent);
    }

    private void choose(MissionBook recent) {
        List<String> options=recent.rows();
        if (options.isEmpty()) {host.message("暂无新读数。可先读当前页，或用模板添加。");return;}
        boolean[] chosen=new boolean[options.size()];
        String[] labels=new String[options.size()];
        for (int i=0;i<labels.length;i++) labels[i]=(MissionBook.type(options.get(i))==9 ? "" : MissionBook.TYPES[MissionBook.type(options.get(i))]+" · ")+options.get(i);
        new AlertDialog.Builder(host).setTitle("按限定任务加入 · 可编辑为每日")
                .setMultiChoiceItems(labels,chosen,(d,i,on)->chosen[i]=on)
                .setPositiveButton("加入计划",(d,w)->{
                    int added=0;
                    for (int i=0;i<chosen.length;i++) if (chosen[i] && book.merge(options.get(i),special.isChecked())>0) {
                        kept.add(MissionBook.key(options.get(i)));added++;
                    }
                    host.message("新增 "+added+" 项 · 同一任务只留一条，最多 40 项");draw();
                }).setNegativeButton("取消",null).show();
    }
}
