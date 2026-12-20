package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static io.github.umafarm.local.MainActivity.GREEN;
import static io.github.umafarm.local.MainActivity.INK;
import static io.github.umafarm.local.MainActivity.MUTED;

/** Drafts from offline recognition stay in memory until the user reviews and saves them. */
final class ClubRequestDialog {
    private static final long FRESH_MS = 120_000L;
    private static String shoes = "", flags = "";
    private static long shoesTime, flagsTime;

    private ClubRequestDialog() {}

    /** Called on the main thread after independent, matching readings. Never retain the context. */
    static void remember(Context context, ClubReader.Result result) {
        if (context == null || result == null || !result.valid()) return;
        if (ClubReader.SHOES.equals(result.category)) {
            shoes = result.rows;
            shoesTime = SystemClock.elapsedRealtime();
        } else if (ClubReader.FLAGS.equals(result.category)) {
            flags = result.rows;
            flagsTime = SystemClock.elapsedRealtime();
        }
    }

    private static String recent() {
        long now = SystemClock.elapsedRealtime();
        if (now - shoesTime > FRESH_MS) shoes = "";
        if (now - flagsTime > FRESH_MS) flags = "";
        return shoes.isEmpty() ? flags : flags.isEmpty() ? shoes : shoes + "\n" + flags;
    }

    private static void review(MainActivity host, EditText rows) {
        String data = recent();
        if (data.isEmpty()) {
            Toast.makeText(host, "读取结果已过期，请重读", Toast.LENGTH_SHORT).show();
            return;
        }
        String scope = shoes.isEmpty() ? "仅优胜锦旗" : flags.isEmpty() ? "仅运动鞋" : "运动鞋和优胜锦旗";
        new AlertDialog.Builder(host).setTitle("核对可见项 · " + scope)
                .setMessage(data + "\n\n只比较已读到的可见项。「？」表示名称未确认，请填入清单后对照画面补全。"
                        + "9,999+ 的道具以 - 标记，暂不参与比较。填入会替换编辑框内容，保存后才生效。")
                .setPositiveButton("填入清单", (d, w) -> {
                    if (!data.equals(recent())) {
                        Toast.makeText(host, "读取结果已变更，请重新核对", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    rows.setText(data);
                    rows.requestFocus();
                }).setNegativeButton("返回", null).show();
    }

    static void show(MainActivity host) {
        SharedPreferences prefs = host.getSharedPreferences("club_request", Context.MODE_PRIVATE);
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(host.dp(22), host.dp(4), host.dp(22), host.dp(12));
        scroll.addView(form, MATCH_PARENT, WRAP_CONTENT);
        String last = prefs.getString("last", "");
        if (!last.isEmpty()) host.label(form, "上次确认发布 · " + last, 15, GREEN, true, 6);
        host.label(form, "请对照游戏画面更新库存。可分别读取两类道具，2 分钟内在这里核对。仅提供离线建议，需在游戏内自行发布。",
                14, MUTED, false, 6);

        host.label(form, "指定道具 · 留空默认选库存最少的", 15, INK, true, 14);
        EditText preferred = new EditText(host);
        preferred.setSingleLine(true);
        preferred.setContentDescription("指定道具名称，留空使用默认规则");
        preferred.setHint("与清单中的名称一致");
        preferred.setText(prefs.getString("preferred", ""));
        form.addView(preferred, host.full(2));

        host.label(form, "道具清单 · 每行填名称和库存", 15, INK, true, 12);
        host.label(form, "用空格分隔，也可粘贴两列表格。不可请求的道具把库存填成 -。",
                14, MUTED, false, 4);
        EditText rows = new EditText(host);
        rows.setSingleLine(false);
        rows.setMinLines(3);
        rows.setGravity(Gravity.TOP | Gravity.START);
        rows.setContentDescription("道具名称和库存清单");
        rows.setHint("道具甲 12\n道具乙 8\n道具丙 -");
        rows.setText(prefs.getString("rows", ""));
        form.addView(rows, host.full(2));

        host.label(form, "默认规则 · 接近范围（件）", 15, INK, true, 12);
        host.label(form, "0 只选库存最少的道具。填 2 时，比最低库存多 2 件以内也视为并列。",
                14, MUTED, false, 4);
        EditText gap = new EditText(host);
        gap.setInputType(InputType.TYPE_CLASS_NUMBER);
        gap.setContentDescription("与最低库存的最大差值");
        gap.setText(String.valueOf(prefs.getInt("gap", ClubRequest.DEFAULT_GAP)));
        form.addView(gap, host.full(2));
        CheckBox rotate = new CheckBox(host);
        rotate.setText("并列时从上次成功项之后轮换");
        rotate.setTextSize(15);
        rotate.setTextColor(INK);
        rotate.setMinHeight(host.dp(48));
        rotate.setChecked(prefs.getBoolean("rotate", ClubRequest.DEFAULT_ROTATE));
        form.addView(rotate, host.full(2));
        host.label(form, "关闭轮换时固定选并列项中最靠前的一个。指定道具优先，不可请求时不替换。",
                14, MUTED, false, 2);

        boolean completed = !last.isEmpty() && prefs.getString("pending", "").isEmpty();
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("社团道具请求")
                .setView(scroll).setPositiveButton(completed ? "准备下一次" : "保存并查看", null)
                .setNegativeButton("关闭", null);
        boolean hasReadings = !recent().isEmpty();
        if (hasReadings) builder.setNeutralButton("核对读取", null);
        AlertDialog settings = builder.show();
        if (hasReadings)
            settings.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> review(host, rows));
        settings.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int limit;
            try { limit = ClubRequest.parseGap(gap.getText().toString()); }
            catch (IllegalArgumentException e) {
                gap.setError(e.getMessage());
                gap.requestFocus();
                return;
            }
            String inventory = rows.getText().toString();
            String target = preferred.getText().toString();
            ClubRequest suggestion;
            try {
                suggestion = ClubRequest.suggest(inventory, target, limit, rotate.isChecked(),
                        prefs.getString("last", ""));
            } catch (IllegalArgumentException e) {
                rows.setError(e.getMessage());
                rows.requestFocus();
                return;
            }
            prefs.edit().putString("rows", inventory).putString("preferred", target)
                    .putInt("gap", limit).putBoolean("rotate", rotate.isChecked())
                    .putString("pending", suggestion.id).apply();
            if (suggestion.item.isEmpty()) {
                new AlertDialog.Builder(host).setTitle("设置已保存 · 暂无建议")
                        .setMessage(suggestion.reason).setPositiveButton("返回修改", null).show();
                return;
            }
            new AlertDialog.Builder(host).setTitle("建议请求 · " + suggestion.item)
                    .setMessage(suggestion.reason + "\n\n在游戏内成功发布「" + suggestion.item
                            + "」后再确认。仅记录这次选择，库存仍需手动更新。")
                    .setNegativeButton("返回", null)
                    .setPositiveButton("本人确认发布成功", (d, w) -> {
                        if (suggestion.confirm(prefs.getString("pending", ""), true)) {
                            prefs.edit().putString("last", suggestion.item).remove("pending").apply();
                            shoes = flags = "";
                            Toast.makeText(host, "本机已记录 · " + suggestion.item, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(host, "建议已过期或已记录", Toast.LENGTH_SHORT).show();
                        }
                        settings.dismiss();
                    }).show();
        });
    }
}
