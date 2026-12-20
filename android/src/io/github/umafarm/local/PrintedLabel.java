package io.github.umafarm.local;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import java.util.Locale;

/** Verify all glyphs in a complete dark label, including traditional characters missing from OCR.
 * Only fixed race and fragment names are eligible. Never used for prices, amounts or buttons.
 */
final class PrintedLabel {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect bounds=new Rect();
    private final String[] labels;
    PrintedLabel(String target,boolean races) {
        paint.setTextLocale(Locale.TAIWAN);
        paint.setColor(0xff483a2f);
        java.util.List<String> pool=new java.util.ArrayList<>();
        if (races) {
            pool.add("月光賞");
            pool.add("木星盃");
        }
        int k=target.indexOf('［');
        if (k>0 && target.endsWith("］") && target.length()<=32) {
            for (String s:new String[]{target,target.substring(k)+target.substring(0,k)}) {
                pool.add(s+"碎片");
                pool.add(s+"的碎片");
            }
        }
        labels=pool.toArray(new String[0]);
    }

    String match(int[] screen,int left,int top,int w,int h) {
        if (w<52 || h<16 || h>39) return "";
        String matched="";
        for (String name:labels) {
            paint.setTextSize(30);
            paint.getTextBounds(name,0,name.length(),bounds);
            if (bounds.isEmpty()) continue;
            float scale=w/(float)bounds.width();
            if (Math.abs(h-scale*bounds.height())>4) continue;
            int guess=Math.round(30*scale);
            for (int delta:new int[]{0,1,-1}) {
                paint.setTextSize(guess+delta);
                paint.getTextBounds(name,0,name.length(),bounds);
                if (Math.abs(bounds.width()-w)>5 || Math.abs(bounds.height()-h)>4) continue;
                if (agrees(screen,left,top,w,h,name)) {
                    if (!matched.isEmpty()) return "";
                    matched=name;
                    break;
                }
            }
        }
        return matched;
    }

    private boolean agrees(int[] screen,int left,int top,int w,int h,String name) {
        int bw=bounds.width()+8,bh=bounds.height()+8;
        Bitmap sample=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
        int[] data=new int[bw*bh];
        try {
            sample.eraseColor(0xfffcfcf9);
            new Canvas(sample).drawText(name,4-bounds.left,4-bounds.top,paint);
            sample.getPixels(data,0,bw,0,0,bw,bh);
        } finally {sample.recycle();}
        int l=bw,t=bh,r=-1,b=-1;
        for (int y=0;y<bh;y++) {
            int dark=0;
            for (int x=0;x<bw;x++) if ((data[y*bw+x]>>>8&255)<142) dark++;
            if (dark>=4) {t=Math.min(y,t);b=Math.max(y,b);}
        }
        for (int y=t;y<=b;y++) for (int x=0;x<bw;x++) if ((data[y*bw+x]>>>8&255)<142) {
            l=Math.min(l,x);r=Math.max(r,x);
        }
        if (Math.abs((r-l+1)-w)>3 || Math.abs((b-t+1)-h)>3) return false;
        int all=0,both=0;
        for (int i=0;i<name.length();i++) {
            int union=0,shared=0;
            for (int y=0;y<h;y++) {
                int y0=t+Math.round((b-t)*y/(float)(h-1));
                for (int x=i*w/name.length();x<(i+1)*w/name.length();x++) {
                    int x0=l+Math.round((r-l)*x/(float)(w-1));
                    boolean a=(data[y0*bw+x0]>>>8&255)<142;
                    boolean c=(screen[(top+y)*720+left+x]>>>8&255)<142;
                    if (a || c) union++;
                    if (a && c) shared++;
                }
            }
            // A similar suffix cannot compensate for a different character.
            if (union<10 || shared*100<union*56) return false;
            all+=union;both+=shared;
        }
        return both*100>=all*70;
    }
}
