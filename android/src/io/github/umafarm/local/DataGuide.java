package io.github.umafarm.local;

import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import org.json.JSONArray;
import org.json.JSONException;

import static io.github.umafarm.local.MainActivity.*;

/** Show the source, scope and use of each collection without exporting its contents. */
final class DataGuide {
    static void open(MainActivity host) {
        new Thread(() -> {
            Library.Snapshot data = new Library(host.getFilesDir()).load();
            host.runOnUiThread(() -> {
                if (!host.isDestroyed() && !host.isFinishing()) show(host,data);
            });
        },"local-catalog-counts").start();
    }

    private static void show(MainActivity host, Library.Snapshot data) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(host.dp(15),0,host.dp(15),host.dp(12));
        scroll.addView(list);
        String text = host.getSharedPreferences("stable_filter",0).getString("rows","");
        int rows = 0;
        for (String line : text.split("[\\r\\n]+")) if (!line.trim().isEmpty()) rows++;
        int parents = host.getSharedPreferences("parent_candidates_v1",0).getAll().size();
        String cards;
        try {
            cards = new JSONArray(host.getSharedPreferences("support_pool",0).getString("cards","[]")).length()+" 条";
        } catch (JSONException error) { cards = "请核对本机卡池"; }
        host.label(list,"我的资料 · 只保存在本机",16,GREEN,true,6);
        item(host,list,"可培育角色",host.runners.counts(),
                "决定选马时显示哪些头像、版本和星数。抽到新角色到「培育计划 → 选角色 → 更新已拥有」。");
        item(host,list,"成品马库",rows + " 行",
                "已练完的马。在「种马」按技能和蓝因子整理，给大赛马留位置。只建议标记，不会删除。");
        item(host,list,"双亲候选",parents + " 条",
                "在「培育计划 → 双亲」录入亲本和胜场，试配两匹。与成品马库分开，只有候选参与配对。");
        item(host,list,"支援卡池",cards,
                "选好剧本再进「支援卡」。填类型、突破和借用状态，按六个位置推荐并提示缺口。");
        item(host,list,"培育计划与标记","11 个剧本 · 15 个图标",
                "计划记录本局目标和训练方向。标记帮助区分上场与留种，点首页图例可写备注。");
        String summary = data.version == 0 || data.damaged ? data.status() : "v" + data.version + " · " +
                (data.count("事件")+data.count("技能")+data.count("角色")+data.count("比赛")) + " 条";
        host.label(list,"离线资料库 · " + summary,16,GREEN,true,14);
        String[] names = {"事件","技能","角色","比赛"};
        String[] uses = {"查选项和效果，供只读核对。未匹配的经历另存在「事件笔记」。",
                "查技能原名和说明。是否出了技能因子，仍需看本局结算。",
                "查角色说明与攻略。同一角色可有多条记录，持有状态看选马页。",
                "查赛事资料。计划中的巅峰杯参考赛程独立保存。"};
        for (int i=0;i<names.length;i++)
            item(host,list,names[i],data.count(names[i])+" 条",uses[i]);
        host.label(list,"导入本机 UMA1 文件只更新离线资料库。不会替换上面的个人名单、马库或卡池。",13,MUTED,false,12);
        new AlertDialog.Builder(host).setTitle("数据列表与用途").setView(scroll)
                .setPositiveButton("返回",null).show();
    }

    private static void item(MainActivity host,LinearLayout list,String name,String count,String use) {
        LinearLayout card = ScenarioDialog.tile(host,list,0xffeef6f3,false);
        host.label(card,name + "　·　" + count,15,INK,true,0);
        host.label(card,use,14,MUTED,false,4);
    }
    private DataGuide() {}
}
