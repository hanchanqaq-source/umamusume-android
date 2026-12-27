package io.github.umafarm.local;

final class UraFansTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args) {
        String target="於如月賞跑入前5名以內",need="參賽條件未獲勝戰第1名·";
        for(int turn=1;turn<=10;turn++) {
            String day=(turn<3?"經典級1":"新手級"+(14-(turn+1)/2))+"月"+(turn%2==0?"前":"後")+"半";
            check(UraFans.maidenTurns(day)==turn);
            check(UraFans.maidenGap(UraProfile.SPECIAL,day,turn,target,need,"·還剩610人","610人")==610);
            check(UraFans.maidenGap(UraProfile.SPECIAL,day,turn+1,target,need,"·還剩610人","610人")==-1);
        }
        check(UraFans.maidenTurns(null)<0 && UraFans.maidenTurns("新手級8月後半")<0);
        String autumn="新手級10月前半";
        check(UraFans.maidenGap(UraProfile.SCARLET,autumn,8,target,need,"·還剩610人","610人")<0);
        check(UraFans.maidenGap(UraProfile.SPECIAL,autumn,8,"於日本打比跑入前5名以內",need,"·還剩610人","610人")<0);
        check(UraFans.maidenGap(UraProfile.SPECIAL,autumn,8,target,"參賽條件還剩","·還剩610人","610人")<0);
        for(String s:new String[]{"","640人","610","+610人","1,610人","6100人",null})
            check(UraFans.maidenGap(UraProfile.SPECIAL,autumn,8,target,need,"·還剩610人",s)<0);
        check(UraFans.maidenTotal(610,"粉絲數","390人"));
        for(String wrong:new String[]{"391人","390","390人I","3,90人","+390人","",null})
            check(!UraFans.maidenTotal(610,"粉絲數",wrong));
        check(!UraFans.maidenTotal(610,"新增","390人") && !UraFans.maidenTotal(0,"粉絲數","1000人"));
        check(UraFans.maidenReceipt(390,"粉絲數","1,290(+900)")==1290);
        check(UraFans.maidenReceipt(390,"粉絲數","440(+50)")==440);
        for(String wrong:new String[]{"1,290(+901)","900(+1,290)","440","4,40(+50)","440(+0)",null})
            check(UraFans.maidenReceipt(390,"粉絲數",wrong)<0);
        check(UraFans.maidenReceipt(390,"道具","440(+50)")<0 && UraFans.maidenReceipt(-1,"粉絲數","440(+441)")<0);
        check(UraFans.maidenRace("未獲勝戰","未獲勝","東京草地2000m","+500人"));
        check(UraFans.maidenRace("未獲勝戰","未獲勝","京都草地2200m","+500人"));
        for(String track:new String[]{"東京沙地1300m","東京沙地2000m","東京草地1600m","東京草地200m","",null})
            check(!UraFans.maidenRace("未獲勝戰","未獲勝",track,"+500人"));
        check(!UraFans.maidenRace("出道戰","未獲勝","東京草地2000m","+500人"));
        check(!UraFans.maidenRace("未獲勝戰","目標","東京草地2000m","+500人"));
        check(!UraFans.maidenRace("未獲勝戰","未獲勝","東京草地2000m","+5,000人"));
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
        String kyoto="新手級11月後半",nakayama="新手級12月後半";
        int needed=UraFans.juniorGap("累積3000名粉絲","達成條件還剩1,750人","1,750人");
        check(needed==1750);
        check(UraFans.juniorGap("累積10000名粉絲","達成條件還剩1,750人","1,750人")<0);
        check(UraFans.juniorGap("累積3000名粉絲","達成條件還剩1,750人","1,751人")<0);
        check(UraFans.juniorGap("累積3000名粉絲","達成條件還剩0人","0人")<0);
        check(UraFans.juniorGap("累積3000名粉絲","達成條件還剩1,75人","1,75人")<0);
        check(UraFans.juniorTotal(needed,"粉絲數","1,250人"));
        check(!UraFans.juniorTotal(needed,"粉絲數","1,251人"));
        check(!UraFans.juniorTotal(needed,"粉絲數","+1,250人"));
        check(!UraFans.juniorTotal(needed,"粉絲數","1250(+1249)"));
        for(UraProfile p:UraProfile.values()) {
            check(UraFans.juniorTrack(p,kyoto).equals(p==UraProfile.MCQUEEN?"京都草地2000m":""));
            check(UraFans.juniorTrack(p,nakayama).equals(p==UraProfile.MCQUEEN?"中山草地2000m":""));
            check(UraFans.juniorTrack(p,"新手級12月前半").isEmpty());
        }
        check(UraFans.juniorRace(needed,kyoto,"京都草地2000m","+3,300人"));
        check(UraFans.juniorRace(needed,nakayama,"中山草地2000m","+7000人"));
        check(!UraFans.juniorRace(2100,nakayama,"中山草地2000m","+7,000人"));
        check(!UraFans.juniorRace(2700,kyoto,"京都草地2000m","+3,300人"));
        check(!UraFans.juniorRace(needed,kyoto,"東京草地1800m","+3,300人"));
        check(!UraFans.juniorRace(needed,nakayama,"中山草地2000m","+1,000人"));
        check(!UraFans.juniorRace(needed,nakayama,"中山草地2000m","7,000人"));
        check(!UraFans.juniorRace(needed,"新手級12月前半","阪神草地1600m","+6,500人"));
        check(!UraFans.juniorRace(needed,kyoto,"京都草地2000m","+3,500人"));
        check(!UraFans.juniorRace(needed,nakayama,"中山沙地2000m","+7,000人"));
        System.out.println("Verified junior fan thresholds, aptitude routes and exact readback");
    }
}
