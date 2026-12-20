package io.github.umafarm.local;

import android.app.AlertDialog;
import android.os.SystemClock;
import android.widget.EditText;
import android.widget.LinearLayout;
import static io.github.umafarm.local.MainActivity.*;

final class DailyScanDialog {
    static final int STOCK=609, TASKS=610, SHARDS=611, ALARM=612;
    private static String stock="",tasks="",shards="",alarm="";
    private static long stockTime,taskTime,shardTime,alarmTime;
    private static String shardTarget="";

    static String mode(int code) {
        return code==STOCK ? "stock_stream" : code==TASKS ? "mission_stream" :
                code==SHARDS ? "shard_stream" : code==ALARM ? "alarm_stream" : "";
    }
    static int type(String mode) {
        for (int i=STOCK;i<=ALARM;i++) if (mode(i).equals(mode)) return i;
        return -1;
    }

    static void request(MainActivity host,int code) {
        String message=code==TASKS ? "请停在活动任务列表，显示要读的任务文字。" :
                "请在仓库或物品说明里打开单件详情，完整显示名称和「持有數」。仅识别可见文字，不能读取只有图片的网格。";
        new AlertDialog.Builder(host).setTitle("系统共享 · 只读识别")
                .setMessage(message+"\n\n保持全屏。两次读数一致后，2 分钟内回到这里核对。不会自动保存、点按或消费。")
                .setNegativeButton("取消",null).setPositiveButton("授权后读取",(b,w)->host.requestProjection(code)).show();
    }

    static void store(int type,String text,android.content.Context context) {
        long now=SystemClock.elapsedRealtime();
        switch(type) {
            case TASKS:tasks=text;taskTime=now;break;
            case STOCK:stock=text;stockTime=now;break;
            case ALARM:alarm=text;alarmTime=now;break;
            case SHARDS:shards=text;shardTime=now;shardTarget=LegendTargetDialog.selected(context);break;
        }
    }

    private static String current(int type,MainActivity host) {
        long cutoff=SystemClock.elapsedRealtime()-120000;
        if (type==TASKS) return taskTime>=cutoff ? tasks : "";
        if (type==STOCK) return stockTime>=cutoff ? stock : "";
        if (type==ALARM) return alarmTime>=cutoff ? alarm : "";
        return shardTime>=cutoff && shardTarget.equals(LegendTargetDialog.selected(host)) ? shards : "";
    }

    static void controls(MainActivity host,LinearLayout box,int type,EditText field) {
        String label=type==TASKS ? "读当前活动任务" : type==SHARDS ? "读碎片详情" : type==ALARM ? "读闹钟详情" : "读仓库单件详情";
        LinearLayout buttons=host.row(box,6);
        android.widget.Button read=host.button(label,GREEN,PALE,v->{
            if (type!=ALARM && !host.jobsEditor.read().permits(mode(type))) {
                host.message("请先勾选对应日常并确认今天尚未完成");return;
            }
            request(host,type);
        });
        read.setTextSize(14);
        buttons.addView(read,host.weighted(0));
        buttons.addView(host.button("核对读数",GREEN,PALE,v->{
            String text=current(type,host);
            if (text.isEmpty()) {host.message("暂无有效结果。先读取，2 分钟内回来核对。");return;}
            if (type!=ALARM && !host.jobsEditor.read().permits(mode(type))) {
                host.message("请先检查对应日常是否开启或已完成");return;
            }
            if (type==TASKS) {
                String[] items=text.split("\n");
                boolean special=host.getSharedPreferences("plan",0).getBoolean("eventSpecial",false);
                java.util.List<String> visible=new java.util.ArrayList<>();
                for (String line : items) if (!DailyText.sensitive(line) || special) visible.add(line);
                if (visible.isEmpty()) {host.message("没有普通任务可显示");return;}
                new AlertDialog.Builder(host).setTitle("选一条填入 · 仅供核对")
                        .setItems(visible.toArray(new String[0]),(d,w)->{
                            String line=visible.get(w);
                            if (DailyText.sensitive(line)) {
                                new AlertDialog.Builder(host).setTitle("特殊任务 · 只提醒")
                                        .setMessage(line+"\n请自行核对。助手不会转移、购买或删除。")
                                        .setPositiveButton("知道了",null).show();
                            } else field.setText(line);
                        }).setNegativeButton("返回",null).show();
                return;
            }
            String[] item=text.split("\n",-1);
            if (item.length!=2) return;
            if (!item[0].isEmpty() && (type==ALARM && !item[0].matches("鬧鐘|目覺鐘|鬧鐘道具") ||
                    type==SHARDS && !item[0].endsWith("碎片"))) {
                host.message("物品类型不一致，未填入");return;
            }
            LinearLayout body=new LinearLayout(host);
            body.setOrientation(1);
            body.setPadding(host.dp(20),0,host.dp(20),host.dp(8));
            host.label(body,"读到持有 "+item[1]+" 件 · 请对照游戏确认物品和数量。",15,INK,true,6);
            EditText name=new EditText(host);
            name.setSingleLine(true);
            name.setHint("名称未读出，请补全");
            name.setText(item[0]);
            if (type==STOCK) body.addView(name);
            else host.label(body,"要更新的记录 · "+(type==ALARM ? "闹钟" : shardTarget)+"\n识别名称 · "+
                    (item[0].isEmpty() ? "未确认" : item[0]),14,MUTED,false,6);
            AlertDialog dialog=new AlertDialog.Builder(host).setTitle("核对单件库存").setView(body)
                    .setNegativeButton("取消",null).setPositiveButton("确认并填入",null).show();
            dialog.getButton(-1).setOnClickListener(button->{
                if (!text.equals(current(type,host))) {host.message("请重新读取");return;}
                try {
                    field.setText(type==STOCK ? ClubRequest.change(field.getText().toString(),name.getText().toString().trim(),item[1]) : item[1]);
                } catch (IllegalArgumentException e) {name.setError(e.getMessage());return;}
                dialog.dismiss();
            });
        }),host.weighted(6));
    }
}
