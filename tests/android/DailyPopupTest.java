package io.github.umafarm.local;

import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyChecklist.*;

public final class DailyPopupTest {
    static void verify(boolean b) {if (!b) throw new AssertionError("popup scope");}
    String title="確認",first="您有一封新郵件或未讀郵件",second="請前往用戶中心確認",button="取消";
    boolean masked;
    int pixel(int x,int y) {
        int[][] palette={{96,405,0x84d00a},{553,411,0x7fcd0a},{100,824,0xf8f7fa},{283,840,0xf2f1f4},
                {425,828,0x8dd408},{605,820,0x76c203},{265,512,0xe8151d},{322,604,0xffb228}};
        for (int[] p:palette) if (x==p[0] && y==p[1] && !masked) return p[2];
        return 0;
    }
    String text(int x,int y,int r,int b) {
        return x==289?title:x==191?first:x==229?second:x==138?button:"";
    }
    Step read(int job)throws Exception {return new DailyPanels(this::pixel,this::text,this::text).unread(job);}
    public static void main(String[] args)throws Exception {
        DailyPopupTest t=new DailyPopupTest();
        DailyChecklist d=new DailyChecklist(255,4,0,0,0,0);
        DailyFlow f=new DailyFlow();
        Step dismiss=t.read(ARENA);
        verify(dismiss!=null && dismiss.type==UNREAD_CANCEL && dismiss.x==202 && dismiss.y==834);
        verify(!f.pair(dismiss,d,15,200,260) && f.pair(t.read(ARENA),d,15,790,820));
        verify(!f.eligible(new Step(UNREAD_CANCEL,ARENA,516,834,0,dismiss.key),d,15));
        f.submitted(dismiss);verify(!f.eligible(t.read(ARENA),d,15));
        f=new DailyFlow();
        f.submitted(DailyNavigation.home(REWARD,DailyNavigation.TEAM_LOBBY));
        verify(!f.eligible(t.read(ARENA),d,15) && f.eligible(t.read(REWARD),d,15));
        f.submitted(t.read(REWARD));verify(f.awaitingHome()==REWARD && f.claimed==0);
        f=new DailyFlow();f.submitted(new Step(CLAIM,REWARD,360,1081,1,"claim_daily"));
        verify(!f.eligible(t.read(REWARD),d,15));
        t.second="購買道具";verify(t.read(ARENA)==null);
        t.second="請前往用戶中心確認";t.first="";verify(t.read(ARENA)==null);
        t.first="您有一封新郵件或未讀郵件";t.button="確定";verify(t.read(ARENA)==null);
        t.button="取消";t.masked=true;verify(t.read(ARENA)==null);
        System.out.println("Unread mail cancel only, no account navigation, no repeat OK");
    }
}
