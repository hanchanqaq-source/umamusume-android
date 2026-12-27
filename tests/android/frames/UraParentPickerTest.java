package io.github.umafarm.local;

import java.io.StringReader;

/** Artificial colours and OCR transcripts. No game artwork or account roster. */
final class UraParentPickerTest {
    private static final int BOARD=0,LIST=1,DETAIL=2;
    private static final int BLUE=0x23b2f6,PINK=0xff6fb3,GREEN=0x76c70c;
    private static void check(boolean v,String msg) {if(!v)throw new AssertionError(msg);}
    private static HallBook book()throws Exception {
        StringBuilder data=new StringBuilder();
        for(int i=1;i<=4;i++) {
            String tag=i==1?"3力":i==2?"3耐":"1智";
            String family=i==1?"9力":i==2?"9耐":"3智";
            String hint=i==1?"一哩直線○":i==2?"彎道靈巧○":"";
            data.append("00"+i+"\t样本"+i+"\t版本"+i+"\t"+(40000+i)+"\tAGGAGGGAEG\t\t"+
                    tag+"\t"+family+"\t"+hint+"\t无标记\n");
        }
        return HallBook.read(new StringReader(data.toString()));
    }
    private static final class Scene extends UraFrame {
        int page,slot,applied,offset=-19;
        boolean filtered,rental,selected,wrongScore,dim,conceal,wrongBody,oneCorner,wrongVersion;
        int blueStart() {return offset==0?613:595;}
        static int art(int n,boolean left) {
            return left?0xe8edf4:new int[]{0x111111,0x017f20,0x804020,0x6068fa}[n];
        }
        @Override int pixel(int x,int y) {
            check(x>=0 && x<720 && y>=0 && y<1280,"outside");
            return 0xff000000|rgb(x,y);
        }
        int rgb(int x,int y) {
            if(page==DETAIL) {
                if(x==43 && y==50 || x==288 && y==549)return GREEN;
                if(x==112 && y>=blueStart() && y<blueStart()+24)return GREEN;
                int q=y-offset;
                if(x==312 && q==668)return 0x40bcf7;
                if(x==609 && q==665)return 0xff83b8;
                if(q>=695 && q<702)return 0xffcb21;
                if(q==738 && x==348)return GREEN;
                if(q==738 && x==434)return 0xb5c0e8;
                return 0;
            }
            if(y<=192 && x>=528 && x<=567) {
                int dx=x*2-1095,dy=y*2-345,d=dx*dx+dy*dy;
                return d>=24*24 && d<=28*28?0xf52424:0xffdb33;
            }
            if(y==1070 && x==250)return GREEN;
            if(page==BOARD) {
                if(x==38 && y==690)return BLUE;
                if(x==377 && y==695)return PINK;
                if(y>=832 && y<=834)return 0xffcb11;
                if(y>=744 && y<808) {
                    int side=x<340?0:1;
                    return art(applied>side?side+1:3,x<95+340*side);
                }
                return 0;
            }
            if(y==655 && x==31 || y==664 && x==314)return rental?0xffffff:GREEN;
            if(x==439 && y==658)return rental?GREEN:0xf4f4f8;
            if(x==8 || x==711)return slot==0?BLUE:PINK;
            if(x==695 && y>=706 && y<=1005)return y<730?0x7d788e:0xd3d1db;
            for(int col=1;col<=4;col++) {
                int dx=x-87-col*134;
                if(Math.abs(dx)>67)continue;
                boolean wanted=col==slot+1;
                boolean grey=dim && wanted;
                if(y>=838 && y<=850) {
                    if(Math.abs(dx)<22 && dx%2==0)return grey?0x482919:0x80461b;
                    return grey?0xb0adb2:0xfefefe;
                }
                if(y>=728 && y<=807 && Math.abs(dx)<=40)return art(Math.min(col,3),dx<0);
                if(selected && wanted && Math.abs(dx)>45 && y>=810 && y<829 && (!oneCorner || dx>0))
                    return 0xafea21;
            }
            return 0;
        }
        @Override String text(int x,int y,int r,int b) {
            if(page==DETAIL) {
                if(x==255 && y==41)return "賽馬娘詳情";
                if(x==289 && y==1151)return "關閉";
                if(x==79 && y==261)return Integer.toString(40001+slot);
                if(y==138)return "样本"+(slot+1);
                if(y==108)return wrongVersion?"版本0":"版本"+(slot+1);
                if(y==533)return "繼承";
                if(y==611+offset)return "因子";
                if(y==663+offset)return slot==0?"力量":"持久力";
                if(y==725+offset && !conceal)return slot==0?"一哩直線":"彎道靈巧";
                return "";
            }
            if(y==148 || y==153)return "選擇繼承賽馬娘";
            if(page==BOARD) {
                if(y==683)return x==36?"第1人":"第2人";
                if(y==1050)return "繼續";
                if(y==852)return "變更";
                if(y==812)return wrongBody?"智力":x<340?"力量":"持久力";
                return "";
            }
            if(y==632)return "賽馬娘";
            if(y==637)return "租借";
            if(y==1054)return "返回";
            if(y==1055)return "決定";
            if(y==974)return x==22?"顯示因子OFF":filtered?"篩選:ON":"篩選:OFF";
            if(y==978)return "登錄日期";
            if(y==981)return "升序";
            if(y==832 && x>=168)return Integer.toString(40000+(x-34)/134);
            return "";
        }
        @Override String alt(int x,int y,int r,int b) {
            if(page==LIST && wrongScore)return "43,333";
            return text(x,y,r,b);
        }
    }

