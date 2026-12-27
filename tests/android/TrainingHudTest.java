package io.github.umafarm.local;

public final class TrainingHudTest {
    static void check(boolean pass) {if (!pass) throw new AssertionError();}
    public static void main(String[] args) {
        check(TrainingHud.clock("UGE舉辦剩餘","")==TrainingHud.Clock.COUNTDOWN);
        check(TrainingHud.clock("回合結束後","舉辦UGE")==TrainingHud.Clock.EXAM);
        check(TrainingHud.clock("回合結束後","")==TrainingHud.Clock.NONE);
        check(TrainingHud.clock("","舉辦UGE")==TrainingHud.Clock.NONE);
        check(TrainingHud.clock(null,null)==TrainingHud.Clock.NONE);
        for(String race:new String[]{"預賽","準決賽","決賽"}) {
            String goal="於URA決勝系列賽"+race+"獲得第1名";
            check(TrainingHud.finals("結束","EX","決勝系列賽舉辦中",goal));
            check(!TrainingHud.finals("","EX","決勝系列賽舉辦中",goal));
            check(!TrainingHud.finals("結束","EX","",goal));
            check(!TrainingHud.finals("結束","目標","決勝系列賽舉辦中",goal));
            check(!TrainingHud.finals("結束","EX","決勝系列賽舉辦中",goal+"?"));
            String[] a={"結束","","決勝系列賽舉辦中",goal,"決勝系列賽舉辦中","EX",race,"達成參賽條件!"};
            for(int i=-1;i<a.length;i++){
                String[] v=a.clone();
                if(i>=0)v[i]=i==1?"G1":i==6?("決賽".equals(race)?"預賽":"決賽"):"";
                check(TrainingHud.finalRow(v[0],v[1],v[2],v[3],v[4],v[5],v[6],v[7])==(i==-1));
            }
        }
        check(!TrainingHud.finals("結束","EX","決勝系列賽舉辦中","於有馬紀念獲得第1名"));
        check(TrainingHud.bonusBand((x,y)->y==755?0xff10dcce:0xffffffff,648));
        for(int center:new int[]{82,195,308,421,534,648}) {
            TrainingHud.Pixel band=(x,y)->(y==756 || y==791)?
                    (x<center-20?0xfffab600:x<center?0xffd4dc01:0xff49e25a):0xffffffff;
            check(TrainingHud.bonusBand(band,center));
            TrainingHud.Pixel shine=(x,y)->y==790?band.get(x,791):y==791?0xfffffff7:band.get(x,y);
            check(TrainingHud.bonusBand(shine,center));
            check(TrainingHud.bonusBand((x,y)->y==755?band.get(x,756):y==756?0xffffffff:shine.get(x,y),center));
            check(!TrainingHud.bonusBand((x,y)->y==790?band.get(x,791):0xffffffff,center));
            check(!TrainingHud.bonusBand((x,y)->y==789?band.get(x,791):y==791?0xffffffff:band.get(x,y),center));
            check(!TrainingHud.bonusBand((x,y)->y==791?0xffffffff:band.get(x,y),center));
            check(!TrainingHud.bonusBand((x,y)->band.get(2*center-x,y),center));
            check(!TrainingHud.bonusBand((x,y)->0xfffab600,center));
        }
        check(!TrainingHud.bonusBand((x,y)->y==788?0xff10dcce:0xffffffff,82));
        check(!TrainingHud.bonusBand((x,y)->x<76?0xff10dcce:0xffffffff,82));
        check(TrainingHud.gain("+17")+TrainingHud.gain("+7")==24);
        check(TrainingHud.hundred("100","+100") && TrainingHud.hundred("+100","+100"));
        for(String s:new String[]{null,"100","4100","+10","-100","", "+1000"})
            check(!TrainingHud.hundred("100",s));
        check(!TrainingHud.hundred("+10","+100") && !TrainingHud.hundred(null,"+100"));
        check(TrainingHud.menuEnergy(27,"26","26","100","100")==26);
        check(TrainingHud.menuEnergy(99,"96","96","100","100")==96);
        check(TrainingHud.menuEnergy(53,"60","60","120","120")==50);
        check(TrainingHud.menuEnergy(55,"57","57","100","100")==55);
        check(TrainingHud.menuEnergy(48,"23","23","100","100")==48);
        check(TrainingHud.menuEnergy(55,"53","55","100","100")==55);
        check(TrainingHud.menuEnergy(55,"53","53","100","110")==55);
        check(TrainingHud.menuEnergy(55,"53","53","99","99")==55);
        check(TrainingHud.menuEnergy(-1,"1","1","100","100")==-1);
        check(TrainingHud.menuEnergy(100,"00","00","100","100")==100);
        check(TrainingHud.menuEnergy(55,null,"53","100","100")==55);
        for(String s:new String[]{null,"7","-7","+0","++9","+17+7","7%","+100"})
            check(TrainingHud.gain(s)==0);
        for(int accent:new int[]{0x5992df,0xff7fdd,0xee6b46,0x42c878,0x9769dd}) {
            check(TrainingHud.statsBand((x,y)->y<834 || x==40?0xffffff:accent));
            check(!TrainingHud.statsBand((x,y)->y==841 || x==40 || x==580?0xffffff:accent));
            check(!TrainingHud.statsBand((x,y)->y==846?0x161616:accent));
            check(TrainingHud.ribbon(accent,accent,accent,accent));
            check(TrainingHud.ribbon(0xffffff,accent,accent,accent));
            check(!TrainingHud.ribbon(0xffffff,accent,0x151515,accent));
        }
        check(!TrainingHud.ribbon(0x333333,0x444444,0x444444,0x555555));
        check(!TrainingHud.ribbon(0xeeeeee,0xf1f1f1,0xffffff,0xeeeeee));
        check(!TrainingHud.ribbon(0xff7fdd,0x5992df,0xff7fdd,0x5992df));
        check(!TrainingHud.ribbon(0x5992df,0x5992df,0x5992df));
        check(ScreenClassifier.Region.TURN.top>=154);
        check(TrainingHud.turn("11","11")==11 && TrainingHud.turn("3","3")==3);
        check(TrainingHud.turn("1","11")==-1 && TrainingHud.turn("0","0")==-1);
        check(TrainingHud.turn("","2")==-1 && TrainingHud.turn("+1","+1")==-1);
        check(TrainingHud.uge("UGE舉辦剩餘") && !TrainingHud.uge("23回合") && !TrainingHud.uge(null));
        check(TrainingHud.mechanicalTurn("回合","11","11")==11);
        check(TrainingHud.mechanicalTurn("回合","3","3")==3);
        check(TrainingHud.mechanicalTurn("回合","11","23")==-1);
        check(TrainingHud.mechanicalTurn("上場","11","11")==-1);
        check(TrainingHud.mechanicalTurn("23回合","11","11")==-1);
        check(TrainingHud.decision("決定") && TrainingHud.decision("确定"));
        check(!TrainingHud.decision("定") && !TrainingHud.decision("取消"));
        check(TrainingHud.summer("休息&","外出"));
        check(!TrainingHud.summer("休息","外出") && !TrainingHud.summer("休息&","")
                && !TrainingHud.summer(null,"外出"));
        int[] row=new int[278];
        java.util.Arrays.fill(row,0x757575);
        java.util.Arrays.fill(row,0,139,0x26cc16);
        java.util.Arrays.fill(row,112,139,0x8d7311);
        check(TrainingHud.fill(row,false)==139);
        java.util.Arrays.fill(row,139,153,0xefff83);
        check(TrainingHud.fill(row,true)==139 && TrainingHud.fill(row,false)==-1);
        row[173]=0x00eeee;
        check(TrainingHud.fill(row,true)==-1);
        java.util.Arrays.fill(row,0);
        check(TrainingHud.fill(row,true)==-1);
        System.out.println("Training HUD labels, counts, shadows and recovery OK");
    }
}
