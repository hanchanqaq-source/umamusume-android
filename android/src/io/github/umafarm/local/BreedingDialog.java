package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import static io.github.umafarm.local.MainActivity.*;

/** Manual, offline review. Only plan values and icon choices go to preferences. */
final class BreedingDialog {
    private static final String[] DISTANCES = {"短距离","一哩","中距离","长距离"};
    private static final String[] STYLES = {"领头","前列","居中","后追"};
    private static final String[] BLUE = {"任意","速度","耐力","力量","毅力","智力"};
    private static final String[] RED = {"任意","草地","沙地","短距离","一哩","中距离","长距离","领头","前列","居中","后追"};
    private static final String[] MARKS = {"用途优选","因子候选","技能组候选"};
    private static final String[] ICONS = MarkLegend.ICONS;
    private static final String[] WHY = {"条件都达标，优先作亲本", "蓝红达标，留作因子备选", "指定白因子达标，留作技能备选"};
    private final MainActivity host;
    private final SharedPreferences plans;

    private final Runnable onSaved;

    static void show(MainActivity host, Runnable onSaved) {
        BreedingDialog screen = new BreedingDialog(host, onSaved);
        screen.plan(screen.lastPlan());
    }

    static int[] currentIcons(MainActivity host) {
        BreedingDialog screen = new BreedingDialog(host, null);
        String key = "plan." + screen.lastPlan() + ".icon";
        int[] chosen = new int[MARKS.length];
        for (int i = 0; i < chosen.length; i++) chosen[i] = screen.plans.getInt(key + i, i);
        return chosen;
    }

    static void legend(MainActivity host) {
        MarkLegend.show(host, currentIcons(host));
    }

    private int lastPlan() {
        int last = plans.getInt("last",5);
        return last >= 0 && last < DISTANCES.length * STYLES.length ? last : 5;
    }

    static void summary(MainActivity host, LinearLayout box) {
        BreedingDialog screen = new BreedingDialog(host, null);
        int id = screen.lastPlan();
        String key = "plan." + id + ".";
        SharedPreferences saved = screen.plans;
        box.removeAllViews();
        host.section(box, screen.purpose(id)).setText(saved.contains(key+"blue") ? "已保存" : "默认条件");
        screen.factor(box,"蓝因子",0xff255fa4,BLUE[saved.getInt(key+"blue",0)] + "   本体"
                + minimum(saved.getString(key+"self","3")) + "   合计" + minimum(saved.getString(key+"family","9")));
        screen.hint(box,"蓝色传五维属性。6 耐 3 速是本体和双亲合计。");
        screen.factor(box,"红因子",0xffb44749,RED[saved.getInt(key+"red",0)] + "   本体"
                + minimum(saved.getString(key+"stars","1")));
        screen.hint(box,"红色提升适性，包括场地、距离或跑法。");
        screen.factor(box,"白因子",MUTED,"总数" + minimum(saved.getString(key+"total","0"))
                + "   指定命中" + minimum(saved.getString(key+"hits","0")));
        screen.hint(box,"白色包括技能提示、比赛和剧本因子。学过的技能不一定会变成可传的白因子。");
    }

    static void reroll(MainActivity host) {
        BreedingDialog screen = new BreedingDialog(host,null);
        screen.budget(screen.lastPlan());
    }

