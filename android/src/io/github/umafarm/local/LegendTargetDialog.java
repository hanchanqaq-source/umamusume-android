package io.github.umafarm.local;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Called on the main thread. A read never replaces a saved target. */
final class LegendTargetDialog {
    private static final int INK = 0xff15352f, MUTED = 0xff516761, GREEN = 0xff00765e;
    private static LegendTarget.Frame pending;
    private static long captured;

    private LegendTargetDialog() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("legend_target", Context.MODE_PRIVATE);
    }

    private static LegendTarget saved(SharedPreferences p) {
        return LegendTarget.bind(p.getString("label", ""), new LegendTarget.Frame(
                p.getString("name", ""), p.getString("course", ""),
                p.getString("portrait", ""), p.getString("fragment", "")));
    }

    static String review(Context context, LegendTarget.Frame first, LegendTarget.Frame second,
                         boolean bind) {
        pending = null;
        LegendTarget target = saved(prefs(context));
        LegendTarget.Verdict result = LegendTarget.compare(target, first, second);
        if (result == LegendTarget.Verdict.UNCERTAIN)
            return "详情识别不完整或两帧不同，保留机会。请停在每日传奇的竞赛详情。";
        if (bind) {
            pending = second;
            captured = SystemClock.elapsedRealtime();
            return "已读取「" + second.name + "」。请在 2 分钟内回到「指定碎片」确认衣装，未参赛。";
        }
        if (result == LegendTarget.Verdict.UNBOUND)
            return "还没有指定衣装，请先读取样本并保存，保留机会。";
        if (result == LegendTarget.Verdict.MATCH)
            return "已匹配「" + RunnerCatalog.title(target.label) + "」的头像和碎片，未参赛。";
        return "与「" + RunnerCatalog.title(target.label) + "」的样本不一致，保留机会。";
    }

    private static LegendTarget.Frame recent() {
        if (!LegendTarget.fresh(captured, SystemClock.elapsedRealtime())) pending = null;
        return pending;
    }

    static void show(Activity host) {
        SharedPreferences p = prefs(host);
        LegendTarget current = saved(p);
        LegendTarget.Frame sample = recent();
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(22 * host.getResources().getDisplayMetrics().density);
        form.setPadding(padding, padding / 2, padding, padding / 2);
        scroll.addView(form);
        text(host, form, current == null ? "尚未指定衣装" :
                "当前目标 · " + RunnerCatalog.title(current.label) + "\n" + current.sample.name + "  " + current.sample.course, true);
        if (sample == null) {
            text(host, form, "可先暂存角色标记，再手动打开每日传奇的竞赛详情，使用「读取样本」。"
                    + "回到这里确认绑定后，使用「核对衣装」比较头像和碎片。暂存标记不会改变已绑定的目标。", false);
        } else {
            text(host, form, "本次样本 · " + sample.name + "\n" + sample.course, true);
            text(host, form, "请按刚才看到的衣装选择标记。角色名和赛道可能相同，需本人确认。样本有效期为 2 分钟。", false);
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("指定碎片")
                .setView(scroll).setNegativeButton("关闭", null);
        String draft = p.getString("draft", "");
        boolean canClear = current != null || !draft.isEmpty();
        if (canClear) builder.setNeutralButton("清除", null);
        String[] presets = RunnerNames.presets();
        RadioGroup choices = new RadioGroup(host);
        choices.setOrientation(RadioGroup.VERTICAL);
        form.addView(choices);
        for (String preset : presets) {
            RadioButton row = choice(host, choices, RunnerCatalog.title(preset));
            row.setEnabled(sample == null || "小栗帽".equals(sample.name));
            if (row.isEnabled() && preset.equals(draft)) choices.check(row.getId());
        }
        RadioButton custom = choice(host, choices, "自定义全名和简称");
        if ("custom".equals(draft)) choices.check(custom.getId());
        EditText full = field(host, form, "角色全名，含衣装名", p.getString("draftFull", ""));
        EditText alias = field(host, form, "简称，可留空", p.getString("draftAlias", ""));
        full.setVisibility(custom.isChecked() ? View.VISIBLE : View.GONE);
        alias.setVisibility(full.getVisibility());
        CheckBox confirmed = new CheckBox(host);
        choices.setOnCheckedChangeListener((group, id) -> {
            full.setVisibility(id == custom.getId() ? View.VISIBLE : View.GONE);
            alias.setVisibility(full.getVisibility());
            confirmed.setChecked(false);
        });
        if (sample != null) {
            confirmed.setText("已在游戏中核对目标衣装与主要报酬");
            confirmed.setTextColor(INK);
            confirmed.setMinHeight(padding * 2);
            form.addView(confirmed);
            builder.setPositiveButton(current == null ? "保存目标" : "替换目标", null);
        } else builder.setPositiveButton("暂存标记", null);
        text(host, form, "仅在本机保存名称、赛道和图像特征摘要，不保存截图，不会参赛。", false);
        AlertDialog dialog = builder.show();
        if (canClear) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                    new AlertDialog.Builder(host).setTitle("清除指定碎片")
                            .setMessage("清除本机已绑定的目标、暂存标记及本次样本？")
                            .setNegativeButton("取消", null)
                            .setPositiveButton("清除", (d, w) -> {
                                p.edit().clear().apply();
                                pending = null;
                                dialog.dismiss();
                            }).show());
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (sample != recent()) {
                Toast.makeText(host, "样本已过期或已更新，请重新核对", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                return;
            }
            int id = choices.getCheckedRadioButtonId();
            if (id == View.NO_ID) {
                Toast.makeText(host, "请选择角色标记或自定义全名", Toast.LENGTH_SHORT).show();
                return;
            }
            String name = full.getText().toString(), shortName = alias.getText().toString();
            String label = custom.isChecked() ? RunnerNames.display(name, "", shortName)
                    : presets[choices.indexOfChild(choices.findViewById(id))];
            if (LegendTarget.cleanLabel(label).isEmpty()) {
                full.setError("请填写全名，含简称和括号共 1 至 32 个字符");
                full.requestFocus();
                return;
            }
            if (sample == null) {
                p.edit().putString("draft", custom.isChecked() ? "custom" : label)
                        .putString("draftFull", custom.isChecked() ? name : "")
                        .putString("draftAlias", custom.isChecked() ? shortName : "").apply();
                Toast.makeText(host, "标记已暂存，请在竞赛详情读取样本", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                return;
            }
            if (!confirmed.isChecked()) {
                Toast.makeText(host, "请先核对衣装和主要报酬", Toast.LENGTH_SHORT).show();
                return;
            }
            LegendTarget target = LegendTarget.bind(label, sample);
            if (target == null) return;
            p.edit().remove("draft").remove("draftFull").remove("draftAlias")
                    .putString("label", target.label).putString("name", sample.name)
                    .putString("course", sample.course).putString("portrait", sample.portrait)
                    .putString("fragment", sample.fragment).apply();
            pending = null;
            Toast.makeText(host, "已保存「" + RunnerCatalog.title(target.label) + "」，未参赛", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
    }

    private static RadioButton choice(Activity host, RadioGroup choices, String text) {
        RadioButton row = new RadioButton(host);
        row.setId(View.generateViewId());
        row.setText(text);
        row.setTextColor(INK);
        row.setMinHeight(Math.round(48 * host.getResources().getDisplayMetrics().density));
        choices.addView(row);
        return row;
    }

    private static EditText field(Activity host, LinearLayout form, String hint, String value) {
        EditText field = new EditText(host);
        field.setSingleLine(true);
        field.setHint(hint);
        field.setContentDescription(hint);
        field.setText(value);
        form.addView(field);
        return field;
    }

    private static void text(Activity host, LinearLayout form, String value, boolean heading) {
        TextView line = new TextView(host);
        line.setText(value);
        line.setTextSize(heading ? 16 : 14);
        line.setTextColor(heading ? GREEN : MUTED);
        line.setPadding(0, 0, 0, Math.round(10 * host.getResources().getDisplayMetrics().density));
        form.addView(line);
    }
}
