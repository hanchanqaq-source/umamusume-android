package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

import static io.github.umafarm.local.MainActivity.*;
import static io.github.umafarm.local.SupportPool.*;

/** Local inventory draft. The recommendation is a preview, separate from the training plan. */
final class SupportPoolDialog {
    private static final String[] LIMITS = {"0 突", "1 突", "2 突", "3 突", "4 突"};
    private static final int PALE_GREEN = 0xffe4f2eb;
    private final MainActivity host;
    private final SharedPreferences prefs;
    private final String runner, special;
    private final int[] types;
    private final List<Card> draft = new ArrayList<>();
    private LinearLayout body;
    private ScrollView scroll;
    private AlertDialog dialog;
    private int nextType;

    static void show(MainActivity host, String runner, int[] types, String special) {
        new SupportPoolDialog(host, runner, types, special).open();
    }

    private SupportPoolDialog(MainActivity host, String runner, int[] types, String special) {
        this.host = host;
        this.runner = runner;
        this.types = types.clone();
        this.special = special;
        prefs = host.getSharedPreferences("support_pool", MainActivity.MODE_PRIVATE);
    }

    private LinearLayout form(ScrollView container) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(host.dp(16), host.dp(4), host.dp(16), host.dp(14));
        container.addView(box);
        return box;
    }

    private void open() {
        try {
            JSONArray rows = new JSONArray(prefs.getString("cards", "[]"));
            for (int i = 0; i < rows.length(); i++) {
                JSONArray row = rows.getJSONArray(i);
                String name = row.getString(0);
                int type = row.getInt(1), limit = row.getInt(2);
                if (!valid(name) || type < 0 || type >= TYPES.length || limit < 0 || limit >= LIMITS.length)
                    throw new JSONException("Invalid card");
                draft.add(new Card(name, type, limit, row.getBoolean(3)));
            }
        } catch (JSONException | IllegalArgumentException | ClassCastException invalid) {
            Toast.makeText(host, "卡池读取失败，已保留本机记录。", Toast.LENGTH_LONG).show();
            return;
        }
        scroll = new ScrollView(host);
        body = form(scroll);
        dialog = new AlertDialog.Builder(host).setTitle("我的支援卡")
                .setView(scroll).setNegativeButton("取消", null)
                .setPositiveButton("保存卡池", (d, which) -> save()).show();
        render(false);
    }

    private void save() {
        JSONArray rows = new JSONArray();
        for (Card c : draft)
            rows.put(new JSONArray().put(c.name).put(c.type).put(c.limit).put(c.borrowed));
        prefs.edit().putString("cards", rows.toString()).apply();
        Toast.makeText(host, "已在本机保存 " + draft.size() + " 张支援卡", Toast.LENGTH_SHORT).show();
    }

    private static String description(Card card) {
        return card.name + " · " + LIMITS[card.limit] + (card.borrowed ? " · 借用" : "");
    }

    private void render(boolean changed) {
        body.removeAllViews();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(changed);
        Card[] slots = recommend(draft, runner, types, special);
        int count = 0;
        nextType = types[0];
        for (int i = slots.length - 1; i >= 0; i--) {
            if (slots[i] == null) nextType = types[i];
            else count++;
        }
        LinearLayout preview = ScenarioDialog.tile(host, body, 0xffeef8f3, false);
        host.label(preview, "六槽试配  ·  " + count + " / 6", 17, GREEN, true, 0);
        host.label(preview, runner.isEmpty() ? "未选育成角色，暂未排除同名卡" : "排除与「" + runner + "」同名的支援卡",
                13, MUTED, false, 4);
        for (int i = 0; i < slots.length; i++) {
            Card c = slots[i];
            String target = types[i] >= 5 && !special.isEmpty() ? " · " + special : "";
            host.label(preview, TYPES[types[i]] + "　" + (c == null ? (draft.isEmpty() ? "待录入" : "暂无匹配") + target : description(c)),
                    14, c == null ? 0xff865012 : INK, false, 5);
        }
        host.label(body, draft.isEmpty() ? "尚未录入支援卡。请添加自己持有或能借到的卡。"
                : "优先填满六槽，再比较突破总数。同名只选一张，最多借一张。请另行核对技能和卡面。",
                13, MUTED, false, 10);
        body.addView(host.button("添加支援卡", WHITE, GREEN, v -> edit(null)), host.full(10));
        host.label(body, "我的卡池 · " + draft.size() + " 张" + (changed ? " · 未保存" : ""), 16, INK, true, 14);
        host.label(body, "点卡片可修改或移除。保存卡池只写入本机，不改变培育计划。", 13, MUTED, false, 3);
        for (Card c : draft) {
            LinearLayout tile = ScenarioDialog.tile(host, body, 0xffeff5f3, false);
            host.label(tile, c.name, 15, INK, true, 0);
            host.label(tile, TYPES[c.type] + " · " + LIMITS[c.limit] + (c.borrowed ? " · 可借" : " · 自有"),
                    14, GREEN, false, 3);
            tile.setFocusable(true);
            tile.setOnClickListener(v -> edit(c));
        }
        scroll.scrollTo(0, 0);
    }

    private static boolean valid(String name) {
        return !name.isEmpty() && name.length() <= 80 && !name.matches("(?s).*\\p{Cc}.*");
    }

    private void edit(Card original) {
        ScrollView fields = new ScrollView(host);
        LinearLayout box = form(fields);
        int[] choice = {original == null ? nextType : original.type, original == null ? 0 : original.limit};
        Button type = host.button("", GREEN, PALE_GREEN, null);
        Button limit = host.button("", GREEN, PALE_GREEN, null);
        box.addView(type, host.full(6));
        host.label(box, "填写游戏中的角色原名，省略卡名和衣装。", 13, MUTED, false, 10);
        EditText name = new EditText(host);
        name.setHint("支援卡角色原名");
        name.setSingleLine(true);
        if (original != null) name.setText(original.name);
        box.addView(name, host.full(4));
        Button suggested = host.button("填入 " + special, GREEN, PALE_GREEN, v -> name.setText(special));
        suggested.setAllCaps(false);
        box.addView(suggested, host.full(4));
        box.addView(limit, host.full(8));
        CheckBox loan = new CheckBox(host);
        loan.setText("可借卡（占用一个借卡位）");
        loan.setTextColor(INK);
        loan.setMinHeight(host.dp(48));
        loan.setChecked(original != null && original.borrowed);
        box.addView(loan, host.full(6));
        Runnable refresh = () -> {
            type.setText("类型 · " + TYPES[choice[0]]);
            limit.setText("突破等级 · " + LIMITS[choice[1]]);
            suggested.setVisibility(choice[0] >= 5 && !special.isEmpty() ? View.VISIBLE : View.GONE);
        };
        type.setOnClickListener(v -> ScenarioDialog.pickCards(host, "支援卡类型", TYPES, choice[0],
                i -> { choice[0] = i; refresh.run(); }));
        limit.setOnClickListener(v -> ScenarioDialog.pickCards(host, "突破等级", LIMITS, choice[1],
                i -> { choice[1] = i; refresh.run(); }));
        refresh.run();
        AlertDialog.Builder builder = new AlertDialog.Builder(host)
                .setTitle(original == null ? "添加支援卡" : "修改支援卡")
                .setView(fields).setNegativeButton("取消", null)
                .setPositiveButton(original == null ? "加入试配" : "更新试配", null);
        if (original != null) builder.setNeutralButton("移除", (d, which) -> {
            draft.remove(original);
            render(true);
        });
        AlertDialog editor = builder.show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = name.getText().toString().replace('　', ' ').trim();
            if (!valid(value)) {
                name.setError("请填写游戏原名，最长 80 个字符");
                return;
            }
            for (Card c : draft) {
                if (c != original && c.name.equals(value) && c.type == choice[0]
                        && c.limit == choice[1] && c.borrowed == loan.isChecked()) {
                    name.setError("相同卡片已录入");
                    return;
                }
            }
            Card card = new Card(value, choice[0], choice[1], loan.isChecked());
            if (original == null) draft.add(card);
            else draft.set(draft.indexOf(original), card);
            editor.dismiss();
            render(true);
        });
    }
}
