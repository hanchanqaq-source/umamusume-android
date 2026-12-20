package io.github.umafarm.local;

import android.widget.Button;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Called on the main thread. A read never replaces a saved target. */
final class LegendTargetDialog {
    private static final int INK = 0xff15352f, MUTED = 0xff516761, GREEN = 0xff00765e;
    private static LegendTarget.Frame pending;
    private static long captured;
    private static String pendingButton="", pendingFor="";
    static void remember(String label,LegendTarget.Frame sample,String button) {
        pendingFor=label;
        pending=sample;
        pendingButton=button;
        captured=SystemClock.elapsedRealtime();
    }
    static boolean needsReview(Context c) {
        return recent()!=null && pendingFor.equals(selected(c)) && !pendingButton.isEmpty();
    }
    static LegendTarget approved(Context c) {
        SharedPreferences p=prefs(c);
        return ready(c) && p.getString("approvedButton","").matches("[0-9a-f]{64}") ? saved(p) : null;
    }
    static String button(Context c) {return prefs(c).getString("approvedButton","");}
    static void syncGrade(MainActivity host) {
        String name=selected(host);
        if (!name.isEmpty()) prefs(host).edit().putInt("grade."+name,host.runners.grade(name)).apply();
    }
    static int grade(Context c,String name) {return prefs(c).getInt("grade."+name,-1);}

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
        pending = null;pendingButton="";pendingFor="";
        SharedPreferences p = prefs(context);
        LegendTarget target = p.getString("draft","").isEmpty() ? saved(p) : null;
        LegendTarget.Verdict result = LegendTarget.compare(target, first, second);
        if (result == LegendTarget.Verdict.UNCERTAIN)
            return "详情识别不完整或两帧不同，保留机会。请停在每日传奇的竞赛详情。";
        if (bind) {
            pending = second;
            captured = SystemClock.elapsedRealtime();
            return "已读取「" + second.name + "」。请在 2 分钟内回到「核对样本」确认版本，未参赛。";
        }
        if (result == LegendTarget.Verdict.UNBOUND)
            return "请先读取样本并确认新目标，保留机会。";
        if (result == LegendTarget.Verdict.MATCH)
            return "已匹配「" + RunnerCatalog.title(target.label) + "」的头像和碎片，未参赛。";
        return "与「" + RunnerCatalog.title(target.label) + "」的样本不一致，保留机会。";
    }

    private static LegendTarget.Frame recent() {
        if (!LegendTarget.fresh(captured, SystemClock.elapsedRealtime())) pending = null;
        return pending;
    }

    static String selected(Context context) {
        SharedPreferences p = prefs(context);
        String draft = p.getString("draft","");
        return RunnerCatalog.title(draft.isEmpty() ? p.getString("label","") :
                "custom".equals(draft) ? p.getString("draftFull","") : draft);
    }

    static boolean ready(Context context) {
        SharedPreferences p = prefs(context);
        return p.getString("draft","").isEmpty() && saved(p) != null;
    }

    static void choose(MainActivity host) {
        host.runners.openLegend(selected(host), label -> {
            if (!host.canEditScenario()) return;
            SharedPreferences p = prefs(host);
            if (!label.equals(selected(host))) pending=null;
            LegendTarget bound = saved(p);
            boolean same = bound != null && RunnerCatalog.title(bound.label).equals(label);
            p.edit().putString("draft",same ? "" : label).remove("draftFull").remove("draftAlias").apply();
            syncGrade(host);
            host.render();
            host.message("已选择 "+label);
        });
    }

    static void show(MainActivity host) {
        SharedPreferences p = prefs(host);
        String label = selected(host);
        LegendTarget.Frame sample = needsReview(host) ? recent() : null;
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(host.dp(18),0,host.dp(18),host.dp(12));
        scroll.addView(form);
        host.label(form, label.isEmpty() ? "还没有选择碎片" : label,17,GREEN,true,8);
        host.label(form, approved(host)!=null ? "已记住此版本。下次启动日常可沿用，点下方可关闭自动参赛。" :
                "第一次请在每日传奇打开目标角色。启动日常，读到详情后 2 分钟内回来核对。未确认不参赛。",14,MUTED,false,6);
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("核对传奇样本")
                .setView(scroll).setNegativeButton("返回",null).setNeutralButton("关闭自动参赛",null)
                .setPositiveButton("记住并允许参赛",null).show();
        form.addView(host.button("选择碎片目标",GREEN,MainActivity.PALE,v -> {
            dialog.dismiss();
            choose(host);
        }),host.full(10));
        boolean available = sample != null && host.runners.matchesLegend(label,sample.name);
        if (sample != null) host.label(form,"样本 · " + sample.name + "  " + sample.course +
                (available ? "" : "\n与所选目标不符，请重新核对。"),14,INK,true,10);
        CheckBox check = new CheckBox(host);
        if (available) {
            check.setText("刚才看到的是所选版本的碎片和「參賽！」按钮");
            check.setTextColor(INK);
            form.addView(check);
        }
        host.label(form,"只在每日传奇勾选且匹配时使用现有 1 张券。每个台服日最多尝试一次，不会买券。",13,MUTED,false,12);
        Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        ok.setEnabled(false);
        check.setOnCheckedChangeListener((button,on) -> ok.setEnabled(on && available));
        ok.setOnClickListener(v -> {
            if (!available || !check.isChecked() || sample != recent() || !label.equals(selected(host)) ||
                    !host.canEditScenario()) {
                Toast.makeText(host,"样本过期或目标已变更，请重新核对",Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                return;
            }
            LegendTarget target = LegendTarget.bind(label,sample);
            if (target == null) return;
            p.edit().putString("approvedButton",pendingButton).remove("draft").remove("draftFull").remove("draftAlias")
                    .putString("label",target.label).putString("name",sample.name)
                    .putString("course",sample.course).putString("portrait",sample.portrait)
                    .putString("fragment",sample.fragment).apply();
            pending=null;
            host.render();
            dialog.dismiss();
        });
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(approved(host)!=null);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            if (!host.canEditScenario()) return;
            p.edit().remove("approvedButton").apply();
            host.render();
            dialog.dismiss();
        });
    }
}