    private void budget(int id) {
        String key = "plan." + id + ".";
        ScrollView scroll = new ScrollView(host);
        LinearLayout box = form(scroll);
        host.label(box,"结算核对用途 · " + purpose(id),16,GREEN,true,0);
        hint(box,"与种马页当前保存的筛选用途同步。只计算建议，不会用 TP 或宝石。");
        CheckBox reroll = check(box,"开启结算重抽建议",plans.getBoolean(key+"reroll",false));
        CheckBox freeOnly = check(box,"仅活动免费时建议重抽",plans.getBoolean(key+"freeOnly",false));
        LinearLayout line = row(box);
        EditText limit = field(line,"每局最多次数",plans.getString(key+"limit","1"),true);
        EditText reserve = field(line,"抽后保留 TP",plans.getString(key+"reserve","0"),true);
        line.setVisibility(reroll.isChecked() ? View.VISIBLE : View.GONE);
        freeOnly.setVisibility(line.getVisibility());
        reroll.setOnCheckedChangeListener((v,on) -> {
            line.setVisibility(on ? View.VISIBLE : View.GONE);
            freeOnly.setVisibility(line.getVisibility());
        });
        hint(box,"平时只考虑自然恢复的 TP。以游戏实际显示价格为准，30 TP 也会扣体力。活动免费另选。不会补药或用宝石。");
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("TP 重抽建议")
                .setView(scroll).setNegativeButton("取消",null).setPositiveButton("保存",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!host.canEditScenario()) { notice("计划已锁定"); return; }
            SharedPreferences.Editor save = plans.edit().putBoolean(key+"reroll",reroll.isChecked());
            if (reroll.isChecked()) {
                save.putBoolean(key+"freeOnly",freeOnly.isChecked());
                int n = number(limit), r = number(reserve);
                if (n < 1 || n > 99 || r < 0 || r > 999) { notice("最多次数填 1–99，保留 TP 填 0–999"); return; }
                save.putString(key+"limit",String.valueOf(n)).putString(key+"reserve",String.valueOf(r));
            }
            save.apply();
            dialog.dismiss();
        });
    }

    private static String minimum(String n) {
        return "0".equals(n) ? "不限" : " ≥ " + n;
    }

    private void factor(LinearLayout box, String name, int color, String value) {
        LinearLayout line = row(box);
        line.setPadding(0, host.dp(10), 0, 0);
        host.label(line,name,14,color,true,0).setLayoutParams(new LinearLayout.LayoutParams(host.dp(78),-2));
        host.label(line,value,14,INK,false,0).setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
    }

    private BreedingDialog(MainActivity host, Runnable onSaved) {
        this.host = host;
        this.onSaved = onSaved;
        plans = host.getSharedPreferences("breeding_plans",MainActivity.MODE_PRIVATE);
    }

    private String purpose(int id) {
        return DISTANCES[id/STYLES.length] + " · " + STYLES[id%STYLES.length];
    }

    private LinearLayout form(ScrollView scroll) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(host.dp(18),host.dp(5),host.dp(18),host.dp(12));
        scroll.addView(box);
        return box;
    }

    private LinearLayout row(LinearLayout box) {
        LinearLayout line = new LinearLayout(host);
        box.addView(line,host.full(2));
        return line;
    }

    private LinearLayout column(LinearLayout line, String name) {
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        line.addView(col,new LinearLayout.LayoutParams(0,-2,1));
        host.label(col,name,13,INK,true,5);
        return col;
    }

    private Spinner pick(LinearLayout line, String name, String[] values, int initial) {
        Spinner spinner = new Spinner(host);
        spinner.setContentDescription(name);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(host,android.R.layout.simple_spinner_item,values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(initial);
        spinner.setMinimumHeight(host.dp(46));
        column(line,name).addView(spinner,host.full(0));
        return spinner;
    }

    private EditText field(LinearLayout line, String name, String value, boolean numeric) {
        EditText input = new EditText(host);
        input.setContentDescription(name);
        input.setTextSize(15);
        input.setSingleLine(true);
        if (numeric) input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSelectAllOnFocus(true);
        input.setText(value);
        column(line,name).addView(input,host.full(0));
        return input;
    }

    private void hint(LinearLayout box, String value) {
        host.label(box,value,13,MUTED,false,4);
    }

    private CheckBox check(LinearLayout box, String text, boolean checked) {
        CheckBox flag = new CheckBox(host);
        flag.setText(text);
        flag.setTextColor(INK);
        flag.setChecked(checked);
        flag.setMinHeight(host.dp(44));
        box.addView(flag,host.full(3));
        return flag;
    }

    private int number(EditText input) {
        String text = input.getText().toString().trim();
        return text.matches("[0-9]{1,3}") ? Integer.parseInt(text) : -1;
    }

    private static String[] names(EditText input) {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return new String[0];
        String[] result = text.split("[,，、]",-1);
        for (int i=0; i<result.length; i++) result[i] = result[i].trim();
        return result;
    }

    private void notice(String message) {
        Toast.makeText(host,message,Toast.LENGTH_LONG).show();
    }

    private LinearLayout fold(LinearLayout box, String name) {
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(View.GONE);
        Button toggle = host.button(name+"　＋",GREEN,0xffe4f2eb,v -> {
            boolean open = body.getVisibility() == View.VISIBLE;
            body.setVisibility(open ? View.GONE : View.VISIBLE);
            ((Button)v).setText(name + (open ? "　＋" : "　－"));
        });
        box.addView(toggle,host.full(8));
        box.addView(body,host.full(0));
        return body;
    }

    private void quick(LinearLayout line, String title, Runnable action) {
        Button button = host.button(title,0xffffffff,GREEN,v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,-2,1);
        if (line.getChildCount()>0) params.setMarginStart(host.dp(5));
        button.setPadding(host.dp(3),host.dp(6),host.dp(3),host.dp(6));
        line.addView(button,params);
    }

    private String threshold(EditText input, String suffix) {
        int n = number(input);
        return n < 0 ? "待填" : n == 0 ? "不限" : "≥"+n+suffix;
    }

    private void plan(int id) {
        String key = "plan." + id + ".";
        ScrollView scroll = new ScrollView(host);
        LinearLayout box = form(scroll);
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("种马筛选 · " + purpose(id))
                .setView(scroll).setNeutralButton("核对本局",null).setNegativeButton("关闭",null)
                .setPositiveButton("保存",null).create();
        box.addView(host.button("切换距离与跑法",GREEN,0xffe4f2eb,v -> {
            String[] labels = new String[DISTANCES.length*STYLES.length];
            for (int i=0; i<labels.length; i++) labels[i] = purpose(i) +
                    (plans.contains("plan." + i + ".blue") ? "　已保存" : "");
            new AlertDialog.Builder(host).setTitle("切换会放弃未保存的修改")
                    .setItems(labels,(d,index) -> {
                        if (index != id) { dialog.dismiss(); plan(index); }
                    }).setNegativeButton("取消",null).show();
        }),host.full(0));
        hint(box,"点模板可预览。保存只影响当前用途。");
        LinearLayout shortcuts = row(box);
        TextView rules = host.label(box,"",14,INK,false,10);
        hint(box,"按结算出的因子给收藏建议。重抽预算在培育页设置。");
        LinearLayout details = fold(box,"自定义筛选");
        LinearLayout colors = row(details);
        Spinner blue = pick(colors,"蓝因子",BLUE,plans.getInt(key+"blue",0));
        Spinner red = pick(colors,"红因子",RED,plans.getInt(key+"red",0));
        LinearLayout stars = row(details);
        EditText self = field(stars,"本体蓝",plans.getString(key+"self","3"),true);
        EditText family = field(stars,"合计蓝",plans.getString(key+"family","9"),true);
        EditText redStars = field(stars,"本体红",plans.getString(key+"stars","1"),true);
        hint(details,"填最低星数。单项 0–3，合计含双亲 0–9。填 0 不限星数。");
        EditText wanted = field(row(details),"目标白因子，用逗号分开",plans.getString(key+"wanted",""),false);
        wanted.setHint("如 前列彎道○、良好場地○");
        LinearLayout white = row(details);
        EditText hits = field(white,"至少命中",plans.getString(key+"hits","0"),true);
        EditText total = field(white,"白因子总数下限",plans.getString(key+"total","0"),true);
        hint(details,"命中填 0 时不限技能。填写结算白因子的原名。赛事白因子和比赛胜场分开核对。");
        LinearLayout marks = fold(box,"设置收藏图标");
        hint(marks,"每匹只建议一个收藏图标。优选先用，因子候选补蓝红，技能组候选补白因子。不标记也可能有其他用途。");
        Spinner[] icons = new Spinner[MARKS.length];
        for (int i=0; i<icons.length; i++)
            icons[i] = pick(row(marks),MARKS[i],ICONS,plans.getInt(key+"icon"+i,i));
        marks.addView(host.button("查看标记图例", GREEN, 0xffe4f2eb, v -> {
            int[] chosen = new int[icons.length];
            for (int i = 0; i < icons.length; i++) {
                chosen[i] = icons[i].getSelectedItemPosition();
                for (int k = 0; k < i; k++) {
                    if (chosen[k] == chosen[i]) { notice("请先选择三个不同的图标"); return; }
                }
            }
            MarkLegend.show(host, chosen);
        }), host.full(8));
        Runnable refresh = () -> {
            String whiteRule = "白因子总数" + threshold(total,"");
            if (number(hits) != 0) whiteRule += "，命中" + threshold(hits,"") + "\n" + wanted.getText()
                    + "\n白因子达标时，蓝红不足也可留作技能组。";
            rules.setText("蓝 · " + blue.getSelectedItem() + "　自身" + threshold(self,"星")
                    + "　合计" + threshold(family,"星") + "\n红 · " + red.getSelectedItem()
                    + "　自身" + threshold(redStars,"星") + "\n" + whiteRule);
        };
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) {}
            @Override public void afterTextChanged(Editable s) { refresh.run(); }
        };
        for (EditText edit : new EditText[]{self,family,redStars,wanted,hits,total})
            edit.addTextChangedListener(watcher);
        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent,View v,int position,long item) { refresh.run(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { refresh.run(); }
        };
        blue.setOnItemSelectedListener(listener);
        red.setOnItemSelectedListener(listener);
        refresh.run();
        // Presets change only the draft filters, never the TP budget or icon mapping.
        boolean[] preset = {false};
        for (String title : new String[]{"9 蓝","技能组"}) {
            quick(shortcuts,title,() -> {
                preset[0] = true;
                boolean skills = "技能组".equals(title);
                blue.setSelection(0);
                red.setSelection(0);
                self.setText("3");
                family.setText("9");
                redStars.setText("1");
                total.setText("0");
                String group = SkillGroups.EXAMPLES[id%STYLES.length];
                wanted.setText(skills ? group+"、良好場地○" : "");
                hits.setText(skills ? "2" : "0");
                refresh.run();
            });
        }
        quick(shortcuts,"还原",() -> { dialog.dismiss(); plan(id); });
        dialog.show();
        View.OnClickListener process = clicked -> {
            BreedingPolicy.Plan p = new BreedingPolicy.Plan();
            p.distance = DISTANCES[id/STYLES.length];
            p.style = STYLES[id%STYLES.length];
            p.blue = blue.getSelectedItem().toString();
            p.red = red.getSelectedItem().toString();
            p.minSelf = number(self);
            p.minFamily = number(family);
            p.minRed = number(redStars);
            p.minHits = number(hits);
            p.minWhites = number(total);
            p.wanted = names(wanted);
            p.freeOnly = plans.getBoolean(key+"freeOnly",false);
            p.reroll = plans.getBoolean(key+"reroll",false);
            if (p.reroll) {
                p.limit = StableFilter.number(plans.getString(key+"limit","1"));
                p.reserveTp = StableFilter.number(plans.getString(key+"reserve","0"));
            }
            String error = BreedingPolicy.validate(p);
            if (!error.isEmpty()) { notice(error); return; }
            int[] chosen = new int[icons.length];
            for (int i=0; i<icons.length; i++) {
                chosen[i] = icons[i].getSelectedItemPosition();
                for (int k=0; k<i; k++) {
                    if (chosen[k]==chosen[i]) { notice("请为三类建议分别选择不同图标"); return; }
                }
            }
            if (clicked == dialog.getButton(AlertDialog.BUTTON_NEUTRAL)) {
                sample(p,chosen);
                return;
            }
            SharedPreferences.Editor save = plans.edit().putInt("last",id)
                    .putInt(key+"blue",blue.getSelectedItemPosition()).putInt(key+"red",red.getSelectedItemPosition())
                    .putString(key+"self",""+p.minSelf).putString(key+"family",""+p.minFamily)
                    .putString(key+"stars",""+p.minRed).putString(key+"wanted",String.join("、",p.wanted))
                    .putString(key+"hits",""+p.minHits).putString(key+"total",""+p.minWhites);
            for (int i=0; i<chosen.length; i++) save.putInt(key+"icon"+i,chosen[i]);
            Runnable commit = () -> {
                save.apply();
                onSaved.run();
                notice("已保存 " + purpose(id));
                dialog.dismiss();
            };
            if (preset[0] && plans.contains(key+"blue")) {
                new AlertDialog.Builder(host).setTitle("更新 " + purpose(id) + " 的筛选？")
                        .setMessage("将替换原计划。点还原可重新加载已保存的条件。")
                        .setPositiveButton("替换",(d,w) -> commit.run()).setNegativeButton("返回",null).show();
            } else commit.run();
        };
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(process);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(process);
    }

    private void sample(BreedingPolicy.Plan p, int[] chosen) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout box = form(scroll);
        hint(box,"手填结算结果，本次输入不保存。仅在游戏中手动标记或重抽。");
        String[] blues = BLUE.clone(), reds = RED.clone();
        blues[0] = reds[0] = "请选择";
        LinearLayout colors = row(box);
        Spinner blue = pick(colors,"本体蓝",blues,0);
        Spinner red = pick(colors,"本体红",reds,0);
        LinearLayout stars = row(box);
        EditText self = field(stars,"蓝星数","",true);
        EditText family = field(stars,"含双亲蓝","",true);
        EditText redStars = field(stars,"红星数","",true);
        EditText total = field(row(box),"白因子总数","",true);
        CheckBox[] matches = new CheckBox[p.minHits>0 && p.wanted.length<=8 ? p.wanted.length : 0];
        if (matches.length>0) hint(box,"勾选实际获得的白因子");
        else if (p.minHits>0) hint(box,"目标为 " + String.join("、",p.wanted));
        LinearLayout typed = row(box);
        EditText found = field(typed,"命中的白因子，未命中留空","",false);
        if (p.minHits==0 || matches.length>0) typed.setVisibility(View.GONE);
        for (int i=0; i<matches.length; i++) matches[i] = check(box,p.wanted[i],false);
        found.setHint("用逗号分开");
        CheckBox complete = check(box,"已核对整份因子列表",false);
        if (p.reroll) hint(box,"仅在游戏明确只消耗 TP 时填写价格。没有重抽过请填 0 次。");
        CheckBox free=check(box,"本次已确认活动免费 · 0 TP",false);
        if (!p.reroll) free.setVisibility(View.GONE);
        LinearLayout budget = row(box);
        EditText price = field(budget,"单次 TP","",true);
        EditText tp = field(budget,"当前 TP","",true);
        EditText used = field(budget,"本局已抽","0",true);
        free.setOnCheckedChangeListener((v,on)->{price.setEnabled(!on);tp.setEnabled(!on);});
        budget.setVisibility(p.reroll ? View.VISIBLE : View.GONE);
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("本局核对 · " + p.distance + " · " + p.style)
                .setView(scroll).setPositiveButton("查看建议",null).setNegativeButton("返回",null)
                .setNeutralButton("示例",null).show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            // Evaluate a separate synthetic sample. Never mix it into the live form.
            BreedingPolicy.Sample s = new BreedingPolicy.Sample();
            s.blue = "速度"; s.red = "一哩"; s.self = 2; s.family = 8; s.redStars = 2;
            s.whiteCount = 4;
            s.whites = new String[]{"前列彎道○","良好場地○","正面對決","快速"};
            s.priceTp = 30; s.currentTp = 80; s.used = 0;
            result(p,s,chosen,"合成示例 · 速度 2 星，合计 8 蓝，一哩 2 星。\n白因子为 "
                    + String.join("、",s.whites) + "。\n当前 80 TP，单次 30 TP，已抽 0 次。\n\n");
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (blue.getSelectedItemPosition()==0 || red.getSelectedItemPosition()==0) {
                notice("请选择实际蓝、红因子"); return;
            }
            if (!complete.isChecked()) { notice("请核对整份因子列表后勾选确认"); return; }
            BreedingPolicy.Sample s = new BreedingPolicy.Sample();
            s.blue = blue.getSelectedItem().toString();
            s.red = red.getSelectedItem().toString();
            s.self = number(self);
            s.family = number(family);
            s.redStars = number(redStars);
            s.whiteCount = number(total);
            s.whites = names(found);
            if (matches.length>0) {
                java.util.ArrayList<String> selected = new java.util.ArrayList<>();
                for (CheckBox match : matches) if (match.isChecked()) selected.add(match.getText().toString());
                s.whites = selected.toArray(new String[0]);
            }
            s.verifiedFree=free.isChecked();
            s.priceTp = s.verifiedFree ? 0 : number(price);
            s.currentTp = number(tp);
            s.used = number(used);
            result(p,s,chosen,"");
        });
    }

    private void result(BreedingPolicy.Plan p, BreedingPolicy.Sample s, int[] chosen, String prefix) {
        BreedingPolicy.Result r = BreedingPolicy.review(p,s);
        String title = r.mark;
        if (!r.paused) for (int i=0; i<MARKS.length; i++)
            if (MARKS[i].equals(r.mark)) {
                title += " · " + ICONS[chosen[i]];
                prefix += WHY[i] + "。请在游戏内手动标记。\n\n";
            }
        new AlertDialog.Builder(host).setTitle(title).setMessage(prefix+r.summary())
                .setPositiveButton("返回核对",null).show();
    }
}
