package io.github.umafarm.local;

import java.util.Arrays;

public final class MissionBookTest {
    static void check(boolean ok){if (!ok) throw new AssertionError("event tasks");}
    public static void main(String[] args) {
        for (int i=0;i<MissionBook.TYPES.length;i++) check(MissionBook.type(MissionBook.EXAMPLES[i])==i);
        String a="完成培育1次", b="隊伍競技場參賽3次", c="累計活動Pt達到10000", x="特別移籍培育賽馬娘1次";
        MissionBook book=new MissionBook();
        check(book.merge(a+"\n"+b+"\n"+x,false)==2);
        check(book.merge(a+"\n"+c,true)==1);
        check(book.merge("累計活動Ｐｔ達到10000",true)==0);
        check(!DailyText.find(Arrays.asList(x,"培育賽馬娘1次"),true,false).contains("培育"));
        check(!DailyText.find(Arrays.asList(c,b),true,false).isEmpty());
        check(MissionBook.type("PPC")==9 && MissionBook.type("特别移籍")==8);
        MissionBook.Pages scan=new MissionBook.Pages();
        check(scan.read(3,a,false)==0 && scan.read(3,a,false)==1);
        check(scan.read(3,a+"\n"+b,false)==0 && scan.read(3,a+"\n"+b,false)==1);
        check(scan.read(3,b,false)==0 && scan.read(3,b,false)==2 && scan.list.items.size()==2);
        check(scan.read(3,c,false)==2);
        scan=new MissionBook.Pages();
        check(scan.read(1,a,false)==0 && scan.read(3,a,false)==2);
        check(new MissionBook.Pages().read(0,a,false)==2);
        scan=new MissionBook.Pages();
        for (int i=0;i<5;i++) {
            check(scan.read(1,a+i,false)==0);
            check(scan.read(1,a+i,false)==(i==4 ? 2 : 1));
        }
        check(scan.swipes==4 && scan.list.items.size()==5);
        check(!new DailyChecklist(0,1,0,0,0,0).permits("mission_pages"));
        System.out.println("Mission templates, overlap, wrong tabs, swipe limit OK");
    }
}