    private static void expect(UraParents p,Scene f,int kind,int x,int y) throws Exception {
        f.now+=500;
        UraStep s=p.read(f);
        if(kind==0) {check(s==null,"did not release");return;}
        check(s!=null && !s.submit && s.kind==kind && (kind!=UraStep.TAP || s.x==x && s.y==y),
                f.slot+"/"+f.page+" want "+kind+" "+x+" "+(s==null?"none":s.kind+" "+s.msg));
        if(kind==UraStep.TAP && y==774 && f.page==LIST && !f.selected)
            check(s.duration==850 || s.duration==95,"tap timing");
    }
    private static void waitOnce(UraParents p,Scene f)throws Exception {expect(p,f,UraStep.WAIT,0,0);}
    private static void tap(UraParents p,Scene f,int x,int y)throws Exception {
        waitOnce(p,f);
        expect(p,f,UraStep.TAP,x,y);
    }
    public static void main(String[] args)throws Exception {
        HallBook h=book();
        UraLineup.Plan plan=UraLineup.automatic(h);
        check(plan!=null && plan.first.entry.race.rating==40001 && plan.second.entry.race.rating==40002,"plan");
        UraParents p=new UraParents(h,UraProfile.OGURI);
        Scene f=new Scene();
        expect(p,f,0,0,0);
        p.arm();
        for(int slot=0;slot<2;slot++) {
            f.slot=slot;
            tap(p,f,slot==0?193:531,876);
            f.page=LIST;f.selected=false;
            f.rental=true;waitOnce(p,f);f.rental=false;
            f.filtered=true;waitOnce(p,f);f.filtered=false;
            f.wrongScore=true;waitOnce(p,f);f.wrongScore=false;
            f.dim=true;waitOnce(p,f);f.dim=false;
            int x=221+134*slot;
            tap(p,f,x,774);
            waitOnce(p,f);
            f.page=DETAIL;f.offset=slot==0?-19:0;
            f.wrongVersion=true;waitOnce(p,f);f.wrongVersion=false;
            f.conceal=true;waitOnce(p,f);f.conceal=false;
            tap(p,f,360,1178);
            f.page=LIST;
            tap(p,f,x,774);
            waitOnce(p,f);
            f.selected=true;f.oneCorner=true;waitOnce(p,f);f.oneCorner=false;
            tap(p,f,360,1078);
            waitOnce(p,f);
            f.page=BOARD;
            waitOnce(p,f);
            f.applied=slot+1;f.wrongBody=true;waitOnce(p,f);f.wrongBody=false;
            waitOnce(p,f);waitOnce(p,f);
        }
        expect(p,f,0,0,0);expect(p,f,0,0,0);
        check(p.summary().contains("已核对本人双亲") && p.complete(UraTeam.pair(f)),"receipt");
        f.applied=1;
        check(!p.complete(UraTeam.pair(f)),"slot reverted");
        waitOnce(p,f);
        System.out.println("Owned parent lookup, two independent details and both slot receipts checked");
    }
}
