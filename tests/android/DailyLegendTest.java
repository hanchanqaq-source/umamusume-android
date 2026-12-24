package io.github.umafarm.local;
import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyChecklist.*;
public final class DailyLegendTest {
    static void check(boolean ok) {if (!ok) throw new AssertionError("legend sequence");}
    private static void previewExit() throws Exception {
        String[] labels={"競賽詳情","LEGENDRACE","HARD","主要報酬","首次第1報酬","取消","參賽!"};
        DailyNavigation.Text label=(x,y,r,b)->x==272?labels[0]:x==277?labels[1]:x==268?labels[2]:
                x==27?(y==656?labels[3]:labels[4]):x==146?labels[5]:x==464?labels[6]:"";
        DailyPanels p=new DailyPanels((x,y)->y==61?0x80cd0a:x==61?0x625d7d:x==93 || x==289?0xf2f0f5:
                x==424?0x88d10a:x==599?0x75c103:0x77c90b,label,label);
        check(DailyLegend.preview(p));
        for(int i=0;i<labels.length;i++){
            String old=labels[i];labels[i]="";
            check(!DailyLegend.preview(p));labels[i]=old;
        }
        check(!DailyLegend.preview(new DailyPanels((x,y)->0,label,label)));
        DailyFlow f=new DailyFlow();
        DailyChecklist d=new DailyChecklist(74,4,0,0,0,0);
        Step cancel=DailyLegend.cancelPreview();
        check(!f.eligible(new Step(LEGEND_CANCEL,LEGEND,519,1180,0,cancel.key),d,15));
        check(!f.eligible(cancel,new DailyChecklist(72,4,0,0,0,0),15));
        check(!f.pair(cancel,d,15,1000,1050));
        check(f.pair(DailyLegend.cancelPreview(),d,15,1800,1900));
        f.legendEntered=true;
        check(!f.eligible(cancel,d,15));
        f.legendEntered=false;
        f.legendCourse="A";
        check(f.eligible(cancel,d,15));
        Step home=DailyNavigation.home(ARENA,DailyNavigation.LEGEND_CARD);
        DailyChecklist all=new DailyChecklist(255,4,0,0,0,0);
        check(!f.eligible(home,all,15));
        f.completed(LEGEND);
        check(f.eligible(home,all,15));
        check(!f.eligible(DailyNavigation.home(LEGEND,DailyNavigation.LEGEND_CARD),all,15));
        check(!f.eligible(cancel,d,15) && f.canReturn(REWARD));
    }
    private static void courseRead() throws Exception {
        String track="某地草地2500m(長距離)順·內";
        String other=track.replace("內","外");
        DailyLegend legend=new DailyLegend("測試",track,"測試賽",true);
        String[] text={track,"",""};
        DailyNavigation.Text read=(x,y,r,b)->{
            if (x==255 && y==95 && r==620 && b==141) return text[0];
            if (x==257 && y==103 && r==620 && b==137) return text[1];
            if (x==257 && y==99 && r==620 && b==137) return text[2];
            return "";
        };
        DailyPanels p=new DailyPanels((x,y)->0,read,read);
        check(legend.runnerCourse(p));
        text[0]="";text[1]=track;
        check(!legend.runnerCourse(p));
        text[2]=track;
        check(legend.runnerCourse(p));
        text[0]=other;
        check(!legend.runnerCourse(p));
        text[0]="";text[1]=other;
        check(!legend.runnerCourse(p));
        text[1]=track;text[2]=other;
        check(!legend.runnerCourse(p));
        text[1]=text[2]=track.replace("2500","2000");
        check(!legend.runnerCourse(p));
        text[1]=text[2]="";
        check(!new DailyLegend("測試","","測試賽",true).runnerCourse(p));
    }
    public static void main(String[] args) throws Exception {
        courseRead();
        previewExit();
        String track="某地草地2500m(長距離)順·內";
        DailyLegend l=new DailyLegend("測試",track,"測試賽",true);
        Step pay=l.step(LEGEND_TICKET);
        check(!l.accepts(pay) && !l.accepts(l.step(LEGEND_VIEW)));
        check(DailyLegend.gap(4,"距離★5還有137")==137);
        check(DailyLegend.gap(4,"距離★4還有137")==0 && DailyLegend.gap(-1,"距離★5還有137")==0);
        check(DailyLegend.gap(4,"距離開放還剩137")==0 && DailyLegend.gap(4,"距離★5還有0")==0);
        check(DailyLegend.gap(4,"距離★5還有301")==0);
        Step pick=l.asLegend(l.race.order("登錄日期","降序"));
        check(pick.job==LEGEND && l.accepts(pick));l.submit(pick);
        check(!l.accepts(pick) && !l.accepts(pay));
        for(int action:new int[]{SORT_SCORE,SORT_OK,RUNNER}) {
            Step s=l.asLegend(l.race.step(action,1));
            check(l.accepts(s));l.submit(s);check(!l.accepts(s));
        }
        check(!l.accepts(pay));
        Step go=l.step(LEGEND_LINEUP);
        check(l.accepts(go));l.submit(go);
        check(!l.accepts(new Step(LEGEND_TICKET,LEGEND,pay.x,pay.y,2,pay.key)));
        check(!l.accepts(new Step(LEGEND_TICKET,LEGEND,200,899,1,pay.key)));
        check(!l.accepts(new Step(LEGEND_TICKET,LEGEND,pay.x,pay.y,1,"別的場次")));
        check(!l.accepts(new Step(LEGEND_TICKET,RACE,pay.x,pay.y,1,pay.key)));
        for(int action:new int[]{LEGEND_TICKET,LEGEND_VIEW,LEGEND_TAP,LEGEND_STANDING,LEGEND_BONUS,LEGEND_DONE}) {
            Step s=l.step(action);
            check(l.accepts(s));l.submit(s);check(!l.accepts(s) && !l.accepts(pay));
        }
        DailyFlow f=new DailyFlow();
        DailyChecklist d=new DailyChecklist(255,4,0,0,0,0);
        check(!f.eligible(pay,d,15) && !f.eligible(go,d,15) && !f.eligible(pick,d,15));
        System.out.println("Legend grid, linked course, one ticket and ordered receipts OK");
    }
}
