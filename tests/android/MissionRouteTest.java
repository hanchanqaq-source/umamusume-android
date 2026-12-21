package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class MissionRouteTest {
    private static void check(boolean v) {if(!v) throw new AssertionError("mission route");}
    static MissionRoute.Page page(int tab,String... rows) {
        MissionRoute.Page page=new MissionRoute.Page(tab);
        for (String row:rows) page.add(row,594+152*page.rows.size());
        return page;
    }
    static void move(MissionRoute r,MissionRoute.Page page,int type) {
        Step s=r.next(page);
        check(s!=null && s.type==type && MissionRoute.valid(s));
        r.accept(s,page);
    }
    public static void main(String[] args) {
        MissionRoute r=new MissionRoute();
        MissionRoute.Page normal=page(0),list=page(1,"週年任務  1/3","秋季聲援  0/1"),details=page(3,"參加每日競賽18次吧  3/18");
        check(r.next(page(-1))==null);
        DailyFlow flow=new DailyFlow();
        DailyChecklist d=new DailyChecklist(1<<EVENT,1,0,0,0,0);
        Step s=r.next(normal);
        check(!flow.eligible(s,new DailyChecklist(1<<REWARD,1,0,0,0,0),15));
        check(!flow.pair(s,d,15,100,110) && flow.pair(r.next(normal),d,15,450,460));
        check(!MissionRoute.valid(new Step(EVENT_OPEN,EVENT,600,1090,1,"领取")));
        check(!MissionRoute.valid(new Step(EVENT_SCROLL,ARENA,305,842,1,"")));
        move(r,normal,EVENT_LIMITED);
        check(r.next(normal)==null);
        move(r,list,EVENT_OPEN);
        check(r.next(list)==null);
        move(r,details,EVENT_SCROLL);
        move(r,details,EVENT_BACK);
        check(r.next(details)==null);
        check(r.next(list).y==746);
        move(r,list,EVENT_OPEN);
        move(r,page(3),EVENT_BACK);
        move(r,list,EVENT_SCROLL);
        move(r,list,EVENT_EXIT);
        check(r.finished && r.next(list)==null && r.book.items.size()==3);
        check(MissionBook.advice("參加每日競賽18次吧  3/18").contains("每日竞赛"));
        check(MissionBook.advice("隊伍競技場累計獲得500萬分以上吧  300/500").contains("竞技场"));
        check(MissionBook.advice("轉移賽馬娘").contains("提醒"));
        check(MissionBook.advice("【朝日盃FS】達成所有培育目標完成培育3次吧  1/3").contains("还差 2 次"));
        check(MissionBook.advice("【朝日盃FS】達成所有培育目標完成培育3次吧  1/3").contains("培育"));
        check(MissionBook.advice("參加每日競賽18次吧  3/18").contains("还差 15 次"));
        check(MissionBook.advice("活動Pt  4/18").contains("14"));
        check(MissionBook.advice("4.5thAnniversary紀念任務第1彈  4/13").contains("9 项"));
        check(!MissionBook.advice("未達成  21/10").contains("-11"));
        check(MissionBook.advice("未知活動  1/1").contains("已达标"));
        r=new MissionRoute();
        move(r,page(1,"不可点击  1/1"),EVENT_SCROLL);
        move(r,page(1,"不可点击  1/1"),EVENT_EXIT);
        r=new MissionRoute();
        for(int i=0;i<2;i++) move(r,page(3,"目標"+i+"  1/2"),EVENT_SCROLL);
        move(r,page(3,"最後  2/3"),EVENT_BACK);
        move(r,page(1),EVENT_EXIT);
        check(r.finished && r.book.items.size()==3);
        System.out.println("Mission tabs, scoped gestures, pagination and return OK");
    }
}
