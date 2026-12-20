package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.View;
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
    private int goal, filter;
    private ScenarioGuide book;
    private String runner;
    private Button purpose, detail, scenario, character;
    private TextView explanation, advice;
    private CheckBox sync;
    private AlertDialog dialog;

    static void show(MainActivity host, SharedPreferences plan) {
        new ScenarioDialog(host, plan).open();
    }

    private ScenarioDialog(MainActivity host, SharedPreferences plan) {
        this.host = host;
        goal = plan.getInt("scenarioGoal", ScenarioGuide.ALL);
        filter = plan.getInt("scenarioFilter", 0);
        book = ScenarioGuide.find(plan.getString("scenarioId", ""), goal, filter);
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
        form.addView(button, host.full(8));
        return button;
    }

    private void open() {
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = form(scroll);
        purpose = field(form, () -> pick("选择用途", ScenarioGuide.GOALS, goal, index -> {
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
        character = field(form, this::pickRunner);
        sync = new CheckBox(host);
        sync.setTextColor(MainActivity.INK);
        sync.setMinHeight(host.dp(48));
        form.addView(sync, host.full(6));
        host.label(form, "计划仅作指引，请在游戏内手动选择剧本和角色。助手不会自动进本，无法保证同时达成多个目标或获得 SS 评价。",
                13, MainActivity.MUTED, false, 10);
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("剧本与角色")
                .setView(scroll).setNegativeButton("取消", null)
                .setPositiveButton("保存计划", (d, w) -> {
                    if (book != null) host.saveScenario(book, goal, filter, runner, sync.isChecked());
                });
        if (book != null) builder.setNeutralButton("清除计划", (d, w) ->
                host.saveScenario(null, ScenarioGuide.ALL, 0, "", false));
        dialog = builder.show();
        refresh();
    }

    private void refresh() {
        purpose.setText("用途 · " + ScenarioGuide.GOALS[goal]);
        String[] filters = ScenarioGuide.filters(goal);
        detail.setVisibility(filters.length == 0 ? View.GONE : View.VISIBLE);
        if (filters.length > 0)
            detail.setText((goal == ScenarioGuide.RACE ? "距离 · " : "属性 · ") + filters[filter]);
        explanation.setText(ScenarioGuide.explanation(goal));
        if (book != null) book = ScenarioGuide.find(book.id, goal, filter);
        int size = ScenarioGuide.choices(goal, filter).size();
        scenario.setText(book == null ? "选择剧本 · " + size + " 个可选" : "剧本 · " + book.name);
        advice.setVisibility(book == null ? View.GONE : View.VISIBLE);
        if (book != null) advice.setText(book.use + "\n" + book.tip + "\n剧本白因子 · " + book.white());
        character.setText("角色 · " + (runner.isEmpty() ? "暂不指定" : runner));
        sync.setVisibility(goal == ScenarioGuide.BLUE ? View.VISIBLE : View.GONE);
        sync.setChecked(false);
        if (goal == ScenarioGuide.BLUE)
            sync.setText("保存时将优先训练改为" + ScenarioGuide.STATS[filter]);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(book != null);
    }

    private void pick(String title, String[] items, int current, IntConsumer select) {
        new AlertDialog.Builder(host).setTitle(title)
                .setSingleChoiceItems(items, current, (d, index) -> {
                    d.dismiss();
                    select.accept(index);
                }).setNegativeButton("返回", null).show();
    }

    private void pickBook() {
        List<ScenarioGuide> choices = ScenarioGuide.choices(goal, filter);
        String[] names = new String[choices.size()];
        for (int i = 0; i < names.length; i++) {
            ScenarioGuide entry = choices.get(i);
            names[i] = entry.name + "\n" + entry.use;
        }
        pick("选择一个剧本", names, choices.indexOf(book), index -> {
            book = choices.get(index);
            boolean checked = sync.isChecked();
            refresh();
            sync.setChecked(checked);
        });
    }

    private void pickRunner() {
        String[] presets = RunnerNames.presets();
        String[] options = new String[presets.length + 2];
        options[0] = "暂不指定";
        int current = runner.isEmpty() ? 0 : options.length - 1;
        for (int i = 0; i < presets.length; i++) {
            options[i + 1] = presets[i];
            if (runner.equals(presets[i])) current = i + 1;
        }
        options[options.length - 1] = "自定义角色和衣装";
        pick("角色预设", options, current, index -> {
            if (index == options.length - 1) customRunner();
            else setRunner(index == 0 ? "" : options[index]);
        });
    }

    private void setRunner(String label) {
        runner = label;
        character.setText("角色 · " + (runner.isEmpty() ? "暂不指定" : runner));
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
        EditText alias = input(form, "常用称呼（可选）");
        Matcher saved = Pattern.compile("([^［（]+)(?:［([^］]+)］)?(?:（([^）]+)）)?").matcher(runner);
        if (saved.matches()) {
            name.setText(saved.group(1));
            costume.setText(saved.group(2));
            alias.setText(saved.group(3));
        }
        AlertDialog edit = new AlertDialog.Builder(host).setTitle("自定义角色")
                .setView(scroll).setNegativeButton("取消", null).setPositiveButton("使用", null).show();
        edit.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String label = RunnerNames.display(name.getText().toString(),
                    costume.getText().toString(), alias.getText().toString());
            if (label.isEmpty() || label.length() > 80 || label.matches("(?s).*\\p{Cc}.*")) {
                name.setError("请填写角色名，完整称呼不超过 80 个字符");
                return;
            }
            setRunner(label);
            edit.dismiss();
        });
    }
}
