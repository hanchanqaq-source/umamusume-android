package io.github.umafarm.local;

final class UraFansTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args) {
        String derby="於日本打比跑入前5名以內",title="參賽條件還剩",aoba="經典級4月後半";
        for(UraProfile p:UraProfile.values())
            check(UraFans.derbyShortage(p,derby,title,"1,600人")== (p==UraProfile.SPECIAL?1600:-1));
        for(String wrong:new String[]{"","0人","1,60人","4,251人","+1600人","1600","-1人",null})
            check(UraFans.derbyShortage(UraProfile.SPECIAL,derby,title,wrong)<0);
        check(UraFans.derbyShortage(UraProfile.SPECIAL,derby,"已達成", "50人")<0);
        check(UraFans.derbyShortage(UraProfile.SPECIAL,"菊花賞",title,"1,600人")<0);
        check(UraFans.derbyTotal(1600,"粉絲數","4,400人"));
        check(!UraFans.derbyTotal(1600,"粉絲數","4,401人"));
        check(!UraFans.derbyTotal(1600,"增加","4,400人"));
        check(UraFans.qualifyingRace(1600,aoba,"東京草地2400m","+5,400人"));
        check(UraFans.qualifyingRace(1600,"經典級5月前半","京都草地2200m","+5,400人"));
        for(String wrong:new String[]{"京都草地2200m","東京草地2000m","","東京沙地2400m",null})
            check(!UraFans.qualifyingRace(1600,aoba,wrong,"+5,400人"));
        for(String wrong:new String[]{"","+1,000人","5400人","1人","+",null})
            check(!UraFans.qualifyingRace(1600,aoba,"東京草地2400m",wrong));
        check(!UraFans.qualifyingRace(1600,"經典級4月前半","東京草地2400m","+5,400人"));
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
