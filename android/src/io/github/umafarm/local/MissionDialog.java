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
    private final long day;
    private final LinearLayout rows;
    private final CheckBox special;
    private final EditText goal,done;
    private final TextView count;
    private final AlertDialog dialog;

    static String summary(SharedPreferences p,DailyChecklist d) {
        MissionBook book=new MissionBook();
        book.merge(p.getString("eventMission",""),p.getBoolean("eventSpecial",false));
        int aim=p.getInt("eventGoal",0);
        int finished=p.getLong("eventDay",-1)==d.day ? p.getInt("eventCount",0) : 0;
        Set<String> done=p.getLong("eventDay",-1)==d.day ? p.getStringSet("eventMarked",new HashSet<>()) : new HashSet<>();
        String next="";
        int left=0;
        for (String s:book.rows()) if (!done.contains(MissionBook.key(s))) {
            if (next.isEmpty()) next=s;
            left++;
        }
        String label=book.items.isEmpty() ? "选模板、识别页面或手动添加" :
                left==0 ? "已标完，请核对奖励" : next+(left>1 ? "等 "+left+" 项" : "");
        return label+(aim>0 ? " · 培育 "+finished+" / "+aim+" 局" : "");
    }

    MissionDialog(MainActivity host) {
        this.host=host;
        prefs=host.getSharedPreferences("plan",0);
        day=host.jobsEditor.read().day;
        book.merge(prefs.getString("eventMission",""),true);
        if (prefs.getLong("eventDay",-1)==day) marked.addAll(prefs.getStringSet("eventMarked",new HashSet<>()));
        LinearLayout root=new LinearLayout(host);
        root.setOrientation(1);
        root.setPadding(host.dp(15),0,host.dp(15),0);
        host.label(root,"可选多条。读完点核对，勾选要保留的任务。",14,MUTED,false,4);
        LinearLayout line=host.row(root,8);
        line.addView(host.button("自动翻页",WHITE,GREEN,v->scan(true)),host.weighted(0));
        line.addView(host.button("读当前页",GREEN,PALE,v->scan(false)),host.weighted(6));
        line.addView(host.button("核对读数",GREEN,PALE,v->review()),host.weighted(6));
        ScrollView scroll=new ScrollView(host);
        LinearLayout panel=new LinearLayout(host);
        panel.setOrientation(1);
        scroll.addView(panel);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,host.dp(440),1f));
        LinearLayout add=host.row(panel,9);
        add.addView(host.button("选任务模板",GREEN,PALE,v->templates()),host.weighted(0));
        add.addView(host.button("手动添加",GREEN,PALE,v->edit("","")),host.weighted(6));
        count=host.label(panel,"",15,INK,true,12);
        rows=new LinearLayout(host);
        rows.setOrientation(1);
        panel.addView(rows,host.full(3));
        host.label(panel,"每日培育进度 · 多条任务可共用一局",14,GREEN,true,12);
        LinearLayout numbers=host.row(panel,6);
        goal=number(numbers,"目标局数 · 0 不限",prefs.getInt("eventGoal",0),0);
        done=number(numbers,"今天已完成",prefs.getLong("eventDay",-1)==day ? prefs.getInt("eventCount",0) : 0,8);
        special=new CheckBox(host);
        special.setText("显示特殊任务 · 只提醒");
        special.setChecked(prefs.getBoolean("eventSpecial",false));
        panel.addView(special,host.full(8));
        host.label(panel,"转移、消耗和购买不会自动执行。勾选只记本机进度。05:00 重置当日标记和局数，保留任务。",13,MUTED,false,4);
        special.setOnCheckedChangeListener((v,checked)->draw());
        draw();
        dialog=new AlertDialog.Builder(host).setTitle("活动任务").setView(root)
                .setNegativeButton("取消",null).setPositiveButton("保存",null).show();
        dialog.getButton(-1).setOnClickListener(v->{if (save()) dialog.dismiss();});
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
        prefs.edit().putString("eventMission",book.text()).putStringSet("eventMarked",new HashSet<>(marked))
                .putBoolean("eventSpecial",special.isChecked()).putLong("eventDay",day)
                .putInt("eventGoal",Integer.parseInt(goal.getText().toString()))
                .putInt("eventCount",Integer.parseInt(done.getText().toString())).apply();
        host.render();
        return true;
    }

    private void draw() {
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
            host.label(tile,MissionBook.TYPES[MissionBook.type(text)]+(checked ? " · 已完成" : " · 待完成"),13,GREEN,true,2);
        }
        count.setText(visible==0 ? "还没有任务 · 先选模板或读屏" : "已选 "+visible+" 项 · 勾选标记完成");
        if (visible==0) host.label(rows,"例如同时跟踪活动 Pt、竞技场和培育次数。计数由你填写，不会自动开局。",14,MUTED,false,6);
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
        AlertDialog.Builder b=new AlertDialog.Builder(host).setTitle(old.isEmpty() ? "添加一项" : "编辑任务")
                .setView(box).setNegativeButton("取消",null).setPositiveButton("确定",null);
        if (!old.isEmpty()) b.setNeutralButton("移出计划",(d,w)->{
            book.items.remove(MissionBook.key(old));marked.remove(MissionBook.key(old));draw();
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
            book.items.put(key,value);draw();editor.dismiss();
        });
    }

    private void templates() {
        String[] choices=new String[MissionBook.TYPES.length];
        for (int i=0;i<choices.length;i++) choices[i]=MissionBook.TYPES[i]+
                (i==9 ? " · 其他任务" : "  ·  "+MissionBook.EXAMPLES[i]);
        new AlertDialog.Builder(host).setTitle("任务模板 · 选后可改条件")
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
                        "\n\n会先保存当前设置。读取结束后 2 分钟内回来点「核对读数」，再选要加入的任务。")
                .setNegativeButton("取消",null).setPositiveButton("保存并读取",(d,w)->{
                    if (!FarmService.connected()) {host.message("请先在首页开启无障碍服务");return;}
                    if (!save()) return;
                    if (pages) host.start("mission_pages");else host.requestProjection(DailyScanDialog.TASKS);
                }).show();
    }

    private void review() {
        MissionBook recent=new MissionBook();
        recent.merge(DailyScanDialog.current(DailyScanDialog.TASKS,host),special.isChecked());
        List<String> options=recent.rows();
        if (options.isEmpty()) {host.message("暂无新读数。可先读当前页，或用模板添加。");return;}
        boolean[] chosen=new boolean[options.size()];
        String[] labels=new String[options.size()];
        for (int i=0;i<labels.length;i++) labels[i]=MissionBook.title(options.get(i));
        new AlertDialog.Builder(host).setTitle("核对读数 · 可多选")
                .setMultiChoiceItems(labels,chosen,(d,i,on)->chosen[i]=on)
                .setPositiveButton("加入计划",(d,w)->{
                    int added=0;
                    for (int i=0;i<chosen.length;i++) if (chosen[i]) added+=book.merge(options.get(i),special.isChecked());
                    host.message("新增 "+added+" 项 · 同一任务只留一条，最多 40 项");draw();
                }).setNegativeButton("取消",null).show();
    }
}
