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
    private ScenarioGuide book;
    private String runner;
    private Button purpose, detail, scenario, character, calendar, guide, supports;
    private TextView traits;
    private TextView explanation, advice;
    private CheckBox sync;
    private AlertDialog dialog;

    static void show(MainActivity host, SharedPreferences plan) {
        new ScenarioDialog(host, plan).open();
    }

    private ScenarioDialog(MainActivity host, SharedPreferences plan) {
        this.host = host;
        route = ClimaxCalendar.route(plan.getInt("climaxRoute", ClimaxCalendar.MILE));
        goal = ScenarioGuide.fromStorage(plan.getInt("scenarioGoal", ScenarioGuide.ALL));
        filter = plan.getInt("scenarioFilter", 0);
        book = ScenarioGuide.selected(plan.getString("scenarioId", ""), goal, filter);
        if (book == null) {
            goal = ScenarioGuide.ALL;
            filter = 0;
        }
        runner = plan.getString("scenarioRunner", "");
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
        purpose = field(form, () -> pick("按用途推荐剧本", ScenarioGuide.GOALS, goal, index -> {
            if (index != goal) {
                goal = index;
                filter = 0;
                refresh();
            }
        }));
        detail = field(form, () -> pick(goal == ScenarioGuide.RACE ? "目标距离" : "目标属性",
                ScenarioGuide.filters(goal), filter, index -> {
                    filter = index;
                    refresh();
                }));
        explanation = host.label(form, "", 14, MainActivity.MUTED, false, 8);

        scenario = field(form, this::pickBook);
        advice = host.label(form, "", 14, MainActivity.INK, false, 8);

        calendar = host.button("", MainActivity.WHITE, MainActivity.GREEN, v ->
                new CalendarDialog(host, route, next -> {
                    route = next;
                    renderCalendar();
                }).show());
        form.addView(calendar, host.full(8));
        guide = field(form, () -> showGuide(false));
        host.label(form, "3　选双亲，再配支援卡", 15, MainActivity.INK, true, 14);
        field(form, () -> ParentPairDialog.show(host, runnerName())).setText("双亲试配 · 因子与共同胜场");
        supports = field(form, () -> showGuide(true));
        sync = new CheckBox(host);
        sync.setTextColor(MainActivity.INK);
        sync.setMinHeight(host.dp(48));
        form.addView(sync, host.full(6));
        host.label(form, "保存只记录这局的目标。请在游戏里手动找角色、选剧本和排比赛。助手不会自动选马或打标。",
                13, MainActivity.MUTED, false, 10);
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("培育计划")
                .setView(scroll).setNegativeButton("取消", null)
                .setPositiveButton("保存计划", (d, w) -> {
                    if (book != null) host.saveScenario(book, goal, filter, runner, sync.isChecked(), route);
                });
        if (book != null) builder.setNeutralButton("清除计划", (d, w) ->
                host.saveScenario(null, ScenarioGuide.ALL, 0, "", false, route));
        dialog = builder.show();
        refresh();
    }

    private void refresh() {
        purpose.setText(goal == ScenarioGuide.ALL ? "按用途推荐剧本（可选）" : "推荐方向 · " + ScenarioGuide.GOALS[goal]);
        String[] filters = ScenarioGuide.filters(goal);
        detail.setVisibility(filters.length == 0 ? View.GONE : View.VISIBLE);
        if (filters.length > 0)
            detail.setText((goal == ScenarioGuide.RACE ? "距离 · " : "属性 · ") + filters[filter]);
        explanation.setVisibility(goal == ScenarioGuide.ALL ? View.GONE : View.VISIBLE);
        explanation.setText(ScenarioGuide.explanation(goal));
        int size = ScenarioGuide.ordered(goal, filter).size();
        String caption = book == null ? "选择剧本" : "climax".equals(book.id) ? "巅峰杯" : book.name;
        scenario.setText(caption + "  ·  查看全部 " + size + " 个剧本");
        advice.setVisibility(book == null ? View.GONE : View.VISIBLE);
        if (book != null) {
            boolean recommended = ScenarioGuide.find(book.id, goal, filter) != null;
            String prefix = goal == ScenarioGuide.ALL ? "" : recommended ? "推荐理由　" : "自行选择　";
            advice.setText(prefix + book.tip + "\n剧本白因子可增加　" + book.white());
        }
        renderCalendar();
        renderRunner();
        sync.setVisibility(goal == ScenarioGuide.BLUE ? View.VISIBLE : View.GONE);
        sync.setChecked(false);
        if (goal == ScenarioGuide.BLUE)
            sync.setText("保存时将优先训练改为" + ScenarioGuide.STATS[filter]);

    }

    private void renderCalendar() {
        guide.setVisibility(book == null ? View.GONE : View.VISIBLE);
        guide.setText("查看训练目标和练法");
        supports.setText(book == null ? "先选择剧本，再查看配卡" : "支援卡 · 攻略参考与我的卡池");
        supports.setEnabled(book != null);
        supports.setAlpha(book == null ? 0.55f : 1f);
        calendar.setVisibility(book != null && "climax".equals(book.id) ? View.VISIBLE : View.GONE);
        calendar.setText("查看赛程 · " + ClimaxCalendar.title(route) + " · " + ClimaxCalendar.count(route) + " 场");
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
            LinearLayout personal = tile(host, form, 0xfff1f5f3, false);
            host.label(personal,"我的卡池",16,MainActivity.INK,true,0);
            host.label(personal,"按已录入的卡和突破等级试配，最多借一张。还没比较技能、训练效果和实际胜率。",14,MainActivity.MUTED,false,5);
            personal.addView(host.button("查看我的卡池与缺口", MainActivity.WHITE, MainActivity.GREEN,
                    v -> SupportPoolDialog.show(host, who, build.types, build.special)),host.full(10));
        } else {
            LinearLayout chosen = tile(host, form, 0xffe7f5ee, false);
            String base = host.runners.traits(runner);
            int dist = goal == ScenarioGuide.RACE ? filter : build.max;
            host.label(chosen, runner.isEmpty() ? "尚未指定角色" : RunnerCatalog.title(runner), 16, MainActivity.INK, true, 0);
            host.label(chosen, ScenarioBuilds.traitsText(base), 13, MainActivity.MUTED, false, 4);
            if (dist < build.min || dist > build.max)
                host.label(chosen,"目标距离与本页参考路线不同，请重新核对剧本和配卡。",14,0xff98520b,true,6);
            if (base != null && !ScenarioBuilds.fits(base,build.min,build.max))
                host.label(chosen,"这匹马有适性低于 B，请先补适性或另选路线。",14,0xff98520b,true,6);
            String examples = host.runners.suitable(build.min,build.max);
            host.label(chosen, "草地与对应距离初始 B 以上 · " + (examples.isEmpty() ? "暂无匹配记录" : examples), 13, MainActivity.GREEN, false, 6);
            LinearLayout training = tile(host, form, 0xfff1f5f3, false);
            host.label(training, ScenarioGuide.DISTANCE[dist] + " · 五维参考目标", 16, MainActivity.INK, true, 0);
            host.label(training, build.targets(goal,filter), 15, MainActivity.GREEN, true, 6);
            host.label(training, build.focus, 14, MainActivity.INK, false, 8);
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
        ScrollView scroll = new ScrollView(host);
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(host.dp(14), host.dp(2), host.dp(14), host.dp(8));
        scroll.addView(list);
        AlertDialog chooser = new AlertDialog.Builder(host).setTitle(title)
                .setView(scroll).setNegativeButton("返回", null).create();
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
            if (selected) {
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
        List<ScenarioGuide> choices = ScenarioGuide.ordered(goal, filter);
        int count = goal == ScenarioGuide.ALL ? 0 : ScenarioGuide.choices(goal, filter).size();
        String[] names = new String[choices.size()];
        for (int i = 0; i < names.length; i++) {
            ScenarioGuide entry = choices.get(i);
            ScenarioBuilds build = ScenarioBuilds.forBook(entry.id, route);
            String traits = host.runners.traits(runner);
            String match = traits == null ? "" : ScenarioBuilds.fits(traits,build.min,build.max)
                    ? " · 参考路线适性 B 以上" : " · 核对适性";
            names[i] = entry.name + "\n" + (i < count ? "推荐 · " : "") + entry.use + match;
        }
        pick("全部 " + choices.size() + " 个剧本" + (count > 0 ? " · 推荐 " + count + " 个" : ""), names, choices.indexOf(book), index -> {
            book = choices.get(index);
            boolean checked = sync.isChecked();
            refresh();
            sync.setChecked(checked);
        });
    }

    private void pickRunner() {
        host.runners.open(runner, this::setRunner, this::customRunner);
    }

    private void renderRunner() {
        host.runners.display(character, runner);
        traits.setVisibility(runner.isEmpty() ? View.GONE : View.VISIBLE);
        traits.setText(ScenarioBuilds.traitsText(host.runners.traits(runner)));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(book != null && host.runners.selectable(runner));
    }

    private void setRunner(String label) {
        runner = label;
        renderRunner();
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
