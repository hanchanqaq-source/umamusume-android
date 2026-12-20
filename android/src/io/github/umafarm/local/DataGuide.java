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
            ReferenceIndex reference=ReferenceDialog.load(host);
            host.runOnUiThread(() -> {
                if (!host.isDestroyed() && !host.isFinishing()) show(host,data,reference);
            });
        },"local-catalog-counts").start();
    }

    private static void show(MainActivity host, Library.Snapshot data, ReferenceIndex reference) {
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
                "默认显示全部版本，只有已确认拥有的版本能选入计划。抽到新角色到「培育计划 → 选角色 → 更新已拥有」。");
        item(host,list,"日常和每日竞赛",host.jobsEditor.read().summary(),
                "台服 05:00 更新进度。社团只选道具。每日竞赛可选金币或支援 Pt，按指定张数或剩余票券安排。");
        item(host,list,"活动任务和特卖","多选 · 仅本机",
                "活动可读单页或翻页，核对后才加入计划。特卖按需选购由你结账，全部购买会自动用金币。");
        item(host,list,"竞技场和巡演","5 个赛道 · 3 组巡演",
                "用本机持有版本的初始适性推荐五组练马人选。同一巡演地点只给一组，需手动派遣。");
        item(host,list,"每日传奇",host.runners.legendCount()+" 个目标",
                "选头像即可。只用匹配版本的碎片详情持有数计算差额，奖励与挑战券不计入。");
        item(host,list,"成品马库",rows + " 行",
                "已练完的马。在「种马」按技能和蓝因子整理，给大赛马留位置。只建议标记，不会删除。");
        item(host,list,"双亲候选",parents + " 条",
                "在「培育计划」录入亲本及胜场。按计划中的技能、红因子、共同 GⅠ 和蓝星选择，也能自选一对。");
        item(host,list,"支援卡池",cards,
                "选好剧本再进「支援卡」。填类型、突破和借用状态，按六个位置推荐并提示缺口。");
        item(host,list,"培育计划与标记","11 个剧本 · 15 个图标",
                "计划记录本局目标和训练方向。标记帮助区分上场与留种，在种马页点图例可写备注。");
        host.label(list,"攻略资料 · " + reference.all.size() + " 条",16,GREEN,true,14);
        String[] descriptions = {"按角色名和版本关键词查询事件、选项和效果。","查看支援卡和支援角色的事件收益。",
                "剧本内的触发事件和通用事件，尚未覆盖所有剧本。","查技能名称、类型和效果。结算时按实际白因子匹配。",
                "查卡名、类型和训练效果。个人卡池另行记录。"};
        for (int i=0;i<ReferenceIndex.KINDS.length;i++)
            item(host,list,ReferenceIndex.KINDS[i],reference.counts[i]+" 条",descriptions[i]);
        item(host,list,"我的补充",host.getSharedPreferences("reference_notes",0).getAll().size()+" 条",
                "本机手写的心得。查攻略时会一起检索，不用于点击。");
        String summary = data.version == 0 || data.damaged ? data.status() : "v" + data.version + " · " +
                (data.count("事件")+data.count("技能")+data.count("角色")+data.count("比赛")) + " 条";
        host.label(list,"只读规则与资料库 · " + summary,16,GREEN,true,14);
        String[] names = {"事件","技能","角色","比赛"};
        String[] uses = {"查选项和效果，供只读核对。未匹配的经历另存在「未匹配事件」。",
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
