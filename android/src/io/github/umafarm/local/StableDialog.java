package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import static io.github.umafarm.local.MainActivity.*;
import static io.github.umafarm.local.StableFilter.*;

/** The example and the unsaved preview have no persistence controls. */
final class StableDialog {
    private static final int MINT_BG = 0xffe8f6ef, SAND = 0xfffff4df;
    private static final String[] STATES = {"种马", "锁定", "已标记", "待核对", "大赛主力", "大赛替补",RARE,PAIR};
    private static final String EXAMPLE = "01|示例甲|3速|6耐3速|2|直線一口氣、後追彎道○\n"
            + "02|示例甲|3耐|9耐|1|先鋒\n03|示例乙|2速|3耐2速|1|直線一口氣\n"
            + "04|示例丙|2|7|1|快速\n05|示例丁|1|5|0|无|已标记\n"
            + "06|示例戊|1|4|0|无|大赛主力|草地 · 中距离 · 前列\n07|示例己|2|9|0|无"
            + "\n08|示例庚|1速|7速|3|前列彎道○、前列直線○、豎起尾巴";
    private final MainActivity host;
    private final SharedPreferences prefs;
    private LinearLayout main;
    private int style = -1;
    private static final String[] MODES = {"沿用培育计划","自动比较四种跑法","领头","前列","居中","后追"};

    static void show(MainActivity host) { new StableDialog(host).open(); }

    private StableDialog(MainActivity host) {
        this.host = host;
        prefs = host.getSharedPreferences("stable_filter", MainActivity.MODE_PRIVATE);
    }

