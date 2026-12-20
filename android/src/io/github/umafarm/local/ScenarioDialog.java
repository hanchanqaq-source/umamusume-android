package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.View;
import android.view.Gravity;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keep a draft separate from the active training settings until the user saves it. */
final class ScenarioDialog {
    private final MainActivity host;
    private int goal, filter, route;
    private final PlanTargets targets = new PlanTargets();
    private Button extra, surface, style, skills, parents;
    private ScenarioGuide book;
    private String runner;
    private Button purpose, detail, scenario, character, calendar, guide, supports;
    private TextView traits;
    private TextView explanation, advice;
    private CheckBox sync;
    private boolean syncDefault,arenaDraft;
    private AlertDialog dialog;

    static void forArena(MainActivity host,ArenaLineup.Pick pick,int group) {
        ScenarioDialog draft=new ScenarioDialog(host,host.getSharedPreferences("plan",0));
        draft.runner=pick.name;
        draft.goal=ScenarioGuide.RACE;
        draft.filter=group==4 ? 1 : group;
        draft.targets.surface=group==4 ? 1 : 0;
        draft.targets.style=pick.style();
        draft.targets.skills=PlanTargets.template(pick.style(),draft.filter);
        draft.targets.manualPair="";
        draft.targets.schedule=new RaceDraft(null);
        draft.book=draft.targets.ordered(draft.goal,draft.filter).get(0);
        draft.syncDefault=true;
        draft.arenaDraft=true;
        draft.open();
    }

    static void show(MainActivity host, SharedPreferences plan) {
        new ScenarioDialog(host, plan).open();
    }

    private ScenarioDialog(MainActivity host, SharedPreferences plan) {
        this.host = host;
        route = ClimaxCalendar.route(plan.getInt("climaxRoute", ClimaxCalendar.MILE));
        targets.schedule = new RaceDraft(plan.getStringSet("raceEdits",null));
        goal = ScenarioGuide.fromStorage(plan.getInt("scenarioGoal", ScenarioGuide.ALL));
        filter = plan.getInt("scenarioFilter", 0);
        book = ScenarioGuide.selected(plan.getString("scenarioId", ""), goal, filter);
        if (book == null) {
            goal = ScenarioGuide.ALL;
            filter = 0;
        }
        runner = plan.getString("scenarioRunner", "");
        targets.extra = goal == ScenarioGuide.BLUE ? PlanTargets.secondary(filter,plan.getInt("scenarioExtra",-1)) : -1;
        targets.surface = plan.getInt("scenarioSurface",0) == 1 ? 1 : 0;
        int style = plan.getInt("scenarioStyle",4);
        targets.style = style >= 0 && style < 5 ? style : 4;
        targets.skills = plan.getString("scenarioSkills","");
        targets.manualPair=plan.getString("parentSelection","");
        syncDefault = plan.getBoolean("scenarioSync",true);
    }

    private LinearLayout form(ScrollView scroll) {
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(host.dp(20), host.dp(6), host.dp(20), host.dp(12));
        scroll.addView(form);
        return form;
    }

    private Button field(LinearLayout form, Runnable choose) {
        Button button = host.button("", MainActivity.GREEN, 0xffe4f2eb, v -> choose.run());
        button.setAllCaps(false);
        form.addView(button, host.full(8));
        return button;
    }

