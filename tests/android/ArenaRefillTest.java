package io.github.umafarm.local;

import java.util.HashMap;
import java.util.Map;
import static io.github.umafarm.local.ArenaRefill.*;

/** Synthetic colour samples and independent OCR responses. No screenshot or device required. */
public final class ArenaRefillTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError("arena refill evidence");
    }

    private static final class Panel implements FrameHealth.Pixels,DailyNavigation.Text {
        final Map<Integer,Integer> pixels=new HashMap<>();
        final Map<Integer,String> labels=new HashMap<>();
        void at(int x,int y,int rgb) {pixels.put(y*720+x,0xff000000|rgb);}
        void label(int x,int y,String s) {labels.put(y*720+x,s);}
        public int getPixel(int x,int y) {return pixels.getOrDefault(y*720+x,0xffffffff);}
        public String read(int x,int y,int right,int bottom) {return labels.getOrDefault(y*720+x,"");}
        Evidence inspect() throws Exception {return ArenaRefill.read(720,1280,this,this,this);}
        void bar(int x,int y,int gap,int count) {
            for (int i=0;i<5;i++) for(int k=-4;k<=4;k++)
                at(x+gap*i+k,y,i<count ? 0x3da7f3 : 0x504d5b);
        }
        void header(int y,int cx,int cy) {
            at(150,y+26,0x83ce0a);at(530,y+44,0x73c60b);at(601,y+22,0x86d10a);
            label(284,y+9,"回復RP");
            at(cx,cy-24,0xf78300);at(cx-24,cy+12,0xf78300);at(cx+12,cy-24,0x40ae55);
            at(cx,cy,0xf9e8e8);at(cx+12,cy+12,0xcf2e28);at(cx-12,cy+24,0xff8f05);
        }
        // A synthetic run of ink per character. Exercise the digit count independently of OCR.
        void number(int x,int y,String value,boolean blue) {
            for (int pad=2;pad<=6;pad++) label(x-pad,y-pad,value);
            for (int i=0;i<value.length();i++) for(int k=0;k<17;k++)
                for(int u=0;u<8;u++) at(x+12*i+u,y+k,blue ? 0x318def : 0x794016);
        }
    }

    private static Panel list(String value) {
        Panel b=new Panel();
        b.header(32,89,323);
        b.at(575,349,0x625d7d);b.at(640,349,0x625d7d);
        b.at(278,1218,0x625d7d);b.at(434,1218,0x625d7d);
        b.label(148,271,"胡蘿蔔果凍(小)");b.label(165,313,"持有數");
        b.label(160,346,"RP回復量");b.label(260,343,"1");
        b.label(577,305,"使用");b.label(314,1160,"關閉");
        b.number(276,319,value,false);
        return b;
    }

    private static Panel confirm(int old,int next) {
        Panel b=new Panel();
        b.header(296,360,427);
        b.bar(287,654,37,1);
        b.at(419,764,0xae8d74);b.at(199,645,0x794016);b.at(523,644,0x794016);
        b.at(87,954,0x625d7d);b.at(315,954,0x625d7d);
        b.at(400,913,0x8cd309);b.at(629,908,0x8ccf03);b.at(448,946,0x61bd0d);
        b.label(250,481,"胡蘿蔔果凍(小)");b.label(260,548,"使用之後RP會回復1。");
        b.label(409,618,"1/5");b.label(145,747,"持有數");b.label(156,899,"取消");b.label(481,899,"OK");
        b.number(330,755,""+old,false);b.number(540,755,""+next,true);
        return b;
    }

    private static Panel done(int old,int next) {
        Panel b=new Panel();
        b.header(380,360,548);
        b.bar(253,719,31,0);b.bar(444,719,31,1);
        b.at(409,712,0xae8d74);b.at(409,751,0xae8d74);
        b.at(263,870,0x625d7d);b.at(440,870,0x625d7d);
        b.label(195,615,"已使用1個胡蘿蔔果凍(小)");b.label(290,645,"回復1點RP");
        b.label(348,683,"0/5");b.label(538,682,"1/5");b.label(145,736,"持有數");
        b.label(313,814,"關閉");
        b.number(312,742,""+old,false);b.number(528,742,""+next,true);
        return b;
    }

    private static void lobby() throws Exception {
        Panel b=new Panel();
        b.bar(414,66,31,0);
        b.at(568,50,0x9fdd18);b.at(588,50,0x90d618);b.at(586,66,0x97da0b);
        b.at(578,52,0xfcfff7);b.at(573,59,0xe7ffcf);b.at(582,59,0xe7ffcf);
        b.at(578,73,0x447216);b.label(399,30,"RP");b.label(520,32,"0/5");
        check(!emptyBar(720,1280,b,b));
        b.label(18,161,"隊伍競技場");b.label(296,824,"隊伍競賽");
        check(emptyBar(720,1280,b,b));
        b.label(520,32,"1/5");check(!emptyBar(720,1280,b,b));
        b.label(520,32,"0/5");b.bar(414,66,31,1);check(!emptyBar(720,1280,b,b));
    }

    private static void margins() throws Exception {
        Panel receipt=done(860,859);
        receipt.label(312-6,742-6,"");
        Evidence a=receipt.inspect();
        check(a!=null && a.type==RECEIPT && a.before==860 && a.after==859);
        Panel other=done(854,853);
        other.label(528-3,742-3,"");
        check(other.inspect().after==853);
        Panel b=confirm(835,834);
        b.label(540-3,755-3,"");
        b.label(540-6,755-6,"");
        check(b.inspect().after==834);
        // A conflicting secondary crop vetoes a match even if the other model agrees.
        DailyNavigation.Text conflict=(x,y,r,d)->x==536 && y==751 ? "833" : b.read(x,y,r,d);
        check(ArenaRefill.read(720,1280,b,conflict,b)==null);
        check(ArenaRefill.read(720,1280,b,b,conflict)==null);
        DailyNavigation.Text sparse=(x,y,r,d)->x==535 && y==750 ? "" : b.read(x,y,r,d);
        check(ArenaRefill.read(720,1280,b,sparse,b)==null);
        check(ArenaRefill.read(720,1280,b,b,sparse)==null);
        b.label(540-6,755-6,"834");
        b.label(540-3,755-3,"833");
        check(b.inspect()==null);
    }

    public static void main(String[] args) throws Exception {
        lobby();
        margins();
        for (int n:new int[]{1023,1000,999,100,10,1}) {
            Evidence row=list(n>=1000 ? "1,"+String.valueOf(n).substring(1) : ""+n).inspect();
            Evidence choice=confirm(n,n-1).inspect(),receipt=done(n,n-1).inspect();
            check(row!=null && row.type==LIST && row.x==610 && row.y==321 && row.before==n && row.after==-1);
            check(choice!=null && choice.type==CONFIRM && choice.x==518 && choice.y==918 && choice.follows(row));
            check(receipt!=null && receipt.type==RECEIPT && receipt.x==360 && receipt.y==834 &&
                    receipt.before==n && receipt.after==n-1 && receipt.follows(choice));
            check(!choice.follows(null) && !receipt.follows(row) && !receipt.follows(receipt));
        }
        check(!confirm(999,998).inspect().follows(list("1,000").inspect()));
        check(!done(999,998).inspect().follows(confirm(1000,999).inspect()));
        check(list("0").inspect()==null && list("1,00").inspect()==null && list("1000").inspect()==null);
        check(confirm(1000,998).inspect()==null && done(901,901).inspect()==null);
        for (String rejected:new String[]{"寶石","胡蘿蔔果凍(大)","胡果凍(小)",""}) {
            Panel b=list("999");b.label(148,271,rejected);check(b.inspect()==null);
            b=confirm(999,998);b.label(250,481,rejected);check(b.inspect()==null);
        }
        Panel b=list("999");b.at(101,335,0xffffff);check(b.inspect()==null);
        b=list("999");b.label(260,343,"5");check(b.inspect()==null);
        b=confirm(9,8);b.label(156,899,"");check(b.inspect()==null);
        b=confirm(9,8);b.at(400,913,0x909090);check(b.inspect()==null);
        b=confirm(9,8);b.label(481,899,"購買");check(b.inspect()==null);
        b=confirm(9,8);b.label(409,618,"2/5");check(b.inspect()==null);
        b=confirm(9,8);b.bar(287,654,37,2);check(b.inspect()==null);
        b=confirm(9,8);b.label(324,749,"8");check(b.inspect()==null);
        b=confirm(9,8);b.number(570,755,"1",true);check(b.inspect()==null);
        b=confirm(1009,1008);
        for (int x=350;x<366;x++) {
            b.at(x,763,0xcabf9f);
            b.at(x+210,763,0x7dbcef);
        }
        Evidence joined=b.inspect();
        check(joined!=null && joined.before==1009 && joined.after==1008);
        b.label(324,749,"109");check(b.inspect()==null);
        b.label(324,749,"1009");
        for(int x=350;x<366;x++) b.at(x,763,0x794016);
        check(b.inspect()==null);
        b=done(9,8);b.label(348,683,"1/5");check(b.inspect()==null);
        b=done(9,8);b.bar(444,719,31,0);check(b.inspect()==null);
        b=done(9,8);b.label(195,615,"已使用1個寶石");check(b.inspect()==null);
        check(ArenaRefill.read(1280,720,b,b,b)==null);
        System.out.println("Arena RP small-item panels and inventory checks OK");
    }
}
