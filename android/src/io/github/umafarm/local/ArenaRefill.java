package io.github.umafarm.local;

import static io.github.umafarm.local.ArenaAnchors.near;
import io.github.umafarm.local.FrameHealth.Pixels;
import io.github.umafarm.local.DailyNavigation.Text;

/** Evidence only. The caller must bind each panel to a live, authorized, zero-RP arena round. */
final class ArenaRefill {
    private ArenaRefill() {}
    static final int LIST=1, CONFIRM=2, RECEIPT=3;
    private static final String SMALL="胡蘿蔔果凍(小)";

    static final class Evidence {
        final int type,x,y,before,after;
        private Evidence(int type,int x,int y,int before,int after) {
            this.type=type;
            this.x=x;
            this.y=y;
            this.before=before;
            this.after=after;
        }
        boolean follows(Evidence previous) {
            if (previous==null || previous.before!=before) return false;
            return type==CONFIRM && previous.type==LIST ||
                    type==RECEIPT && previous.type==CONFIRM && previous.after==after;
        }
    }

    private static boolean at(Pixels p,int x,int y,int rgb) {
        return near(p.getPixel(x,y),rgb,18);
    }

    private static boolean gauge(Pixels p,int x,int y,int gap,int filled) {
        for (int i=0;i<5;i++) for (int offset=-4;offset<=4;offset+=4)
            if (!at(p,x+i*gap+offset,y,i<filled ? 0x3da7f3 : 0x504d5b)) return false;
        return true;
    }

    // Additional evidence for an already identified arena lobby, never a stand-alone navigation rule.
    static boolean emptyBar(int w,int h,Pixels p,Text caption) throws Exception {
        return w==720 && h==1280 && p!=null && caption!=null && gauge(p,414,66,31,0) &&
                at(p,568,50,0x9fdd18) && at(p,588,50,0x90d618) && at(p,586,66,0x97da0b) &&
                at(p,578,52,0xfcfff7) && at(p,573,59,0xe7ffcf) && at(p,582,59,0xe7ffcf) &&
                at(p,578,73,0x447216) && "隊伍競技場".equals(caption.read(18,161,136,192)) &&
                "隊伍競賽".equals(caption.read(296,824,423,864)) && "RP".equals(caption.read(399,30,434,59)) &&
                "0/5".equals(caption.read(520,32,558,58));
    }

    private static boolean header(Pixels p,Text caption,int y) throws Exception {
        return at(p,150,y+26,0x83ce0a) && at(p,530,y+44,0x73c60b) &&
                at(p,601,y+22,0x86d10a) && at(p,245,y+67,0xfafafa) &&
                "回復RP".equals(caption.read(284,y+9,430,y+56));
    }

    // Both green cap and orange bottle, white wrapper and red label. Never identify by slot alone.
    private static boolean bottle(Pixels p,int x,int y) {
        return at(p,x,y-24,0xf78300) && at(p,x-24,y+12,0xf78300) &&
                near(p.getPixel(x+12,y-24),0x40ae55,26) && at(p,x,y,0xf9e8e8) &&
                at(p,x+12,y+12,0xcf2e28) && near(p.getPixel(x-12,y+24),0xff8f05,18);
    }

    // Only a missing reading may trigger this retry. Change the margin, never the ink bounds.
    // Require three readings per model and reject any conflicting nonempty observation.
    private static String consensus(Text model,int originalPad,String first,int l,int t,int r,int b)
            throws Exception {
        String value=first;
        int count=first.isEmpty() ? 0 : 1;
        for (int pad=2;pad<=6;pad++) {
            if (pad==originalPad) continue;
            String s=model.read(l-pad,t-pad,r+pad,b+pad);
            if (s==null) return "";
            if (s.isEmpty()) continue;
            if (!value.isEmpty() && !value.equals(s)) return "";
            value=s;
            count++;
        }
        return count>=3 ? value : "";
    }

