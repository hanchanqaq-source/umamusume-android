package io.github.umafarm.local;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.ArrayList;
import java.util.List;
import static io.github.umafarm.local.MainActivity.*;

/** Exercise the installed OCR and recognition code on local fixtures. No service start or gestures. */
final class DailyCheck {
    private static final int BG=0xfffcfcf9, TEXT=0xff483a2f, ACCENT=0xff64c941;
    private static volatile boolean busy;

    static void open(MainActivity host) {
        if (busy || !host.canEditScenario()) {host.message("请等当前检查结束");return;}
        busy=true;
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(1);
        list.setPadding(host.dp(18),0,host.dp(18),host.dp(14));
        scroll.addView(list);
        host.label(list,"用本机模型识别示例图，不进游戏。系统共享、真实页面和游戏内点按需单独验证。",14,MUTED,false,5);
        DailyChecklist d=host.jobsEditor.read();
        host.label(list,d.summary()+" · "+d.greeting(),15,GREEN,true,10);
        host.label(list,FarmService.connected() ? "无障碍服务已连接" : "服务未连接，点首页右上角开启。",14,INK,false,5);
        android.widget.TextView state=host.label(list,"正在加载识别模型…",14,INK,false,10);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("本机运行检查").setView(scroll)
                .setNegativeButton("关闭",null).show();
        new Thread(()->{
            List<String> results=new ArrayList<>();
            try (Ocr reader=new Ocr(host.getApplicationContext())) {
                verify(reader,results);
            } catch (Exception|LinkageError e) {results.add("模型或图片未能加载，请检查安装包。");}
            host.runOnUiThread(()->{
                busy=false;
                if (!dialog.isShowing() || host.isFinishing() || host.isDestroyed()) return;
                int count=0;
                for (String line:results) if (line.startsWith("✓")) count++;
                state.setText("示例识别通过 "+count+" / "+results.size());
                for (String line : results) host.label(list,line,15,line.startsWith("✓") ? GREEN : 0xff984607,true,8);
            });
        },"local-daily-check").start();
    }