    private LinearLayout form(ScrollView scroll) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(host.dp(16), host.dp(4), host.dp(16), host.dp(14));
        scroll.addView(box);
        return box;
    }

    private void hint(LinearLayout box, String text) {
        host.label(box, text, 13, MUTED, false, 6);
    }

    private void open() {
        ScrollView scroll = new ScrollView(host);
        main = form(scroll);
        render();
        new AlertDialog.Builder(host).setTitle("马库筛选").setView(scroll)
                .setNegativeButton("返回", null).show();
    }

    private int order() {
        int sort = prefs.getInt("sort", 0);
        return sort >= 0 && sort < SORTS.length ? sort : 0;
    }

    private void render() {
        main.removeAllViews();
        String rows = prefs.getString("rows", "");
        SharedPreferences plan = host.getSharedPreferences("plan",0);
        int goal = ScenarioGuide.fromStorage(plan.getInt("scenarioGoal",ScenarioGuide.ALL));
        int focus = goal == ScenarioGuide.BLUE ? plan.getInt("scenarioFilter",-1) : -1;
        if (focus >= 5) focus = -1;
        int inherit=goal==ScenarioGuide.BLUE ? plan.getInt("inheritStyle",-1) : -1;
        int current = style == -1 ? (inherit>=0 && inherit<5 ? inherit : plan.getInt("scenarioStyle",4)) : style;
        String skills = style == -1 ? plan.getString("scenarioSkills","") : "";
        boolean chosen = current>=0 && current<4;
        String label = chosen ? SkillGroups.NAMES[current] : "自动比较四种";
        String blue = focus < 0 ? "最高单项" : ScenarioGuide.STATS[focus];
        main.addView(host.button("跑法 · " + label + "　更换",GREEN,MINT_BG,v ->
                ScenarioDialog.pickCards(host,"本次按哪种跑法筛",MODES,style==-1 ? 0 : style==4 ? 1 : style+2,i -> {
                    style = i==0 ? -1 : i==1 ? 4 : i-2;
                    render();
                })),host.full(4));
        hint(main,"只看结算出的技能白因子。已学技能用于比赛配队，不计入遗传。家族蓝星看" + blue + "。");
        hint(main,RULE);
        if (!skills.isEmpty()) hint(main,"培育计划 · " + SkillPlan.summary(skills));
        else if (chosen) hint(main, SkillPlan.CORE[current] + "、" + SkillPlan.COMMON);
        main.addView(host.button("录入马库与自定条件", WHITE, GREEN, v -> edit()),host.full(8));
        main.addView(host.button("查看跑法、权重和标记",GREEN,MINT_BG,v -> explain()),host.full(6));
        main.addView(host.button("查看筛选示例 · 不保存",GREEN,MINT_BG,v -> {
            ScrollView scroll = new ScrollView(host);
            ranked(form(scroll),EXAMPLE,4,"",-1);
            new AlertDialog.Builder(host).setTitle("自动排序示例").setView(scroll).setNegativeButton("返回",null).show();
        }),host.full(6));
        if (!host.hall.entries.isEmpty())
            hint(main,"殿堂快照 "+host.hall.entries.size()+" 匹 · 本机自动标记。仅统计识别到的技能因子，保留游戏原标记。");
        ranked(main,rows,current,skills,focus);
        if (!prefs.getString("targets","").trim().isEmpty())
            main.addView(host.button("按自定条件复查",GREEN,MINT_BG,v ->
                    preview("已保存的条件",rows,prefs.getString("targets",""),prefs.getInt("minimum",1),order())),host.full(10));
    }

    private void ranked(LinearLayout list,String rows,int current,String skills,int focus) {
        Report r;
        if (list==main && !host.hall.entries.isEmpty()) {
            java.util.List<ArenaLineup.Pick> pool=ArenaTeams.pool(host,rows);
            r=host.hall.rank(rows,current,skills,focus,ArenaLineup.arrange(pool),host.registered,pool);
        } else r=automatic(rows,current,skills,focus);
        if (r.rows.isEmpty()) {
            host.label(list,"本机还没有马库记录",16,INK,true,16);
            hint(list,"先录入结算白因子、蓝星和用途。每次打开会重新排序。这里不会扫描或更改游戏。");
            return;
        }
        if (!r.warning.isEmpty()) hint(list,r.warning);
        host.label(list,"共 " + r.rows.size() + " 匹 · 例外复核 " + r.counts[2] +
                " · 清理候选 " + r.counts[3] + " · 保护 " + r.protectedCount(),16,GREEN,true,14);
        hint(list,"竞技场登记队员、同衣装待核对项、建议首发、原标记和大赛马受保护。助手不会删除或转籍。");
        LinearLayout cards = new LinearLayout(host);
        cards.setOrientation(LinearLayout.VERTICAL);
        list.addView(cards,host.full(0));
        display(cards,r,false);
    }

    private void explain() {
        ScrollView scroll = new ScrollView(host);
        LinearLayout list = form(scroll);
        host.label(list,"按结算白因子逐项匹配",16,GREEN,true,4);
        hint(list,RULE);
        hint(list,"每档按得分排。目标技能白每项 100 分，同属性家族蓝每星 10 分，本体蓝每星再加 1 分。自动比较时只取命中最多的一种跑法。");
        for (int i=0;i<SkillGroups.NAMES.length;i++) {
            LinearLayout card = ScenarioDialog.tile(host,list,MINT_BG,false);
            host.label(card,new String[]{"领头（逃）","前列（先）","居中（差）","后追（追）","通用"}[i] + " · " + SkillGroups.EXAMPLES[i],15,INK,true,0);
            hint(card,SkillGroups.NOTES[i]);
        }
        hint(list,"同属性 9 蓝用白饭，6–8 蓝用饮料，3–5 蓝用巧克力。家族蓝星不能代替本体三星蓝。已自定义的图标优先。");
        list.addView(host.button("看全部图标",GREEN,MINT_BG,v -> BreedingDialog.legend(host)),host.full(10));
        new AlertDialog.Builder(host).setTitle("怎么筛种马").setView(scroll).setNegativeButton("返回",null).show();
    }

    private void preview(String title, String rows, String targets, int minimum, int sort) {
        ScrollView scroll = new ScrollView(host);
        results(form(scroll), rows, targets, minimum, sort, false);
        new AlertDialog.Builder(host).setTitle(title).setView(scroll).setNegativeButton("返回", null).show();
    }

    private void results(LinearLayout box, String rows, String targets, int minimum, int sort, boolean only) {
        Report report = review(rows, targets, minimum, sort);
        hint(box, "只按本机录入内容给出建议，不读取游戏，不会转移或删除。");
        if (report.rows.isEmpty()) {
            LinearLayout card = ScenarioDialog.tile(host, box, MINT_BG, false);
            host.label(card, "尚未录入马匹", 16, GREEN, true, 0);
            hint(card, "种马按技能白和蓝因子挑。大赛主力、替补请单独注明，避免被列为清理候选。");
            if (!targets.isEmpty()) hint(card, "目标 · " + targets + "  最少 " + minimum + " 项");
            return;
        }
        LinearLayout header = ScenarioDialog.tile(host, box, MINT_BG, false);
        host.label(header, "共 " + report.rows.size() + " 匹 · 清理候选 " + report.counts[3]
                + " · 保护与待核对 " + report.counts[HOLD], 15, INK, true, 0);
        hint(header, report.warning.isEmpty() ? "种马 · 本体蓝 3 星，目标技能至少命中 " + minimum + " 项\n" + targets : report.warning);
        hint(header, RULE+" 大赛马、锁定、已标记和资料不全均受保护。");
        CheckBox filter = new CheckBox(host);
        filter.setText("只看清理候选");
        filter.setTextColor(GREEN);
        filter.setMinHeight(host.dp(48));
        filter.setChecked(only);
        box.addView(filter, host.full(2));
        hint(box, sort < 3 ? "每档按" + SORTS[sort] + "从高到低排列，同分并列。" : "每档先看技能命中数，同分再比家族" + SORTS[sort].substring(4) + "星数。");
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list, host.full(0));
        filter.setOnCheckedChangeListener((v, checked) -> display(list, report, checked));
        display(list, report, only);
    }

    private void display(LinearLayout list, Report report, boolean only) {
        list.removeAllViews();
        if (only && report.counts[3] == 0) hint(list, "没有清理候选。取消勾选可查看全部记录。");
        int[] icons = BreedingDialog.currentIcons(host);
        int previous = -1;
        for (Row row : report.rows) {
            if (only && row.group != 3) continue;
            if (!row.auto && previous != row.group) {
                previous = row.group;
                host.label(list, GROUPS[previous] + " · " + report.counts[previous], 16, GREEN, true, 12);
            }
            LinearLayout card = ScenarioDialog.tile(host, list, row.group == 3 ? SAND : 0xffeff5f3, false);
            String rank = row.group == HOLD ? "" : (row.tied ? "并列" : "") + "第 " + row.rank + "  ·  ";
            host.label(card, rank + row.title, 15, INK, true, 0);
            if (row.auto && row.group!=HOLD) host.label(card,AUTO[row.group] + (row.tag<0 ? "" : " · 同属性 " + TAGS[row.tag-6]),14,GREEN,true,3);
            int icon = MarkLegend.suggested(host,row,icons);
            String advice = row.snapshot && icon>=0 ? "本机 · "+MarkLegend.ICONS[icon]+(row.protectedMark ? " · 原标记保留" : "") :
                    icon >= 0 ? (row.raceIcon >= 0 ? "大赛马" : "种马") + " · 建议用" + MarkLegend.ICONS[icon]
                    : row.group == HOLD || row.protectedMark ? "保护 · 保留原标记" : "不改标记";
            android.widget.TextView tag = host.label(card, advice, 14, row.group < 3 ? GREEN : MUTED, true, 4);
            if (row.auto && row.group==3) tag.setVisibility(android.view.View.GONE);
            if (icon >= 0) {
                tag.setCompoundDrawables(MarkLegend.symbol(host,icon,22), null, null, null);
                tag.setCompoundDrawablePadding(host.dp(6));
                tag.setOnClickListener(v -> BreedingDialog.legend(host));
            }
            if (!row.factor.isEmpty()) host.label(card,row.factor,14,0xff27589b,true,4);
            hint(card, row.reason + "　· 第 " + row.line + " 行");
        }
    }

    private EditText field(LinearLayout parent, String title, String value, boolean numeric) {
        hint(parent, title);
        EditText input = new EditText(host);
        input.setContentDescription(title);
        input.setSingleLine(true);
        if (numeric) input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setTextSize(15);
        input.setText(value);
        parent.addView(input, host.full(0));
        return input;
    }

    private void edit() {
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = form(scroll);
        LinearLayout rule = ScenarioDialog.tile(host, form, MINT_BG, false);
        host.label(rule, "种马 · 想传什么技能？", 16, INK, true, 0);
        EditText targets = field(rule, "白因子中的技能，用顿号分隔", prefs.getString("targets", ""), false);
        targets.setHint("可留空，默认按跑法自动比较");
        rule.addView(host.button("按跑法添加目标技能",GREEN,WHITE,v -> {
            String[] options = new String[SkillGroups.NAMES.length];
            for (int i=0; i<options.length; i++)
                options[i] = SkillGroups.NAMES[i] + "\n" + SkillGroups.EXAMPLES[i];
            ScenarioDialog.pickCards(host,"选择技能组",options,-1,i -> {
                String[] skills = SkillGroups.EXAMPLES[i].split("、");
                boolean[] picked = new boolean[skills.length];
                new AlertDialog.Builder(host).setTitle("勾选想传的技能")
                        .setMultiChoiceItems(skills,picked,(d,index,on) -> picked[index]=on)
                        .setNegativeButton("取消",null).setPositiveButton("添加",(d,index) -> {
                            String value = targets.getText().toString().trim();
                            for (int j=0; j<skills.length; j++) {
                                if (!picked[j]) continue;
                                boolean duplicate = false;
                                for (String item : value.split("[,，、]"))
                                    if (SkillGroups.key(item).equals(SkillGroups.key(skills[j]))) duplicate = true;
                                if (!duplicate) value += (value.isEmpty() ? "" : "、") + skills[j];
                            }
                            targets.setText(value);
                        }).show();
            });
        }),host.full(6));
        EditText minimum = field(rule, "最低命中数", String.valueOf(prefs.getInt("minimum", 1)), true);
        hint(rule, "只按结算白因子原名核对，○ 和 ◎ 分开。低蓝多项复核门槛取 3 与最低命中数中较高者。");
        int[] sort = {order()};
        Button order = host.button("档内排序 · " + SORTS[sort[0]], GREEN, 0xffffffff,
                v -> ScenarioDialog.pickCards(host, "档内从高到低", SORTS, sort[0], i -> {
                    sort[0] = i;
                    ((Button)v).setText("档内排序 · " + SORTS[i]);
                }));
        rule.addView(order, host.full(8));
        EditText rows = new EditText(host);
        rows.setContentDescription("每行一匹的马库名单");
        rows.setGravity(Gravity.TOP | Gravity.START);
        rows.setTextSize(15);
        rows.setMinLines(4);
        rows.setMaxLines(10);
        rows.setText(prefs.getString("rows", ""));
        form.addView(host.button("逐匹添加", WHITE, GREEN, v -> append(rows)), host.full(12));
        host.label(form, "批量编辑 · 每行一匹", 15, INK, true, 10);
        hint(form, "编号|名称|本体蓝|家族蓝|白总数|全部白因子\n如 3速 和 6耐3速，旧记录可只写星数。零个白因子写「无」。");
        hint(form,"用途可追加 |已标记、|锁定 或 |待核对。大赛马可写 |大赛主力|草地·中距离·前列 或 |大赛替补。");
        hint(form,"手动核对后可追加 |稀缺技能白|直線一口氣 或 |目标红绿双三星。前者须同时出现在本匹白因子和目标中，后者须确认目标红、绿因子各 3 星。");
        rows.setHint("01|示例甲|3|8|2|前列彎道○、快速\n02|示例乙|2|6|0|无|锁定");
        form.addView(rows, host.full(4));
        hint(form, "预览不写入。保存会替换本机马库及筛选条件，不改培育计划。");
        AlertDialog editor = new AlertDialog.Builder(host).setTitle("条件与名单").setView(scroll)
                .setPositiveButton("保存", null).setNeutralButton("预览", null).setNegativeButton("取消", null).show();
        editor.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            if (targets.getText().toString().trim().isEmpty()) {
                ScrollView box = new ScrollView(host);
                ranked(form(box),rows.getText().toString(),4,"",-1);
                new AlertDialog.Builder(host).setTitle("自动筛选预览").setView(box).setNegativeButton("返回",null).show();
            } else preview("预览 · 未保存",rows.getText().toString(),targets.getText().toString(),
                    number(minimum.getText().toString()),sort[0]);
        });
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String wanted = targets.getText().toString().trim();
            int threshold = number(minimum.getText().toString());
            Report validation = review("", wanted, threshold, sort[0]);
            if (!wanted.isEmpty() && !validation.warning.isEmpty()) {
                targets.setError(validation.warning);
                targets.requestFocus();
                return;
            }
            String data = rows.getText().toString();
            Runnable save = () -> {
                prefs.edit().putString("targets", wanted).putInt("minimum", threshold)
                        .putInt("sort", sort[0]).putString("rows", data).apply();
                editor.dismiss();
                render();
            };
            if (data.trim().isEmpty() && !prefs.getString("rows", "").trim().isEmpty()) {
                new AlertDialog.Builder(host).setTitle("将本机马库保存为空名单？")
                        .setNegativeButton("返回", null).setPositiveButton("保存空名单", (d, i) -> save.run()).show();
            } else save.run();
        });
    }

    private void append(EditText rows) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout box = form(scroll);
        SharedPreferences plan = host.getSharedPreferences("plan",0);
        EditText[] fields = {
                field(box, "唯一编号", "", false), field(box, "角色与衣装", RunnerCatalog.title(plan.getString("scenarioRunner","")), false),
                field(box, "本体蓝 · 如 3速 或 3", "", false), field(box, "本体加双亲 · 如 6耐3速、9耐 或 9", "", false),
                field(box, "白因子总数", "", true), field(box, "全部白因子，用顿号分隔。零个写无", "", false)
        };
        box.addView(host.button("勾选已出的技能因子",GREEN,MINT_BG,v -> {
            java.util.Set<String> options = new java.util.LinkedHashSet<>();
            String wanted = plan.getString("scenarioSkills","");
            for (String part : (wanted + "、" + String.join("、",SkillGroups.EXAMPLES)).split("[、,，]"))
                if (!part.trim().isEmpty()) options.add(part.trim());
            String old = fields[5].getText().toString().trim();
            if (!old.isEmpty() && !old.equals("无") && !old.equals("無"))
                for (String item : old.split("[、,，]")) if (!item.trim().isEmpty()) options.add(item.trim());
            String[] choices=options.toArray(new String[0]);
            boolean[] marked=new boolean[choices.length];
            for (int i=0;i<choices.length;i++) for (String item:old.split("[、,，]"))
                if (item.trim().equals(choices[i])) marked[i]=true;
            new AlertDialog.Builder(host).setTitle("只勾结算实际出现的白因子")
                    .setMultiChoiceItems(choices,marked,(d,i,on) -> marked[i]=on)
                    .setNegativeButton("取消",null).setPositiveButton("填入草稿",(d,w) -> {
                        java.util.List<String> chosen=new java.util.ArrayList<>();
                        for (int i=0;i<choices.length;i++) if (marked[i]) chosen.add(choices[i]);
                        fields[5].setText(chosen.isEmpty() ? "无" : String.join("、",chosen));
                        if (fields[4].getText().toString().trim().isEmpty())
                            fields[4].setText(String.valueOf(chosen.size()));
                    }).show();
        }),host.full(6));
        hint(box,"只录结算出的白因子。即使已经学会，没出白因子的技能也不要填。");
        boolean race = ScenarioGuide.fromStorage(plan.getInt("scenarioGoal",0)) == ScenarioGuide.RACE;
        String note = "";
        if (race) {
            int distance = plan.getInt("scenarioFilter",-1), running = plan.getInt("scenarioStyle",4);
            note = PlanTargets.SURFACES[plan.getInt("scenarioSurface",0)==1 ? 1 : 0] +
                    (distance>=0 && distance<4 ? " · " + ScenarioGuide.DISTANCE[distance] : "") +
                    (running>=0 && running<4 ? " · " + SkillGroups.NAMES[running] : "");
        }
        LinearLayout raceInfo=new LinearLayout(host), rareInfo=new LinearLayout(host);
        raceInfo.setOrientation(LinearLayout.VERTICAL);
        rareInfo.setOrientation(LinearLayout.VERTICAL);
        EditText event = field(raceInfo,"大赛马备注 · 场地、距离、跑法或比赛",note,false);
        EditText rare = field(rareInfo,"已核实的稀缺技能白 · 填结算原名","",false);
        raceInfo.setVisibility(race ? android.view.View.VISIBLE : android.view.View.GONE);
        rareInfo.setVisibility(android.view.View.GONE);
        int[] state = {race ? 4 : 0};
        box.addView(host.button("用途与状态 · " + STATES[state[0]], GREEN, MINT_BG,
                v -> ScenarioDialog.pickCards(host, "用途与保护状态", STATES, state[0], i -> {
                    state[0] = i;
                    ((Button)v).setText("用途与状态 · " + STATES[i]);
                    raceInfo.setVisibility(i==4 || i==5 ? android.view.View.VISIBLE : android.view.View.GONE);
                    rareInfo.setVisibility(i==6 ? android.view.View.VISIBLE : android.view.View.GONE);
                })), host.full(8));
        box.addView(raceInfo,host.full(2));
        box.addView(rareInfo,host.full(2));
        hint(box, "已标记或锁定的马匹优先选保护状态。大赛马只需编号、名称和用途。");
        hint(box, "仅在已核实后选「稀缺技能白」或「目标红绿双三星」。后者表示目标红、绿因子各 3 星。");
        AlertDialog add = new AlertDialog.Builder(host).setTitle("添加一匹").setView(scroll)
                .setPositiveButton("加入草稿", null).setNegativeButton("取消", null).show();
        add.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String[] parts = new String[fields.length];
            for (int i = 0; i < parts.length; i++) {
                parts[i] = fields[i].getText().toString().trim();
                if ((i < 2 && parts[i].isEmpty()) || parts[i].matches("(?s).*[|｜\\r\\n].*")) {
                    fields[i].setError("请填写编号和名称，字段内不能有竖线或换行");
                    fields[i].requestFocus();
                    return;
                }
            }
            if (parts[4].equals("0") && parts[5].isEmpty()) parts[5] = "无";
            String line = String.join("|", parts) + (state[0] == 0 ? "" : "|" + STATES[state[0]]);
            if (state[0]==6) {
                String name=rare.getText().toString().trim();
                if (name.isEmpty() || name.matches("(?s).*[|｜\\r\\n].*") ||
                        !SkillPlan.parse(parts[5]).containsKey(SkillGroups.key(name))) {
                    rare.setError("请填本匹已出的一个稀缺技能白原名"); return;
                }
                line+="|"+name;
            }
            if ((state[0]==4 || state[0]==5) && !event.getText().toString().trim().isEmpty()) {
                String value = event.getText().toString().trim();
                if (value.length()>100 || value.matches("(?s).*[|｜\\r\\n].*")) {
                    event.setError("最多 100 字，不可含竖线、换行"); return;
                }
                line += "|" + value;
            }
            if (rows.length() > 0 && rows.getText().charAt(rows.length()-1) != '\n') rows.append("\n");
            rows.append(line);
            add.dismiss();
        });
    }
}
