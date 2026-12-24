package io.github.umafarm.local;

import android.widget.Button;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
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
    private static String pendingButton="", pendingFor="";
    private static LegendTarget.Today today;
    static boolean temporary(Context c) {
        if(today!=null && needsReview(c) && today.valid(System.currentTimeMillis(),selected(c),pending,pendingButton))
            return true;
        today=null;
        return false;
    }
    private static SharedPreferences preview(Context c) {
        return c.getSharedPreferences("legend_preview",Context.MODE_PRIVATE);
    }
    private static void clearPreview(Context c) {
        today=null;
        pending=null;pendingButton="";pendingFor="";
        preview(c).edit().clear().apply();
    }
    static void remember(Context c,String label,LegendTarget.Frame sample,String button) {
        long now=System.currentTimeMillis();
        if(!LegendTarget.reviewable(now,now,selected(c),label,sample,button)) return;
        // Only store the name, course and fingerprints in a separate unapproved record.
        preview(c).edit().putLong("at",now).putString("for",label).putString("button",button)
                .putString("name",sample.name).putString("course",sample.course)
                .putString("portrait",sample.portrait).putString("fragment",sample.fragment).apply();
        pendingFor=label;
        pending=sample;
        pendingButton=button;
    }
    static boolean needsReview(Context c) {
        SharedPreferences record=preview(c);
        long at=record.getLong("at",0);
        if(at<=0) return false;
        String label=record.getString("for",""),button=record.getString("button","");
        if (pending==null || !label.equals(pendingFor) || !button.equals(pendingButton)) {
            pending=new LegendTarget.Frame(record.getString("name",""),record.getString("course",""),
                    record.getString("portrait",""),record.getString("fragment",""));
            pendingFor=label;pendingButton=button;
        }
        if(!LegendTarget.reviewable(at,System.currentTimeMillis(),selected(c),label,pending,button)) {
            clearPreview(c);return false;
        }
        return true;
    }
    static LegendTarget approved(Context c) {
        if(temporary(c))return today.target;
        SharedPreferences p=prefs(c);
        return ready(c) && p.getString("approvedButton","").matches("[0-9a-f]{64}") ? saved(p) : null;
    }
    static String button(Context c) {return temporary(c)?today.button:prefs(c).getString("approvedButton","");}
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
        if (bind)
            return "已读到「" + second.name + "」。请用「只做一项」读取每日传奇的对手和参赛按钮，再核对版本。";
        if (result == LegendTarget.Verdict.UNBOUND)
            return "请先读取样本并确认新目标，保留机会。";
        if (result == LegendTarget.Verdict.MATCH)
            return "已匹配「" + RunnerCatalog.title(target.label) + "」的头像和碎片，未参赛。";
        return "与「" + RunnerCatalog.title(target.label) + "」的样本不一致，保留机会。";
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
            if (!label.equals(selected(host))) clearPreview(host);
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
        LegendTarget.Frame sample = needsReview(host) ? pending : null;
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(host.dp(18),0,host.dp(18),host.dp(12));
        scroll.addView(form);
        host.label(form, label.isEmpty() ? "还没有选择碎片" : label,17,GREEN,true,8);
        host.label(form, temporary(host) ? "已允许今天参赛一次。退出进程或次日 05:00 后失效。" :
                approved(host)!=null ? "已记住此版本。下次启动日常可沿用，点下方可关闭自动参赛。" :
                "首次启动时先核对对手，保留传奇券。预览保留至次日 05:00，确认后可点「只做一项」运行每日传奇。",14,MUTED,false,6);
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
            check.setText("我核对过该版本的碎片和「參賽！」按钮");
            check.setTextColor(INK);
            form.addView(check);
        }
        host.label(form,"只在每日传奇勾选且匹配时使用现有 1 张券。每个台服日最多尝试一次，不会买券。",13,MUTED,false,12);
        Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        ok.setEnabled(false);
        Button once=host.button("只允许今天参赛一次",GREEN,MainActivity.PALE,v -> {
            if(!available || !check.isChecked() || !host.canEditScenario() || !needsReview(host)
                    || pending!=sample || !label.equals(selected(host))) {
                host.message("样本已变更，请重新核对");
                dialog.dismiss();
                return;
            }
            LegendTarget target=LegendTarget.bind(label,sample);
            if(target==null)return;
            today=new LegendTarget.Today(System.currentTimeMillis(),target,pendingButton);
            dialog.dismiss();
            host.render();
            host.message("仅限今天。可从「只做一项」启动每日传奇");
        });
        if(available)form.addView(once,host.full(8));
        once.setEnabled(false);
        check.setOnCheckedChangeListener((button,on) -> {
            ok.setEnabled(on && available);
            once.setEnabled(on && available);
        });
        ok.setOnClickListener(v -> {
            if (!available || !check.isChecked() || !needsReview(host) || sample != pending || !label.equals(selected(host)) ||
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
            clearPreview(host);
            host.render();
            dialog.dismiss();
        });
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(approved(host)!=null);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            if (!host.canEditScenario()) return;
            boolean temporary=temporary(host);
            clearPreview(host);
            if(!temporary)p.edit().remove("approvedButton").apply();
            host.render();
            dialog.dismiss();
        });
    }
}
