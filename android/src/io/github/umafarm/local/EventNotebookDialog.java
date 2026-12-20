package io.github.umafarm.local;

import android.app.AlertDialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/** Local notes only. No rule editing, service actions or gesture targets. */
final class EventNotebookDialog {
    private static final String[] KINDS = {"未分类", "支援卡", "角色", "剧本"};
    private static final String[] LABELS = {"未分类", "支援卡 · 卡名和版本", "角色 · 角色名和衣装", "剧本 · 剧本名"};

    private interface Work<T> { T run() throws IOException; }

    private static <T> void background(MainActivity host, Work<T> work, Consumer<T> done) {
        new Thread(() -> {
            try {
                T result = work.run();
                host.runOnUiThread(() -> {
                    if (!host.isFinishing() && !host.isDestroyed()) done.accept(result);
                });
            } catch (IOException | RuntimeException error) {
                host.runOnUiThread(() -> {
                    if (!host.isFinishing() && !host.isDestroyed())
                        Toast.makeText(host, "笔记读写失败，请检查分类名称、记录数量和本机存储",
                                Toast.LENGTH_LONG).show();
                });
            }
        }, "event-notebook").start();
    }

    static void show(MainActivity host) {
        EventNotebook book = new EventNotebook(host.getFilesDir());
        background(host, book::list, entries -> browse(host, book, entries));
    }

    private static LinearLayout form(MainActivity host) {
        LinearLayout layout = new LinearLayout(host);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(host.dp(20), host.dp(6), host.dp(20), host.dp(6));
        return layout;
    }

    private static void browse(MainActivity host, EventNotebook book, List<EventNotebook.Entry> entries) {
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("事件笔记 · " + entries.size() + " 条")
                .setNegativeButton("关闭", null);
        if (entries.isEmpty()) {
            builder.setMessage("尚无笔记。用只读识别或普通单局核对事件。会自动定位繁中双选画面的两个选项。"
                    + "两帧的标题、选项和位置一致且未匹配规则时，助手会记录文字。").show();
            return;
        }
        LinearLayout form = form(host);
        host.label(form, "点按查看完整选项、手动分类或删除。识别结果可能有误，分类不会产生点按规则。",
                14, MainActivity.MUTED, false, 0);
        EditText query = new EditText(host);
        query.setHint("查找标题、选项或分类");
        query.setSingleLine(true);
        form.addView(query, host.full(8));
        ListView list = new ListView(host);
        form.addView(list, MATCH_PARENT, host.dp(270));
        List<EventNotebook.Entry> visible = new ArrayList<>();
        ArrayAdapter<String> rows = new ArrayAdapter<>(host, android.R.layout.simple_list_item_1);
        list.setAdapter(rows);
        AlertDialog dialog = builder.setView(form).create();
        list.setOnItemClickListener((parent, view, index, id) -> {
            dialog.dismiss();
            edit(host, book, visible.get(index));
        });
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable value) {
                String key = value.toString().trim().toLowerCase(Locale.ROOT);
                visible.clear();
                rows.setNotifyOnChange(false);
                rows.clear();
                for (EventNotebook.Entry entry : entries) {
                    String row = entry.scope + " · " + entry.title;
                    String content = row + "\n" + String.join("\n", entry.options);
                    if (content.toLowerCase(Locale.ROOT).contains(key)) {
                        visible.add(entry);
                        rows.add(row);
                    }
                }
                rows.notifyDataSetChanged();
                dialog.setTitle("事件笔记 · " + visible.size() + " 条");
            }
        });
        query.setText("");
        dialog.show();
    }

    private static void edit(MainActivity host, EventNotebook book, EventNotebook.Entry entry) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout form = form(host);
        scroll.addView(form);
        host.label(form, entry.title, 17, MainActivity.INK, true, 0);
        for (int i = 0; i < entry.options.length; i++)
            host.label(form, (i + 1) + "　" + entry.options[i], 15, MainActivity.INK, false, 8);
        form.addView(host.button("按标题查攻略资料",MainActivity.GREEN,MainActivity.PALE,
                v -> ReferenceDialog.open(host,entry.title)),host.full(10));
        host.label(form, "手动分类", 14, MainActivity.GREEN, true, 16);
        Spinner kind = new Spinner(host);
        kind.setAdapter(new ArrayAdapter<>(host, android.R.layout.simple_spinner_dropdown_item, LABELS));
        kind.setMinimumHeight(host.dp(48));
        form.addView(kind, host.full(4));
        EditText name = new EditText(host);
        name.setSingleLine(true);
        name.setHint("卡名和版本、角色和衣装或剧本名");
        form.addView(name, host.full(6));
        for (int i = 1; i < KINDS.length; i++) {
            String prefix = KINDS[i] + "·";
            if (entry.scope.startsWith(prefix)) {
                kind.setSelection(i);
                name.setText(entry.scope.substring(prefix.length()));
                break;
            }
        }
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("核对事件文字")
                .setView(scroll).setPositiveButton("保存分类", null)
                .setNegativeButton("返回", (d, w) -> show(host))
                .setNeutralButton("删除", null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int index = kind.getSelectedItemPosition();
            String detail = name.getText().toString().trim();
            if (index > 0 && (detail.isEmpty() || detail.length() > 80 || detail.matches(".*\\p{Cc}.*"))) {
                name.setError("请填写 1 到 80 个字符的单行名称");
                return;
            }
            if (index == 0 && !detail.isEmpty()) {
                name.setError("请选择对应分类，或清空名称后保存为未分类");
                return;
            }
            String scope = index == 0 ? KINDS[0] : KINDS[index] + "·" + detail;
            dialog.dismiss();
            background(host, () -> book.classify(entry, scope), changed -> show(host));
        });
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                new AlertDialog.Builder(host).setTitle("删除这条事件笔记？")
                        .setMessage(entry.title + "\n删除后无法恢复，已有事件规则不受影响。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("删除", (d, w) -> {
                            dialog.dismiss();
                            background(host, () -> book.remove(entry), removed -> show(host));
                        }).show());
    }

    private EventNotebookDialog() {}
}
