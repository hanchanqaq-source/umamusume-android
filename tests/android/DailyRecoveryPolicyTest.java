package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyRecoveryPolicyTest {
    static void check(boolean b) { if(!b) throw new AssertionError("recovery"); }
    static DailyRecovery dialog(String head,String button) {
        DailyRecovery page=new DailyRecovery();
        page.add(head,360,62);
        page.add(button,360,1180);
        return page;
    }
    public static void main(String[] a) {
        DailyChecklist d=new DailyChecklist(255,5,0,0,0,0);
        DailyFlow f=new DailyFlow();
        DailyRecovery p=dialog("公告","關閉");
        Step close=p.close(ARENA,true);
        check(close!=null && !f.pair(close,d,15,100,140));
        check(f.pair(p.close(ARENA,true),d,15,830,900));
        check(!f.eligible(new Step(CLOSE_NOTICE,ARENA,603,1081,0,"公告"),d,15));
        f.submitted(close);
        check(!f.eligible(close,d,15) && f.attempted==0 && !f.arena.inProgress());
        check(p.close(ARENA,false)==null);
        check(dialog("公告","確定").close(ARENA,true)==null);
        check(dialog("活動","關閉").close(ARENA,true)==null);
        p.add("購買",480,1140);
        check(p.close(ARENA,true)==null);
        p=dialog("最新消息","关闭");
        p.add("取消",138,1180);
        check(p.close(ARENA,true)==null);
        p=new DailyRecovery();
        p.add("抽卡",644,654);
        p.add("每日競賽",204,993);
        check(p.reason().isEmpty());
        p.add("消耗RP1",478,918);
        check(p.reason().contains("消耗"));
        p=dialog("登入獎勵","TAP");
        check(p.close(ARENA,true)==null && p.reason().contains("登录"));
        p=dialog("限時特賣開放","取消");
        check(p.close(ARENA,true)==null && p.reason().contains("特卖"));
        p=dialog("無法連線","重試");
        check(p.close(ARENA,true)==null && p.reason().contains("网络"));
        f=new DailyFlow();
        f.submitted(DailyNavigation.start(ARENA));
        check(f.eligible(close,d,15));
        f.submitted(new Step(CLAIM,REWARD,300,1050,1,"task"));
        check(!f.eligible(close,d,15));
        check(f.eligible(new Step(HOME,ARENA,525,1220,0,"竞技场"),d,15));
        f=new DailyFlow();
        for (String from:new String[]{DailyNavigation.HUB,DailyNavigation.CHALLENGE_MENU,DailyNavigation.COURSES}) {
            Step back=DailyNavigation.home(CLUB,from);
            check(f.eligible(back,d,15));
        }
        check(!f.eligible(DailyNavigation.home(CLUB,"未知页"),d,15));
        System.out.println("Recovery state and non-transactional notices OK");
    }
}
