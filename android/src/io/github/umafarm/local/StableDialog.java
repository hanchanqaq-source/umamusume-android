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
    private static final String[] STATES = {"普通", "锁定", "已标记", "待核对"};
    private static final String EXAMPLE = "01|示例甲|3|8|2|前列彎道○、良好場地○\n"
            + "02|示例甲|3|9|1|快速\n03|示例乙|2|6|1|前列弯道○\n"
            + "04|示例丙|2|7|1|快速\n05|示例丁|1|5|0|无|已标记\n"
            + "06|示例戊|1|4|0|无\n07|示例己|2|9|0|无";
    private final MainActivity host;
    private final SharedPreferences prefs;
    private LinearLayout main;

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
        String targets = prefs.getString("targets", "");
        int minimum = prefs.getInt("minimum", 1);
        main.addView(host.button("编辑条件与名单", WHITE, GREEN, v -> edit()), host.full(4));
        main.addView(host.button("查看图标及用途", GREEN, MINT_BG, v -> BreedingDialog.legend(host)), host.full(6));
        results(main, rows, targets, minimum, order(), false);
        main.addView(host.button("查看合成示例", GREEN, MINT_BG,
                v -> preview("合成示例 · 不保存", EXAMPLE, "前列弯道○、良好场地○", 1, 0)), host.full(12));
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
            hint(card, "可逐匹添加或批量粘贴。先查看建议标记，再勾选「只看淘汰候选」清点数量。");
            if (!targets.isEmpty()) hint(card, "目标 · " + targets + "  最少 " + minimum + " 项");
            return;
        }
        LinearLayout header = ScenarioDialog.tile(host, box, MINT_BG, false);
        host.label(header, "共 " + report.rows.size() + " 匹 · 淘汰候选 " + report.counts[3]
                + " · 待核对 " + report.counts[HOLD], 15, INK, true, 0);
        hint(header, report.warning.isEmpty() ? "马库独立规则 · 本体蓝 3 星，至少命中 " + minimum + " 项\n" + targets : report.warning);
        hint(header, "两项都不达标才列为淘汰候选。锁定、已标记和资料不全均受保护。");
        CheckBox filter = new CheckBox(host);
        filter.setText("只看淘汰候选");
        filter.setTextColor(GREEN);
        filter.setMinHeight(host.dp(48));
        filter.setChecked(only);
        box.addView(filter, host.full(2));
        hint(box, "档内按" + SORTS[sort] + "从高到低排列。同分并列，保留录入顺序。");
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list, host.full(0));
        filter.setOnCheckedChangeListener((v, checked) -> display(list, report, checked));
        display(list, report, only);
    }

    private void display(LinearLayout list, Report report, boolean only) {
        list.removeAllViews();
        if (only && report.counts[3] == 0) hint(list, "没有淘汰候选。取消勾选可查看全部记录。");
        int[] icons = BreedingDialog.currentIcons(host);
        int previous = -1;
        for (Row row : report.rows) {
            if (only && row.group != 3) continue;
            if (previous != row.group) {
                previous = row.group;
                host.label(list, GROUPS[previous] + " · " + report.counts[previous], 16, GREEN, true, 12);
            }
            LinearLayout card = ScenarioDialog.tile(host, list, row.group == 3 ? SAND : 0xffeff5f3, false);
            String rank = row.group == HOLD ? "" : (row.tied ? "并列" : "") + "第 " + row.rank + "  ·  ";
            host.label(card, rank + row.title, 15, INK, true, 0);
            String advice = row.group < 3 ? "建议 · " + MarkLegend.ICONS[icons[row.group]]
                    : row.group == HOLD ? "保护 · 保留原标记" : "仅列为候选 · 不改标记";
            android.widget.TextView tag = host.label(card, advice, 14, row.group < 3 ? GREEN : MUTED, true, 4);
            if (row.group < 3) {
                int icon = icons[row.group];
                tag.setCompoundDrawables(MarkLegend.symbol(host,icon,22), null, null, null);
                tag.setCompoundDrawablePadding(host.dp(6));
                tag.setOnClickListener(v -> BreedingDialog.legend(host));
            }
            hint(card, "第 " + row.line + " 行 · " + row.reason);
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
        host.label(rule, "本体蓝 3 星 + 指定白因子", 16, INK, true, 0);
        EditText targets = field(rule, "目标技能原名，用顿号分隔", prefs.getString("targets", ""), false);
        targets.setHint("如 前列彎道○、良好場地○");
        EditText minimum = field(rule, "最低命中数", String.valueOf(prefs.getInt("minimum", 1)), true);
        hint(rule, "同名只计一次，○ 和 ◎ 分开。请沿用游戏原名，仅兼容部分繁简字。");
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
        hint(form, "编号|名称|本体蓝|家族蓝|白总数|全部白因子\n用顿号分隔名称，零个写「无」。同名用不同编号。");
        hint(form, "完整数据默认已核对。受保护时在行末加 |已标记、|锁定 或 |待核对。");
        rows.setHint("01|示例甲|3|8|2|前列彎道○、快速\n02|示例乙|2|6|0|无|锁定");
        form.addView(rows, host.full(4));
        hint(form, "预览不写入。保存会替换本机马库及筛选条件，不改培育计划。");
        AlertDialog editor = new AlertDialog.Builder(host).setTitle("条件与名单").setView(scroll)
                .setPositiveButton("保存", null).setNeutralButton("预览", null).setNegativeButton("取消", null).show();
        editor.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                preview("预览 · 未保存", rows.getText().toString(), targets.getText().toString(),
                        number(minimum.getText().toString()), sort[0]));
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String wanted = targets.getText().toString().trim();
            int threshold = number(minimum.getText().toString());
            Report validation = review("", wanted, threshold, sort[0]);
            if (!validation.warning.isEmpty()) {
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
        EditText[] fields = {
                field(box, "唯一编号", "", false), field(box, "角色与衣装", "", false),
                field(box, "本体蓝星数（1–3）", "", true), field(box, "家族蓝星数（含双亲）", "", true),
                field(box, "白因子总数", "", true), field(box, "全部白因子，用顿号分隔。零个写无", "", false)
        };
        int[] state = {0};
        box.addView(host.button("状态 · 普通", GREEN, MINT_BG,
                v -> ScenarioDialog.pickCards(host, "保护状态", STATES, state[0], i -> {
                    state[0] = i;
                    ((Button)v).setText("状态 · " + STATES[i]);
                })), host.full(8));
        hint(box, "已标记或锁定的马匹请选择对应状态。资料不全可选待核对。");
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
            if (rows.length() > 0 && rows.getText().charAt(rows.length()-1) != '\n') rows.append("\n");
            rows.append(line);
            add.dismiss();
        });
    }
}
