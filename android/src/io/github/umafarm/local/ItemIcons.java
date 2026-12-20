package io.github.umafarm.local;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.BitmapDrawable;
import android.util.LruCache;
import android.widget.*;
import android.view.Gravity;
import java.util.List;
import java.util.function.IntConsumer;
import static io.github.umafarm.local.MainActivity.*;

final class ItemIcons {
    private static final LruCache<Integer,Bitmap> cache=new LruCache<>(50);
    private static final java.util.Set<Integer> missing=new java.util.HashSet<>();
    private ItemIcons() {}

    static Drawable get(MainActivity host,int id,int dp) {
        Bitmap image=cache.get(id);
        if (image==null && !missing.contains(id) && id>0) {
            try (java.io.InputStream input=host.getAssets().open("items/"+id+".png")) {
                image=BitmapFactory.decodeStream(input);
            } catch (java.io.IOException ignored) {}
            if (image==null) missing.add(id);
            else cache.put(id,image);
        }
        if (image==null) {
            int s=id==1 ? 5 : id==4 ? 10 : id==7 ? 11 : id==10 ? 12 : id==13 ? 13 : id==44 ?
                    2 : id==35 || id==34 ? 1 : id==32 ? 7 : 16;
            return MarkLegend.symbol(host,s,dp);
        }
        BitmapDrawable icon=new BitmapDrawable(host.getResources(),image);
        icon.setBounds(0,0,host.dp(dp),host.dp(dp));
        return icon;
    }

    static void decorate(MainActivity host,TextView view,int id,int size) {
        view.setCompoundDrawablesRelative(get(host,id,size),null,null,null);
        view.setCompoundDrawablePadding(host.dp(10));
        view.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        view.setAllCaps(false);
    }

    static void choose(MainActivity host,String title,List<String> labels,int[] ids,IntConsumer callback) {
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(1);
        list.setPadding(host.dp(15),0,host.dp(15),host.dp(12));
        scroll.addView(list);
        AlertDialog d=new AlertDialog.Builder(host).setTitle(title).setView(scroll).setNegativeButton("返回",null).show();
        for (int i=0;i<labels.size();i++) {
            int index=i;
            String label=labels.get(i);
            int icon=ids==null ? TourPlan.icon(label) : ids[i];
            Button row=host.button(label,icon==0 ? WHITE : INK,icon==0 ? GREEN : 0xffeff6f4,v->{
                d.dismiss();callback.accept(index);
            });
            if (icon>0) decorate(host,row,icon,38);
            list.addView(row,host.full(6));
        }
    }
}
