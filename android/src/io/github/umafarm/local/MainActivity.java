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
import android.graphics.Rect;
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
import android.widget.CheckBox;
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
    static final int INK = 0xff15352f, MUTED = 0xff516761, GREEN = 0xff00765e;
    static final int WHITE = 0xffffffff, MINT = 0xffa6f2d3, PALE = 0xffe4f2eb;

    private static final String[] TABS = {"日常", "培育", "种马", "工具"};
    private static final int[] ICONS = {R.drawable.ic_daily, R.drawable.ic_train,
            R.drawable.ic_breed, R.drawable.ic_tools};
    private final ScrollView[] pages = new ScrollView[TABS.length];
    private final Button[] tabs = new Button[TABS.length];
    private int currentPage;
    private LinearLayout root, runningActions, readyActions, parameters, moreActions, logBody;
    private SharedPreferences plan;
    RunnerPicker runners;
    HallBook hall=new HallBook();
    private String hallWarning="";

    private void readHall() {
        java.io.File dir=getExternalFilesDir(null);
        java.io.File file=dir==null ? null : new java.io.File(dir,"hall.tsv");
        hall=new HallBook();
        hallWarning="";
        if (file==null || !file.isFile()) return;
        try (java.io.Reader r=new java.io.InputStreamReader(new java.io.FileInputStream(file),"UTF-8")) {
            if (file.length()>2500000) throw new java.io.IOException();
            hall=HallBook.read(r);
        } catch (java.io.IOException | IllegalArgumentException e) {
            hallWarning="殿堂快照未通过核对，仅显示手动记录";
        }
    }
    private ImageView planPortrait;
    private TextView planStars,uraLast,uraScope;
    private Button uraGo,uraHistory;
    private String shownRunner;
    private TextView title, subtitle, state, hint, log, planSummary, eventTarget;
    private Button settings, calibration, ordinaryButton, pause, resumeGame, planToggle, moreToggle, logToggle;
    private Button chooseScenario, nativeButton, clockButton;
    private ClockPolicy nextClock;
    private TextView scenarioState, scenarioTitle, scenarioDetail;
    private Button[] probes;
    private RadioGroup focus;
    private CheckBox daily;
    DailyDialog jobsEditor;
    private Button tpBudget;
    private Button launch, singleFocus;
    private boolean applyingPlan;
    private SeekBar limit, stamina, risk;

    @SuppressWarnings("deprecation")
    @Override protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        plan = getSharedPreferences("plan", MODE_PRIVATE);
        nextClock = ClockPolicy.restore(plan.getString("clockRules",""));
        runners = new RunnerPicker(this);
        if (Build.VERSION.SDK_INT < 35) getWindow().setDecorFitsSystemWindows(false);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        buildHeader();
        jobsEditor = new DailyDialog(this);
        jobsEditor.build(page(0));
        buildControls(page(1));
        buildBreeding(page(2));
        LinearLayout tools = page(3);
        buildRecognition(tools);
        buildLog(tools);
        buildNavigation();
        if (bundle != null) {
            expand(planToggle, parameters, bundle.getBoolean("parameters"));
            expand(moreToggle, moreActions, bundle.getBoolean("more"));
            expand(logToggle, logBody, bundle.getBoolean("logs"));
        }
        selectPage(bundle == null ? 0 : bundle.getInt("page"));
        setContentView(root);
    }

    private void buildHeader() {
        LinearLayout header = row(root, 0);
        header.setPadding(dp(18), dp(12), dp(16), dp(2));
        ImageView mark = new ImageView(this);
        mark.setImageResource(getApplicationInfo().icon);
        header.addView(mark, dp(42), dp(42));
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setPadding(dp(10), 0, dp(6), 0);
        header.addView(brand, weighted(0));
        title = label(brand, "", 21, INK, true, 0);
        title.setAccessibilityHeading(true);
        subtitle = label(brand, "", 12, MUTED, false, 0);
        settings = button("", GREEN, PALE, v -> openSettings());
        settings.setTextSize(14);
        settings.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_next, 0);
        settings.setPadding(dp(12), 0, dp(4), 0);
        header.addView(settings, WRAP_CONTENT, WRAP_CONTENT);
    }

    private LinearLayout page(int index) {
        ScrollView scroll = pages[index] = new ScrollView(this);
        scroll.setVisibility(View.GONE);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int width = getResources().getConfiguration().screenWidthDp;
        int gutter = dp(Math.max(16, (width - 600) / 2));
        page.setPadding(gutter, 0, gutter, dp(18));
        scroll.addView(page, MATCH_PARENT, WRAP_CONTENT);
        return page;
    }

    private void buildNavigation() {
        // The stop control must remain reachable even with a scrolled page or a long log.
        runningActions = row(root, 0);
        runningActions.setBackgroundColor(WHITE);
        runningActions.setPadding(dp(12), dp(8), dp(12), 0);
        resumeGame = button("返回游戏", GREEN, PALE, v -> openGame(null));
        runningActions.addView(resumeGame, weighted(0));
        pause = button("暂停核对", GREEN, PALE, v -> {
            FarmService.pauseReview();
            render();
        });
        runningActions.addView(pause, weighted(8));
        runningActions.addView(button("停止计划", WHITE, 0xffb52e32, v -> {
            FarmService.stopPlan();
            render();
        }), weighted(8));

        LinearLayout nav = row(root, 0);
        nav.setPadding(dp(10), dp(6), dp(10), dp(6));
        nav.setElevation(dp(5));
        nav.setBackgroundColor(WHITE);
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            Button tab = tabs[i] = button(TABS[i], MUTED, WHITE, v -> selectPage(index));
            tab.setCompoundDrawablesRelativeWithIntrinsicBounds(0, ICONS[i], 0, 0);
            tab.setCompoundDrawablePadding(dp(2));
            tab.setPadding(0, dp(5), 0, dp(5));
            tab.setTextSize(13);
            nav.addView(tab, weighted(i == 0 ? 0 : 4));
        }
    }

    void selectPage(int index) {
        currentPage = index;
        update(title, new String[]{"日常任务", "培育计划", "种马筛选", "本地工具"}[index]);
        update(subtitle, new String[]{"繁中服 · 0.6 开发版", "选择角色、剧本与目标",
                "成品马库与本局因子", "只读识别与离线资料"}[index]);
        for (int i = 0; i < tabs.length; i++) {
            boolean selected = index == i;
            pages[i].setVisibility(selected ? View.VISIBLE : View.GONE);
            Button tab = tabs[i];
            int color = selected ? GREEN : MUTED;
            tab.setSelected(selected);
            tab.setTextColor(color);
            tab.setCompoundDrawableTintList(ColorStateList.valueOf(color));
            tab.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1800765e),
                    shape(selected ? PALE : WHITE, 15), null));
        }
        if (Build.VERSION.SDK_INT >= 33) updateBackHandler();
    }

    @android.annotation.TargetApi(33)
    private static class BackHandler implements android.window.OnBackInvokedCallback {
        private final MainActivity host;
        BackHandler(MainActivity host) { this.host = host; }
        @Override public void onBackInvoked() { host.goBack(); }
    }

    private BackHandler backHandler;

    @android.annotation.TargetApi(33)
    private void updateBackHandler() {
        boolean needed = currentPage != 0;
        if (needed == (backHandler != null)) return;
        if (needed) {
            backHandler = new BackHandler(this);
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, backHandler);
        } else {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backHandler);
            backHandler = null;
        }
    }

    private boolean goBack() {
        if (currentPage == 3 && logBody.getVisibility() == View.VISIBLE) expand(logToggle, logBody, false);
        else if (currentPage == 1 && parameters.getVisibility() == View.VISIBLE) expand(planToggle, parameters, false);
        else if (currentPage == 1 && moreActions.getVisibility() == View.VISIBLE) expand(moreToggle, moreActions, false);
        else if (currentPage != 0) selectPage(0);
        else return false;
        render();
        return true;
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (!goBack()) super.onBackPressed();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("page", currentPage);
        out.putBoolean("parameters", parameters.getVisibility() == View.VISIBLE);
        out.putBoolean("more", moreActions.getVisibility() == View.VISIBLE);
        out.putBoolean("logs", logBody.getVisibility() == View.VISIBLE);
    }

    private Button disclosure(LinearLayout parent, LinearLayout body, String name) {
        Button toggle = button(name, INK, WHITE,
                v -> {
                    boolean opening = body.getVisibility() != View.VISIBLE;
                    expand((Button)v, body, opening);
                    render();
                    if (opening) {
                        ScrollView scroll = pages[currentPage];
                        body.post(() -> {
                            if (!body.isShown()) return;
                            Rect bounds = new Rect();
                            v.getDrawingRect(bounds);
                            scroll.offsetDescendantRectToMyCoords(v, bounds);
                            scroll.smoothScrollTo(0, Math.max(0, bounds.top - dp(12)));
                        });
                    }
                });
        toggle.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        toggle.setPadding(0, 0, 0, 0);
        toggle.setTextSize(16);
        parent.addView(toggle, full(0));
        body.setOrientation(LinearLayout.VERTICAL);
        parent.addView(body, full(0));
        expand(toggle, body, false);
        return toggle;
    }

    private void expand(Button toggle, LinearLayout body, boolean open) {
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        toggle.setStateDescription(open ? "已展开" : "已收起");
        toggle.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0,
                open ? R.drawable.ic_down : R.drawable.ic_next, 0);
        if (Build.VERSION.SDK_INT >= 33 && tabs[0] != null) updateBackHandler();
        if (!open && (body == parameters || body == moreActions) && parameters != null &&
                parameters.getVisibility() == View.GONE && moreActions.getVisibility() == View.GONE) {
            pages[1].scrollTo(0, 0);
        }
        if (!open && body == logBody) pages[3].scrollTo(0, 0);
    }

    LinearLayout featureCard(LinearLayout page) {
        LinearLayout box = card(page, 0xff123f39);
        GradientDrawable surface = (GradientDrawable) box.getBackground();
        surface.setColors(new int[]{0xff123d35, 0xff116751});
        surface.setOrientation(GradientDrawable.Orientation.TL_BR);
        return box;
    }

    LinearLayout featureHeading(LinearLayout box, String caption, int drawable) {
        LinearLayout top = row(box, 0);
        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        top.addView(copy, weighted(0));
        label(copy, caption, 12, MINT, true, 0);
        ImageView art = new ImageView(this);
        art.setImageResource(drawable);
        top.addView(art, dp(59), dp(56));
        return copy;
    }

    private void openUraHistory() {
        android.content.SharedPreferences history=getSharedPreferences(UraSession.HISTORY,0);
        java.util.List<String> labels=new java.util.ArrayList<>(),traces=new java.util.ArrayList<>();
        String active=history.getString("trace","");
        if (!active.isEmpty() && history.getBoolean("started",false)) {
            labels.add("本局 · 尚未结算");traces.add(active);
        }
        int count=history.getInt("finished",0);
        for(int i=count-1;i>=Math.max(0,count-5);i--) {
            String item=UraReview.forDisplay(history.getString("round"+(i%5),""));
            if(item.isEmpty()) continue;
            labels.add(item.split("\\n",2)[0]);traces.add(item);
        }
        if(labels.isEmpty()) {message("较早版本仅保存结算摘要");return;}
        new android.app.AlertDialog.Builder(this).setTitle("小栗帽 · 最近五局")
                .setItems(labels.toArray(new String[0]),(dialog,id)->{
                    TextView detail=text("五维依次为速、耐、力、毅、智。训练分数后的百分比为失败率，括号内依次为五维与技能点增量。补看只记录，未参与本次选择。长按可复制。\n\n"+traces.get(id),14,INK,false);
                    detail.setPadding(dp(16),dp(12),dp(16),dp(12));
                    detail.setTextIsSelectable(true);
                    android.widget.ScrollView scroll=new android.widget.ScrollView(this);
                    scroll.addView(detail);
                    new android.app.AlertDialog.Builder(this).setTitle("训练与赛程记录")
                            .setView(scroll).setPositiveButton("关闭",null).show();
                }).setPositiveButton("关闭",null).show();
    }

    private void buildControls(LinearLayout page) {
        LinearLayout guide = featureCard(page);
        LinearLayout top = row(guide, 0);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        top.addView(info, weighted(0));
        scenarioState = label(info, "", 13, MINT, true, 0);
        scenarioTitle = label(info, "", 24, WHITE, true, 5);
        scenarioDetail = label(info, "", 15, 0xffe3f7ef, false, 3);
        LinearLayout portrait = new LinearLayout(this);
        portrait.setOrientation(LinearLayout.VERTICAL);
        portrait.setGravity(Gravity.CENTER);
        planPortrait = new ImageView(this);
        portrait.addView(planPortrait, MATCH_PARENT, dp(68));
        planStars = label(portrait, "", 13, 0xffffda7d, true, 0);
        planStars.setGravity(Gravity.CENTER);
        top.addView(portrait, dp(getResources().getConfiguration().screenWidthDp < 380 ? 72 : 92), WRAP_CONTENT);
        LinearLayout actions = row(guide, 16);
        chooseScenario = button("", INK, MINT, v -> {
            if (canEditScenario()) ScenarioDialog.show(this, plan);
        });
        actions.addView(chooseScenario, weighted(0));
        clockButton = button("", WHITE, 0x26ffffff, v -> {
            Ordinary run = FarmService.current();
            ClockPolicy clocks = run == null ? nextClock : run.clocks;
            if (clockEditable(run,clocks)) new ClockDialog(this,run,clocks).open();
        });
        actions.addView(clockButton, weighted(8));
        tpBudget = button("结算后 · TP 重抽建议",WHITE,0x22ffffff,v -> BreedingDialog.reroll(this));
        guide.addView(tpBudget,full(8));

        eventTarget=label(page,"",15,GREEN,true,10);
        eventTarget.setBackground(shape(PALE,14));
        eventTarget.setPadding(dp(15),dp(12),dp(15),dp(12));
        eventTarget.setOnClickListener(v->jobsEditor.configure(DailyChecklist.EVENT));
        LinearLayout operations = card(page, WHITE);
        operations.setPadding(dp(18), dp(14), dp(18), dp(6));
        state = label(operations, "", 18, INK, true, 0);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        hint = label(operations, "", 14, MUTED, false, 5);
        daily = new CheckBox(this);
        daily.setText("先做已勾选的日常");
        daily.setTextColor(INK);
        daily.setTextSize(16);
        daily.setMinHeight(dp(44));
        daily.setChecked(plan.getBoolean("dailyBeforeTrain",false));
        operations.addView(daily, full(0));
        daily.setOnCheckedChangeListener((button,checked) -> {
            plan.edit().putBoolean("dailyBeforeTrain",checked).remove("dailyStartBeforeTrain").apply();
            render();
        });
        launch = button("",WHITE,GREEN,v -> launchSelected());
        operations.addView(launch, full(8));
        readyActions = row(operations, 6);
        readyActions.setOrientation(LinearLayout.VERTICAL);
        moreActions = new LinearLayout(this);
        moreToggle = disclosure(readyActions, moreActions, "只看建议、比赛快进和游戏自主培育");
        moreActions.addView(button("只看下一步建议",GREEN,PALE,v -> {if (plan.getBoolean("dailyProjection",true)) requestProjection(DailyFrames.ADVICE); else start("observe");}), full(0));
        label(moreActions,"只读当前页面并给出选择建议，不会点按。",13,MUTED,false,5);
        moreActions.addView(button("巅峰杯 · 快进已报名的一场", GREEN, PALE,
                v -> confirmCareerRace()), full(8));
        label(moreActions,"需先在巅峰杯报名。仅尝试本场快进和赛后页面，未实局验收。",13,MUTED,false,6);
        nativeButton = button("", 0xff694004, 0xffffe6b7, v -> confirmNative());
        moreActions.addView(nativeButton, full(8));
        label(moreActions, "仅限 URA，由游戏自己的功能跑一局，沿用游戏内编组。消耗 15 点自然 TP，不用下面的训练参数。", 13, MUTED, false, 8);
        LinearLayout trial=card(page,0xfffff8e9);
        label(trial,"独立试跑 · 普通 URA",17,0xff744301,true,0);
        uraScope=label(trial,"",14,0xff744301,true,6);
        label(trial,"小栗帽［星光躍動］ · 草地一哩前列种马，主耐副智。自动核对双亲和牌组，完成训练、比赛、学技能和因子结算。",14,MUTED,false,6);
        label(trial,"从游戏主页开始，限一局。只用自然 TP，不做日常、不补体、不用闹钟、不重抽。",13,MUTED,false,6);
        uraGo=button("试跑普通 URA · 15 TP",WHITE,0xff885113,v -> {
            if (!canEditScenario()) return;
            android.content.SharedPreferences history=getSharedPreferences(UraSession.HISTORY,0);
            if (!history.getBoolean("started",false)) {requestProjection(DailyFrames.URA);return;}
            new android.app.AlertDialog.Builder(this).setTitle("上次普通 URA 尚未核实结算")
                    .setMessage("在同一局的训练或比赛画面点「继续本局」，不会再次开局。仅在游戏确认没有未完成存档，且准备使用 15 自然 TP 时，才可解除保护并开新局。")
                    .setPositiveButton("继续本局",(d,w)->requestProjection(DailyFrames.URA))
                    .setNegativeButton("取消",null)
                    .setNeutralButton("已核实无存档",(d,w)->{
                        if (canEditScenario() && history.edit().putBoolean("started",false).commit())
                            requestProjection(DailyFrames.URA);
                    }).show();
        });
        trial.addView(uraGo,full(10));
        uraLast=label(trial,"",13,GREEN,false,8);
        uraHistory=button("查看本机复盘",GREEN,PALE,v -> openUraHistory());
        trial.addView(uraHistory,full(8));

        buildPlan(page);
        LinearLayout reference=row(page,8);
        reference.addView(button("技能与事件资料",GREEN,PALE,v->ReferenceDialog.open(this)),weighted(0));
        reference.addView(button("数据库说明",GREEN,PALE,v->DataGuide.open(this)),weighted(8));
        page.addView(button("竞技场选马 · 适合的距离与技能",GREEN,PALE,v->{
            if (canEditScenario()) ArenaTeams.show(this);
        }),full(8));
        label(page, "使用保存的计划时，请先在游戏里按计划编组并开局。遇到未知页面，助手会停下。", 13, MUTED, false, 10);
    }

    private void launchSelected() {
        if (daily.isChecked() && jobsEditor.hasStart() && !dailyStarted()) {
            jobsEditor.startDaily(true);
            return;
        }
        confirmRun();
    }

    private void rememberDailyLaunch() {
        if (plan.getBoolean("running",false) && "daily_flow".equals(plan.getString("mode","")))
            plan.edit().putLong("dailyStartBeforeTrain",jobsEditor.read().day).apply();
    }

    void startDailyCapture(int request) {
        String mode=DailyFrames.action(request);
        if (mode.isEmpty() || !canEditScenario()) return;
        if (plan.getBoolean("dailyProjection",true)) {requestProjection(request);return;}
        start(mode);
        if (request==DailyFrames.BEFORE_TRAIN) rememberDailyLaunch();
    }

    private boolean dailyStarted() {
        return plan.getLong("dailyStartBeforeTrain",-1)==jobsEditor.read().day;
    }

    void shopOptions() { SaleDialog.show(this); }

    private int alternate() {
        return PlanTargets.secondary(selection(),plan.getInt("alternate",-1));
    }

    private String priority() {
        int next = alternate();
        return LABELS[selection()] + "优先" + (next < 0 ? "" : " · 兼练" + LABELS[next]);
    }

    static TrainingProfile profile(SharedPreferences plan) {
        return TrainingProfile.of(plan.getString("scenarioId",""),
                ScenarioGuide.fromStorage(plan.getInt("scenarioGoal",0)),plan.getInt("scenarioFilter",0),
                plan.getBoolean("scenarioSync",false));
    }

    private String rotation() {
        return profile(plan).plan(selection(),alternate());
    }

    void rosterChanged() {
        shownRunner = null;
        render();
    }

    boolean canEditScenario() {
        return FarmService.current() == null && !(FarmService.connected() && plan.getBoolean("running", false));
    }

    void saveClocks(ClockPolicy policy, int inventory, int threshold) {
        plan.edit().putString("clockRules",policy.rules()).putInt("clockStock",inventory)
                .putInt("clockLow",threshold).apply();
        if (nextClock != policy) nextClock=ClockPolicy.restore(policy.rules());
        String warning=ClockPolicy.warning(inventory,threshold);
        if (!warning.isEmpty()) message("闹钟 · "+warning);
        render();
    }

    boolean clockEditable(Ordinary session, ClockPolicy clocks) {
        return session == FarmService.current() && !plan.getBoolean("running",false) &&
                (session == null ? nextClock == clocks : session.clocks == clocks && !session.done());
    }

    private boolean nativeAllowed() {
        String id = plan.getString("scenarioId", "");
        return id.isEmpty() || "ura".equals(id);
    }

    void saveScenario(ScenarioGuide book, int goal, int filter, String runner, boolean syncFocus, int route, PlanTargets targets) {
        if (!canEditScenario()) {
            message("计划已锁定，请先结束当前操作或普通单局。");
            return;
        }
        if (book != null && !runners.selectable(runner)) {
            message("请先核对所选衣装的持有状态。");
            return;
        }
        SharedPreferences.Editor edit = plan.edit();
        if (book == null) {
            edit.remove("raceEdits").remove("climaxRoute").remove("scenarioId").remove("scenarioGoal").remove("scenarioFilter").remove("scenarioRunner");
        } else {
            edit.putString("scenarioId", book.id).putInt("scenarioGoal", ScenarioGuide.toStorage(goal))
                    .putInt("scenarioFilter", filter).putString("scenarioRunner", runner);
            if ("climax".equals(book.id)) edit.putInt("climaxRoute", ClimaxCalendar.route(route))
                    .putStringSet("raceEdits", targets.schedule.changes);
        }
        boolean sync = book != null && syncFocus && PlanTargets.primary(goal,filter) >= 0;
        int next = sync ? targets.alternate(goal,filter) :
                book != null && goal == ScenarioGuide.ALL ? alternate() : -1;
        edit.putString("parentSelection",book==null ? "" : targets.manualPair)
                .putString("planParents",book==null ? "" : targets.parents);
        edit.putInt("alternate",next).putBoolean("scenarioSync",book == null || syncFocus);
        if (book == null) {
            edit.remove("scenarioExtra").remove("scenarioSurface").remove("scenarioStyle").remove("scenarioSkills")
                    .remove("inheritStyle").remove("skillDistances").remove("wantUnique");
        } else {
            edit.putInt("scenarioExtra", goal == ScenarioGuide.BLUE ? targets.extra : -1)
                    .putInt("scenarioSurface",targets.surface).putInt("scenarioStyle",targets.style)
                    .putString("scenarioSkills",targets.skills)
                    .putInt("inheritStyle",goal==ScenarioGuide.BLUE ? targets.inheritanceStyle : -1)
                    .putInt("skillDistances",targets.skillDistances).putString("wantUnique",targets.unique);
        }
        int primary = PlanTargets.primary(goal,filter);
        if (sync) edit.putString("focus", FOCUS[primary]);
        edit.apply();
        if (sync) {
            applyingPlan = true;
            try { focus.check(focus.getChildAt(primary).getId()); }
            finally { applyingPlan = false; }
        }
        render();
    }

    private void renderScenario(boolean idle) {
        int goal = ScenarioGuide.fromStorage(plan.getInt("scenarioGoal", ScenarioGuide.ALL));
        int filter = plan.getInt("scenarioFilter", 0);
        ScenarioGuide book = ScenarioGuide.selected(plan.getString("scenarioId", ""), goal, filter);
        String runner = plan.getString("scenarioRunner", "");
        String identity = book == null ? "none" : "book:" + runner;
        if (!identity.equals(shownRunner)) {
            runners.hero(runner, planPortrait, planStars);
            shownRunner = identity;
            update(scenarioDetail, book == null ? "再按目标挑选剧本" :
                    runner.isEmpty() ? "角色暂不指定" : RunnerCatalog.title(runner));
        }
        String caption = "培育计划";
        if (book != null && goal != ScenarioGuide.ALL) {
            PlanTargets saved = new PlanTargets();
            saved.extra = PlanTargets.secondary(filter,plan.getInt("scenarioExtra",-1));
            saved.surface = plan.getInt("scenarioSurface",0) == 1 ? 1 : 0;
            saved.style = Math.max(0,Math.min(4,plan.getInt("scenarioStyle",4)));
            caption = saved.headline(goal,filter);
        }
        String pair=plan.getString("planParents","");
        update(scenarioState, idle ? caption+(pair.isEmpty() ? "" : "\n双亲"+pair) : "计划已锁定");
        update(scenarioTitle, book == null ? "先选角色和用途" : "climax".equals(book.id) ? "巅峰杯" : book.name);
        update(uraScope, book==null ? "固定角色和剧本，独立运行。" :
                "本次不使用已保存的「"+scenarioTitle.getText()+"」计划。");
        update(chooseScenario, book == null ? "制定培育计划" : "调整培育计划");
        chooseScenario.setEnabled(idle);
        chooseScenario.setAlpha(idle ? 1f : 0.48f);
        boolean ura = nativeAllowed();
        nativeButton.setEnabled(ura);
        nativeButton.setAlpha(ura ? 1f : 0.48f);
        update(nativeButton, ura ? "游戏自主培育 · 单局" : "自主培育仅限 URA");
    }

    private void ordinaryDialog() {
        Ordinary run = FarmService.current();
        if (run == null) {
            new AlertDialog.Builder(this).setTitle("普通培育 · 单局只读")
                    .setMessage("从主页或普通编组页开始。每步双帧核对后暂停，需手动确认并在游戏内操作，再回助手复核。请先设置训练参数。禁止补药、用宝石、转移或删除。服务关闭会中断本局。")
                    .setPositiveButton("开始一局", (d,w) -> {
                        FarmService.newOrdinary(stamina.getProgress(), risk.getProgress(), LABELS[selection()], nextClock);
                        if (FarmService.current() != null) nextClock = ClockPolicy.restore(plan.getString("clockRules",""));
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

    private void buildBreeding(LinearLayout page) {
        LinearLayout stable = featureCard(page);
        LinearLayout heading = featureHeading(stable, "本机马库    /    标记建议", R.drawable.picks);
        label(heading, "先看技能，再比蓝星", 21, WHITE, true, 5).setAccessibilityHeading(true);
        label(stable, "按跑法分别筛选。大赛马单列，未标记也不会被删除。", 14, 0xffe2fff3, false, 6);
        LinearLayout actions = row(stable, 12);
        actions.addView(button("一键筛选", INK, MINT, v -> StableDialog.show(this)), weighted(0));
        actions.addView(button("图标含义", WHITE, 0x26ffffff, v -> BreedingDialog.legend(this)), weighted(8));
        LinearLayout panel = card(page,WHITE);
        LinearLayout summary = row(panel,0);
        summary.setOrientation(LinearLayout.VERTICAL);
        BreedingDialog.summary(this,summary);
        panel.addView(button("手动核对本局因子",GREEN,PALE,
                v -> BreedingDialog.show(this,() -> BreedingDialog.summary(this,summary))),full(12));
        label(panel,"输入结算数据获取建议。游戏内收藏需要自己点。",14,MUTED,false,6);
        LinearLayout review = card(page,WHITE);
        section(review,"训练还差多少").setText("离线试算");
        label(review,"输入当前五维、剩余回合和体力，比较距目标的差距和事件收益。不预测出货率。",14,MUTED,false,7);
        review.addView(button("试算巅峰杯属性差距",GREEN,PALE,v -> CareerReviewDialog.show(this)), full(10));
    }

    private void setActionsEnabled(Button[] actions, boolean enabled) {
        for (Button button : actions) {
            button.setEnabled(enabled);
            button.setAlpha(enabled ? 1f : 0.48f);
        }
    }

    private void buildRecognition(LinearLayout page) {
        LinearLayout test = featureCard(page);
        LinearLayout heading = featureHeading(test, "离线自检    /    不进游戏", R.drawable.recognition);
        label(heading, "本机运行检查", 21, WHITE, true, 5).setAccessibilityHeading(true);
        label(test, "本机核对任务、邮箱、竞赛券和角色碎片。", 14, 0xffe2fff3, false, 6);
        test.addView(button("检查日常识别", INK, MINT, v -> DailyCheck.open(this)), full(12));

        LinearLayout panel = card(page, WHITE);
        section(panel, "识别游戏画面").setText("只读测试");
        label(panel, "切到游戏后读取当前画面。测速只比较取图和识别耗时。", 14, MUTED, false, 6);
        Button check = button("检查当前画面", WHITE, GREEN, v -> start("screen"));
        panel.addView(check, full(12));
        LinearLayout speed = row(panel, 8);
        Button probe = button("无障碍测速", GREEN, PALE, v -> start("probe"));
        Button share = button("共享取图测速", GREEN, PALE, v -> requestProjection());
        speed.addView(probe, weighted(0));
        speed.addView(share, weighted(8));
        probes = new Button[]{check, probe, share};
        ordinaryButton = button("", GREEN, PALE, v -> ordinaryDialog());
        panel.addView(ordinaryButton, full(8));

        LinearLayout library = card(page, WHITE);
        section(library, "事件与资料").setText("仅本机");
        library.addView(button("查攻略资料 · 手动补充",WHITE,GREEN,v -> ReferenceDialog.open(this)),full(9));
        library.addView(button("数据列表与用途",GREEN,PALE,v -> DataGuide.open(this)),full(8));
        label(library, "遇到有两个选项的事件时，用 OCR 读取屏幕文字，并连续看两张图核对。查不到规则的会记到本机，方便你补充。", 14, MUTED, false, 7);
        calibration = button("", GREEN, PALE, v -> editEvent());
        library.addView(calibration, full(12));
        LinearLayout resources = row(library, 8);
        resources.addView(button("未匹配事件", GREEN, PALE,
                v -> EventNotebookDialog.show(this)), weighted(0));
        resources.addView(button("规则库与导入", GREEN, PALE,
                v -> openLibrary(null)), weighted(8));
    }

    private static final int PICK_LIBRARY = 303;
    private static final int PROBE_DISPLAY = 604;

    static final int CLUB_DISPLAY=606, SHOP_DISPLAY=607, ROSTER_DISPLAY=608;
    private void requestProjection() {requestProjection(PROBE_DISPLAY);}
    void requestProjection(int code) {
        if (!canEditScenario() || !FarmService.connected()) {message("请先开启服务并结束运行中的任务");return;}
        try {
            android.media.projection.MediaProjectionManager manager =
                    getSystemService(android.media.projection.MediaProjectionManager.class);
            startActivityForResult(manager.createScreenCaptureIntent(),code);
        } catch (RuntimeException e) { message("系统共享不可用，请改用普通截图"); }
    }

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
        if (request == RosterImport.REQUEST) {
            runners.received(result == RESULT_OK ? intent : null);
            return;
        }
        String action=DailyFrames.action(request);
        if (request==DailyFrames.ADVICE || request==DailyFrames.OBSERVE || !action.isEmpty() || !DailyScanDialog.mode(request).isEmpty() || request==PROBE_DISPLAY || request==CLUB_DISPLAY || request==SHOP_DISPLAY || request==ROSTER_DISPLAY) {
            if (result != RESULT_OK || intent == null) { message("已取消共享，未读屏"); return; }
            if (!canEditScenario() || !FarmService.connected()) { message("请核对服务状态"); return; }
            try {
                String mode=request==DailyFrames.ADVICE ? "observe" : request==DailyFrames.OBSERVE ? "daily_probe_stream" : !action.isEmpty() ? action : !DailyScanDialog.mode(request).isEmpty() ? DailyScanDialog.mode(request) :
                        request==CLUB_DISPLAY ? "club_stream" : request==SHOP_DISPLAY ? "shop_stream" :
                        request==ROSTER_DISPLAY ? "roster_stream" : "stream";
                if (request!=DailyFrames.URA && !action.isEmpty() && !plan.getBoolean("dailyProjection",true)) {
                    message("取图方式已变，请重新启动");return;
                }
                startForegroundService(new Intent(this,ProjectionProbe.class).putExtra("grant",intent)
                        .putExtra("mode",mode).putExtra("dailyRun",!action.isEmpty()));
                start(mode,!action.isEmpty() || request==DailyFrames.ADVICE);
                if (request==DailyFrames.BEFORE_TRAIN) rememberDailyLaunch();
            } catch (RuntimeException e) {
                stopService(new Intent(this,ProjectionProbe.class));
                message("系统共享启动失败，请改用普通截图");
            }
            return;
        }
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
        label(form, "留空自动核对繁中双选画面。手动框选浅底事件时，按 720 × 1280 填两行。先标题，后全部选项，每行填左、上、右、下。",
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
            if (!regions.isEmpty() && !EventReader.valid(regions)) {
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
        LinearLayout box = card(page, WHITE);
        box.setPadding(dp(18), dp(4), dp(18), dp(14));
        parameters = new LinearLayout(this);
        planToggle = disclosure(box, parameters, "训练参数");
        planSummary = label(box, "", 14, MUTED, false, 0);
        planSummary.setOnClickListener(v -> planToggle.performClick());
        LinearLayout panel = parameters;
        label(panel,"保存双属性计划后按剧本分配训练回合。这里设置单次动作数、休息和失败率上限。不会根据历局自动改动。",14,MUTED,false,6);
        LinearLayout presets=row(panel,8);
        presets.addView(button("稳妥试跑",WHITE,GREEN,v->preset(1,50,0)),weighted(0));
        presets.addView(button("恢复默认",GREEN,PALE,v->preset(10,40,5)),weighted(8));
        label(panel,"自定义 · 手动换属性会切回单项",14,INK,true,9);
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
        singleFocus = button("",GREEN,PALE,v -> {
            plan.edit().remove("alternate").putBoolean("scenarioSync",false).apply();
            render();
        });
        panel.addView(singleFocus,full(4));
        limit = slider(panel, "自动动作上限", "limit", 1, 200, 10, " 次");
        stamina = slider(panel, "休息体力线", "stamina", 10, 80, 40, "%");
        risk = slider(panel, "最高失败率", "risk", 0, 30, 5, "%");
        label(panel,"初试可用 10 次、40%、5%。想先观察就把动作上限降到 1。体力低时想早点休息就调高休息线。失败率超过上限会停，求稳可降到 0%。每次只改一项再观察。",14,MUTED,false,8);
        focus.setOnCheckedChangeListener((group, id) -> {
            if (applyingPlan) return;
            plan.edit().remove("alternate").putBoolean("scenarioSync",false).apply();
            savePlan();
            render();
        });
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
                if (user && !view.isPressed()) savePlan();
            }
            @Override public void onStartTrackingTouch(SeekBar view) {}
            @Override public void onStopTrackingTouch(SeekBar view) { savePlan(); }
        });
        parent.addView(bar, MATCH_PARENT, dp(48));
        return bar;
    }

    private void buildLog(LinearLayout page) {
        LinearLayout panel = card(page, WHITE);
        panel.setPadding(dp(18), dp(6), dp(18), dp(6));
        logBody = new LinearLayout(this);
        logBody.setPadding(0, 0, 0, dp(10));
        logToggle = disclosure(panel, logBody, "本地日志");
        log = label(logBody, "", 13, MUTED, false, 0);
        log.setTextIsSelectable(true);
        log.setLineSpacing(dp(4), 1f);
        label(page, "助手无需联网或 Root。可在系统设置中关闭无障碍服务。", 12, MUTED, false, 12);
    }

    private int selection() {
        return focus.indexOfChild(focus.findViewById(focus.getCheckedRadioButtonId()));
    }

    private void preset(int actions,int rest,int failure) {
        if (!canEditScenario()) return;
        limit.setProgress(actions);
        stamina.setProgress(rest);
        risk.setProgress(failure);
        savePlan();
        render();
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

    private void confirmCareerRace() {
        new AlertDialog.Builder(this).setTitle("巅峰杯 · 赛后快进")
                .setMessage("仅限 720 × 1280。先在游戏中手动报名，停在有「觀看結果」的出赛准备页。\n\n"
                        + "每步核对两帧。点击观看结果后，仅在确认第一名时继续点过对手、积分、名次和奖励，跳过演唱会。最多 6 次。\n\n"
                        + "不会报名、重赛或选事件。遇到未识别画面会等待或暂停。运行时请勿操作游戏，可点悬浮条停止。")
                .setNegativeButton("取消", null)
                .setPositiveButton("已报名，快进一场", (dialog, which) -> start("career_race"))
                .show();
    }

    private void confirmStadium() {
        new AlertDialog.Builder(this).setTitle("日常 · 竞技场快进")
                .setMessage("请先手动选择对手并完成报名。仅支持 720 × 1280 队伍竞技场，第 4 场已结束、第 5 场参赛前的准备页。双帧核对后仅点一次免费「觀看結果」。\n\n"
                        + "不报名、不补充资源、不领奖。其他场次请手动操作。自动点按有账号风险，可随时点悬浮条停止。")
                .setNegativeButton("取消", null)
                .setPositiveButton("已报名，快进一次", (dialog, which) -> start("stadium"))
                .show();
    }

    void confirmRun() {
        String runner = plan.getString("scenarioRunner","");
        if (!runners.selectable(runner)) { message("没有确认持有这个版本，请先更新选马。"); return; }
        new AlertDialog.Builder(this)
                .setTitle("接手当前培育？")
                .setMessage((runner.isEmpty() ? "" : "请确认游戏里已选 " + RunnerCatalog.title(runner) + "。\n") +
                        "只接手已经开始的培育，不做日常。\n" + priority() + "。" + rotation()
                        + "\n最多执行 " + limit.getProgress()
                        + " 次动作。\n休息体力线 " + stamina.getProgress() + "%，最高失败率 "
                        + risk.getProgress() + "%。\n\n识别可能出错，自动点按可能影响进度并带来账号风险。"
                        + "请留意游戏画面，随时可点悬浮条停止。")
                .setNegativeButton("取消", null)
                .setPositiveButton("开始执行", (dialog, which) -> {
                    if (plan.getBoolean("dailyProjection",true)) requestProjection(DailyFrames.TRAIN);
                    else start("run");
                })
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

    void start(String mode) {start(mode,false);}

    private void start(String mode,boolean sharedRun) {
        if (!jobsEditor.read().permits(mode)) { message("此项未开启或今天已暂停，请到日常页查看设置");return; }
        if (!FarmService.connected()) {message("请先在右上角开启服务");return;}
        if ("legend".equals(mode) && !LegendTargetDialog.ready(this)) { message("请先核对目标样本"); return; }
        if (("run".equals(mode) || "native".equals(mode)) && !runners.selectable(plan.getString("scenarioRunner",""))) {
            message("所选版本未确认持有，已停止。");
            return;
        }
        if ("native".equals(mode) && !nativeAllowed()) {
            message("当前计划不是 URA，无法启动自主培育。");
            return;
        }
        savePlan();
        if (!plan.getBoolean("running", false)) openGame(mode,sharedRun);
    }

    // A null mode only returns to an existing plan and must preserve its action count.
    private void openGame(String mode) {openGame(mode,false);}

    static Intent gameEntry(PackageManager pm) {
        Intent intent = pm.getLaunchIntentForPackage(GAME);
        if (intent == null) {
            intent = new Intent(Intent.ACTION_MAIN).setPackage(GAME);
            ResolveInfo entry = pm.resolveActivity(intent, 0);
            if (entry != null && entry.activityInfo != null && entry.activityInfo.exported
                    && GAME.equals(entry.activityInfo.packageName)) {
                intent.setComponent(new ComponentName(GAME, entry.activityInfo.name));
            }
        }
        if (intent.getComponent()==null || !GAME.equals(intent.getComponent().getPackageName())) return null;
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    private void openGame(String mode,boolean sharedRun) {
        try {
            Intent intent=gameEntry(getPackageManager());
            if (intent==null) {
                if (mode == null) FarmService.stopPlan();
                message("找不到繁中服官网版入口，请确认游戏已安装。");
                return;
            }
            if (mode != null && !FarmService.startPlan(mode,sharedRun)) {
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

    void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    // A settings change and an actual service connection can arrive at different times.
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            root.postDelayed(this, 750);
        }
    };

    private static MainActivity resumed;
    static boolean inFront() {
        return resumed!=null && !resumed.isFinishing() && !resumed.isDestroyed() && resumed.hasWindowFocus();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed=this;
        // The first refresh after returning from the game must have a live settings handle.
        if (plan==null) plan=getSharedPreferences("plan",MODE_PRIVATE);
        readHall();
        if (!hallWarning.isEmpty()) message(hallWarning);
        refresh.run();
    }

    @Override protected void onPause() {
        if (resumed==this) resumed=null;
        root.removeCallbacks(refresh);
        super.onPause();
    }

    void render() {
        boolean connected = FarmService.connected();
        boolean active = connected && plan.getBoolean("running", false);
        String mode = plan.getString("mode", "observe");
        int actions = plan.getInt("count", 0);
        Ordinary session = FarmService.current();
        update(settings, !connected ? "开启服务" : active ? "运行中" : session != null ? "核对暂停" : "服务已连接");
        String serviceDescription = settings.getText() + "，打开无障碍设置";
        if (!TextUtils.equals(settings.getContentDescription(), serviceDescription))
            settings.setContentDescription(serviceDescription);
        ordinaryButton.setVisibility(connected && !active ? View.VISIBLE : View.GONE);
        update(ordinaryButton, session == null ? "逐步核对一局 · 测试用" : "继续核对 / 报告失败 / 取消本局");
        pause.setVisibility(active && session != null ? View.VISIBLE : View.GONE);
        boolean choosing = !active && session == null;
        android.content.SharedPreferences historyUra=getSharedPreferences(UraSession.HISTORY,0);
        boolean runningUra=active && UraSession.MODE.equals(mode);
        boolean startedUra=historyUra.getBoolean("started",false);
        uraGo.setEnabled(choosing && connected);
        update(uraGo,runningUra ? "普通 URA · "+actions+" 次操作" :
                startedUra ? "接续普通 URA · 不另开局" : "试跑普通 URA · 15 TP");
        String lastUra=runningUra ? plan.getString("status","") : UraReview.forDisplay(historyUra.getString("result",""));
        uraLast.setVisibility(lastUra.isEmpty() ? View.GONE : View.VISIBLE);
        uraHistory.setVisibility(historyUra.contains("trace") || historyUra.contains("round0") ? View.VISIBLE : View.GONE);
        update(uraLast,runningUra || lastUra.isEmpty() ? lastUra : "上次 URA　"+lastUra);
        boolean jobs = daily.isChecked() && !dailyStarted() && jobsEditor.hasStart();
        daily.setVisibility(choosing ? View.VISIBLE : View.GONE);
        DailyChecklist tasks = jobsEditor.read();
        jobsEditor.render(tasks,choosing);
        eventTarget.setVisibility(tasks.pending(DailyChecklist.EVENT) ? View.VISIBLE : View.GONE);
        if (tasks.pending(DailyChecklist.EVENT)) update(eventTarget,"今日活动 · "+jobsEditor.description(DailyChecklist.EVENT,tasks)+
                (jobs ? "\n已选择先做日常。" : ""));
        tpBudget.setEnabled(choosing);
        tpBudget.setAlpha(choosing ? 1f : .5f);
        launch.setVisibility(choosing ? View.VISIBLE : View.GONE);
        update(launch, jobs ? "先启动日常" : "接手已开局的培育");
        launch.setEnabled((connected || jobs) && choosing);
        launch.setAlpha(launch.isEnabled() ? 1f : 0.5f);
        readyActions.setVisibility(connected && choosing && !jobs ? View.VISIBLE : View.GONE);
        runningActions.setVisibility(active || session != null ? View.VISIBLE : View.GONE);
        resumeGame.setVisibility(active ? View.VISIBLE : View.GONE);
        boolean idle = !active && session == null;
        renderScenario(idle);
        ClockPolicy clocks = session == null ? nextClock : session.clocks;
        clockButton.setEnabled(!active);
        clockButton.setAlpha(active ? 0.48f : 1f);
        String alert = ClockPolicy.warning(plan.getInt("clockStock",-1),plan.getInt("clockLow",10));
        update(clockButton, "闹钟 · " + (!clocks.enabled() ? "关闭" : session == null ?
                "每局 " + clocks.limit() + " 个" : "已用 " + clocks.used() + "/" + clocks.limit()) +
                (alert.isEmpty() ? "" : "\n" + alert));
        clockButton.setTextColor(alert.isEmpty() ? WHITE : 0xffffd598);
        setActionsEnabled(probes, idle && connected);
        if (!connected) {
            update(state, "无障碍服务未连接");
            update(hint, "点右上角「开启服务」，在系统设置中开启「育成助手」。也可继续离线规划。");
        } else if (session != null) {
            update(state, active ? "普通单局 · 只读核对中" : "普通单局暂停 · 去工具页继续");
            update(hint, plan.getString("status", "") + (active ? "" : "\n上次记录（换页后请重新核对） · " + session.status()));
        } else if (!active) {
            update(state, jobs ? "日常完成后再培育" : "接手当前培育");
            update(hint, jobs ? "日常结束后回到助手，点「接手已开局的培育」。" :
                    "从已开局的训练页继续。请在游戏中自行处理比赛和技能。");
        } else if (UraSession.MODE.equals(mode)) {
            update(state,"独立试跑 · 普通 URA");
            update(hint,"本局使用小栗帽固定方案。点悬浮窗暂停。");
        } else if (DailyFrames.observe(mode)) {
            update(state,"日常 · 只识别");
            update(hint,"只看页面与可用按钮，不点击、不滑动。");
        } else if ("mission_pages".equals(mode)) {
            update(state,"识别活动任务");
            update(hint,"只在任务页滑动，最多 4 次。回到活动页核对后选择要保存的任务。");
        } else if (DailyFrames.batch(mode)) {
            int only=DailyFrames.only(mode);
            update(state,only<0 ? "日常执行中" : "仅执行"+DailyChecklist.NAMES[only]);
            update(hint,plan.getString("status","")+"。点悬浮条停止。");
        } else if ("shop".equals(mode)) {
            update(state, "限时特卖 · 金币兑换");
            update(hint, plan.getString("status", "") + "。点悬浮条可停止，已提交的兑换无法撤销。");
        } else if (RewardPolicy.index(mode)>=0) {
            update(state,"核对领取按钮");
            update(hint,"只尝试点击一次当前页面的全部领取按钮。");
        } else if (DailyScanDialog.type(mode)>=0 || "roster_stream".equals(mode) || "club_stream".equals(mode) || mode.startsWith("shop_")) {
            update(state,"只读检查 · 不点按");
            update(hint,plan.getString("status",""));
        } else if ("club".equals(mode) || "legend".equals(mode) || "legend_bind".equals(mode)) {
            update(state, "club".equals(mode) ? "社团 · 读取库存" :
                    "legend_bind".equals(mode) ? "每日传奇 · 读取样本" : "每日传奇 · 核对衣装");
            update(hint, "正在核对两帧。只读，不会发送请求、参赛或消耗资源。");
        } else if ("probe".equals(mode) || "stream".equals(mode)) {
            update(state, "本机连续识别测速");
            update(hint, "采集 8 帧并在本机识别，不保存画面，不点按。可点悬浮条停止。");
        } else if ("career_race".equals(mode)) {
            update(state, "巅峰杯 · 赛后快进");
            update(hint, "已点 " + actions + " 次，最多 6 次。点悬浮条可停止。");
        } else if ("stadium".equals(mode)) {
            update(state, "日常 · 竞技场快进");
            update(hint, "只核对已报名的第 5 场，最多点一次免费观看结果。点悬浮条可停止。");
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
        update(calibration, plan.getString("eventAreas","").isEmpty() ? "事件识别不准？调整文字区域" :
                plan.getString("eventRule","").isEmpty() ? "已设区域 · 编辑规则" : "已设区域和 1 条规则 · 编辑");
        boolean editing = parameters.getVisibility() == View.VISIBLE;
        singleFocus.setVisibility(alternate() >= 0 ? View.VISIBLE : View.GONE);
        singleFocus.setEnabled(idle);
        if (alternate() >= 0) update(singleFocus,rotation() + " 点此改为单项");
        update(planToggle, !idle ? "高级设置 · 已锁定" : editing ? "高级设置 · 自动保存" : "高级设置 · 训练参数");
        update(planSummary, priority() + "  ·  " + limit.getProgress()
                + " 次  ·  体力线 " + stamina.getProgress() + "%  ·  失败率 ≤ " + risk.getProgress() + "%");
        planSummary.setVisibility(editing ? View.GONE : View.VISIBLE);
        update(logToggle, "本地日志  ·  已执行 " + actions + " 次");
        if (logBody.getVisibility() == View.VISIBLE) {
            String history = plan.getString("log", "");
            update(log, history.isEmpty() ? plan.getString("status", "尚未启动计划") : history);
        }
    }

    static void update(TextView view, String value) {
        if (!TextUtils.equals(view.getText(), value)) view.setText(value);
    }

    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    LinearLayout.LayoutParams full(int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(margin);
        return params;
    }

    LinearLayout.LayoutParams weighted(int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        params.setMarginStart(dp(margin));
        return params;
    }

    GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(dp(radius));
        drawable.setColor(color);
        return drawable;
    }

    LinearLayout card(LinearLayout parent, int background) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(shape(background, 20));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        parent.addView(box, full(14));
        return box;
    }

    LinearLayout row(LinearLayout parent, int margin) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(line, full(margin));
        return line;
    }

    TextView section(LinearLayout parent, String title) {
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

    TextView label(LinearLayout parent, String value, int size, int color, boolean bold, int margin) {
        TextView label = text(value, size, color, bold);
        parent.addView(label, full(margin));
        return label;
    }

    Button button(String title, int color, int fill, View.OnClickListener click) {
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
