package io.github.umafarm.local;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

public final class MainActivity extends Activity {
    private static final String GAME = "com.komoe.umamusumeofficial";
    private static final String[] FOCUS = {"speed", "stamina", "power", "guts", "wisdom"};
    private static final String[] LABELS = {"速度", "耐力", "力量", "毅力", "智力"};
    private static final int INK = 0xff15352f, MUTED = 0xff516761, GREEN = 0xff00765e;
    private static final int WHITE = 0xffffffff, MINT = 0xffa6f2d3, PALE = 0xffe4f2eb;

    private SharedPreferences plan;
    private TextView state, hint, saved, count, status, log;
    private Button settings, connect, calibration, ordinaryButton, pause;
    private LinearLayout readyActions, runningActions;
    private RadioGroup focus;
    private SeekBar limit, stamina, risk;

    @SuppressWarnings("deprecation") // Android 15 already lays out a target-35 window edge to edge.
    @Override protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        plan = getSharedPreferences("plan", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT < 35) getWindow().setDecorFitsSystemWindows(false);
        ScrollView scroll = new ScrollView(this);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(26));
        scroll.addView(page, MATCH_PARENT, WRAP_CONTENT);
        buildControls(page);
        buildRecognition(page);
        buildPlan(page);
        buildLog(page);
        setContentView(scroll);
    }

    private void buildControls(LinearLayout page) {
        LinearLayout header = row(page, 0);
        ImageView mark = new ImageView(this);
        mark.setImageResource(getApplicationInfo().icon);
        header.addView(mark, dp(42), dp(42));
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setPadding(dp(10), 0, 0, 0);
        header.addView(brand, weighted(0));
        label(brand, "育成助手", 20, INK, true, 0);
        label(brand, "繁中服 · 离线 0.4.0", 12, MUTED, false, 0);
        settings = button("服务设置", GREEN, PALE, v -> openSettings());
        header.addView(settings, WRAP_CONTENT, WRAP_CONTENT);

        LinearLayout hero = card(page, 0xff123f39);
        GradientDrawable surface = (GradientDrawable) hero.getBackground();
        surface.setColors(new int[]{0xff123b36, 0xff145b50});
        surface.setOrientation(GradientDrawable.Orientation.TL_BR);
        state = label(hero, "", 22, WHITE, true, 0);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        hint = label(hero, "", 14, 0xffd4eae4, false, 5);
        connect = button("打开无障碍设置", INK, MINT, v -> openSettings());
        hero.addView(connect, full(16));

        ordinaryButton = button("普通培育 · 单局只读", INK, MINT, v -> ordinaryDialog());
        hero.addView(ordinaryButton, full(12));
        pause = button("暂停核对 · 保留本局", INK, PALE, v -> FarmService.pauseReview());
        hero.addView(pause, full(10));
        readyActions = row(hero, 16);
        readyActions.setOrientation(LinearLayout.VERTICAL);
        readyActions.addView(button("只读识别 · 核对两帧", INK, MINT,
                v -> start("screen")), full(0));
        LinearLayout regular = row(readyActions, 10);
        regular.addView(button("训练预览", INK, PALE,
                v -> start("observe")), weighted(0));
        regular.addView(button("开始执行", WHITE, 0xff317468,
                v -> confirmRun()), weighted(10));
        readyActions.addView(button("游戏自主培育 · 单局", 0xff5e3905, 0xffffdfa2,
                v -> confirmNative()), full(10));
        runningActions = row(hero, 16);
        runningActions.addView(button("返回游戏", INK, MINT,
                v -> openGame(null)), weighted(0));
        runningActions.addView(button("停止计划", 0xff7c2420, 0xffffe3dd,
                v -> {
                    FarmService.stopPlan();
                    render();
                }), weighted(10));

        label(page, "逐回合执行仅支持已有培育的部分操作。自主培育单局消耗 15 点自然 TP。未知页面会暂停，不处理登录、付费或连续开局。自动点按有账号风险。",
                13, MUTED, false, 12);
    }

    private void ordinaryDialog() {
        Ordinary run = FarmService.current();
        if (run == null) {
            new AlertDialog.Builder(this).setTitle("普通培育 · 单局只读")
                    .setMessage("从主页或普通编组页开始。每步双帧核对后暂停，需手动确认并在游戏内操作，再回助手复核。请先设置训练参数。禁止补药、用宝石、转移或删除。服务关闭会中断本局。")
                    .setPositiveButton("开始一局", (d,w) -> {
                        FarmService.newOrdinary(stamina.getProgress(), risk.getProgress(), LABELS[selection()]);
                        render();
                        if (FarmService.current() != null) ordinaryDialog();
                    }).setNegativeButton("返回", null).show();
            return;
        }
        boolean confirm = run.needsFactors() || run.needsSaveConfirmation();
        String[] choices = {run.needsFactors() ? "已手动核对本次因子" :
                run.needsSaveConfirmation() ? "本人确认本局已保存 · 完成本局" : "手动确认并核对当前页",
                "返回游戏 · 不采样", "暂停 · 保留本局", "报告失败或资源不足", "取消本局"};
        new AlertDialog.Builder(this).setTitle("只读 · 需手动确认")
                .setItems(choices, (d,i) -> {
                    if (FarmService.current() != run) return;
                    if (i == 0 && !confirm) { reviewOrdinary(run); return; }
                    if (i == 0) FarmService.manual(run, true, false);
                    if (i == 1) openGame(null);
                    if (i >= 3) FarmService.manual(run, false, i == 3);
                    render();
                }).show();
    }

    private void reviewOrdinary(Ordinary run) {
        EditText area = new EditText(this);
        area.setHint("左,上,右,下 · 常规页留空");
        area.setSingleLine(true);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("本步 · 双帧复核")
                .setMessage(run.status() + "\n\n请确认仍在同一局且上步已手动处理。训练预览标注完整失败率行。编组、技能、失败或保存完成页请按 720 × 1280 标注完整单行标题。保存须已成功，勿框选按钮或确认框。其余页面留空。")
                .setView(area).setPositiveButton("已确认，核对", null).setNegativeButton("暂停", null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (FarmService.current() != run) { dialog.dismiss(); return; }
            String crop = area.getText().toString().trim();
            try { Ordinary.crop(crop); }
            catch (IllegalArgumentException e) { area.setError("请填写有效的单行区域"); return; }
            plan.edit().putString("ordinaryCrop", crop).apply();
            dialog.dismiss();
            start("ordinary");
        });
    }

    private void buildRecognition(LinearLayout page) {
        LinearLayout panel = card(page, WHITE);
        section(panel, "页面核对").setText("只读");
        label(panel, "停在游戏目标页后启动只读识别。两帧一致才报告页面，无法确定时停下。不会点击、扣除 TP 或保存截图。",
                14, MUTED, false, 8);
        calibration = button("", GREEN, PALE, v -> editEvent());
        panel.addView(calibration, full(12));
        panel.addView(button("离线资料库 · 检索与导入", GREEN, PALE,
                v -> openLibrary(null)), full(10));
        label(panel, "请先设置事件区域。手动规则和本地资料一起核对，只有唯一匹配才建议，冲突时暂停。",
                13, MUTED, false, 8);
    }

    private static final int PICK_LIBRARY = 303;

    private void openLibrary(android.net.Uri uri) {
        Library library = new Library(getFilesDir());
        new Thread(() -> {
            String message = "";
            if (uri != null) {
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new java.io.IOException();
                    library.install(in);
                    message = "导入成功";
                } catch (Library.Invalid invalid) {
                    message = "未导入 · " + invalid.getMessage();
                } catch (java.io.IOException | RuntimeException failure) {
                    message = "读写失败，请核对本地文件、UTF-8 编码和存储空间";
                }
            }
            Library.Snapshot data = library.load();
            String notice = message;
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) showLibrary(data, notice);
            });
        }, "offline-library").start();
    }

    private void showLibrary(Library.Snapshot data, String notice) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(6), dp(20), dp(6));
        if (!notice.isEmpty()) label(form, notice, 14, INK, true, 6);
        label(form, data.status(), 14, GREEN, true, 6);
        label(form, "仅选择可信的本机 UMA1 文件。导入更高版本将替换整库，并用于下次只读核对。", 14, MUTED, false, 8);
        EditText query = new EditText(this);
        query.setHint("事件、技能、角色、比赛或关键词");
        query.setSingleLine(true);
        form.addView(query, full(8));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("离线资料库")
                .setView(form).setPositiveButton("检索", null).setNegativeButton("关闭", null)
                .setNeutralButton("本地导入", (d, w) -> {
                    Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                            .putExtra(Intent.EXTRA_LOCAL_ONLY, true);
                    try { startActivityForResult(pick, PICK_LIBRARY); }
                    catch (ActivityNotFoundException e) {
                        Toast.makeText(this, "找不到系统文件选择器", Toast.LENGTH_LONG).show();
                    }
                }).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            java.util.List<String> hits = data.search(query.getText().toString());
            if (hits.isEmpty()) {
                query.setError("没有匹配资料");
                return;
            }
            new AlertDialog.Builder(this).setTitle("匹配 " + hits.size() + " 条 · 点按查看全文")
                    .setItems(hits.toArray(new String[0]), (d, i) ->
                            new AlertDialog.Builder(this).setTitle(data.status())
                                    .setMessage(hits.get(i)).setPositiveButton("关闭", null).show())
                    .setNegativeButton("返回", null).show();
        });
    }

    @Override protected void onActivityResult(int request, int result, Intent intent) {
        super.onActivityResult(request, result, intent);
        if (request != PICK_LIBRARY || result != RESULT_OK || intent == null) return;
        android.net.Uri uri = intent.getData();
        if (uri != null && "content".equals(uri.getScheme())) openLibrary(uri);
        else Toast.makeText(this, "请选择本地文档", Toast.LENGTH_LONG).show();
    }

    private void editEvent() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(4), dp(22), dp(12));
        scroll.addView(form, MATCH_PARENT, WRAP_CONTENT);
        label(form, "按 720 × 1280 坐标填写两行。第一行框住标题，第二行框住全部选项。每行依次填左、上、右、下。示例只用于合成图。",
                14, MUTED, false, 8);
        EditText area = new EditText(this);
        area.setSingleLine(false);
        area.setContentDescription("标题和选项区域");
        area.setMinLines(2);
        area.setHint(EventReader.EXAMPLE_REGIONS);
        area.setText(plan.getString("eventAreas", ""));
        form.addView(area, full(6));
        label(form, "可选规则 · 第一行填标题，其后每行一个选项。在目标选项前加 *。仅保存在此设备。",
                14, MUTED, false, 12);
        EditText rule = new EditText(this);
        rule.setSingleLine(false);
        rule.setContentDescription("单条事件规则");
        rule.setMinLines(4);
        rule.setHint("事件标题\n选项一\n*选项二");
        rule.setText(plan.getString("eventRule", ""));
        form.addView(rule, full(6));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("事件区域与规则")
                .setView(scroll).setPositiveButton("保存", null).setNegativeButton("取消", null)
                .setNeutralButton("清除", (d, w) -> {
                    plan.edit().remove("eventAreas").remove("eventRule").apply();
                    render();
                }).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String regions = area.getText().toString().trim();
            if (!EventReader.valid(regions)) {
                area.setError("请填写两行有效且不重叠的区域坐标");
                area.requestFocus();
                return;
            }
            String spec = rule.getText().toString().trim();
            try { EventRule.parse(spec); }
            catch (IllegalArgumentException e) {
                rule.setError(e.getMessage());
                rule.requestFocus();
                return;
            }
            plan.edit().putString("eventAreas", regions).putString("eventRule", spec).apply();
            dialog.dismiss();
            render();
        });
    }

    private void buildPlan(LinearLayout page) {
        LinearLayout panel = card(page, WHITE);
        saved = section(panel, "逐回合参数");
        label(panel, "优先训练", 14, MUTED, false, 14);
        focus = new RadioGroup(this);
        focus.setOrientation(RadioGroup.HORIZONTAL);
        focus.setBackground(shape(0xfff0f4f2, 13));
        focus.setPadding(dp(3), dp(3), dp(3), dp(3));
        panel.addView(focus, full(6));
        String selected = plan.getString("focus", "speed");
        int checked = android.R.attr.state_checked;
        ColorStateList colors = new ColorStateList(new int[][]{{checked}, {}}, new int[]{WHITE, INK});
        for (int i = 0; i < FOCUS.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setId(View.generateViewId());
            option.setButtonDrawable(null);
            option.setGravity(Gravity.CENTER);
            option.setText(LABELS[i]);
            option.setTextSize(14);
            option.setTextColor(colors);
            option.setMinHeight(dp(48));
            option.setPadding(0, 0, 0, 0);
            StateListDrawable tile = new StateListDrawable();
            tile.addState(new int[]{checked}, shape(GREEN, 10));
            tile.addState(new int[]{}, shape(0, 10));
            option.setBackground(tile);
            focus.addView(option, new RadioGroup.LayoutParams(0, WRAP_CONTENT, 1));
            if (i == 0 || FOCUS[i].equals(selected)) focus.check(option.getId());
        }
        limit = slider(panel, "自动动作上限", "limit", 1, 200, 10, " 次");
        stamina = slider(panel, "休息体力线", "stamina", 10, 80, 40, "%");
        risk = slider(panel, "最高失败率", "risk", 0, 30, 5, "%");
        focus.setOnCheckedChangeListener((group, id) -> savePlan());
    }

    private SeekBar slider(LinearLayout parent, String name, String key,
                           int min, int max, int initial, String unit) {
        LinearLayout line = row(parent, 12);
        line.addView(text(name, 15, INK, false), weighted(0));
        TextView value = text("", 17, GREEN, true);
        line.addView(value);
        SeekBar bar = new SeekBar(this);
        bar.setContentDescription(name);
        bar.setMax(max);
        bar.setMin(min);
        bar.setKeyProgressIncrement(1);
        bar.setProgress(plan.getInt(key, initial));
        value.setText(bar.getProgress() + unit);
        bar.setStateDescription(value.getText());
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar view, int progress, boolean user) {
                value.setText(progress + unit);
                view.setStateDescription(value.getText());
            }
            @Override public void onStartTrackingTouch(SeekBar view) {}
            @Override public void onStopTrackingTouch(SeekBar view) { savePlan(); }
        });
        parent.addView(bar, MATCH_PARENT, dp(48));
        return bar;
    }

    private void buildLog(LinearLayout page) {
        LinearLayout panel = card(page, WHITE);
        count = section(panel, "本地日志");
        status = label(panel, "", 14, GREEN, true, 10);
        log = label(panel, "", 13, MUTED, false, 8);
        log.setTextIsSelectable(true);
        log.setLineSpacing(dp(4), 1f);
        label(page, "助手无需联网或 Root。可在系统无障碍设置中随时关闭服务。",
                12, MUTED, false, 14);
    }

    private int selection() {
        return focus.indexOfChild(focus.findViewById(focus.getCheckedRadioButtonId()));
    }

    private void savePlan() {
        plan.edit().putString("focus", FOCUS[selection()]).putInt("limit", limit.getProgress())
                .putInt("stamina", stamina.getProgress()).putInt("risk", risk.getProgress()).apply();
    }

    private void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            message("请在系统设置中找到「无障碍」，手动开启「育成助手」。");
        }
    }

    private void confirmRun() {
        new AlertDialog.Builder(this)
                .setTitle("开始逐回合执行？")
                .setMessage("优先训练" + LABELS[selection()] + "，最多执行 " + limit.getProgress()
                        + " 次动作。\n休息体力线 " + stamina.getProgress() + "%，最高失败率 "
                        + risk.getProgress() + "%。\n\n识别可能出错，自动点按可能影响进度并带来账号风险。"
                        + "请留意游戏画面，随时可点悬浮条停止。")
                .setNegativeButton("取消", null)
                .setPositiveButton("开始执行", (dialog, which) -> start("run"))
                .show();
    }

    private void confirmNative() {
        new AlertDialog.Builder(this)
                .setTitle("消耗 15 点自然 TP？")
                .setMessage("仅限 URA 自主训练最后确认页。请先关闭所有道具、闹钟和再次挑战。\n\n"
                        + "本局沿用游戏内已确认的配队、赛程和技能设定，不使用助手的逐回合参数。"
                        + "助手只点一次开始，随后由游戏自行培育。停止助手无法撤销该局。\n\n"
                        + "识别可能出错。自动点按有账号风险，请自行核对设置并承担风险。")
                .setNegativeButton("取消", null)
                .setPositiveButton("确认开局", (dialog, which) -> start("native"))
                .show();
    }

    private void start(String mode) {
        savePlan();
        if (!plan.getBoolean("running", false)) openGame(mode);
    }

    // A null mode only returns to an existing plan and must preserve its action count.
    private void openGame(String mode) {
        try {
            PackageManager pm = getPackageManager();
            Intent intent = pm.getLaunchIntentForPackage(GAME);
            if (intent == null) {
                intent = new Intent(Intent.ACTION_MAIN).setPackage(GAME);
                ResolveInfo entry = pm.resolveActivity(intent, 0);
                if (entry != null && entry.activityInfo != null && entry.activityInfo.exported
                        && GAME.equals(entry.activityInfo.packageName)) {
                    intent.setComponent(new ComponentName(GAME, entry.activityInfo.name));
                }
            }
            if (intent.getComponent() == null || !GAME.equals(intent.getComponent().getPackageName())) {
                if (mode == null) FarmService.stopPlan();
                message("找不到繁中服官网版入口，请确认游戏已安装。");
                return;
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            if (mode != null && !FarmService.startPlan(mode)) {
                message("无障碍服务尚未连接，请检查服务设置。");
                return;
            }
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            FarmService.stopPlan();
            message("无法打开游戏。请手动确认游戏可启动后再试。");
        } finally {
            render();
        }
    }

    private void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    // A settings change and an actual service connection can arrive at different times.
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            state.postDelayed(this, 750);
        }
    };

    @Override protected void onResume() {
        super.onResume();
        refresh.run();
    }

    @Override protected void onPause() {
        state.removeCallbacks(refresh);
        savePlan();
        super.onPause();
    }

    private void render() {
        boolean connected = FarmService.connected();
        boolean active = connected && plan.getBoolean("running", false);
        String mode = plan.getString("mode", "observe");
        int actions = plan.getInt("count", 0);
        settings.setVisibility(connected ? View.VISIBLE : View.GONE);
        connect.setVisibility(connected ? View.GONE : View.VISIBLE);
        Ordinary session = FarmService.current();
        ordinaryButton.setVisibility(connected && !active ? View.VISIBLE : View.GONE);
        update(ordinaryButton, session == null ? "普通培育 · 单局只读" : "继续核对 / 报告失败 / 取消本局");
        pause.setVisibility(active && session != null ? View.VISIBLE : View.GONE);
        readyActions.setVisibility(connected && !active && session == null ? View.VISIBLE : View.GONE);
        runningActions.setVisibility(active ? View.VISIBLE : View.GONE);
        if (!connected) {
            update(state, "无障碍服务未连接");
            update(hint, "请在系统设置中手动开启「育成助手」，再回来选择只读识别或自动点按。启动计划后才会识别游戏画面。");
        } else if (session != null) {
            update(state, active ? "普通单局 · 只读核对中" : "普通单局 · 暂停，需手动确认");
            update(hint, plan.getString("status", "") + (active ? "" : "\n上次记录（换页后请重新核对） · " + session.status()));
        } else if (!active) {
            update(state, "服务已连接");
            if ("ordinary".equals(mode)) {
                update(state, plan.getString("status", "请核对本局记录"));
            }
            update(hint, "先用只读识别核对页面，或用训练预览检查已有培育回合。只有执行模式会自动点按。");
        } else if ("native".equals(mode)) {
            update(state, "游戏自主培育 · 单局");
            update(hint, "助手仅在 URA 最后确认页点一次开始。游戏接手后，停止助手无法撤销该局。");
        } else {
            boolean observe = "observe".equals(mode) || "screen".equals(mode);
            update(state, observe ? "只读识别中" : "正在自动执行");
            update(hint, (observe ? "本次只识别画面，不会点按。" : "已执行 " + actions + " / "
                    + limit.getProgress() + " 次动作。") + "可在游戏内点悬浮条停止。");
        }
        for (int i = 0; i < focus.getChildCount(); i++) focus.getChildAt(i).setEnabled(!active && session == null);
        limit.setEnabled(!active && session == null);
        stamina.setEnabled(!active && session == null);
        risk.setEnabled(!active && session == null);
        calibration.setEnabled(!active);
        update(calibration, !plan.contains("eventAreas") ? "设置事件区域与规则" :
                plan.getString("eventRule","").isEmpty() ? "已设区域 · 编辑规则" : "已设区域和 1 条规则 · 编辑");
        update(saved, active || session != null ? "运行中锁定" : "自动保存");
        update(count, "已执行 " + actions + " 次");
        update(status, plan.getString("status", "尚未启动计划"));
        String history = plan.getString("log", "");
        update(log, history.isEmpty() ? "识别结果和操作记录将显示在这里，最新记录在前。" : history);
    }

    private static void update(TextView view, String value) {
        if (!TextUtils.equals(view.getText(), value)) view.setText(value);
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private LinearLayout.LayoutParams full(int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(margin);
        return params;
    }

    private LinearLayout.LayoutParams weighted(int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        params.setMarginStart(dp(margin));
        return params;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(dp(radius));
        drawable.setColor(color);
        return drawable;
    }

    private LinearLayout card(LinearLayout parent, int background) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(shape(background, 20));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        parent.addView(box, full(14));
        return box;
    }

    private LinearLayout row(LinearLayout parent, int margin) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(line, full(margin));
        return line;
    }

    private TextView section(LinearLayout parent, String title) {
        LinearLayout line = row(parent, 0);
        TextView heading = text(title, 18, INK, true);
        heading.setAccessibilityHeading(true);
        line.addView(heading, weighted(0));
        TextView detail = text("", 13, MUTED, false);
        line.addView(detail);
        return detail;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setLineSpacing(dp(2), 1f);
        return text;
    }

    private TextView label(LinearLayout parent, String value, int size, int color, boolean bold, int margin) {
        TextView label = text(value, size, color, bold);
        parent.addView(label, full(margin));
        return label;
    }

    private Button button(String title, int color, int fill, View.OnClickListener click) {
        Button button = new Button(this);
        button.setStateListAnimator(null);
        button.setText(title);
        button.setTextSize(15);
        button.setTextColor(color);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24000000), shape(fill, 13), null));
        button.setMinHeight(dp(48));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        button.setOnClickListener(click);
        return button;
    }
}
