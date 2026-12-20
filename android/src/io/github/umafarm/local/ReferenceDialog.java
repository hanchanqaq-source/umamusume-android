package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static io.github.umafarm.local.MainActivity.*;
import static io.github.umafarm.local.ReferenceIndex.*;

final class ReferenceDialog {
    private final MainActivity host;
    private final SharedPreferences own;
    private final ReferenceIndex index;
    private static volatile ReferenceIndex cached;
    private EditText query;
    private Button notes;

    private ReferenceDialog(MainActivity host,ReferenceIndex index) {
        this.host=host;
        this.index=index;
        own=host.getSharedPreferences("reference_notes",0);
    }

    static void open(MainActivity host) { open(host,""); }

    static ReferenceIndex load(MainActivity host) {
        ReferenceIndex data = cached;
        if (data!=null) return data;
        try (InputStreamReader input = new InputStreamReader(host.getAssets().open("tw-reference.tsv"),"UTF-8")) {
            return cached=ReferenceIndex.read(input);
        } catch (IOException error) { return new ReferenceIndex(); }
    }

    static void open(MainActivity host,String preset) {
        new Thread(() -> {
            ReferenceDialog page = new ReferenceDialog(host,load(host));
            host.runOnUiThread(() -> {
                if (!host.isDestroyed() && !host.isFinishing()) page.show(preset);
            });
        },"read-reference").start();
    }

    private LinearLayout form(ScrollView scroll) {
        LinearLayout box=new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(host.dp(16),0,host.dp(16),host.dp(10));
        scroll.addView(box);
        return box;
    }

    private void show(String preset) {
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=form(scroll);
        host.label(list,index.all.isEmpty() ? "未安装参考资料，可先手动补充。" :
                "繁中服 Wiki · " + index.all.size() + " 条。供查阅，未核对的资料不会替你选事件。",14,MUTED,false,6);
        query=new EditText(host);
        query.setSingleLine(true);
        query.setHint("搜角色、卡名、标题或技能");
        query.setText(preset);
        list.addView(query,host.full(6));
        list.addView(host.button("搜索所有资料",WHITE,GREEN,v -> results(-1)),host.full(8));
        for (int i=0;i<KINDS.length;i++) {
            final int k=i;
            list.addView(host.button(KINDS[i]+"　"+index.counts[i],GREEN,PALE,v -> results(k)),host.full(6));
        }
        notes=host.button("",GREEN,PALE,v -> personal());
        count();
        list.addView(notes,host.full(6));
        host.label(list,"点分类可单独查询。选项缺原文时只显示序号，按游戏实际效果核对。",13,MUTED,false,8);
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("攻略资料").setView(scroll)
                .setNegativeButton("关闭",null).setPositiveButton("手动补充",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> edit(null,query.getText().toString(),""));
        if (!preset.isEmpty()) results(-1);
    }

    private void count() { notes.setText("我的补充　" + own.getAll().size()); }

    private void results(int kind) {
        String text=query.getText().toString().trim();
        if (text.length()>100) { query.setError("最多 100 字"); return; }
        List<Item> items=new ArrayList<>();
        if (kind<0) for (Object entry : own.getAll().values()) {
            String[] pair=entry.toString().split("\n",2);
            if (pair.length==2 && (pair[0]+pair[1]).contains(text)) items.add(new Item("我的补充",pair[0],"我的补充",pair[1]));
        }
        items.addAll(index.find(text,kind));
        if (items.isEmpty()) { query.setError("没有匹配项，可清空关键词或手动补充"); return; }
        android.widget.ListView list = new android.widget.ListView(host);
        list.setDivider(null);
        list.setPadding(host.dp(14),host.dp(4),host.dp(14),0);
        list.setAdapter(new android.widget.BaseAdapter() {
            @Override public int getCount() { return items.size(); }
            @Override public Object getItem(int i) { return items.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public android.view.View getView(int i,android.view.View reuse,android.view.ViewGroup parent) {
                LinearLayout panel=(LinearLayout)reuse;
                if (panel==null) {
                    panel=new LinearLayout(host);
                    panel.setOrientation(LinearLayout.VERTICAL);
                    panel.setPadding(0,0,0,host.dp(8));
                    LinearLayout tile=ScenarioDialog.tile(host,panel,0xffedf6f2,false);
                    host.label(tile,"",16,INK,true,0);
                    host.label(tile,"",13,MUTED,false,5);
                }
                LinearLayout tile=(LinearLayout)panel.getChildAt(0);
                Item row=items.get(i);
                ((android.widget.TextView)tile.getChildAt(0)).setText(row.name);
                ((android.widget.TextView)tile.getChildAt(1)).setText(row.scope);
                return panel;
            }
        });
        new AlertDialog.Builder(host).setTitle("找到 " + items.size() + " 条").setView(list)
                .setNegativeButton("返回",null).show();
        list.setOnItemClickListener((a,v,i,id) -> {
            Item item=items.get(i);
            new AlertDialog.Builder(host).setTitle(item.name)
                    .setMessage(item.kind + " · " + item.scope + "\n\n" + item.body.replace(" 【","\n\n【").replace("　【","\n\n【"))
                    .setPositiveButton("返回",null).setNeutralButton("补充一条",(d,w) -> edit(null,item.name,"")).show();
        });
    }

    private void personal() {
        Map<String,?> saved=own.getAll();
        if (saved.isEmpty()) { edit(null,query.getText().toString(),""); return; }
        String[] ids=saved.keySet().toArray(new String[0]);
        String[] names=new String[ids.length];
        for (int i=0;i<names.length;i++) names[i]=saved.get(ids[i]).toString().split("\n",2)[0];
        new AlertDialog.Builder(host).setTitle("我的补充 · 点按编辑")
                .setItems(names,(d,i) -> edit(ids[i],names[i],saved.get(ids[i]).toString().split("\n",2)[1]))
                .setNegativeButton("返回",null).show();
    }

    private void edit(String id,String title,String body) {
        ScrollView scroll=new ScrollView(host);
        LinearLayout box=form(scroll);
        EditText name=new EditText(host), note=new EditText(host);
        name.setSingleLine(true);
        name.setHint("标题或技能名称");
        name.setText(title);
        note.setHint("角色、选项、效果或自己的心得");
        note.setMinLines(4);
        note.setText(body);
        box.addView(name);
        box.addView(note);
        host.label(box,"仅存本机，不会生成点击规则。更新攻略库时保留。",14,MUTED,false,6);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("手动补充资料").setView(scroll)
                .setNegativeButton("取消",null).setPositiveButton("保存",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String key=name.getText().toString().trim(), value=note.getText().toString().trim();
            if (key.isEmpty() || key.length()>100 || key.contains("\n")) { name.setError("请填 1–100 字的单行标题"); return; }
            if (value.isEmpty() || value.length()>1500) { note.setError("请填 1–1500 字"); return; }
            if (id==null && own.getAll().size()>=500) { note.setError("已满 500 条，请改已有补充"); return; }
            own.edit().putString(id==null ? UUID.randomUUID().toString() : id,key+"\n"+value).apply();
            count();
            dialog.dismiss();
            Toast.makeText(host,"已保存到我的补充",Toast.LENGTH_SHORT).show();
        });
    }
}
