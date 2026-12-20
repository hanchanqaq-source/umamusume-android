package io.github.umafarm.local;

import android.app.AlertDialog;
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

    String traits(String label) {
        Entry entry = catalog.find(label);
        return entry == null ? null : aptitudes.get(entry.id);
    }

    String suitable(int min, int max) {
        List<String> matches = new ArrayList<>();
        for (Entry entry : catalog.entries) {
            String stats = aptitudes.get(entry.id);
            if (RunnerCatalog.owned(entry.stars) && ScenarioBuilds.fits(stats,min,max)) matches.add(entry.fullName);
            if (matches.size() == 3) break;
        }
        return String.join("、",matches);
    }

    private String rating(Entry entry) {
        return RunnerCatalog.owned(entry.stars) ? "★★★★★".substring(0, entry.stars) : "未核对";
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
        return entry == null || RunnerCatalog.owned(entry.stars);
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

    void open(String current, Consumer<String> choose, Runnable custom) {
        new Picker(current, choose, custom).show();
    }

    private final class Picker extends BaseAdapter {
        final Entry current;
        final Consumer<String> choose;
        final Runnable custom;
        final List<Entry> visible = new ArrayList<>();
        AlertDialog dialog;
        EditText query;
        TextView empty;
        GridView grid;

        Picker(String label, Consumer<String> choose, Runnable custom) {
            this.current = catalog.find(label);
            this.choose = choose;
            this.custom = custom;
        }

        void show() {
            LinearLayout box = new LinearLayout(host);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(host.dp(12), host.dp(2), host.dp(12), 0);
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
                if (RunnerCatalog.owned(entry.stars)) {
                    dialog.dismiss();
                    choose.accept(entry.fullName);
                }
            });
            android.widget.FrameLayout list = new android.widget.FrameLayout(host);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, host.dp(432), 1);
            lp.topMargin = host.dp(8);
            box.addView(list, lp);
            list.addView(grid, MATCH_PARENT, MATCH_PARENT);
            empty = new TextView(host);
            empty.setTextColor(MUTED);
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, MATCH_PARENT, MATCH_PARENT);
            grid.setEmptyView(empty);
            dialog = new AlertDialog.Builder(host).setView(box)
                    .setNeutralButton("自定义", (d,w) -> custom.run())
                    .setNegativeButton("暂不指定", (d,w) -> choose.accept(""))
                    .setPositiveButton("返回", null).create();
            query.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable text) { refresh(); }
            });
            refresh();
            dialog.show();
        }

        private void refresh() {
            visible.clear();
            String search = query.getText().toString().trim();
            for (Entry e : catalog.entries) {
                if (RunnerCatalog.owned(e.stars) && e.matches(search)) visible.add(e);
            }
            dialog.setTitle("已拥有 · " + visible.size());
            empty.setText(search.isEmpty() ? "还没有已核对的角色" : "已拥有的角色中没有匹配项");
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
                grade.setMaxLines(1);
                // GridView advances by the last tile's height. Keep both columns on the same baseline.
                setLayoutParams(new GridView.LayoutParams(MATCH_PARENT,
                        host.dp(Math.max(88, Math.round(72 * getResources().getConfiguration().fontScale) + 16))));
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
                grade.setText(rating(entry));
                setContentDescription(entry.fullName + "，" + entry.stars + " 星" + (selected ? "，当前选择" : ""));
            }
        }
    }
}
