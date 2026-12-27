package io.github.umafarm.local;

final class UraFansTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args) {
        String date="新手級12月前半",goal="於鬱金香賞跑進前5名";
        check(UraFans.debut("1,347(+1,346)")==1347);
        check(UraFans.debut("1347(+1346)")==1347);
        for(String bad:new String[]{null,"","1347","1,347(+456)","1,34(+1,33)","1,347(+1,347)","10,002(+8,655)"})
            check(UraFans.debut(bad)==-1);
        for(UraProfile p:UraProfile.values())
            check(UraFans.beforeTulip(p,date,goal,1347)==(p==UraProfile.SCARLET));
        check(UraFans.beforeTulip(UraProfile.SCARLET,date,"郁金香赏",1000));
        check(UraFans.beforeTulip(UraProfile.SCARLET,date,goal,1749));
        check(!UraFans.beforeTulip(UraProfile.SCARLET,date,goal,1750));
        check(!UraFans.beforeTulip(UraProfile.SCARLET,date,goal,999));
        check(!UraFans.beforeTulip(UraProfile.SCARLET,date,goal,-1));
        check(!UraFans.beforeTulip(UraProfile.SCARLET,"新手級12月後半",goal,1347));
        check(!UraFans.beforeTulip(UraProfile.SCARLET,date,"累積3000名粉絲",1347));
        check(UraFans.sameTotal(1347,"粉絲數","1,347人"));
        check(!UraFans.sameTotal(1347,"粉絲數","1,346人"));
        check(!UraFans.sameTotal(1347,"粉絲數","1,347"));
        check(!UraFans.sameTotal(1347,"","1,347人"));
        System.out.println("Verified junior fan thresholds and exact readback");
    }
}
