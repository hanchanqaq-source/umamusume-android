package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.*;
import static io.github.umafarm.local.MainActivity.*;

final class SaleDialog {
    static int policy(SharedPreferences prefs) {
        return SaleItems.policy(prefs.getBoolean("shopAllCoins",false),prefs.getInt("shopOnly",0));
    }
    static int[][] icons(android.content.Context c) {
        int[][] pixels=new int[SaleItems.ICONS.length][];
        for (int i=2;i<=9;i++) {
            try (java.io.InputStream input=c.getAssets().open("items/"+SaleItems.ICONS[i]+".png")) {
                Bitmap original=BitmapFactory.decodeStream(input);
                if (original==null) continue;
                Bitmap tile=Bitmap.createScaledBitmap(original,96,96,true);
                int[] p=new int[96*96];
                tile.getPixels(p,0,96,0,0,96,96);
                pixels[i]=p;
                if (original!=tile) original.recycle();
                tile.recycle();
            } catch (java.io.IOException missing) { /* unavailable items cannot be selected by image */ }
        }
        return pixels;
    }
    private static android.graphics.drawable.Drawable shard(MainActivity host,int number) {
        android.graphics.drawable.GradientDrawable ticket=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xffffe0ef,0xffd8ebff});
        ticket.setCornerRadius(host.dp(6));
        ticket.setStroke(host.dp(1),0xff95739b);
        Bitmap b=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas=new android.graphics.Canvas(b);
        ticket.setBounds(0,0,96,96);ticket.draw(canvas);
        android.graphics.Path path=new android.graphics.Path();
        for (int i=0;i<10;i++) {
            double a=(i*.2-.5)*Math.PI;
            float r=i%2==0 ? 43 : 29;
            float x=48+(float)Math.cos(a)*r,y=49+(float)Math.sin(a)*r;
            if (i==0) path.moveTo(x,y);else path.lineTo(x,y);
        }
        path.close();
        android.graphics.Paint pen=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        pen.setColor(0xff80528e);canvas.drawPath(path,pen);
        pen.setTextSize(38);pen.setFakeBoldText(true);pen.setColor(WHITE);
        pen.setTextAlign(android.graphics.Paint.Align.CENTER);
        canvas.drawText(String.valueOf(number),48,62,pen);
        android.graphics.drawable.BitmapDrawable icon=new android.graphics.drawable.BitmapDrawable(host.getResources(),b);
        icon.setBounds(0,0,host.dp(30),host.dp(30));
        return icon;
    }
    static void show(MainActivity host) {
        SharedPreferences p=host.getSharedPreferences("plan",0);
        int existing=policy(p);
        int[] mask={existing==SaleItems.ALL ? 0 : existing};
        boolean[] all={existing==SaleItems.ALL};
        LinearLayout root=new LinearLayout(host);
        root.setOrientation(1);
        root.setPadding(host.dp(14),host.dp(5),host.dp(14),0);
        Button buy=host.button("",INK,PALE,null);
        ItemIcons.decorate(host,buy,59,32);
        root.addView(buy,host.full(0));
        TextView note=host.label(root,"",14,MUTED,false,8);
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(1);
        scroll.addView(list);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,host.dp(394),1));
        Button[] rows=new Button[SaleItems.LABELS.length];
        Runnable refresh=()->{
            buy.setText("全部购买  ·  ALL IN"+(all[0] ? "   ✓" : ""));
            buy.setSelected(all[0]);
            buy.setTextColor(all[0] ? WHITE : GREEN);
            buy.setBackground(host.shape(all[0] ? GREEN : PALE,12));
            note.setText(all[0] ? "自动全选整店，包括屏外商品。可能花完普通金币，每天最多 3 次。点下方商品切回按需选购。" :
                    "按需选购 · 已选 "+Integer.bitCount(mask[0])+" 项。自己滑动列表，助手勾选能认出的可见商品，最后由你结账。");
            for (int i=0;i<rows.length;i++) {
                boolean selected=!all[0] && SaleItems.includes(mask[0],i);
                rows[i].setText(SaleItems.LABELS[i]+(selected ? "  ✓" : ""));
                rows[i].setSelected(selected);
                rows[i].setTextColor(selected ? WHITE : INK);
                rows[i].setBackground(host.shape(selected ? GREEN : 0xffeff5f2,12));
            }
        };
        buy.setOnClickListener(v->{all[0]=!all[0];refresh.run();});
        for (int i=0;i<rows.length;i++) {
            int id=i;
            if (i==0 || i==2 || i==5) host.label(list,i==0 ? "随机碎片 · 按本次货架位置" : i==2 ? "常用道具" : "强化材料",14,GREEN,true,10);
            Button row=rows[i]=host.button("",INK,PALE,v->{
                if (all[0]) {all[0]=false;mask[0]=0;}
                mask[0]^=1<<id;
                refresh.run();
            });
            row.setTextSize(14);
            if (i>1) ItemIcons.decorate(host,row,SaleItems.ICONS[i],30);
            else {
                row.setCompoundDrawablesRelative(shard(host,i+1),null,null,null);
                row.setCompoundDrawablePadding(host.dp(10));
                row.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);
            }
            list.addView(row,host.full(5));
        }
        refresh.run();
        AlertDialog d=new AlertDialog.Builder(host).setTitle("限时特卖 · 只用普通金币").setView(root)
                .setNeutralButton("清空",null).setNegativeButton("取消",null)
                .setPositiveButton("保存",(dialog,w)->{
                    if (!host.canEditScenario()) return;
                    int bit=1<<DailyChecklist.SHOP,jobs=host.jobsEditor.read().mask;
                    boolean on=all[0] || mask[0]!=0;
                    p.edit().putBoolean("shopAllCoins",all[0]).putInt("shopOnly",all[0] ? 0 : mask[0])
                            .putInt("jobs",on ? jobs|bit : jobs&~bit).apply();
                    host.render();
                }).show();
        d.getButton(-3).setOnClickListener(v->{all[0]=false;mask[0]=0;refresh.run();});
    }
}
