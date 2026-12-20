package io.github.umafarm.local;

import android.app.AlertDialog;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.function.BiConsumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static io.github.umafarm.local.ClimaxCalendar.*;
import static io.github.umafarm.local.MainActivity.*;

/** Selecting a route updates only the parent draft. No registration or live race actions. */
final class CalendarDialog {
    private static final int[] ROUTES = {SHORT, MILE, LONG};
    private final MainActivity host;
    private final BiConsumer<Integer,RaceDraft> apply;
    private final RaceDraft draft;
    private final Button[] years = new Button[3];
    private int route, year = 1;
    private Button switcher;
    private ScrollView scroll;
    private LinearLayout list;
    private TextView summary;

    CalendarDialog(MainActivity host, int route, RaceDraft original, BiConsumer<Integer,RaceDraft> apply) {
        this.draft = new RaceDraft(original.changes);
        this.host = host;
        this.route = route;
        this.apply = apply;
    }

    void show() {
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(host.dp(14), host.dp(8), host.dp(14), 0);
        switcher = host.button("", GREEN, 0xffe4f2eb, v -> chooseRoute());
        body.addView(switcher, host.full(0));
        LinearLayout tabs = new LinearLayout(host);
        body.addView(tabs, host.full(8));
        for (int i = 0; i < years.length; i++) {
            int index = i;
            years[i] = host.button(YEARS[i], INK, 0xffeff5f3, v -> {
                year = index + 1;
                render();
            });
            years[i].setPadding(0,0,0,0);
            tabs.addView(years[i], host.weighted(i == 0 ? 0 : 6));
        }
        summary = host.label(body, "", 13, MUTED, false, 8);
        scroll = new ScrollView(host);
        body.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT,host.dp(365),1));
        list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0,0,0,host.dp(8));
        scroll.addView(list);
        render();
        new AlertDialog.Builder(host).setTitle("巅峰杯 · 草地赛程")
                .setView(body).setNegativeButton("返回", null)
                .setNeutralButton("增减本年比赛",null)
                .setPositiveButton("选用路线", (d,w) -> apply.accept(route,draft)).show()
                .getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> adjust());
    }

    private void chooseRoute() {
        String[] options = new String[ROUTES.length];
        int index = 0;
        for (int i = 0; i < ROUTES.length; i++) {
            int key = ROUTES[i];
            if (key == route) index = i;
            options[i] = title(key) + " · " + count(key) + " 场\n" + focus(key);
        }
        ScenarioDialog.pickCards(host,"按草地和距离适性选路线",options,index,i -> {
            route = ROUTES[i];
            render();
        });
    }

    private void adjust() {
        List<Race> all = RaceDraft.options(year);
        List<Race> chosen = draft.year(route,year);
        boolean[] flags = new boolean[all.size()];
        String[] labels = new String[all.size()];
        for (int i=0; i<all.size(); i++) {
            Race race = all.get(i);
            flags[i] = chosen.contains(race);
            labels[i] = race.date() + "　" + race.grade + " · " + race.meters + " 米\n" + race.name;
        }
        AlertDialog editor = new AlertDialog.Builder(host).setTitle(YEARS[year-1] + " · 同期只能选一场")
                .setMultiChoiceItems(labels,flags,(d,i,checked) -> {
                    flags[i] = checked;
                    if (!checked) return;
                    for (int j=0; j<all.size(); j++) {
                        if (j != i && flags[j] && RaceDraft.slot(all.get(i)) == RaceDraft.slot(all.get(j))) {
                            flags[j] = false;
                            ((AlertDialog)d).getListView().setItemChecked(j,false);
                        }
                    }
                }).setNegativeButton("取消",null).setPositiveButton("更新草稿",null)
                .setNeutralButton("恢复本年",(d,i) -> {
                    draft.save(route,year,races(route,year));
                    render();
                }).show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            java.util.List<Race> selected = new java.util.ArrayList<>();
            for (int i=0; i<flags.length; i++) if (flags[i]) selected.add(all.get(i));
            if (!draft.save(route,year,selected)) return;
            editor.dismiss();
            render();
        });
    }

    private void render() {
        switcher.setText(title(route) + (draft.edited(route) ? " · 自定 " : " · 共 ") + draft.total(route) + " 场　换路线");
        for (int i = 0; i < years.length; i++) {
            boolean active = year == i + 1;
            years[i].setSelected(active);
            years[i].setBackground(host.shape(active ? GREEN : 0xffeff5f3, 12));
            years[i].setTextColor(active ? WHITE : INK);
        }
        List<Race> races = draft.year(route, year);
        int priority = 0;
        for (Race race : races) if (race.priority()) priority++;
        summary.setText("本年 " + races.size() + " 场 · 主推 " + priority + " 场 GⅠ　" +
                (draft.crowded(route) ? "有连续三场，请留意体力。" : draft.edited(route) ? "自定草稿，保存计划后生效。" : year == 1 ? "出道战另计，先练羁绊。" : year == 2 ? "7、8 月留给集训。" : "巅峰决赛另计。"));
        list.removeAllViews();
        for (Race race : races) {
            LinearLayout card = ScenarioDialog.tile(host,list,race.priority() ? 0xffe7f5ee : 0xfff1f4f3,false);
            host.label(card, race.date() + "　" + race.grade + (race.priority() ? " · 主推" : " · 备选"),
                    13, race.priority() ? GREEN : MUTED, true, 0);
            host.label(card, race.name, 16, INK, true, 2);
            host.label(card, race.track + "  ·  草地 " + race.meters + " 米  ·  粉丝 ≥ " + race.fans,
                    13, MUTED, false, 3);
        }
        host.label(list, focus(route) + "\n空档用于训练或休息。若疲劳或适性不足，先减备选，另核对年度成绩点、粉丝和实际报名条件。建议最多连排两场。",13,MUTED,false,12);
        host.label(list,"参考 GameWith、神ゲー攻略与繁中赛事表。仅作计划，不自动报名。",12,MUTED,false,6);
        scroll.scrollTo(0,0);
    }
}