    // Bound the actual digits before running both local models. Reject clipped digits, wrong
    // counter colours, merged glyphs, malformed thousands separators and contradictory reads.
    private static int stock(Pixels p,Text event,Text caption,int left,int top,int right,int bottom,
                             boolean blue,boolean list) throws Exception {
        int l=right,t=bottom,r=left,b=top,columns=0;
        boolean ink=false;
        for (int x=left;x<right;x++) {
            boolean found=false;
            for (int y=top;y<bottom;y++) {
                int rgb=p.getPixel(x,y);
                int green=rgb>>8&255;
                if (green>=205) continue;
                int diff=(rgb>>16&255)-(rgb&255);
                if (blue ? diff>-45 : diff<15) return -1;
                l=Math.min(l,x);
                t=Math.min(t,y);
                r=x+1;
                b=Math.max(b,y+1);
                // The antialiased edges of adjacent zeros can touch. Count only their darker
                // cores, but keep every edge pixel for colour checks and both full OCR crops.
                if (green<(blue ? 175 : 150)) found=true;
            }
            if (found && !ink) columns++;
            ink=found;
        }
        if (columns<1 || columns>6 || b-t<15 || b-t>(list ? 23 : 19) ||
                l-left<4 || t-top<4 || right-r<4 || bottom-b<4) return -1;
        String a=caption.read(l-3,t-3,r+3,b+3),v=event.read(l-6,t-6,r+6,b+6);
        if (a==null || v==null) return -1;
        if (a.isEmpty() || v.isEmpty()) {
            a=consensus(caption,3,a,l,t,r,b);
            v=consensus(event,6,v,l,t,r,b);
        }
        if (!a.equals(v) || a.length()!=columns ||
                !a.matches(list ? "[1-9][0-9]{0,2}|[1-9][0-9]?,[0-9]{3}" : "0|[1-9][0-9]{0,4}")) return -1;
        return Integer.parseInt(a.replace(",",""));
    }

    private static boolean smallRow(Pixels p,Text c) throws Exception {
        if (!bottle(p,89,323) || !at(p,576,309,0xfaf9fc) || !at(p,648,333,0xf5f4f7) ||
                !at(p,575,349,0x625d7d) || !at(p,640,349,0x625d7d) ||
                !at(p,278,1218,0x625d7d) || !at(p,434,1218,0x625d7d)) return false;
        // The reader for "1" must not be the prefix of a larger quantity.
        for (int y=345;y<374;y++) for (int x=288;x<386;x++)
            if ((p.getPixel(x,y)>>8&255)<205) return false;
        return SMALL.equals(c.read(148,271,348,303)) && "持有數".equals(c.read(165,313,242,342)) &&
                "RP回復量".equals(c.read(160,346,251,373)) && "1".equals(c.read(260,343,288,374)) &&
                "使用".equals(c.read(577,305,639,336)) && "關閉".equals(c.read(314,1160,410,1204));
    }

    private static boolean oneSelected(Pixels p,Text c) throws Exception {
        return bottle(p,360,427) && gauge(p,287,654,37,1) && at(p,419,764,0xae8d74) &&
                at(p,199,645,0x794016) && at(p,523,644,0x794016) &&
                at(p,87,954,0x625d7d) && at(p,315,954,0x625d7d) && at(p,81,914,0xf4f3f7) &&
                at(p,400,913,0x8cd309) && at(p,629,908,0x8ccf03) && at(p,448,946,0x61bd0d) &&
                SMALL.equals(c.read(250,481,454,513)) &&
                "使用之後RP會回復1。".equals(c.read(260,548,459,577)) &&
                "1/5".equals(c.read(409,618,463,645)) && "持有數".equals(c.read(145,747,225,781)) &&
                "取消".equals(c.read(156,899,249,938)) && "OK".equals(c.read(481,899,559,938));
    }

    private static boolean restored(Pixels p,Text c) throws Exception {
        return bottle(p,360,548) && gauge(p,253,719,31,0) && gauge(p,444,719,31,1) &&
                at(p,409,712,0xae8d74) && at(p,409,751,0xae8d74) &&
                at(p,263,870,0x625d7d) && at(p,440,870,0x625d7d) && at(p,247,837,0xf0eff4) &&
                ("已使用1個"+SMALL).equals(c.read(195,615,517,649)) &&
                "回復1點RP".equals(c.read(290,645,437,679)) &&
                "0/5".equals(c.read(348,683,400,710)) && "1/5".equals(c.read(538,682,590,710)) &&
                "持有數".equals(c.read(145,736,224,767)) && "關閉".equals(c.read(313,814,407,854));
    }

    static Evidence read(int width,int height,Pixels p,Text event,Text caption) throws Exception {
        if (width!=720 || height!=1280 || p==null || event==null || caption==null) return null;
        if (header(p,caption,296)) {
            if (!oneSelected(p,caption)) return null;
            int before=stock(p,event,caption,271,741,409,789,false,false);
            int after=stock(p,event,caption,469,741,635,789,true,false);
            return before>0 && after==before-1 ? new Evidence(CONFIRM,518,918,before,after) : null;
        }
        if (header(p,caption,380)) {
            if (!restored(p,caption)) return null;
            int before=stock(p,event,caption,260,736,400,770,false,false);
            int after=stock(p,event,caption,471,736,620,770,true,false);
            return before>0 && after==before-1 ? new Evidence(RECEIPT,360,834,before,after) : null;
        }
        if (header(p,caption,32) && smallRow(p,caption)) {
            int count=stock(p,event,caption,261,309,398,346,false,true);
            if (count>0) return new Evidence(LIST,610,321,count,-1);
        }
        return null;
    }
}
