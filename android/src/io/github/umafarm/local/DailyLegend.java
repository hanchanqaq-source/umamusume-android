package io.github.umafarm.local;

import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyChecklist.LEGEND;

/** A grid tile only opens a preview. The caller must match a bound detail before creating a run. */
final class DailyLegend {
    final String name,course,venue;
    final DailyRace race=new DailyRace(false,1);
    private int stage;
    DailyLegend(String name,String course,String venue,boolean high) {
        this.name=name;
        this.course=course;
        this.venue=venue;
        race.preferHigh=high;
        race.submit(race.step(EXTREME,1));
        race.submit(race.step(RACE_DETAIL,1));
    }
    boolean needsLeftClear() {
        return race.sorting() || stage==LEGEND_LINEUP || stage==LEGEND_STANDING;
    }
    // Detail identity sufficient only for the white Cancel button, never for spending a ticket.
    static boolean preview(DailyPanels p) throws Exception {
        return p.at(180,61,0x80cd0a) && p.at(586,61,0x80cd0a) &&
                p.at(340,508,0x77c90b) && p.at(340,678,0x77c90b) && p.at(340,831,0x77c90b) &&
                p.at(61,1180,0x625d7d) && p.at(93,1182,0xf2f0f5) && p.at(289,1183,0xf4f3f6) &&
                p.at(424,1180,0x88d10a) && p.at(599,1180,0x75c103) &&
                p.label(272,42,449,89).equals("競賽詳情") && p.label(277,158,445,189).equals("LEGENDRACE") &&
                p.label(268,269,420,316).equals("HARD") && p.label(27,656,121,688).equals("主要報酬") &&
                p.label(27,818,150,847).equals("首次第1報酬") &&
                p.label(146,1156,260,1205).equals("取消") && p.label(464,1157,570,1210).matches("參賽[!！]");
    }
    static Step cancelPreview() {return new Step(LEGEND_CANCEL,LEGEND,204,1180,0,"取消传奇预览");}

