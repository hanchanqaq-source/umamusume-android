package io.github.umafarm.local;

import java.util.Arrays;
import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyChecklist.*;

public final class DailyFlowTest {
    private static void check(boolean ok) {if (!ok) throw new AssertionError("daily route");}
    static Step item(){return new Step(ITEM,CLUB,328,242,0,"短距離運動鞋");}
    static Step send(){return new Step(SEND,CLUB,517,832,0,"短距離運動鞋");}
    static Step claim(int bit){return new Step(CLAIM,REWARD,350,1120,bit,"claim");}
    public static void main(String[] args) {
        for (int mask=0;mask<256;mask++) for(int done=0;done<256;done++) {
            DailyChecklist d=new DailyChecklist(mask,1,done,0,0,0);
            DailyFlow f=new DailyFlow();
            check(f.eligible(item(),d,15)==((mask & ~done & 1)!=0));
            check(!f.eligible(send(),d,15));
            check(!f.eligible(claim(1),d,14));
            check(f.eligible(claim(4),d,15)==((mask & ~done & 64)!=0));
            check(d.pending(RACE)==((mask & ~done & 128)!=0));
        }
        DailyChecklist d=new DailyChecklist(255,1,0,0,0,0);
        DailyFlow f=new DailyFlow();
        check(!f.pair(item(),d,15,1,3));
        f.interrupted();
        check(!f.pair(item(),d,15,2,4));
        check(!f.pair(null,d,15,2,4));
        check(!f.pair(item(),d,15,3,6));
        check(!f.pair(item(),d,15,3,7));
        check(!f.pair(item(),d,15,4,2000));
        check(!f.pair(item(),d,15,2001,2010));
        check(f.pair(item(),d,15,2100,2250));
        f.submitted(item());
        check(!f.eligible(claim(2),d,15));
        check(!f.eligible(new Step(SEND,CLUB,517,832,0,"長距離運動鞋"),d,15));
        check(!f.pair(send(),d,15,3100,3200));
        check(f.pair(send(),d,15,4100,4250));
        f.submitted(send());
        check(!f.eligible(item(),d,15) && !f.eligible(send(),d,15));
        f.completed(CLUB);
        check(f.eligible(claim(1),d,15));
        f.submitted(claim(1));
        check(!f.eligible(claim(1),d,15) && !f.eligible(claim(4),d,15));
        check(!new DailyFlow().eligible(claim(3),d,15));
        Step empty=new Step(RECEIVED,REWARD,0,0,1,"claim_daily");
        check(!f.eligible(empty,d,15)); // A generic empty label cannot clear a pending claim.
        f=new DailyFlow();
        check(f.eligible(empty,d,15));
        check(!f.eligible(new Step(RECEIVED,REWARD,0,0,4,"claim_mail"),d,15));
        check(!f.eligible(new Step(RECEIVED,REWARD,0,0,3,"claim_daily"),d,15));
        f.emptyPages|=1;
        check(!f.eligible(empty,d,15));
        check(tickets(5,3)==3 && tickets(0,6)==6 && tickets(2,6)==2 && tickets(-1,6)==0);
        check(ticketBatch(Arrays.asList("月光賞","每日競賽券持有數3","使用每日競賽券3"),false,0)==3);
        check(ticketBatch(Arrays.asList("木星盃","每日競賽券持有數3","使用每日競賽券2"),true,2)==2);
        check(ticketBatch(Arrays.asList("木星盃","每日競賽券持有數0"),true,0)==0);
        for (String problem:new String[]{"寶石","購買","木星盃","木星","月光","使用每日競賽券1","每日競賽券持有數1"})
            check(ticketBatch(Arrays.asList("月光賞","每日競賽券持有數3","使用每日競賽券3",problem),false,0)<0);
        String target="小栗帽［奇蹟白星］";
        check(fragments(target,Arrays.asList("[奇蹟白星]小栗帽的碎片","持有數128"))==128);
        check(fragments(target,Arrays.asList("小栗帽［星光躍動］碎片","持有數128"))<0);
        check(fragments(target,Arrays.asList("小栗帽碎片","持有數128"))<0);
        check(fragments(target,Arrays.asList(target+"碎片","主要報酬","持有數128"))<0);
        check(fragments(target,Arrays.asList(target+"碎片","持有數128","持有數18"))<0);
        System.out.println("Daily route: 65,536 task masks, gestures, ticket limits, exact fragments OK");
    }
}
