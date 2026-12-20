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
                state.setText("示例检查结果");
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
                result(out,first!=null && first.same(RewardReader.read(other,reader,"claim_daily")),"每日领取按钮 · 仅定位");
                result(out,RewardReader.read(other,reader,"claim_mail")==null,"拦截错误的领奖页");
            } finally {other.recycle();}
            String[][] more={{"任務","限定","claim_limited","限定任务"},{"任務","活動","claim_event","活动奖励"},
                    {"禮物盒","","claim_mail","邮箱礼物"}};
            for (String[] type : more) {
                Bitmap page=sample(type[0],type[1],"全部領取");
                try {
                    StringBuilder labels=new StringBuilder();
                    boolean found=RewardReader.read(page,reader,type[2],labels)!=null;
                    result(out,found,type[3]+" · 仅定位"+(found ? "" : "　样例读数 "+labels));
                }
                finally {page.recycle();}
            }
            Bitmap purchase=sample("任務","每日","全部兌換");
            try {result(out,RewardReader.read(purchase,reader,"claim_daily")==null,"拦截兑换按钮");}
            finally {purchase.recycle();}
            b.eraseColor(0xff000000);
            result(out,!visible(b),"拦截黑屏");
        } finally {b.recycle();}
    }
}
