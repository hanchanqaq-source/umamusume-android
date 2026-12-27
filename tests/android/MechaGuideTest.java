package io.github.umafarm.local;
final class MechaGuideTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        int g=0xff9cde18,b=0xff794016;
        int old=0xff038582,future=0xff05d6ca;
        for(int i=0;i<32;i++) {
            int[] colors=new int[5];
            for(int j=0;j<5;j++)colors[j]=(i&(1<<j))==0?future:old;
            check(MechaGuide.scheduled(colors)==((i&(i+1))==0?Integer.bitCount(i):0));
        }
        check(MechaGuide.scheduleRow(1,"第2次UpgradeExam","經典級6月後半結束時"));
        check(!MechaGuide.scheduleRow(1,"第2次UpgradeExam","資深級6月後半結束時"));
        check(!MechaGuide.scheduleRow(5,"第6次UpgradeExam",""));
        for(int i=-1;i<=6;i++)
            check(MechaGuide.unlocked(i,"晶片開放!","晶片已開放!","關閉")==(i==2 || i==4));
        check(!MechaGuide.unlocked(2,"晶片開放!","晶片已開放!","確定"));
        check(!MechaGuide.unlocked(4,"晶片開放!","晶片已開放!購買","關閉"));
        String before="03:01:30  机械 · 关闭 UGE 考核说明\n";
        String stamp=before+"03:01:35  "+MechaGuide.ENTER+"確切的成果\n";
        check(MechaGuide.logged(stamp,MechaGuide.ENTER));
        check(MechaGuide.logged("3:14:12 "+MechaGuide.ENTER+"確切的成果",MechaGuide.ENTER));
        check(!MechaGuide.logged(stamp.trim()+" 待核对",MechaGuide.ENTER));
        check(!MechaGuide.logged(stamp+"03:01:47  "+MechaGuide.RESULT+"例",MechaGuide.RESULT));
        check(MechaGuide.logged(stamp+"03:01:59  "+MechaGuide.SCHEDULE+"1/5",MechaGuide.SCHEDULE));
        check(!MechaGuide.logged(stamp+"03:01:59  "+MechaGuide.SCHEDULE+"6/5",MechaGuide.SCHEDULE));
        check("S".equals(MechaGuide.grade("UpgradeExam","S評價!!","繼續")));
        check("A".equals(MechaGuide.grade("UpgradeExam","A評價!","繼續")));
        check(MechaGuide.grade("UpgradeExam","S評價!!","關閉").isEmpty());
        check(MechaGuide.grade("UGE","S評價!!","繼續").isEmpty());
        check(MechaGuide.grade("UpgradeExam","S評價!!購買","繼續").isEmpty());
        check(!MechaGuide.logged(stamp+before,MechaGuide.ENTER));
        check(!MechaGuide.logged("待复核 "+MechaGuide.ENTER,MechaGuide.ENTER));
        check(MechaGuide.entryColors(0xfff44540,0xfffd548d));
        check(!MechaGuide.entryColors(0xfffd548d,0xfff44540));
        for(String result:new String[]{"確切的成果","相當不錯的成果","還需努力的成果"})
            check(MechaGuide.entering("UGE","研究進度",result,"上場","UGE"));
        check(!MechaGuide.entering("UGE","研究進度","S評價","上場","UGE"));
        check(!MechaGuide.entering("UGE","研究進度","確切的成果","上場","比賽"));
        check(MechaGuide.finalColors(0xffffe544,0xffffb62c));
        check(!MechaGuide.finalColors(0xffffb62c,0xffffe544));
        check(!MechaGuide.finalColors(0xffffe544,0xffffe544));
        check(MechaGuide.finalEntry(5,"UGE","研究進度","相當不錯的成果","舉辦!","縮短版","履歷"));
        check(!MechaGuide.finalEntry(4,"UGE","研究進度","相當不錯的成果","舉辦!","縮短版","履歷"));
        check(!MechaGuide.finalEntry(5,"UGE","研究進度","S評價","舉辦!","縮短版","履歷"));
        check(!MechaGuide.finalEntry(5,"UGE","研究進度","確切的成果","上場","縮短版","履歷"));
        String[] names={"琵琶晨光","成田大進","空中神宮","克莉斯耶絲象徵","谷水琴蕾","燈光博士"};
        for(int i=0;i<6;i++) {
            String[] changed=names.clone();
            changed[2]=names[i];changed[i]=names[2];
            check(MechaGuide.reportRow("集中力、彎道靈巧○",changed)==i);
            check(MechaGuide.reportRow("集中力",changed)==-1);
            changed[i]=names[5];
            check(MechaGuide.reportRow("彎道靈巧○",changed)==-1);
            changed[i]=null;
            check(MechaGuide.reportRow("彎道靈巧○",changed)==-1);
        }
        String title="以在UGE獲得S評價為目標!",intro="UGE會依據研究進度而改變結果。";
        String condition="在「確切的成果」的狀態下進行UGE將獲得「S評價」";
        check(MechaGuide.exam(title,intro,condition,"關閉"));
        check(!MechaGuide.exam(title,intro,condition,"說明"));
        check(!MechaGuide.exam("",intro,condition,"關閉"));
        check(!MechaGuide.exam(title,intro,"S評價","關閉"));
        for(int flags=0;flags<16;flags++) {
            int[] dots={b,b,b,b};
            for(int i=0;i<4;i++)if((flags>>i&1)==1)dots[i]=g;
            check(MechaGuide.page(dots)==(Integer.bitCount(flags)==1?1+Integer.numberOfTrailingZeros(flags):0));
        }
        check(MechaGuide.page(g,b,b,0)==0);
        check(MechaGuide.page(g,b)==1 && MechaGuide.page(b,g)==2);
        check(MechaGuide.page(g,g)==0 && MechaGuide.page(b,b)==0 && MechaGuide.page(g)==1 && MechaGuide.page(b)==0);
        MechaGuide tuning=new MechaGuide();
        String head="調整是透過在頭部胸部腳部的核心所設置的晶片中";
        String chips="分配機械EN,來強化機械賽馬娘的性能。";
        String note="根據分配至各核心的機械EN總量", boost="驅動加速發動時的效果會有所變化。";
        check(!tuning.tuning(1,"確定","",head,chips) && !tuning.tuning(1,"繼續","",head,""));
        check(tuning.tuning(1,"繼續","",head,chips));
        tuning.sent(1);
        check(!tuning.tuning(1,"繼續","",head,chips));
        check(!tuning.tuning(2,"關閉","",note,boost) && !tuning.tuning(2,"關閉","往前",note,""));
        check(tuning.tuning(2,"關閉","往前",note,boost));
        tuning.sent(2);
        check(!tuning.tuning(2,"關閉","往前",note,boost));
        MechaGuide guide=new MechaGuide();
        check(!guide.matches(2,"確定","往前","機械齒輪驅動加速量條"));
        check(!guide.matches(3,"繼續","往前","驅動加速"));
        check(guide.matches(2,"繼續","往前","機械齒輪驅動加速量條"));
        guide.sent(2);
        check(guide.seen(2) && guide.seen(1) && !guide.seen(3));
        check(!guide.matches(4,"關閉","往前","機械EN調整"));
        check(!guide.matches(3,"繼續","往前","機械EN調整並購買"));
        check(!guide.matches(3,"繼續","往前","驅動加速"));
        check(guide.matches(3,"繼續","往前","UGE結束，機械EN調整"));
        guide.sent(3);
        check(!guide.matches(4,"繼續","","機械EN調整"));
        check(!guide.matches(4,"關閉","往前","機械EN調整"));
        check(!guide.matches(4,"繼續","往前","驅動加速量條，發動驅動加速"));
        check(guide.matches(4,"關閉","往前","驅動加速量條，發動驅動加速"));
        guide.sent(4);
        check(!guide.matches(4,"關閉","往前","機械EN調整"));
        System.out.println("Mechanical slides, ambiguous indicators, restart, order and repeated arrivals OK");
    }
}