    private void open() {
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = form(scroll);
        host.label(form, "1　选择培育角色", 15, MainActivity.INK, true, 4);
        character = field(form, this::pickRunner);
        traits = host.label(form, "", 13, MainActivity.MUTED, false, 6);
        host.label(form, "2　用途与剧本", 15, MainActivity.INK, true, 14);
        purpose = field(form,this::purpose);
        LinearLayout options = new LinearLayout(host);
        boolean compact = host.getResources().getConfiguration().screenWidthDp >= 340 &&
                host.getResources().getConfiguration().fontScale <= 1.2f;
        if (!compact) options.setOrientation(LinearLayout.VERTICAL);
        form.addView(options,host.full(0));
        detail = field(options, () -> pick(goal == ScenarioGuide.RACE ? "目标距离" : "主属性",
                ScenarioGuide.filters(goal), filter, index -> {
                    filter = index;
                    targets.extra = PlanTargets.secondary(filter,targets.extra);
                    refresh();
                }));
        extra = field(options,this::secondary);
        surface = field(options,() -> pick("目标场地",PlanTargets.SURFACES,targets.surface,
                i -> { targets.surface = i; refresh(); }));
        if (compact) for (Button item : new Button[]{detail,extra,surface}) {
            LinearLayout.LayoutParams size = host.weighted(item == detail ? 0 : 8);
            size.topMargin = host.dp(8);
            size.height = LinearLayout.LayoutParams.MATCH_PARENT;
            item.setLayoutParams(size);
            item.setTextSize(15);
        }
        style = field(form,this::style);
        skills = field(form,this::skillGoals);
        explanation = host.label(form, "", 14, MainActivity.MUTED, false, 8);

        scenario = field(form, this::pickBook);
        advice = host.label(form, "", 14, MainActivity.INK, false, 8);

        calendar = host.button("", MainActivity.WHITE, MainActivity.GREEN, v ->
                new CalendarDialog(host, route, targets.schedule, (next,schedule) -> {
                    targets.schedule = schedule;
                    route = next;
                    renderCalendar();
                }).show());
        form.addView(calendar, host.full(8));
        guide = field(form, () -> showGuide(false));
        host.label(form, "3　选双亲，再配支援卡", 15, MainActivity.INK, true, 14);
        parents=field(form,()->{
            String text=ParentPairDialog.select(host,runnerName(),goal,filter,targets,true,this::refresh);
            if (targets.parents.isEmpty()) host.message(text);
        });
        host.label(form,"先比计划里的技能因子和目标红因子，再比共同 GⅠ、目标蓝星。点推荐组合可自己换。",13,MainActivity.MUTED,false,6);
        field(form, () -> ParentPairDialog.show(host,runnerName(),goal,filter,targets,this::refresh))
                .setText("添加双亲候选 · 查看战绩");
        supports = field(form, () -> showGuide(true));
        sync = new CheckBox(host);
        sync.setChecked(syncDefault);
        sync.setTextColor(MainActivity.INK);
        sync.setMinHeight(host.dp(48));
        form.addView(sync, host.full(6));
        host.label(form, "双亲和支援卡会根据本机录入资料试配。请在游戏里自行编组、开局和排赛程。",
                13, MainActivity.MUTED, false, 10);
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("培育计划")
                .setView(scroll).setNegativeButton("取消", null)
                .setPositiveButton("保存计划", (d, w) -> {
                    if (book != null) host.saveScenario(book, goal, filter, runner, sync.isChecked(), route, targets);
                });
        if (book != null && !arenaDraft) builder.setNeutralButton("清除计划", (d, w) ->
                host.saveScenario(null, ScenarioGuide.ALL, 0, "", false, route, targets));
        dialog = builder.show();
        refresh();
    }

    private void purpose() {
        int[] values = {ScenarioGuide.BLUE, ScenarioGuide.RACE, ScenarioGuide.ALL};
        int selected = goal == ScenarioGuide.BLUE ? 0 : goal == ScenarioGuide.RACE ? 1 : goal == ScenarioGuide.ALL ? 2 : -1;
        pick("这匹要用来做什么？",new String[]{
                "种马 · 留给下一代\n想传的技能、主副属性和亲本组合",
                "大赛马 · 自己上场\n场地、距离、跑法和本局想学的技能",
                "自由选剧本\n保留当前训练设置，查看全部剧本"},selected,i -> {
            if (values[i] != goal) {
                goal = values[i];
                filter = goal == ScenarioGuide.RACE ? PlanTargets.initialDistance(host.runners.traits(runner)) : 0;
                targets.extra = -1;
                sync.setChecked(true);
                refresh();
            }
        });
    }

