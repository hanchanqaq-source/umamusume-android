package io.github.umafarm.local;

final class UraSkillWindowTest {
    public static void main(String[] args) {
        for(int delay=0;delay<=2800;delay+=25) {
            UraSkillWindow.Opening gate=new UraSkillWindow.Opening();
            check(!gate.ready("3/樱花赏",0));
            check(gate.ready("3/樱花赏",delay)==(delay>=480 && delay<=2400));
        }
        UraSkillWindow.Opening gate=new UraSkillWindow.Opening();
        check(!gate.ready("3/樱花赏",1400));
        check(!gate.ready("4/樱花赏",2100));
        check(gate.ready("4/樱花赏",2700));
        check(!gate.ready("4/樱花赏",4100));
        check(!gate.ready("4/樱花赏",5010));
        check(!gate.ready("5/奥克斯",5610));
        check(!gate.ready("4/樱花赏",6210));
        check(gate.ready("4/樱花赏",6820));
        for(int now=9000;now<49000;now+=650)check(!gate.ready("4/樱花赏",now));
        gate=new UraSkillWindow.Opening();
        check(!gate.ready("5/打比",0) && gate.ready("5/打比",600));
        gate.seal();
        check(!gate.ready("5/打比",4000) && !gate.ready("5/打比",4600));
        for(UraProfile p:UraProfile.values()) {
            check(!UraSkillWindow.date(p,"資深級5月前半"));
            check(!UraSkillWindow.date(p,""));
            check(!UraSkillWindow.date(p,null));
            check(UraSkillWindow.match(p,"經典級5月前半","").isEmpty());
            check(UraSkillWindow.match(p,"經典級4月後半","NHK一哩賽").isEmpty()==(p!=UraProfile.OGURI));
            check(UraSkillWindow.match(p,"經典級3月後半","於櫻花賞跑進前5名").isEmpty()==(p!=UraProfile.SCARLET));
            check(UraSkillWindow.match(p,"經典級5月前半","東京優駿（日本打比）").isEmpty()==(p==UraProfile.OGURI));
            check(UraSkillWindow.match(p,"經典級10月前半","菊花賞").isEmpty()==(p==UraProfile.OGURI));
            check(UraSkillWindow.match(p,"經典級5月前半","菊花賞").isEmpty());
            check(UraSkillWindow.match(p,"經典級10月前半","NHK").isEmpty());
        }
        check(UraSkillWindow.match(null,"經典級5月前半","日本打比").isEmpty());
        check(UraSkillWindow.match(UraProfile.SPECIAL,"经典级 5 月前半","参加日本打比").equals("日本打比"));
        check(UraSkillWindow.match(UraProfile.SCARLET,"經典級5月前半","奧克斯").equals("奥克斯"));
        System.out.println("Goal and date both needed before skill scan");
    }
    private static void check(boolean value){if(!value)throw new AssertionError();}
}
