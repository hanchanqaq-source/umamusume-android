package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static io.github.umafarm.local.MainActivity.*;
import static io.github.umafarm.local.ParentPair.*;

/** Private manual notes. Neither opening this screen nor comparing pairs changes stored data. */
final class ParentPairDialog {
    private final MainActivity host;
    private final SharedPreferences saved;
    private final List<Candidate> candidates = new ArrayList<>();
    private LinearLayout list;

    static void show(MainActivity host, String runner, int goal, int filter, PlanTargets targets,Runnable refresh) {
        new ParentPairDialog(host).open(runner == null ? "" : runner.trim(),goal,filter,targets,refresh);
    }

    private ParentPairDialog(MainActivity host) {
        this.host = host;
        saved = host.getSharedPreferences("parent_candidates_v1", MainActivity.MODE_PRIVATE);
    }

    private LinearLayout body(ScrollView scroll) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(host.dp(16), 0, host.dp(16), host.dp(14));
        scroll.addView(box);
        return box;
    }

    private EditText input(LinearLayout box, String title, String value, String hint) {
        host.label(box, title, 14, INK, true, 9);
        EditText field = new EditText(host);
        field.setTextSize(15);
        field.setSingleLine(true);
        field.setContentDescription(title);
        field.setHint(hint);
        field.setText(value);
        box.addView(field, host.full(0));
        return field;
    }

    private Spinner choice(LinearLayout row, String label, String[] values, String initial) {
        LinearLayout cell = new LinearLayout(host);
        cell.setOrientation(LinearLayout.VERTICAL);
        row.addView(cell, host.weighted(0));
        host.label(cell, label, 14, INK, true, 0);
        Spinner spinner = new Spinner(host);
        spinner.setContentDescription(label);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(host, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.max(0, Arrays.asList(values).indexOf(initial)));
        spinner.setMinimumHeight(host.dp(46));
        cell.addView(spinner, host.full(0));
        return spinner;
    }

    private LinearLayout row(LinearLayout box) {
        LinearLayout line = new LinearLayout(host);
        box.addView(line, host.full(10));
        return line;
    }

    private void open(String runner, int goal, int filter, PlanTargets targets,Runnable onClose) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout box = body(scroll);
        EditText main = runner.isEmpty() ? input(box, "培育角色", "", "游戏原名，不含版本") : null;
        if (main == null) host.label(box, "培育角色 · " + runner, 16, GREEN, true, 8);
        host.label(box, "手填至少两匹不同角色的成品。排除培育角色，最多借一匹。目标因子只影响排序。", 14, MUTED, false, 5);
        LinearLayout line = row(box);
        Spinner blue = choice(line, "目标蓝因子", BLUE, goal == ScenarioGuide.BLUE ? BLUE[filter+1] : BLUE[0]);
        Spinner red = choice(line, "目标红因子", RED, goal == ScenarioGuide.RACE ? ScenarioGuide.DISTANCE[filter] : RED[0]);
        EditText white = input(box, "优先传的技能或白因子",
                goal == ScenarioGuide.BLUE || goal == ScenarioGuide.RACE ? targets.prioritySkill() : "", "可留空，限一个完整名称");
        host.label(box,"带入计划中的第一项技能。请核对结算白因子名称，例如「先發必勝」要查「先鋒」。",13,MUTED,false,5);
        list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list, host.full(5));
        refresh();
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("双亲试配")
                .setView(scroll).setNegativeButton("关闭", null)
                .setNeutralButton("添加候选", null).setPositiveButton("试配", null).show();
        dialog.setOnDismissListener(b->onClose.run());
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> edit(null));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                String b = blue.getSelectedItem().toString(), r = red.getSelectedItem().toString();
                String w = white.getText().toString().trim();
                results(compare(candidates, main == null ? runner : main.getText().toString(), b, r, w), b, r, w);
            } catch (IllegalArgumentException e) { notice(e.getMessage()); }
        });
    }

    private void notice(String msg) {
        Toast.makeText(host, msg, Toast.LENGTH_LONG).show();
    }

    private int load() {
        candidates.clear();
        int invalid = 0;
        for (Map.Entry<String,?> item : saved.getAll().entrySet()) {
            try {
                JSONArray a = new JSONArray(String.valueOf(item.getValue()));
                Candidate c = new Candidate(a.getString(0), a.getString(1), a.getBoolean(2),
                        a.getString(3), a.getInt(4), a.getString(5), a.getString(6),
                        a.getString(7), a.getString(8), a.getString(9));
                if (!item.getKey().equals(c.idKey)) invalid++;
                else candidates.add(c);
            } catch (JSONException | IllegalArgumentException bad) { invalid++; }
        }
        candidates.sort((a,b) -> a.idKey.compareTo(b.idKey));
        return invalid;
    }

    private void refresh() {
        list.removeAllViews();
        int invalid=load();
        host.label(list, "本机候选 · " + candidates.size(), 16, INK, true, 8);
        host.label(list, "点候选可修改或删除。只保存你确认过的候选，试配目标不保存。", 13, MUTED, false, 3);
        if (invalid > 0) host.label(list, "有 " + invalid + " 条记录无法读取，已跳过。", 13, 0xff984500, false, 6);
        for (Candidate c : candidates) {
            LinearLayout card = ScenarioDialog.tile(host, list, 0xffeff5f3, false);
            host.label(card, c.label(), 16, INK, true, 0);
            host.label(card, c.blue + " " + c.stars + " 星 · GⅠ " +
                    (c.races == null ? "待核对" : c.races.size() + " 胜"), 14, MUTED, false, 3);
            card.setFocusable(true);
            card.setOnClickListener(v -> edit(c));
        }
    }

    private static String identity(Pair p) {
        return p.left.idKey.length()+":"+p.left.idKey+p.right.idKey;
    }

    static String select(MainActivity host,String runner,int goal,int filter,PlanTargets targets,boolean open,Runnable refresh) {
        ParentPairDialog form=new ParentPairDialog(host);
        form.load();
        targets.parents="";
        if (runner.isEmpty()) return "先选择培育角色";
        String blue=goal==ScenarioGuide.BLUE ? BLUE[filter+1] : BLUE[0];
        String red=goal==ScenarioGuide.RACE ? ScenarioGuide.DISTANCE[filter] : RED[0];
        Report report;
        int style=goal==ScenarioGuide.BLUE && targets.inheritanceStyle>=0 ? targets.inheritanceStyle : targets.style;
        try {report=rank(form.candidates,runner,blue,red,goal==ScenarioGuide.ALL ? "" : targets.skills,true,style);}
        catch (IllegalArgumentException e) {return e.getMessage();}
        if (report.pairs.isEmpty()) {
            String local=host.hall.parents(runner,targets.skills,style,goal==ScenarioGuide.BLUE ? filter : -1);
            if (open) show(host,runner,goal,filter,targets,refresh);
            if (local.isEmpty()) return "还没有可配对的候选";
            targets.parents="殿堂试配 · "+local;
            return targets.parents;
        }
        Pair best=report.pairs.get(0);
        boolean manual=false;
        for (Pair p : report.pairs) if (identity(p).equals(targets.manualPair)) {
            best=p; manual=true;break;
        }
        if (!manual) targets.manualPair="";
        targets.parents=(manual ? "自选" : "推荐")+" · "+best.left.label()+" ＋ "+best.right.label();
        if (open) {
            String[] labels=new String[report.pairs.size()+1];
            labels[0]="使用自动推荐 · 随目标更新";
            int j=1;
            for (Pair pair : report.pairs)
                labels[j++]=pair.left.label()+" ＋ "+pair.right.label()+"\n技能 "+pair.coverage+" 种 · 红 "+pair.redHits+" · 共同 GⅠ "+
                        pair.shared.size()+" · 蓝 "+pair.blueStars+" 星";
            new AlertDialog.Builder(host).setTitle("双亲自选 · 按目标命中排序")
                    .setItems(labels,(b,w)->{
                        targets.manualPair=w==0 ? "" : identity(report.pairs.get(w-1));refresh.run();
                    }).setNegativeButton("返回",null).show();
        }
        return targets.parents+"\n技能 "+best.coverage+" 种 · 红 "+best.redHits+" · 同胜 GⅠ "+best.shared.size()+" · 蓝 "+best.blueStars+" 星";
    }

    private void edit(Candidate old) {
        if (old == null && candidates.size() >= LIMIT) {
            notice("候选已达 " + LIMIT + " 匹，请先整理");
            return;
        }
        ScrollView scroll = new ScrollView(host);
        LinearLayout box = body(scroll);
        EditText role = input(box, "角色原名", old == null ? "" : old.role, "照游戏填写，不含衣装");
        EditText id = input(box, "唯一备注", old == null ? "" : old.id, "如 03 号，用来区分同名成品");
        CheckBox borrowed = new CheckBox(host);
        borrowed.setText("借用亲本");
        borrowed.setChecked(old != null && old.borrowed);
        box.addView(borrowed, host.full(2));
        String[] blues = BLUE.clone(), reds = RED.clone();
        blues[0] = "请选择";
        reds[0] = "未核对";
        LinearLayout line = row(box);
        Spinner blue = choice(line, "本体蓝因子", blues, old == null ? "" : old.blue);
        Spinner stars = choice(line, "蓝星数", new String[]{"请选择", "1", "2", "3"},
                old == null ? "" : String.valueOf(old.stars));
        Spinner red = choice(row(box), "本体红因子", reds, old == null ? "" : old.red);
        host.label(box, "清单用顿号分隔。留空表示未核对，确认没有填「无」。相同比赛只记一次。", 13, MUTED, false, 4);
        EditText whites = input(box, "白因子", old == null ? "" : old.whites, "填写完整名称");
        EditText wins = input(box, "本体赢过的 GⅠ", old == null ? "" : old.wins, "如 日本盃、安田紀念");
        EditText first = input(box, "上代一赢过的 GⅠ（可选）", old == null ? "" : old.first, "这匹成品的第一位亲本");
        EditText second = input(box, "上代二赢过的 GⅠ（可选）", old == null ? "" : old.second, "这匹成品的第二位亲本");
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle(old == null ? "添加候选" : "修改候选")
                .setView(scroll).setNegativeButton("取消", null).setPositiveButton("保存到本机", null);
        if (old != null) builder.setNeutralButton("删除", null);
        AlertDialog dialog = builder.show();
        if (old != null) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                new AlertDialog.Builder(host).setTitle("删除这条本机记录？")
                        .setMessage(old.label() + "\n不会操作游戏里的马匹。")
                        .setNegativeButton("取消", null).setPositiveButton("删除", (d,w) -> {
                            saved.edit().remove(old.idKey).apply();
                            dialog.dismiss();
                            refresh();
                        }).show());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                Candidate c = new Candidate(id.getText().toString(), role.getText().toString(),
                        borrowed.isChecked(), blue.getSelectedItem().toString(), stars.getSelectedItemPosition(),
                        red.getSelectedItemPosition() == 0 ? "" : red.getSelectedItem().toString(),
                        whites.getText().toString(), wins.getText().toString(),
                        first.getText().toString(), second.getText().toString());
                if (saved.contains(c.idKey) && (old == null || !c.idKey.equals(old.idKey))) {
                    id.setError("备注已使用，请另填");
                    id.requestFocus();
                    return;
                }
                JSONArray a = new JSONArray().put(c.id).put(c.role).put(c.borrowed).put(c.blue)
                        .put(c.stars).put(c.red).put(c.whites).put(c.wins).put(c.first).put(c.second);
                SharedPreferences.Editor change = saved.edit();
                if (old != null && !old.idKey.equals(c.idKey)) change.remove(old.idKey);
                change.putString(c.idKey, a.toString()).apply();
                dialog.dismiss();
                refresh();
            } catch (IllegalArgumentException e) { notice(e.getMessage()); }
        });
    }

    private void results(Report result, String blue, String red, String white) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout box = body(scroll);
        boolean hasTargets = !red.equals(RED[0]) || !white.isEmpty();
        host.label(box, "蓝 · " + blue + "　红 · " + red + "　白 · " + (white.isEmpty() ? "不限" : white), 14, GREEN, true, 6);
        host.label(box, "最多列三对。先比较共同赢过的 GⅠ 场数，再看" + (hasTargets ? "目标红白命中数、" : "")
                + "本体蓝星合计。上代单列，不计入排序。", 14, INK, false, 6);
        host.label(box, "仅供手动核对，未计算游戏相性，不会自动选马。", 13, MUTED, false, 5);
        if (result.pairs.isEmpty()) {
            host.label(box, "暂无可试配组合", 16, INK, true, 10);
            host.label(box, "需两匹不同角色，至少一匹自有。请填各自赢过的 GⅠ，确认无胜场填「无」。", 14, MUTED, false, 4);
        }
        for (int i = 0; i < Math.min(3, result.pairs.size()); i++) {
            Pair p = result.pairs.get(i);
            LinearLayout card = ScenarioDialog.tile(host, box, 0xffeff5f3, false);
            host.label(card, p.left.label() + "\n＋ " + p.right.label(), 16, INK, true, 0);
            host.label(card, "共同 GⅠ " + p.shared.size() + " 场" + (hasTargets ? " · 红白命中 " + p.hits : "") +
                    " · " + (blue.equals(BLUE[0]) ? "蓝" : blue) + " " + p.blueStars + " 星", 14, GREEN, true, 5);
            if (!p.shared.isEmpty()) host.label(card, TextUtils.join("、", p.shared), 14, INK, false, 4);
            host.label(card, p.details.trim(), 13, MUTED, false, 5);
        }
        if (result.same + result.borrowed > 0)
            host.label(box, "已跳过同角色 " + result.same + " 对、双借用 " + result.borrowed + " 对。", 13, MUTED, false, 8);
        if (!result.skipped.isEmpty()) host.label(box, TextUtils.join("\n", result.skipped), 13, MUTED, false, 6);
        new AlertDialog.Builder(host).setTitle("双亲试配 · 共 " + result.pairs.size() + " 对")
                .setView(scroll).setPositiveButton("返回", null).show();
    }
}