    private void secondary() {
        String[] names = new String[5];
        int[] indexes = new int[5];
        names[0] = "只练主属性";
        indexes[0] = -1;
        int position = 0, n = 1;
        for (int i=0; i<5; i++) if (i != filter) {
            indexes[n] = i;
            names[n] = "兼练" + ScenarioGuide.STATS[i];
            if (i == targets.extra) position = n;
            n++;
        }
        pick("主练" + ScenarioGuide.STATS[filter],names,position,i -> {
            targets.extra = indexes[i]; refresh();
        });
    }

    private void skillGoals() {
        ScrollView scroll = new ScrollView(host);
        LinearLayout list = form(scroll);
        host.label(list,goal == ScenarioGuide.BLUE ? "希望后代继承的技能提示" : "本局想学的技能",
                16,MainActivity.INK,true,0);
        host.label(list,SkillGroups.NOTES[targets.style],14,MainActivity.MUTED,false,6);
        EditText input = input(list,"输入技能原名，用顿号分隔");
        input.setSingleLine(false);
        input.setMaxLines(4);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(160)});
        input.setText(targets.skills);
        String aptitude=host.runners.traits(runner);
        int distance=goal==ScenarioGuide.RACE ? filter : aptitude==null ? -1 : PlanTargets.initialDistance(aptitude);
        String template=PlanTargets.template(targets.style,distance);
        host.label(list,(runner.isEmpty() ? "" : RunnerCatalog.title(runner)+" · ")+(distance<0 ? "适性待确认" : ScenarioGuide.DISTANCE[distance])+" · "+SkillGroups.NAMES[targets.style],
                14,MainActivity.GREEN,true,8);
        host.label(list,template,14,MainActivity.INK,false,6);
        if (distance>=0) field(list,()->input.setText(template)).setText("套用跑法＋距离模板");
        field(list,()->input.setText(SkillGroups.EXAMPLES[targets.style])).setText("只用跑法模板");
        field(list,()->{input.setText("");input.requestFocus();}).setText("清空后自定义");
        for (String name : SkillGroups.EXAMPLES[targets.style].split("、")) {
            field(list,() -> {
                String text = input.getText().toString().trim();
                for (String s : text.split("[、,，]")) if (SkillGroups.key(s).equals(SkillGroups.key(name))) return;
                input.setText(text + (text.isEmpty() ? "" : "、") + name);
            }).setText("＋  " + name);
        }
        host.label(list,"套用会替换输入框，保存前可增删。种马距离按本机适性建议，双亲推荐会比较整组。",13,MainActivity.MUTED,false,10);
        new AlertDialog.Builder(host).setTitle(SkillGroups.NAMES[targets.style] + " · 技能目标").setView(scroll)
                .setNegativeButton("取消",null).setPositiveButton("应用",(d,i) -> {
                    targets.skills = input.getText().toString().trim(); refresh();
                }).show();
    }

    private void style() {
        String[] options = new String[5];
        for (int i=0; i<5; i++) options[i] = SkillGroups.NAMES[i] + "\n" + SkillGroups.EXAMPLES[i];
        pick("目标跑法与技能示例",options,targets.style,i -> {
            targets.style = i;
            refresh();
        });
    }

    private void refresh() {
        parents.setText("双亲 · "+ParentPairDialog.select(host,runnerName(),goal,filter,targets,false,this::refresh));
        purpose.setText(goal == ScenarioGuide.ALL ? "选用途 · 种马或大赛马" : "用途 · " + ScenarioGuide.GOALS[goal]);
        String[] filters = ScenarioGuide.filters(goal);
        detail.setVisibility(filters.length == 0 ? View.GONE : View.VISIBLE);
        if (filters.length > 0)
            detail.setText((goal == ScenarioGuide.RACE ? "距离 · " : "主属性 · ") + filters[filter]);
        boolean race = goal == ScenarioGuide.RACE, parent = goal == ScenarioGuide.BLUE;
        ((View)detail.getParent()).setVisibility(filters.length == 0 ? View.GONE : View.VISIBLE);
        extra.setVisibility(parent ? View.VISIBLE : View.GONE);
        extra.setText(targets.extra < 0 ? "副属性 · 可选" : "副属性 · " + ScenarioGuide.STATS[targets.extra]);
        surface.setVisibility(race ? View.VISIBLE : View.GONE);
        surface.setText("场地 · " + PlanTargets.SURFACES[targets.surface]);
        style.setVisibility(race || parent ? View.VISIBLE : View.GONE);
        style.setText("目标跑法 · " + SkillGroups.NAMES[targets.style]);
        skills.setVisibility(style.getVisibility());
        skills.setText((parent ? "想传的技能" : "想学的技能") + " · " +
                (targets.skills.isEmpty() ? "选例子或填写" : targets.skills));
        explanation.setVisibility(goal == ScenarioGuide.ALL ? View.GONE : View.VISIBLE);
        int size = ScenarioGuide.ordered(goal, filter).size();
        String caption = book == null ? "选择剧本" : "climax".equals(book.id) ? "巅峰杯" : book.name;
        scenario.setText(caption + "  ·  查看全部 " + size + " 个剧本");
        advice.setVisibility(book == null ? View.GONE : View.VISIBLE);
        if (book != null) {
            boolean recommended = targets.recommended(goal,filter).contains(book);
            String prefix = goal == ScenarioGuide.ALL ? "" : recommended ? "推荐理由　" : "自行选择　";
            advice.setText(prefix + book.tip + (goal == ScenarioGuide.WHITE ? "\n剧本因子 · " + book.white() : ""));
        }
        renderCalendar();
        renderRunner();
        sync.setVisibility(race || parent ? View.VISIBLE : View.GONE);
        sync.setText("按计划训练 · " + targets.recommendation(goal,filter));

    }

    private void renderCalendar() {
        guide.setVisibility(book == null ? View.GONE : View.VISIBLE);
        guide.setText("查看训练目标和练法");
        supports.setText(book == null ? "先选择剧本，再查看配卡" : "支援卡 · 攻略参考与我的卡池");
        supports.setEnabled(book != null);
        supports.setAlpha(book == null ? 0.55f : 1f);
        calendar.setVisibility(book != null && "climax".equals(book.id) ? View.VISIBLE : View.GONE);
        calendar.setText("查看赛程 · " + ClimaxCalendar.title(route) + " · " + targets.schedule.total(route) + " 场" + (targets.schedule.edited(route) ? " · 自定" : ""));
    }

    private String runnerName() {
        return runner.split("[［\\[（(]", 2)[0].trim();
    }

    private void showGuide(boolean cards) {
        if (book == null) return;
        ScenarioBuilds build = ScenarioBuilds.forBook(book.id, route);
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = form(scroll);
        String title = "climax".equals(book.id) ? "巅峰杯" : book.name;
        boolean race = goal == ScenarioGuide.RACE;
        if (race || goal == ScenarioGuide.BLUE) {
            host.label(form,targets.headline(goal,filter),16,MainActivity.INK,true,2);
            host.label(form,targets.recommendation(goal,filter) + "　" + (race ? "想学" : "想传") + " · " +
                    (targets.skills.isEmpty() ? "未指定" : targets.skills),14,MainActivity.GREEN,false,5);
            if (targets.style != 4) host.label(form,SkillGroups.NOTES[targets.style],13,MainActivity.MUTED,false,5);
        }
        host.label(form, title + " · " + build.style, 15, MainActivity.GREEN, true, 4);
        if (cards) {
            LinearLayout deck = tile(host, form, 0xffe7f5ee, false);
            host.label(deck, "攻略参考 · 六个位置", 16, MainActivity.INK, true, 0);
            host.label(deck, build.deck(), 15, MainActivity.GREEN, true, 6);
            String lineup = build.examples;
            if (!build.special.isEmpty()) lineup += "\n" + SupportPool.TYPES[build.types[5]] + " · " + build.special;
            String who = runnerName();
            if (!who.isEmpty()) lineup = lineup.replace(who, who + "（同名需换）");
            host.label(deck, lineup, 14, MainActivity.INK, false, 6);
            host.label(deck, "这是按剧本整理的一套示例。冲突时换同类型的其他角色。开局前配好，全程沿用。", 13, MainActivity.MUTED, false, 8);
            int[] slots = build.adjusted(PlanTargets.primary(goal,filter),targets.alternate(goal,filter));
            LinearLayout personal = tile(host, form, 0xfff1f5f3, false);
            host.label(personal,"按本局目标试配",16,MainActivity.INK,true,0);
            host.label(personal,ScenarioBuilds.deck(slots),15,MainActivity.GREEN,true,6);
            if (!java.util.Arrays.equals(slots,build.types))
                host.label(personal,"从重复类型中换出位置，补上目标属性卡，保留剧本友人或团队。",14,MainActivity.INK,false,6);
            host.label(personal,"按已录入的卡和突破等级试配，最多借一张。还没比较技能、训练效果和实际胜率。",14,MainActivity.MUTED,false,5);
            personal.addView(host.button("查看我的卡池与缺口", MainActivity.WHITE, MainActivity.GREEN,
                    v -> SupportPoolDialog.show(host, who, slots, build.special)),host.full(10));
        } else {
            LinearLayout chosen = tile(host, form, 0xffe7f5ee, false);
            String base = host.runners.traits(runner);
            int dist = goal == ScenarioGuide.RACE ? filter : build.max;
            host.label(chosen, runner.isEmpty() ? "尚未指定角色" : RunnerCatalog.title(runner), 16, MainActivity.INK, true, 0);
            host.label(chosen, ScenarioBuilds.traitsText(base), 13, MainActivity.MUTED, false, 4);
            if (dist < build.min || dist > build.max)
                host.label(chosen,"目标距离与本页参考路线不同，请重新核对剧本和配卡。",14,0xff98520b,true,6);
            if (base != null && !(race ? targets.fitsRace(base,dist) : ScenarioBuilds.fits(base,build.min,build.max)))
                host.label(chosen,"这匹马有适性低于 B，请先补适性或另选路线。",14,0xff98520b,true,6);
            if ("climax".equals(book.id) && targets.schedule.edited(route))
                host.label(chosen,"已调整赛程。下面按原路线推荐，增补比赛请另核对距离和适性。",14,0xff98520b,true,6);
            if (race && targets.surface == 1 && "climax".equals(book.id))
                host.label(chosen,"巅峰杯现有路线都是草地，沙地目标请另核对赛程。",14,0xff98520b,true,6);
            String examples = host.runners.suitable(race ? dist : build.min,race ? dist : build.max,race ? targets : null);
            host.label(chosen, (race ? "场地、距离与指定跑法" : "草地与路线距离") + "初始 B 以上 · " +
                    (examples.isEmpty() ? "暂无匹配记录" : examples), 13, MainActivity.GREEN, false, 6);
            LinearLayout training = tile(host, form, 0xfff1f5f3, false);
            host.label(training, ScenarioGuide.DISTANCE[dist] + " · 五维参考目标", 16, MainActivity.INK, true, 0);
            LinearLayout stats = new LinearLayout(host);
            training.addView(stats,host.full(9));
            for (String pair : build.targets(goal,filter,targets.extra).split("　")) {
                String[] parts = pair.split(" ");
                LinearLayout column = new LinearLayout(host);
                column.setOrientation(LinearLayout.VERTICAL);
                stats.addView(column,host.weighted(0));
                host.label(column,parts[0],13,MainActivity.MUTED,false,0).setGravity(Gravity.CENTER);
                TextView number = host.label(column,parts[1],15,MainActivity.GREEN,true,2);
                number.setGravity(Gravity.CENTER);
                number.setMaxLines(1);
                number.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            host.label(training, build.focus, 14, MainActivity.INK, false, 8);
            if (goal == ScenarioGuide.BLUE || goal == ScenarioGuide.WHITE) {
                LinearLayout note = tile(host,form,0xfffff4df,false);
                host.label(note,"白因子有什么用？",15,MainActivity.INK,true,0);
                host.label(note,"技能因子有机会给后代技能提示，比赛因子可补属性或提示。这个剧本的因子可补 " +
                        book.white() + "。是否获得和触发都有随机性。",14,MainActivity.MUTED,false,5);
            }
            host.label(training, "这组数值是初次试跑的参考线，未实测达成率。不同跑法、支援卡、回复技能和赛道需要调整。", 13, MainActivity.MUTED, false, 6);
        }
        new AlertDialog.Builder(host).setTitle(cards ? "支援卡搭配" : "训练目标和练法")
                .setView(scroll).setPositiveButton("返回", null).show();
    }

    private void pick(String title, String[] items, int current, IntConsumer select) {
        pickCards(host, title, items, current, select);
    }

    static LinearLayout tile(MainActivity host, LinearLayout list, int fill, boolean selected) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(host.dp(14), host.dp(11), host.dp(14), host.dp(11));
        GradientDrawable bg = host.shape(selected ? 0xffdef6ec : fill, 14);
        if (selected) bg.setStroke(host.dp(2), MainActivity.GREEN);
        box.setBackground(bg);
        list.addView(box, host.full(8));
        return box;
    }

    static void pickCards(MainActivity host, String title, String[] items, int current, IntConsumer select) {
        pickCards(host,title,items,current,select,null);
    }

    private static void pickCards(MainActivity host,String title,String[] items,int current,IntConsumer select,int[] ratings) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(host.dp(14), host.dp(2), host.dp(14), host.dp(8));
        scroll.addView(list);
        AlertDialog chooser = new AlertDialog.Builder(host).setTitle(title)
                .setView(scroll).setNegativeButton("返回", null).create();
        if (ratings!=null) host.label(list,"符合用途得 2 星，参考路线或目标赛道适性达 B 再加 1 星。仅供选剧本参考。",14,MainActivity.MUTED,false,4);
        for (int i = 0; i < items.length; i++) {
            boolean selected = current == i;
            String[] lines = items[i].split("\\n", 2);
            LinearLayout box = tile(host, list, 0xffeff5f3, selected);
            LinearLayout top = new LinearLayout(host);
            top.setGravity(Gravity.CENTER_VERTICAL);
            box.addView(top, host.full(0));
            TextView heading = new TextView(host);
            heading.setText(lines[0]);
            heading.setTextSize(16);
            heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            heading.setTextColor(selected ? MainActivity.GREEN : MainActivity.INK);
            top.addView(heading, host.weighted(0));
            if (ratings!=null) {
                TextView stars=new TextView(host);
                stars.setText(new String[]{"☆☆☆","★☆☆","★★☆","★★★"}[ratings[i]]);
                stars.setTextColor(0xffa45b00);
                stars.setTextSize(16);
                stars.setPadding(host.dp(6),0,0,0);
                top.addView(stars);
                if (selected) host.label(box,"已选",12,MainActivity.GREEN,true,2);
            } else if (selected) {
                TextView tag = new TextView(host);
                tag.setText("已选");
                tag.setTextSize(13);
                tag.setTextColor(MainActivity.GREEN);
                tag.setPadding(host.dp(8),0,0,0);
                top.addView(tag);
            }
            if (lines.length == 2) host.label(box, lines[1], 13, MainActivity.MUTED, false, 3);
            box.setSelected(selected);
            box.setFocusable(true);
            box.setMinimumHeight(host.dp(48));
            box.setGravity(Gravity.CENTER_VERTICAL);
            int index = i;
            box.setOnClickListener(v -> {
                chooser.dismiss();
                select.accept(index);
            });
        }
        chooser.show();
    }

    private void pickBook() {
        List<ScenarioGuide> choices = targets.ordered(goal, filter);
        int count = goal == ScenarioGuide.ALL ? 0 : targets.recommended(goal,filter).size();
        String[] names = new String[choices.size()];
        int[] ratings=goal==ScenarioGuide.ALL ? null : new int[choices.size()];
        for (int i = 0; i < names.length; i++) {
            ScenarioGuide entry = choices.get(i);
            ScenarioBuilds build = ScenarioBuilds.forBook(entry.id, route);
            String traits = host.runners.traits(runner);
            if (ratings!=null) ratings[i]=targets.fitRating(i<count,traits,goal,filter,build);
            String match = traits == null ? "" : goal == ScenarioGuide.RACE
                    ? targets.fitsRace(traits,filter) ? " · 大赛适性 B 以上" : " · 核对大赛适性"
                    : ScenarioBuilds.fits(traits,build.min,build.max) ? " · 参考路线适性 B 以上" : " · 核对适性";
            String reason = goal == ScenarioGuide.BLUE && i < count ? targets.recommendation(goal,filter)
                    : goal == ScenarioGuide.BLUE ? build.style : entry.use;
            names[i] = entry.name + "\n" + (i < count ? "推荐 · " : "") + reason + match;
        }
        pickCards(host,"全部 " + choices.size() + " 个剧本" + (count > 0 ? " · 推荐 " + count + " 个" : ""), names, choices.indexOf(book), index -> {
            book = choices.get(index);
            boolean checked = sync.isChecked();
            refresh();
            sync.setChecked(checked);
        },ratings);
    }

    private void pickRunner() {
        host.runners.open(runner, this::setRunner, this::customRunner, () -> { host.rosterChanged(); renderRunner(); });
    }

    private void renderExplanation() {
        String hint = ScenarioGuide.explanation(goal);
        String base = host.runners.traits(runner);
        if (goal == ScenarioGuide.RACE && base != null) {
            String styleRank = targets.style == 4 ? "" : "　" + SkillGroups.NAMES[targets.style] + " " + base.charAt(6+targets.style);
            boolean ok = targets.fitsRace(base,filter);
            hint = "初始适性　" + PlanTargets.SURFACES[targets.surface] + " " + base.charAt(targets.surface)
                    + "　" + ScenarioGuide.DISTANCE[filter] + " " + base.charAt(filter+2) + styleRank
                    + (ok ? "。请按赛道确认技能。" : "。有适性低于 B，建议先补适性或调整目标。");
        }
        explanation.setText(hint);
    }

    private void renderRunner() {
        renderExplanation();
        host.runners.display(character, runner);
        traits.setVisibility(runner.isEmpty() ? View.GONE : View.VISIBLE);
        traits.setText(ScenarioBuilds.traitsText(host.runners.traits(runner)));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(book != null && host.runners.selectable(runner));
    }

    private void setRunner(String label) {
        runner = label;
        targets.manualPair="";
        refresh();
    }

    private EditText input(LinearLayout parent, String hint) {
        EditText value = new EditText(host);
        value.setSingleLine(true);
        value.setHint(hint);
        parent.addView(value, host.full(6));
        return value;
    }

    private void customRunner() {
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = form(scroll);
        EditText name = input(form, "角色名");
        EditText costume = input(form, "衣装名（可选）");
        CheckBox owned = new CheckBox(host);
        owned.setText("已确认拥有该角色和衣装");
        form.addView(owned, host.full(8));
        Matcher saved = Pattern.compile("([^［（]+)(?:［([^］]+)］)?(?:（([^）]+)）)?").matcher(runner);
        if (saved.matches()) {
            name.setText(saved.group(1));
            costume.setText(saved.group(2));
        }
        AlertDialog edit = new AlertDialog.Builder(host).setTitle("自定义角色")
                .setView(scroll).setNegativeButton("取消", null).setPositiveButton("使用", null).show();
        edit.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String label = RunnerNames.display(name.getText().toString(),
                    costume.getText().toString(), "");
            if (label.isEmpty() || label.length() > 80 || label.matches("(?s).*\\p{Cc}.*")) {
                name.setError("请填写角色名，完整称呼不超过 80 个字符");
                return;
            }
            if (!host.runners.selectable(label)) {
                costume.setError("这套衣装还未确认拥有，请更新名单后再选");
                return;
            }
            if (!owned.isChecked()) {
                owned.setError("请确认已拥有");
                return;
            }
            setRunner(label);
            edit.dismiss();
        });
    }
}
