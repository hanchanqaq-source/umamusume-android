package io.github.umafarm.local;

final class UraFinaleTest {
    static void check(boolean ok) {if(!ok)throw new AssertionError();}
    public static void main(String[] args) {
        String entry="00:00:01  确认参赛 · 目标赛 決勝系列賽舉辦中 阪神草地2200m\n";
        String end="00:00:02  比赛奖励 · 继续\n";
        String reward="00:00:02  系列赛奖励 · 继续\n";
        String prior=entry+reward+entry+reward+entry+end;
        check(UraFinale.swapped(1280,720,720,1280,720,1280));
        check(UraFinale.swapped(720,1280,1280,720,1280,720));
        check(!UraFinale.swapped(720,1280,1280,720,720,1280));
        check(!UraFinale.swapped(720,1280,1280,719,1280,720));
        check(!UraFinale.swapped(360,640,640,360,640,360));
        check(UraFinale.restore(6,entry+entry+entry+end)==UraFinale.NONE);
        check(UraFinale.restore(6,entry+entry+reward+reward+entry+end)==UraFinale.NONE);
        check(UraFinale.restore(6,prior+entry+end)==UraFinale.NONE);
        check(UraFinale.restore(6,prior)==UraFinale.SHOW);
        check(UraFinale.restore(5,prior)==UraFinale.NONE);
        check(UraFinale.restore(6,entry+entry+end)==UraFinale.NONE);
        check(UraFinale.restore(6,prior+"未完成")==UraFinale.NONE);
        check(UraFinale.restore(6,prior+"01:23:45  "+UraFinale.CLOSED+"\n")==UraFinale.ACK);
        check(UraFinale.receipt("獲得歌曲","已獲得歌曲","關閉"));
        String[] valid={"演唱會確認","閉幕演唱會","確定要前往演唱會嗎?","跳過","前往演唱會"};
        for(int i=-1;i<5;i++){
            String[] a=valid.clone();
            if(i>=0)a[i]="確定";
            check(UraFinale.concert(a[0],a[1],a[2],a[3],a[4])==(i==-1));
        }
        check(!UraFinale.concert(valid[0],valid[1],valid[2],valid[4],valid[3]));
        check(UraFinale.restore(6,prior+"00:00:03  "+UraFinale.SKIPPED)==UraFinale.NONE);
        for(int phase=0;phase<3;phase++)for(int mask=0;mask<16;mask++)
            check(UraFinale.accepted(phase,(mask&1)==0,(mask&2)!=0,(mask&4)!=0?202:518,
                    (mask&8)!=0?919:918,UraFinale.SKIPPED)==(phase==UraFinale.SHOW && mask==15));
        check(!UraFinale.receipt("獲得歌曲","已獲得歌曲","確定"));
        check(!UraFinale.receipt("獲得歌曲","獲得歌曲","關閉"));
        check(!UraFinale.receipt(null,"已獲得歌曲","關閉"));
        for(int phase=0;phase<3;phase++)for(int mask=0;mask<32;mask++) {
            boolean wide=(mask&1)!=0;
            boolean correct=(mask&2)!=0;
            boolean ok=UraFinale.accepted(phase,wide,(mask&4)!=0,
                    (mask&8)!=0?640:639,(mask&16)!=0?555:550,correct?UraFinale.CLOSED:"训练");
            check(ok==(wide?phase==1 && mask==31:!correct));
        }
        UraFinale show=new UraFinale();
        check(!show.ready(1,false) && !show.ready(156000,true) && !show.ready(156155,true));
        check(!show.ready(156210,false) && !show.ready(156560,true));
        show.interrupted();
        check(!show.ready(157100,true) && show.ready(157400,true) && !show.ready(158100,true));
        check(!show.expired(300000) && show.expired(300001));
        System.out.println("Finale stage, title and one close gesture only on verified wide frames OK");
    }
}
