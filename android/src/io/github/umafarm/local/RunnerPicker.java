package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.CheckBox;
import android.widget.ScrollView;
import android.widget.Toast;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static io.github.umafarm.local.MainActivity.*;
import static io.github.umafarm.local.RunnerCatalog.Entry;

/** Local, manually confirmed ownership per costume. No game access or automatic selection. */
final class RunnerPicker {
    private final MainActivity host;
    private final RunnerCatalog catalog = new RunnerCatalog();
    private final LruCache<String,Bitmap> cache = new LruCache<>(36);

    private final Map<String,String> aptitudes = new HashMap<>();

    RunnerPicker(MainActivity host) {
        this.host = host;
        saved = host.getSharedPreferences("owned_versions",0);
        try (InputStreamReader reader = new InputStreamReader(
                host.getAssets().open("portraits/roster.tsv"), "UTF-8")) {
            catalog.load(reader);
        } catch (IOException ignored) {
            // Without the optional local pack the two built-in presets remain unverified.
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                host.getAssets().open("portraits/aptitudes.tsv"), "US-ASCII"))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.matches("[0-9]{6}\\t[A-GS]{10}")) aptitudes.put(line.substring(0,6), line.substring(7));
            }
        } catch (IOException ignored) {
            aptitudes.clear();
        }
    }

    String counts() {
        int own = 0;
        for (Entry e : catalog.entries) if (RunnerCatalog.owned(stars(e))) own++;
        return own + " 个已确认 · " + catalog.entries.size() + " 个版本";
    }

    String traits(String label) {
        Entry entry = catalog.find(label);
        return entry == null ? null : aptitudes.get(entry.id);
    }

    String suitable(int min, int max, PlanTargets race) {
        List<String> matches = new ArrayList<>();
        for (Entry entry : catalog.entries) {
            String stats = aptitudes.get(entry.id);
            if (RunnerCatalog.owned(stars(entry)) && (race == null ? ScenarioBuilds.fits(stats,min,max) : race.fitsRace(stats,min))) matches.add(entry.fullName);
            if (matches.size() == 3) break;
        }
        return String.join("、",matches);
    }

    private String rating(Entry entry) {
        int value = stars(entry);
        return RunnerCatalog.owned(value) ? "★★★★★".substring(0, value) : value == 0 ? "未拥有" : "未核对";
    }

    private Bitmap portrait(Entry entry) {
        Bitmap hit = cache.get(entry.id);
        if (hit != null) return hit;
        try (InputStream data = host.getAssets().open("portraits/" + entry.id + ".png")) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 2;
            Bitmap image = BitmapFactory.decodeStream(data, null, options);
            if (image != null) cache.put(entry.id, image);
            return image;
        } catch (IOException missing) { return null; }
    }

    boolean selectable(String label) {
        Entry entry = catalog.find(label);
        return entry == null || RunnerCatalog.owned(stars(entry));
    }

    void dailyPortrait(String label, ImageView image) {
        Entry entry=catalog.find(label);
        Bitmap icon=entry==null ? null : portrait(entry);
        if (icon==null) image.setImageResource(R.drawable.track);
        else image.setImageBitmap(icon);
        image.setContentDescription(label.isEmpty() ? "选择传奇角色" : label);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
    }

    void hero(String label, ImageView image, TextView rating) {
        Entry entry = catalog.find(label);
        Bitmap bitmap = entry == null ? null : portrait(entry);
        if (bitmap == null) image.setImageResource(R.drawable.track);
        else image.setImageBitmap(bitmap);
        rating.setVisibility(entry == null ? View.GONE : View.VISIBLE);
        if (entry != null) rating.setText(rating(entry));
    }

    void display(Button button, String label) {
        Entry entry = catalog.find(label);
        Bitmap image = entry == null ? null : portrait(entry);
        BitmapDrawable icon = null;
        if (image != null) {
            icon = new BitmapDrawable(host.getResources(), image);
            icon.setBounds(0, 0, host.dp(50), host.dp(55));
        }
        button.setCompoundDrawablesRelative(icon, null, null, null);
        button.setCompoundDrawablePadding(host.dp(8));
        button.setAllCaps(false);
        button.setText(label.isEmpty() ? "选择培育角色" : RunnerCatalog.title(label) +
                (entry == null ? "" : "\n" + rating(entry)));
    }

    private final SharedPreferences saved;
    private Picker pending;

    int grade(String label) {
        Entry entry=catalog.find(label);
        return entry==null ? -1 : stars(entry);
    }

    java.util.List<Entry> owned() {
        java.util.List<Entry> pool=new java.util.ArrayList<>();
        for (Entry e : catalog.entries) if (RunnerCatalog.owned(stars(e))) pool.add(e);
        return pool;
    }

    private int stars(Entry entry) {
        return saved.getInt(entry.id, entry.stars);
    }

    void received(Intent result) {
        Picker picker = pending;
        pending = null;
        if (result == null || picker == null || !picker.dialog.isShowing()) return;
        new RosterImport(host).read(result,catalog,picker::review);
    }

    private void notice(String message) {
        Toast.makeText(host,message,Toast.LENGTH_LONG).show();
    }

    void open(String current, Consumer<String> choose, Runnable custom, Runnable changed) {
        new Picker(current, choose, custom, changed, false, false).show();
    }

    void openLegend(String current, Consumer<String> choose) {
        new Picker(current, choose, null, null, false, true).show();
    }

    boolean matchesLegend(String label, String name) {
        Entry entry = catalog.find(label);
        return entry != null && LegendCatalog.available(entry.id) && entry.name.equals(name);
    }

    int legendCount() {
        return catalog.browse("", RunnerCatalog.ListMode.LEGEND, this::stars).size();
    }

    private final class Picker extends BaseAdapter {
        final Entry current;
        final Consumer<String> choose;
        final Runnable custom, changed;
        final boolean manage, legend;
        boolean ownedOnly;
        Button filter;
        final List<Entry> visible = new ArrayList<>();
        AlertDialog dialog;
        EditText query;
        TextView empty;
        GridView grid;

        Picker(String label, Consumer<String> choose, Runnable custom, Runnable changed, boolean manage, boolean legend) {
            this.legend = legend;
            this.changed = changed;
            this.manage = manage;
            this.current = catalog.find(label);
            this.choose = choose;
            this.custom = custom;
        }

        void show() {
            LinearLayout box = new LinearLayout(host);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(host.dp(12), host.dp(2), host.dp(12), 0);
            if (legend) host.label(box,"繁中服 · 截至 2026 年 7 月 23 日。按版本记住碎片，已够或满星的排在后面。",14,MUTED,false,4);
            else if (!manage) {
                LinearLayout bar = new LinearLayout(host);
                box.addView(bar,host.full(4));
                filter = host.button("只看已拥有",GREEN,PALE,v -> {
                    ownedOnly = !ownedOnly;
                    filter.setText(ownedOnly ? "显示全部" : "只看已拥有");
                    refresh();
                });
                bar.addView(filter,host.weighted(0));
                bar.addView(host.button("更新已拥有",GREEN,PALE,v -> update()),host.weighted(8));
            }
            else host.label(box,"点头像核对版本和当前星数，保存后返回选马。",14,MUTED,false,4);
            query = new EditText(host);
            query.setHint("搜索角色名或版本名");
            query.setSingleLine(true);
            query.setTextSize(15);
            box.addView(query, host.full(0));
            grid = new GridView(host);
            grid.setNumColumns(GridView.AUTO_FIT);
            grid.setColumnWidth(host.dp(Math.max(148,
                    Math.round(145 * host.getResources().getConfiguration().fontScale))));
            grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            grid.setHorizontalSpacing(host.dp(8));
            grid.setVerticalSpacing(host.dp(8));
            grid.setOnItemClickListener((parent, view, index, id) -> {
                Entry entry = visible.get(index);
                if (manage) { correct(entry); return; }
                if (legend || RunnerCatalog.owned(stars(entry))) {
                    dialog.dismiss();
                    choose.accept(entry.fullName);
                    return;
                }
                boolean missing = stars(entry) == 0;
                new AlertDialog.Builder(host).setTitle(missing ? "未拥有，无法选择" : "持有情况未核对")
                        .setMessage(entry.fullName + (missing ? "\n已标为未拥有。刚抽到可以更新星数。" :
                                "\n本机还没有这个版本的持有记录。已有这张卡可核对星数，其他版本不会代替它。"))
                        .setNegativeButton("返回选马",null)
                        .setPositiveButton("核对持有情况",(d,w) -> correct(entry)).show();
            });
            android.widget.FrameLayout list = new android.widget.FrameLayout(host);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, host.dp(372), 1);
            lp.topMargin = host.dp(8);
            box.addView(list, lp);
            list.addView(grid, MATCH_PARENT, MATCH_PARENT);
            empty = new TextView(host);
            empty.setTextColor(MUTED);
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, MATCH_PARENT, MATCH_PARENT);
            grid.setEmptyView(empty);
            AlertDialog.Builder builder = new AlertDialog.Builder(host).setView(box);
            if (!manage && !legend) builder.setNeutralButton("自定义", (d,w) -> custom.run())
                    .setNegativeButton("暂不指定", (d,w) -> choose.accept(""));
            dialog = builder.setPositiveButton("返回", null).create();
            query.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable text) { refresh(); }
            });
            refresh();
            dialog.show();
        }

        private void update() {
            ScrollView scroll = new ScrollView(host);
            LinearLayout list = new LinearLayout(host);
            list.setPadding(host.dp(18),0,host.dp(18),host.dp(12));
            list.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(list);
            AlertDialog popup = new AlertDialog.Builder(host).setTitle("更新已拥有").setView(scroll)
                    .setNegativeButton("返回", null).create();
            LinearLayout live=ScenarioDialog.tile(host,list,0xffe7f5ee,false);
            host.label(live,"直接读游戏列表",17,GREEN,true,0);
            host.label(live,"先打开「培育賽馬娘一覽」五列头像页。授权系统共享后，每隔约两秒读一页，最多八页。请自己缓慢翻页。回这里核对后才写入。",14,INK,false,5);
            String report=host.getSharedPreferences("plan",0).getString("rosterReport","");
            if (!report.isEmpty()) host.label(live,"上次 · "+report,13,MUTED,false,5);
            RosterScan.Batch result=LiveRoster.result();
            if (result!=null) live.addView(host.button("核对上次结果 · "+result.seen.size()+" 个版本",WHITE,GREEN,v->{
                popup.dismiss();review(result);
            }),host.full(8));
            live.addView(host.button("只读扫描 · 不点游戏",GREEN,WHITE,v->{
                popup.dismiss();host.requestProjection(MainActivity.ROSTER_DISPLAY);
            }),host.full(8));
            LinearLayout scan = ScenarioDialog.tile(host,list,0xfff1f5f3,false);
            host.label(scan,"识别列表截图",17,GREEN,true,0);
            host.label(scan,"在「培育賽馬娘一覽」截下五列头像和星数。可多选完整竖屏原图，翻页时保留一行重叠。",14,INK,false,6);
            scan.addView(host.button("选择本机截图 · 可多选",WHITE,GREEN,v -> {
                popup.dismiss();
                pending = this;
                try { new RosterImport(host).pick(); }
                catch (RuntimeException e) {
                    pending = null;
                    notice("无法打开本机图片，请从图鉴补录。");
                }
            }),host.full(10));
            LinearLayout manual = ScenarioDialog.tile(host,list,0xfff1f5f3,false);
            host.label(manual,"只抽到一两匹？",16,INK,true,0);
            host.label(manual,"按头像和版本名补录，或改正已有星数。图鉴里没有的可返回选「自定义」。",14,MUTED,false,5);
            manual.addView(host.button("图鉴补录与校正 · " + catalog.entries.size() + " 个版本",GREEN,WHITE,v -> {
                popup.dismiss();
                new Picker(current == null ? "" : current.fullName,choose,custom,this::updated,true,false).show();
            }),host.full(10));
            host.label(list,"截图只在本机处理。确认后才更新，未出现的角色照常保留。",13,MUTED,false,12);
            popup.show();
        }

        private void updated() {
            refresh();
            changed.run();
        }

        private void correct(Entry entry) {
            int was = stars(entry);
            String[] items = {"未拥有 · 不能选入计划","★","★★","★★★","★★★★","★★★★★"};
            String[] options = manage ? items : new String[]{"★","★★","★★★","★★★★","★★★★★"};
            int[] value = {manage ? was : -1};
            AlertDialog edit = new AlertDialog.Builder(host).setTitle(entry.fullName)
                    .setSingleChoiceItems(options,manage ? was : -1,(d,i) -> value[0] = manage ? i : i+1)
                    .setNegativeButton("取消",null).setPositiveButton(manage ? "确认持有状态" : "确认并选用",null).show();
            edit.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (!host.canEditScenario() || value[0] < 0) { notice("请核对星数和计划状态"); return; }
                if (value[0] == 0 && (entry == current || entry == catalog.find(
                        host.getSharedPreferences("plan",0).getString("scenarioRunner","")))) {
                    notice("这个版本已在计划中，请先更换角色再改为未拥有。");
                    return;
                }
                if (was != value[0]) {
                    saved.edit().putInt(entry.id,value[0]).apply();
                    refresh();
                    changed.run();
                    notice("已更新 " + entry.fullName + " · " + rating(entry));
                }
                edit.dismiss();
                if (!manage && RunnerCatalog.owned(value[0])) {
                    dialog.dismiss();
                    choose.accept(entry.fullName);
                }
            });
        }

        private void review(RosterScan.Batch batch) {
            if (!dialog.isShowing()) return;
            ScrollView scroll = new ScrollView(host);
            LinearLayout list = new LinearLayout(host);
            list.setPadding(host.dp(16),0,host.dp(16),host.dp(12));
            list.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(list);
            Map<Entry,CheckBox> options = new java.util.LinkedHashMap<>();
            int more = 0, upgrade = 0, lower = 0;
            for (Entry e : catalog.entries) {
                if (!batch.seen.containsKey(e.id)) continue;
                if (batch.seen.get(e.id) < stars(e)) lower++;
                if (!batch.change(e.id,stars(e))) continue;
                if (stars(e) > 0) upgrade++; else more++;
                options.put(e,new CheckBox(host));
            }
            host.label(list, batch.images + " 张图 · 认出 " + batch.seen.size() + " 个版本",16,INK,true,6);
            host.label(list, "新增 " + more + "　升星 " + upgrade + "　未扫到的保留",15,GREEN,true,5);
            if (batch.unreadable + batch.skipped + batch.conflicts.size() + lower > 0)
                host.label(list, "未读出 " + batch.unreadable + " 张 · 跳过 " + batch.skipped +
                        " 个不清晰头像 · 重复、星数冲突或降低 " + (batch.conflicts.size()+lower) + " 个版本。可从图鉴校正。",13,0xff935112,false,6);
            if (batch.seen.isEmpty()) host.label(list, "请选择繁中服五列一览的完整原图（建议 720 × 1280）。请留出完整头像和星数，勿裁剪。",14,MUTED,false,10);
            else if (options.isEmpty()) host.label(list,"没有需要补录或升星的版本，原名单保持不变。",14,MUTED,false,10);
            else host.label(list,"请核对头像、版本和星数。只保存勾选的变动。",14,MUTED,false,8);
            for (Map.Entry<Entry,CheckBox> choice : options.entrySet()) {
                Entry e = choice.getKey();
                CheckBox check = choice.getValue();
                LinearLayout card = ScenarioDialog.tile(host,list,0xffeff6f3,false);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                ImageView icon = new ImageView(host);
                icon.setImageBitmap(portrait(e));
                card.addView(icon,host.dp(48),host.dp(53));
                check.setText(e.fullName + "\n" + (stars(e) > 0 ? stars(e) + " 星 → " : "新增 · ") + batch.seen.get(e.id) + " 星");
                check.setTextColor(INK);
                check.setChecked(true);
                card.addView(check,host.weighted(6));
            }
            AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("核对识别结果")
                    .setView(scroll).setNegativeButton(options.isEmpty() ? "返回" : "取消", null);
            if (!options.isEmpty()) builder.setPositiveButton("确认更新",(d,i) -> {
                if (!host.canEditScenario()) { notice("计划已锁定，未更新"); return; }
                SharedPreferences.Editor editor = saved.edit();
                int count = 0;
                for (Map.Entry<Entry,CheckBox> item : options.entrySet()) {
                    Entry e = item.getKey();
                    if (item.getValue().isChecked() && batch.change(e.id,stars(e))) {
                        editor.putInt(e.id,batch.seen.get(e.id));
                        count++;
                    }
                }
                if (count > 0) {
                    editor.apply();
                    query.setText("");
                    updated();
                }
                notice("已更新 " + count + " 个版本");
            });
            builder.show();
        }

        private void refresh() {
            visible.clear();
            String search = query.getText().toString().trim();
            RunnerCatalog.ListMode mode = legend ? RunnerCatalog.ListMode.LEGEND :
                    ownedOnly ? RunnerCatalog.ListMode.OWNED : RunnerCatalog.ListMode.ALL;
            visible.addAll(catalog.browse(search, mode, RunnerPicker.this::stars));
            if (legend) visible.sort(java.util.Comparator.comparing(e->ShardDialog.met(host,e.fullName)));
            dialog.setTitle((manage ? "图鉴补录 · " : legend ? "传奇碎片 · " :
                    ownedOnly ? "已拥有 · " : "全部角色 · ") + visible.size());
            empty.setText(ownedOnly ? "没有符合条件的持有记录" : "没有匹配的版本");
            grid.setAdapter(this);
        }

        @Override public int getCount() { return visible.size(); }
        @Override public Entry getItem(int position) { return visible.get(position); }
        @Override public long getItemId(int position) { return Long.parseLong(getItem(position).id); }

        @Override public View getView(int position, View recycled, ViewGroup parent) {
            Tile tile = recycled == null ? new Tile() : (Tile)recycled;
            tile.bind(getItem(position));
            return tile;
        }

        final class Tile extends LinearLayout {
            final ImageView image = new ImageView(host);
            final TextView name, version, grade;

            Tile() {
                super(host);
                setGravity(Gravity.CENTER_VERTICAL);
                setPadding(host.dp(6), host.dp(8), host.dp(5), host.dp(8));
                addView(image, host.dp(56), host.dp(61));
                LinearLayout info = new LinearLayout(host);
                info.setOrientation(VERTICAL);
                info.setPadding(host.dp(5),0,0,0);
                addView(info,new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
                name = host.label(info,"",15,INK,true,0);
                name.setMaxLines(1);
                name.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                version = host.label(info,"",12,MUTED,false,2);
                version.setMaxLines(2);
                version.setEllipsize(android.text.TextUtils.TruncateAt.END);
                version.setAutoSizeTextTypeUniformWithConfiguration(10,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                grade = host.label(info,"",13,0xffac5c00,true,2);
                grade.setMaxLines(legend ? 2 : 1);
                grade.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                // GridView advances by the last tile's height. Keep both columns on the same baseline.
                setLayoutParams(new GridView.LayoutParams(MATCH_PARENT,
                        host.dp((legend ? 20 : 0)+Math.max(92, Math.round(76 * getResources().getConfiguration().fontScale) + 16))));
            }

            void bind(Entry entry) {
                boolean selected = current == entry;
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(host.dp(12));
                bg.setColor(selected ? 0xffe2f6ec : 0xfff1f6f4);
                if (selected) bg.setStroke(host.dp(2), GREEN);
                setBackground(bg);
                Bitmap bitmap = portrait(entry);
                if (bitmap == null) image.setImageResource(R.drawable.ic_train);
                else image.setImageBitmap(bitmap);
                name.setText(entry.name);
                version.setText(entry.costume);
                String status = legend ? ShardDialog.summary(host,entry.fullName) : rating(entry);
                grade.setText(status);
                grade.setTextColor(legend ? (ShardDialog.met(host,entry.fullName) ? MUTED : GREEN) : stars(entry) > 0 ? 0xffac5c00 : stars(entry) == 0 ? 0xffa44231 : MUTED);
                setContentDescription(entry.fullName + "，" + status + (selected ? "，当前选择" : ""));
            }
        }
    }
}
