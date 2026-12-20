package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.Button;
import java.util.Map;
import java.util.List;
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

    static String summary(MainActivity host) {
        SharedPreferences p = host.getSharedPreferences("club_request",0);
        String name = p.getString("preferred","").trim();
        if (name.isEmpty()) return p.getInt("gap",0)==0 ? "默认 · 优先库存最少" : "低库存优先 · 相差 " + p.getInt("gap",0) + " 件内并列";
        int aim = p.getInt("aim",0);
        return "指定 · " + name + (aim>0 ? " · 补到 " + aim + " 件" : "");
    }

    private static void choose(MainActivity host, EditText rows, EditText preferred, boolean asc) {
        String raw = rows.getText().toString();
        Map<String,Integer> stock;
        List<String> names;
        try {
            stock = ClubRequest.parse(raw);
            names = ClubRequest.choices(raw,asc);
        } catch (IllegalArgumentException e) {
            rows.setError(e.getMessage());
            rows.requestFocus();
            return;
        }
        for (String name : new String[]{"短距離運動鞋","一哩運動鞋","中距離運動鞋","長距離運動鞋","沙地運動鞋"})
            if (!names.contains(name)) names.add(name);
        String[] labels = new String[names.size()+2];
        labels[0] = "默认 · 先选库存最少的";
        for (int i=0; i<names.size(); i++) {
            String name = names.get(i);
            Integer n = stock.get(name);
            labels[i+1] = name + "　" + (n==null ? "未录入" : n<0 ? "跳过" : n+" 件");
        }
        labels[labels.length-1] = "＋ 录入优胜锦旗或其他道具";
        new AlertDialog.Builder(host).setTitle(asc ? "持有数从少到多" : "持有数从多到少")
                .setItems(labels,(d,i) -> {
                    if (i==0) { preferred.setText(""); return; }
                    String name = i==labels.length-1 ? "" : names.get(i-1);
                    Integer value = stock.get(name);
                    LinearLayout form = new LinearLayout(host);
                    form.setPadding(host.dp(18),0,host.dp(18),host.dp(10));
                    form.setOrientation(LinearLayout.VERTICAL);
                    EditText item = new EditText(host);
                    item.setHint("游戏里的道具全名");
                    item.setSingleLine(true);
                    item.setText(name);
                    item.setEnabled(name.isEmpty());
                    form.addView(item);
                    EditText count = new EditText(host);
                    count.setInputType(InputType.TYPE_CLASS_NUMBER);
                    count.setHint("持有数，未知可留空");
                    if (value != null && value >= 0) count.setText(String.valueOf(value));
                    host.label(form,"当前持有数",14,INK,true,6);
                    form.addView(count);
                    CheckBox skip = new CheckBox(host);
                    skip.setText("不可请求，跳过这个道具");
                    skip.setChecked(value!=null && value<0);
                    form.addView(skip);
                    host.label(form,"这里填库存。留空会移除该条库存。只更新库存不会切换目标。",14,MUTED,false,6);
                    AlertDialog edit = new AlertDialog.Builder(host).setTitle("道具和持有数").setView(form)
                            .setPositiveButton("指定道具",null).setNeutralButton("只改库存",null)
                            .setNegativeButton("返回",null).show();
                    for (int id : new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEUTRAL})
                        edit.getButton(id).setOnClickListener(v -> {
                            String key = item.getText().toString().trim();
                            if (skip.isChecked() && id==AlertDialog.BUTTON_POSITIVE) {
                                count.setError("跳过的道具不能指定"); return;
                            }
                            try {
                                rows.setText(ClubRequest.change(raw,key,skip.isChecked() ? "-" : count.getText().toString().trim()));
                            } catch (IllegalArgumentException error) { item.setError(error.getMessage()); return; }
                            if (id==AlertDialog.BUTTON_POSITIVE) preferred.setText(key);
                            edit.dismiss();
                        });
                }).setNeutralButton(asc ? "改为降序" : "改为升序",(d,i) -> choose(host,rows,preferred,!asc))
                .setNegativeButton("返回",null).show();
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
        host.label(form, "可指定道具，或默认选库存最少的。数量指持有数，实际请求量以游戏为准。仅建议，需自己发布。",
                14, MUTED, false, 6);

        EditText rows = new EditText(host);
        EditText preferred = new EditText(host);
        preferred.setSingleLine(true);
        preferred.setContentDescription("指定道具名称，留空使用默认规则");
        preferred.setHint("默认 · 最低库存优先");
        preferred.setText(prefs.getString("preferred", ""));
        form.addView(host.button("选择道具与数量",MainActivity.WHITE,GREEN,v -> choose(host,rows,preferred,true)),host.full(12));
        host.label(form,"指定道具 · 留空按最低库存",14,INK,true,10);
        form.addView(preferred, host.full(0));
        EditText aim = new EditText(host);
        host.label(form,"目标库存 · 达到后跳过",14,INK,true,6);
        aim.setHint("选好指定道具后可填件数");
        aim.setSingleLine(true);
        aim.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (prefs.getInt("aim",0)>0) aim.setText(String.valueOf(prefs.getInt("aim",0)));
        aim.setEnabled(preferred.length()>0);
        preferred.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(android.text.Editable s) {
                if (!s.toString().trim().equals(prefs.getString("preferred","").trim())) aim.setText("");
                aim.setEnabled(s.toString().trim().length()>0);
            }
        });
        form.addView(aim,host.full(0));

        host.label(form, "道具清单 · 每行填名称和库存", 15, INK, true, 12);
        host.label(form, "用空格分隔，也可粘贴两列表格。不可请求的道具把库存填成 -。",
                14, MUTED, false, 4);
        rows.setSingleLine(false);
        rows.setMinLines(2);
        rows.setGravity(Gravity.TOP | Gravity.START);
        rows.setContentDescription("道具名称和库存清单");
        rows.setHint("道具甲 12\n道具乙 8");
        rows.setText(prefs.getString("rows", ""));
        form.addView(rows, host.full(2));

        LinearLayout advanced = new LinearLayout(host);
        advanced.setOrientation(LinearLayout.VERTICAL);
        advanced.setVisibility(android.view.View.GONE);
        form.addView(host.button("并列时怎么选",GREEN,MainActivity.PALE,v -> advanced.setVisibility(
                advanced.getVisibility()==android.view.View.GONE ? android.view.View.VISIBLE : android.view.View.GONE)),host.full(8));
        form.addView(advanced,host.full(0));
        host.label(advanced, "默认规则 · 接近范围（件）", 15, INK, true, 12);
        host.label(advanced, "0 只选库存最少的道具。填 2 时，比最低库存多 2 件以内也视为并列。",
                14, MUTED, false, 4);
        EditText gap = new EditText(host);
        gap.setInputType(InputType.TYPE_CLASS_NUMBER);
        gap.setContentDescription("与最低库存的最大差值");
        gap.setText(String.valueOf(prefs.getInt("gap", ClubRequest.DEFAULT_GAP)));
        advanced.addView(gap, host.full(2));
        CheckBox rotate = new CheckBox(host);
        rotate.setText("并列时从上次成功项之后轮换");
        rotate.setTextSize(15);
        rotate.setTextColor(INK);
        rotate.setMinHeight(host.dp(48));
        rotate.setChecked(prefs.getBoolean("rotate", ClubRequest.DEFAULT_ROTATE));
        advanced.addView(rotate, host.full(2));
        host.label(advanced, "关闭轮换时固定选并列项中最靠前的一个。指定道具优先，不可请求时不替换。",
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
            if (!host.canEditScenario()) return;
            int limit;
            try { limit = ClubRequest.parseGap(gap.getText().toString()); }
            catch (IllegalArgumentException e) {
                gap.setError(e.getMessage());
                gap.requestFocus();
                return;
            }
            String inventory = rows.getText().toString();
            String target = preferred.getText().toString().trim();
            int goal;
            try { goal = target.isEmpty() ? 0 : ClubRequest.parseGap(aim.getText().toString()); }
            catch (IllegalArgumentException e) { aim.setError("请填写有效件数"); return; }
            ClubRequest suggestion;
            try {
                suggestion = ClubRequest.restock(goal,inventory, target, limit, rotate.isChecked(),
                        prefs.getString("last", ""));
            } catch (IllegalArgumentException e) {
                rows.setError(e.getMessage());
                rows.requestFocus();
                return;
            }
            prefs.edit().putString("rows", inventory).putString("preferred", target)
                    .putInt("aim",goal).putInt("gap", limit).putBoolean("rotate", rotate.isChecked())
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