    private static Bitmap sample(String title,String tab,String action) {
        Bitmap bitmap=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bitmap);
        c.drawColor(BG);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextLocale(java.util.Locale.TAIWAN);
        p.setTextSize(30);p.setColor(TEXT);
        c.drawText(title,360,75,p);
        p.setColor(ACCENT);
        c.drawRect(70,128,222,188,p);
        c.drawRect(330,1090,594,1156,p);
        p.setColor(WHITE);
        p.setTextSize(25);c.drawText(tab,146,167,p);
        p.setTextSize(31);c.drawText(action,462,1134,p);
        p.setTextSize(28);p.setColor(TEXT);
        c.drawText("持有數 128",395,425,p);
        c.drawText("完成培育3次",395,514,p);
        return bitmap;
    }

    private static boolean visible(Bitmap b) {
        return GameViewport.find(720,1280,(y,row)->b.getPixels(row,0,720,0,y,720,1))!=null;
    }

    private static void result(List<String> rows,boolean ok,String label) {
        rows.add((ok ? "✓  " : "未通过 · ")+label);
    }

    private static Bitmap fixture(String title,String... rows) {
        Bitmap b=sample(title,"","略過");
        Canvas c=new Canvas(b);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextLocale(java.util.Locale.TAIWAN);
        p.setColor(BG);
        c.drawRect(0,100,720,900,p);
        p.setTextSize(27);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(TEXT);
        for (int i=0;i<rows.length;i++) c.drawText(rows[i],360,288+94*i,p);
        return b;
    }

    private static void race(Ocr reader,List<String> out,boolean support) throws Exception {
        String name=support ? "木星盃" : "月光賞";
        Bitmap page=fixture("每日競賽",name,"每日競賽券持有數 3","使用每日競賽券 "+(support ? 2 : 3));
        try {
            List<String> rows=DailyTextReader.lines(page,reader,"",true);
            int n=DailyRoutine.previewTickets(page,reader,rows,support,support ? 2 : 0);
            boolean ok=n==(support ? 2 : 3) &&
                    DailyRoutine.previewTickets(page,reader,rows,!support,n)<0 &&
                    DailyRoutine.previewTickets(page,reader,rows,support,1)<0;
            result(out,ok,name+(support ? " · 指定 2 张券" : " · 全部 3 张券")+(ok ? "" : " "+reader.readEvent(page,269,42,451,88)+" "+new java.util.LinkedHashSet<>(rows)));
        } finally {page.recycle();}
    }

    private static void missions(Ocr reader,List<String> out) throws Exception {
        MissionBook.Pages track=new MissionBook.Pages();
        boolean ok=true;
        for (int page=0;page<3;page++) for (int pass=0;pass<2;pass++) {
            Bitmap screen=sample("任務","活動","全部領取");
            try {
                Canvas c=new Canvas(screen);
                Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
                pen.setTextAlign(Paint.Align.CENTER);
                pen.setTextLocale(java.util.Locale.TAIWAN);
                pen.setTextSize(28);pen.setColor(TEXT);
                c.drawText(page==0 ? "完成培育1次" : "完成培育5次",395,635,pen);
                String rows=DailyTextReader.read(screen,reader,true,false);
                int tab=RewardReader.current(screen,reader);
                int step=track.read(tab,rows,false);
                ok&=tab==3 && step==(pass==0 ? MissionBook.Pages.AGAIN :
                        page<2 ? MissionBook.Pages.SCROLL : MissionBook.Pages.END);
            } finally {screen.recycle();}
        }
        result(out,ok && track.list.items.size()==3 && track.swipes==2,"任务跨页去重 · 重复即停");
    }

    static void verify(Ocr reader,List<String> out) throws Exception {
        Bitmap b=sample("任務","每日","全部領取");
        try {
            boolean fresh=visible(b);
            String stock=DailyTextReader.read(b,reader,false,false);
            String task=DailyTextReader.read(b,reader,true,false);
            RewardPolicy.Frame first=RewardReader.read(b,reader,"claim_daily");
            reader.clearCache();
            Bitmap other=sample("任務","每日","全部領取");
            try {
                String next=DailyTextReader.read(other,reader,false,false);
                result(out,fresh && stock.endsWith("\n128") && next.equals(stock),"两次读到库存 128");
                result(out,task.contains("培育") && DailyTextReader.read(other,reader,true,false).equals(task),"活动任务文字");
                result(out,RewardReader.current(other,reader)==0 && first!=null && first.same(RewardReader.read(other,reader,"claim_daily")),"每日领取按钮 · 仅定位");
                result(out,RewardReader.read(other,reader,"claim_mail")==null,"拦截错误的领奖页");
            } finally {other.recycle();}
            String[][] more={{"任務","限定","claim_limited","限定任务"},{"任務","活動","claim_event","活动奖励"},
                    {"禮物盒","","claim_mail","邮箱礼物"}};
            for (String[] type : more) {
                Bitmap page=sample(type[0],type[1],"全部領取");
                try {
                    StringBuilder labels=new StringBuilder();
                    boolean found=RewardReader.current(page,reader)==RewardPolicy.index(type[2]) && RewardReader.read(page,reader,type[2],labels)!=null;
                    if (RewardPolicy.index(type[2])==2) result(out,!found,"邮箱 · 未确认筛选状态时不领取");
                    else result(out,found,type[3]+" · 仅定位"+(found ? "" : "　样例读数 "+labels));
                }
                finally {page.recycle();}
            }
            Bitmap purchase=sample("任務","每日","全部兌換");
            try {result(out,RewardReader.read(purchase,reader,"claim_daily")==null,"拦截兑换按钮");}
            finally {purchase.recycle();}
            race(reader,out,false);
            race(reader,out,true);
            Bitmap piece=fixture("持有道具","小栗帽［奇蹟白星］碎片","持有數 128");
            try {
                List<String> rows=DailyTextReader.lines(piece,reader,"小栗帽［奇蹟白星］",false);
                boolean ok=DailyFlow.fragments("小栗帽［奇蹟白星］",rows)==128 &&
                        DailyFlow.fragments("小栗帽［星光躍動］",rows)<0;
                result(out,ok,"同名角色 · 碎片与版本"+(ok ? "" : " "+new java.util.LinkedHashSet<>(rows)));
            } finally {piece.recycle();}
            Bitmap wrong=fixture("每日競賽","月光","木星臺","小栗帽［奇幻白星］碎片","持有數 128","每日競賽券持有數 3","使用每日競賽券 3");
            try {
                List<String> rows=DailyTextReader.lines(wrong,reader,"小栗帽［奇蹟白星］",true);
                result(out,DailyFlow.fragments("小栗帽［奇蹟白星］",rows)<0 && DailyFlow.ticketBatch(rows,false,0)<0 &&
                        DailyFlow.ticketBatch(rows,true,0)<0,"拦截缺字与相似版本");
            } finally {wrong.recycle();}
            missions(reader,out);
            Canvas edge=new Canvas(b);
            Paint ink=new Paint();
            ink.setColor(0xff000000);
            edge.drawRect(0,0,720,15,ink);
            edge.drawRect(0,1263,720,1280,ink);
            boolean recognized=GameViewport.daily(720,1280,(y,row)->b.getPixels(row,0,720,0,y,720,1))!=null;
            if (first!=null) edge.drawRect(125,640,516,830,ink);
            result(out,recognized && first!=null && first.same(RewardReader.read(b,reader,"claim_daily")),"暗边和背景变化 · 保留相同按钮");
            b.eraseColor(0xff000000);
            ink.setColor(0xffd75442);
            edge.drawRect(462,270,720,365,ink);
            result(out,GameViewport.daily(720,1280,(y,row)->b.getPixels(row,0,720,0,y,720,1))==null,"拦截仅有停止浮窗的黑屏");
            b.eraseColor(0xff000000);
            result(out,!visible(b),"拦截黑屏");
        } finally {b.recycle();}
    }
}