    static int gap(int grade,String line) {
        if (grade<1 || grade>4) return 0;
        String prefix="距離★"+(grade+1)+"還有";
        if (!line.startsWith(prefix)) return 0;
        String tail=line.substring(prefix.length());
        if (!tail.matches("[1-9][0-9]{0,2}")) return 0;
        int amount=Integer.parseInt(tail);
        return amount<=300 ? amount : 0;
    }
    static Step grid(DailyPanels p,String label,int grade) throws Exception {
        int cut=label.indexOf('［');
        if (cut<=0 || grade<1 || grade>4 || !p.at(150,28,0x615c7d) ||
                !p.label(12,12,159,47).equals("每日傳奇競賽") || !p.label(42,1054,132,1101).equals("返回") ||
                !p.read(607,6,696,46).equals("1/1") || !p.read(615,11,682,42).equals("1/1")) return null;
        String who=label.substring(0,cut);
        Step found=null;
        for (int bottom=612;bottom<=965;bottom++) {
            if (!p.at(93,bottom,0x59546d) || !p.at(135,bottom,0x59546d) || !p.at(178,bottom,0x59546d) ||
                    !p.at(93,bottom+2,0xfbfbfd) || !p.at(317,bottom,0x59546d) || !p.at(541,bottom,0x59546d)) continue;
            for (int x=32;x<500;x+=224) {
                if (!who.equals(p.label(x+25,bottom-139,x+139,bottom-77))) continue;
                int left=gap(grade,p.label(x+10,bottom-68,x+180,bottom-39));
                if (left==0) continue;
                String venue=p.label(x+28,bottom-37,x+178,bottom-3);
                if (!venue.matches("[一-鿿ぁ-ヿA-Za-z0-9·・]{2,22}") || found!=null) return null;
                found=new Step(LEGEND_GRID,LEGEND,x+104,bottom-94,left,venue);
            }
            bottom+=148;
        }
        return found;
    }
    static boolean tile(Step s) {
        return s.job==LEGEND && s.type==LEGEND_GRID && (s.x==136 || s.x==360 || s.x==584) && s.y>=518 &&
                s.y<=871 && s.value>0 && s.value<=300 && s.key.matches("[一-鿿ぁ-ヿA-Za-z0-9·・]{2,22}");
    }
    Step asLegend(Step s) {
        return s==null ? null : new Step(s.type,LEGEND,s.x,s.y,s.value,venue);
    }
    private Step forRace(Step s) {
        return new Step(s.type,DailyChecklist.RACE,s.x,s.y,s.value,race.target);
    }
    Step step(int type) {
        int x,y;
        switch(type) {
            case LEGEND_LINEUP:x=360;y=1175;break;
            case LEGEND_TICKET:x=503;y=904;break;
            case LEGEND_VIEW:x=251;y=1175;break;
            case LEGEND_TAP:x=359;y=1057;break;
            case LEGEND_STANDING:x=521;y=1175;break;
            case LEGEND_BONUS:x=351;y=1170;break;
            case LEGEND_DONE:x=y=0;break;
            default:return null;
        }
        return new Step(type,LEGEND,x,y,type==LEGEND_TICKET?1:0,venue);
    }
    boolean checkingReward() {return stage==LEGEND_BONUS;}
    boolean accepts(Step s) {
        if (s==null || s.job!=LEGEND || !venue.equals(s.key)) return false;
        if (roster(s.type) || s.type==RUNNER) return stage==0 && race.accepts(forRace(s));
        if (!s.same(step(s.type))) return false;
        switch(s.type) {
            case LEGEND_LINEUP:return stage==RUNNER;
            case LEGEND_TICKET:return stage==LEGEND_LINEUP;
            case LEGEND_VIEW:return stage==LEGEND_TICKET;
            case LEGEND_TAP:return stage==LEGEND_VIEW;
            case LEGEND_STANDING:return stage==LEGEND_VIEW || stage==LEGEND_TAP;
            case LEGEND_BONUS:return stage==LEGEND_STANDING;
            case LEGEND_DONE:return stage==LEGEND_BONUS;
            default:return false;
        }
    }
    void submit(Step s) {
        if (roster(s.type)) {race.submit(forRace(s));return;}
        stage=s.type;
    }
    String hint() {
        switch(stage) {
            case RUNNER:return "出赛名单";
            case LEGEND_LINEUP:return "1 张传奇券 · 不用道具";
            case LEGEND_TICKET:return "观看结果";
            case LEGEND_VIEW:case LEGEND_TAP:return "对战名次";
            case LEGEND_STANDING:return "参赛报酬";
            case LEGEND_BONUS:return "核对传奇券";
            default:return "核对评分和适性";
        }
    }
    private boolean blank(DailyPanels p,int start) {
        for(int x=start;x<start+90;x+=6) for(int y=723;y<=796;y+=6) if (!p.at(x,y,0xf7f7f7)) return false;
        return true;
    }
    private boolean ticket(DailyPanels p) throws Exception {
        // Two empty item slots and the red Legend coupon on both sides of the bill.
        return p.at(126,320,0x85d00a) && p.at(612,899,0x80c803) && p.at(436,912,0x85d009) &&
                p.at(196,852,0x813244) && p.at(205,856,0xa85353) && p.at(423,926,0xec898b) &&
                p.at(415,936,0xd06f6e) && blank(p,246) && blank(p,381) &&
                p.label(260,303,450,352).equals("選擇道具") && p.label(284,417,440,465).equals("請選擇道具") &&
                p.label(132,831,192,866).equals("持有") && p.read(325,825,396,869).equals("1/1") &&
                p.read(420,827,497,866).equals("0/1") && p.label(442,879,567,918).equals("參賽!") &&
                p.label(466,917,571,945).equals("消耗1") && p.label(129,889,286,938).equals("取消");
    }
    boolean viewing() {return stage==LEGEND_TICKET;}
    boolean runnerCourse(DailyPanels p) throws Exception {
        if (course.isEmpty()) return false;
        String primary=p.read(255,95,620,141);
        if (!primary.isEmpty()) return course.equals(primary);
        // A portrait change behind the translucent header can push a full crop below the OCR threshold.
        // Only retry a missing read. Both tighter crops must match the entire bound course.
        return course.equals(p.read(257,103,620,137)) && course.equals(p.read(257,99,620,137));
    }
    Step read(DailyPanels p,String view) throws Exception {
        switch(stage) {
            case 0:
                if (race.sorting()) return asLegend(p.sortDialog(race));
                if (!p.runnerControls() || !p.label(11,11,183,52).equals("選擇參賽賽馬娘") ||
                        !p.label(94,52,332,102).equals("HARDVS"+name) ||
                        !runnerCourse(p)) return null;
                return asLegend(p.chooseRunner(race));
            case RUNNER:
                return p.at(257,1187,0x72c60b) && p.at(468,1170,0x8bd004) &&
                        p.label(255,68,492,110).equals(venue+"HARD") && p.label(42,1154,129,1193).equals("返回") &&
                        p.label(290,1151,443,1199).equals("繼續") ? step(LEGEND_LINEUP) : null;
            case LEGEND_LINEUP:return ticket(p) ? step(LEGEND_TICKET) : null;
            case LEGEND_TICKET:return view.equals(venue+"HARD") ? step(LEGEND_VIEW) : null;
            case LEGEND_VIEW:case LEGEND_TAP:
                if (p.at(416,1176,0x88d109) && p.at(630,1176,0x90d305) && p.label(345,106,498,148).equals("LEGEND") &&
                        p.label(364,171,538,218).equals(name) && p.label(141,1150,279,1203).equals("名次表") &&
                        p.label(450,1150,588,1204).equals("繼續")) return step(LEGEND_STANDING);
                return stage==LEGEND_VIEW && p.label(302,1024,421,1094).equals("TAP") &&
                        p.read(315,1031,414,1085).equals("TAP") ? step(LEGEND_TAP) : null;
            case LEGEND_STANDING:
                return p.at(242,1186,0x79ca0a) && p.at(459,1178,0x86cc04) && p.at(184,336,0x77c90b) &&
                        p.label(177,195,534,311).equals("獲得報酬") && p.label(27,320,138,347).equals("參賽報酬") &&
                        p.label(317,1155,432,1205).equals("繼續") ? step(LEGEND_BONUS) : null;
            case LEGEND_BONUS:
                Step check=p.hub(LEGEND);
                return check!=null && check.type==NO_TICKETS ? step(LEGEND_DONE) : null;
            default:return null;
        }
    }
}
