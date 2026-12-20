package io.github.umafarm.local;

import android.app.AlertDialog;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Toast;
import java.util.EnumSet;
import static io.github.umafarm.local.ClockPolicy.Race;

/** A single session's manual review, with no link to gesture dispatch. */
final class ClockDialog {
    private static final Race[] TYPES = {Race.DEBUT,Race.G1,Race.G2,Race.G3,Race.OP,Race.CLIMAX};
    private static final String[] NAMES = {"出道战","GⅠ","GⅡ","GⅢ","OP","巅峰决赛"};
    private final MainActivity host;
    private final Ordinary session;
    private final ClockPolicy policy;

    ClockDialog(MainActivity host, Ordinary session, ClockPolicy policy) {
        this.host=host;
        this.session=session;
        this.policy=policy;
    }

    private boolean valid() {
        boolean ok = host.clockEditable(session, policy);
        if (!ok) Toast.makeText(host,"本局已变化，请重新打开", Toast.LENGTH_SHORT).show();
        return ok;
    }

    private LinearLayout form(ScrollView scroll) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(host.dp(20),host.dp(6),host.dp(20),host.dp(10));
        scroll.addView(box);
        return box;
    }

    private CheckBox toggle(LinearLayout parent,String name,boolean value) {
        CheckBox check = new CheckBox(host);
        check.setTextColor(MainActivity.INK);
        check.setText(name);
        check.setChecked(value);
        check.setMinHeight(host.dp(46));
        parent.addView(check,new LinearLayout.LayoutParams(parent.getOrientation()==LinearLayout.HORIZONTAL ? 0 : -1,-2,1));
        return check;
    }

    private EditText field(LinearLayout box,String hint,boolean numeric) {
        EditText result = new EditText(host);
        result.setSingleLine(true);
        result.setHint(hint);
        result.setContentDescription(hint);
        if (numeric) result.setInputType(InputType.TYPE_CLASS_NUMBER);
        box.addView(result,host.full(5));
        return result;
    }

    void open() {
        ScrollView scroll=new ScrollView(host);
        LinearLayout box=form(scroll);
        CheckBox enabled=toggle(box,"允许用库存闹钟重赛",policy.enabled());
        ItemIcons.decorate(host,enabled,95,34);
        CheckBox once=toggle(box,"同一场最多用 1 个",policy.oncePerRace());
        host.label(box,"可重赛的赛事",15,MainActivity.GREEN,true,10);
        CheckBox[] flags=new CheckBox[TYPES.length];
        for (int row=0;row<3;row++) {
            LinearLayout group=new LinearLayout(host);
            group.setOrientation(LinearLayout.HORIZONTAL);
            box.addView(group,host.full(0));
            for (int i=2*row; i<2*row+2; i++)
                flags[i]=toggle(group,NAMES[i],policy.allowed().contains(TYPES[i]));
        }
        host.label(box,"整局最多消耗多少个库存闹钟（0–99）",14,MainActivity.INK,true,8);
        EditText cap=field(box,"整局上限",true);
        cap.setText(String.valueOf(policy.limit()));
        android.content.SharedPreferences prefs=host.getSharedPreferences("plan",0);
        host.label(box,"剩余库存（个）　　　 提醒线（个）",14,MainActivity.INK,true,8);
        LinearLayout pair=new LinearLayout(host);
        box.addView(pair,host.full(0));
        EditText stock=new EditText(host), low=new EditText(host);
        stock.setHint("未知可留空");
        stock.setContentDescription("剩余库存");
        low.setContentDescription("提醒线");
        for (EditText e : new EditText[]{stock,low}) {
            e.setInputType(InputType.TYPE_CLASS_NUMBER);
            e.setSelectAllOnFocus(true);
            pair.addView(e,host.weighted(e==stock ? 0 : 8));
        }
        if (session==null) {
            DailyScanDialog.controls(host,box,DailyScanDialog.ALARM,stock);
            String report=prefs.getString("alarmReport","");
            if (!report.isEmpty()) host.label(box,"上次 · "+report,13,MainActivity.MUTED,false,5);
        }
        int saved=prefs.getInt("clockStock",-1);
        if (saved>=0) stock.setText(String.valueOf(saved));
        low.setText(String.valueOf(prefs.getInt("clockLow",10)));
        host.label(box,"规则一直保留，开新局只重算当局用量。登记后更新余量，达到提醒线会提示。"+
                (session==null ? "" :
                "本局已登记 "+policy.used()+" 个，另有 "+policy.freeUsed()+" 次免费重赛。")+
                "免费不扣库存额度。只做判断与登记，须在游戏中手动重赛，不用宝石或购买。",
                13,MainActivity.MUTED,false,6);
        AlertDialog.Builder builder=new AlertDialog.Builder(host).setTitle("闹钟重赛 · 长期设置")
                .setView(scroll).setPositiveButton("保存",null).setNegativeButton("取消",null);
        if (session!=null) builder.setNeutralButton("保存并核对", null);
        AlertDialog dialog=builder.show();
        Runnable save=()->{
            if (!valid()) {dialog.dismiss();return;}
            String value=cap.getText().toString().trim();
            if (!value.matches("[0-9]{1,2}")) {cap.setError("请输入 0 到 99");return;}
            String left=stock.getText().toString().trim(), threshold=low.getText().toString().trim();
            if (!left.matches("[0-9]{0,7}")) {stock.setError("最多 7 位");return;}
            if (!threshold.matches("[0-9]{1,7}")) {low.setError("请填写提醒线");return;}
            EnumSet<Race> types=EnumSet.noneOf(Race.class);
            for (int i=0;i<TYPES.length;i++) if (flags[i].isChecked()) types.add(TYPES[i]);
            if (enabled.isChecked() && types.isEmpty()) {
                cap.setError("请至少勾选一种赛事");return;
            }
            if (!policy.configure(enabled.isChecked(), once.isChecked(),Integer.parseInt(value),types)) {
                cap.setError("请核对本局已用数和上限");return;
            }
            host.saveClocks(policy,left.isEmpty() ? -1 : Integer.parseInt(left),Integer.parseInt(threshold));
            dialog.dismiss();
        };
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->save.run());
        if (session!=null) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
            save.run();
            if (!dialog.isShowing() && valid()) review();
        });
    }

    private void review() {
        ScrollView scroll=new ScrollView(host);
        LinearLayout box=form(scroll);
        host.label(box,"只核对仍显示重赛入口的失利。若已出现培育失败，请回单局报告失败。",14,MainActivity.MUTED,false,0);
        EditText id=field(box,"年份和赛事名，同场重赛保持一致",false);
        Spinner race=new Spinner(host);
        race.setAdapter(new ArrayAdapter<>(host,android.R.layout.simple_spinner_dropdown_item,NAMES));
        box.addView(race,host.full(6));
        EditText inventory=field(box,"重赛前的实际库存，请重新核对",true);
        CheckBox loss=toggle(box,"已确认这场未获胜",false);
        CheckBox retry=toggle(box,"仍可继续挑战",false);
        CheckBox free=toggle(box,"本次明确标为免费",false);
        CheckBox safe=toggle(box,"已确认仅用库存或免费，无购买或宝石",false);
        AlertDialog review=new AlertDialog.Builder(host).setTitle("重赛条件 · 手动核对").setView(scroll)
                .setPositiveButton("查看建议",null).setNegativeButton("返回",null).show();
        review.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if (!valid()) {review.dismiss();return;}
            String number=inventory.getText().toString().trim();
            if (!number.matches("[0-9]{1,7}")) {inventory.setError("请核对库存"); return;}
            String key=id.getText().toString().trim();
            if (key.isEmpty()) {id.setError("请输入年份和赛事名"); return;}
            ClockPolicy.Input input=new ClockPolicy.Input(key,TYPES[race.getSelectedItemPosition()],
                    loss.isChecked(),retry.isChecked(),free.isChecked(),Integer.parseInt(number),!safe.isChecked());
            ClockPolicy.Decision result=policy.review(input);
            AlertDialog.Builder prompt=new AlertDialog.Builder(host).setTitle(result.allowed?"可以手动重赛":"本次不建议重赛")
                    .setMessage(result.reason+"\n本场已用 "+policy.used(key)+" 个。仅在游戏中实际完成重赛后登记一次。")
                    .setNegativeButton("返回",null);
            if (result.allowed) {
                String receipt=key+"#"+(result.free?"free":String.valueOf(policy.used(key)+1));
                prompt.setPositiveButton("已手动重赛，登记",(d,w)->{
                    if (!valid()) return;
                    ClockPolicy.Decision answer=policy.confirm(input,receipt);
                    String note=answer.reason;
                    if (answer.allowed) {
                        int remaining=input.inventory-(answer.free ? 0 : 1);
                        android.content.SharedPreferences prefs=host.getSharedPreferences("plan",0);
                        prefs.edit().putInt("clockStock",remaining).apply();
                        String warning=ClockPolicy.warning(remaining,prefs.getInt("clockLow",10));
                        if (!warning.isEmpty()) note+=" · "+warning;
                    }
                    Toast.makeText(host,note,Toast.LENGTH_LONG).show();
                    review.dismiss();
                });
            }
            prompt.show();
        });
    }
}
