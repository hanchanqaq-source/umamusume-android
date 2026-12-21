package io.github.umafarm.local;

import android.graphics.Bitmap;

/** Taiwanese mission overview and detail pages. A card is only a local suggestion. */
final class MissionCards {
    private static boolean title(Bitmap b,Ocr o) throws Exception {
        return b.getWidth()==720 && b.getHeight()==1280 && (b.getPixel(150,28)&0xffffff)==0x615c7d &&
                RewardPolicy.canonical(o.readEvent(b,17,13,72,46)).equals("任務") &&
                o.readEvent(b,45,1063,114,1099).equals("返回");
    }
    private static boolean green(Bitmap b,int x,int y) {
        int c=b.getPixel(x,y);
        return (c>>8&255)>181 && (c&255)<40 && (c>>16&255)<178;
    }
    static int tab(Bitmap b,Ocr o) throws Exception {
        if (!title(b,o) || !o.readEvent(b,237,468,307,500).equals("主要") ||
                !o.readEvent(b,584,470,649,501).equals("限定")) return -1;
        boolean limited=green(b,548,477) && green(b,551,492);
        boolean daily=green(b,39,477) && green(b,42,492);
        return limited==daily ? -1 : limited ? 1 : o.readEvent(b,72,468,134,501).equals("每日") ? 0 : -1;
    }
    static boolean detail(Bitmap b,Ocr o) throws Exception {
        return b.getWidth()==720 && b.getHeight()==1280 && (b.getPixel(160,1004)&0xffffff)==0x4ac84a &&
                title(b,o) && o.readEvent(b,400,233,712,268).matches("[0-9]{2}/[0-9]{4}:[0-9]{2}[~～][0-9]{2}/[0-9]{4}:[0-9]{2}");
    }
    static RewardPolicy.Frame claim(Bitmap b,Ocr o,int index) throws Exception {
        if (index!=0 && index!=1 || tab(b,o)!=index || !green(b,240,1093) || !green(b,480,1083) ||
                !RewardPolicy.canonical(o.readEvent(b,353,1064,418,1103)).equals("領取")) return null;
        // White letter profile of the complete 一併領取 control. A disabled button has no white strokes.
        int[] profile={12,30,24,92,102,91,81,128,115,115,150,74};
        int[] rgb=new int[120*30];
        b.getPixels(rgb,0,120,296,1068,120,30);
        for(int i=0;i<rgb.length;i++) {
            int c=rgb[i];
            if ((c>>16&255)>210 && (c>>8&255)>210 && (c&255)>210) profile[i%120/10]--;
        }
        for(int n:profile) if(Math.abs(n)>6) return null;
        return RewardPolicy.verify(RewardPolicy.MODES[index],"任務",index==1 ? "限定" : "每日","一併領取",360,1081);
    }

    private static String line(Bitmap b,Ocr o,int[] rgb,int x1,int x2,int y) throws Exception {
        int l=x2,r=x1;
        for (int v=y-11;v<=y+10;v++) for (int x=x1;x<x2;x++) {
            int c=rgb[v*720+x],g=c>>8&255;
            if (g<131 && (c>>16&255)>g+32 && (c&255)<90) {l=Math.min(l,x);r=Math.max(r,x);}
        }
        if (r-l<9) return "";
        for(int p:new int[]{5,3,7}) {
            String s=o.readEvent(b,l-p,y-16,r+p+1,y+16);
            if(!s.isEmpty()) return s;
        }
        return "";
    }
    private static int bar(int c) {
        int r=c>>16&255,g=c>>8&255,b=c&255;
        if (r>=173 && r<207 && g>=220 && g<250 && b<85) return 1;
        return Math.abs(r-100)<10 && Math.abs(g-100)<10 && Math.abs(b-100)<10 ? 0 : -1;
    }
    static String read(Bitmap b,Ocr o,boolean overview,boolean special) throws Exception {
        return rows(b,o,overview,special).text();
    }
    static MissionRoute.Page scan(Bitmap b,Ocr o,boolean special) throws Exception {
        int index=tab(b,o);
        if (index==0) return new MissionRoute.Page(0);
        if (index==1) return rows(b,o,true,special);
        return detail(b,o) ? rows(b,o,false,special) : null;
    }

    // The disclosure arrow is aligned to the card, independent of list scroll.
    private static int arrow(int[] rgb,int y) {
        int n=0;
        for(int v=y-11;v<=y+11;v++) for (int x=660;x<=675;x++) {
            int c=rgb[v*720+x];
            if (Math.abs((c>>16&255)-98)<16 && Math.abs((c>>8&255)-93)<16 && Math.abs((c&255)-125)<16) n++;
        }
        return n>=125 && n<=190 ? y : 0;
    }

    private static MissionRoute.Page rows(Bitmap b,Ocr o,boolean overview,boolean special) throws Exception {
        int left=overview?270:162,right=overview?650:534,top=overview?515:470,bottom=overview?1026:982;
        int[] pixels=new int[720*1280];
        b.getPixels(pixels,0,720,0,0,720,1280);
        MissionRoute.Page rows=new MissionRoute.Page(overview?1:3);
        int first=-1;
        for(int v=top;v<bottom;v++) {
            int good=0;
            for(int x=left;x<right;x+=5) if(bar(pixels[720*v+x])>=0) good++;
            if(good>=(right-left)*93/500) {if(first<0) first=v;continue;}
            int y=(first+v)/2,h=v-first;first=-1;
            if(h<4 || h>12 || y<top+67 || y+36>=bottom) continue;
            int filled=0;
            for(int x=left;x<right;x++) if(bar(pixels[720*y+x])==1) filled++;
            String progress=line(b,o,pixels,left,right,y+23);
            if(!MissionBook.progress(progress,filled,right-left)) continue;
            String upper=line(b,o,pixels,left-6,right,y-52);
            String lower=line(b,o,pixels,left-6,right,y-24);
            String label=MissionBook.caption(upper,lower,overview);
            if (label.length()>=4 && (special || !DailyText.sensitive(label))) rows.add(label+"  "+progress,overview ? arrow(pixels,y-18) : 0);
        }
        return rows;
    }
}
