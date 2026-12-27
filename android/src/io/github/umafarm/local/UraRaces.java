package io.github.umafarm.local;

import java.util.regex.Pattern;

/**
 * Oguri has three additional race windows. Scarlet and Special Week can
 * make up a verified fan deficit before the Tulip Sho or Derby.
 * Enter only a selected target row or a checked turf race on its date.
 * A race costs a turn. Never dispatch its confirmation twice, even if the
 * previous list reappears before the network response.
 */
final class UraRaces {
    private final boolean oguri;
    private final UraProfile profile;
    private int debutFans=-1;
    private final boolean mechanical;
    UraRaces(UraProfile profile) {this(profile,-1);}
    UraRaces(UraProfile profile,int savedFans) {
        this(profile,savedFans,false);
    }
    UraRaces(UraProfile profile,int savedFans,boolean mechanical) {
        this.profile=profile;
        this.mechanical=mechanical;
        oguri=profile==UraProfile.OGURI;
        if(profile==UraProfile.SCARLET && savedFans>=1000 && savedFans<1750)debutFans=savedFans;
    }
    int debutFans() {return debutFans;}
    private static final Pattern COURSE=Pattern.compile("(?:阪神|東京|中山|京都|中京|新潟|札幌|函館|小倉|福島)草地[1-3][0-9]{3}m");
    private static final String HANS="新手級12月前半", OSAKA="資深級3月後半", VICTORIA="資深級5月前半";
    private static final String HANSHIN_MILE="阪神草地1600m", HANSHIN_2000="阪神草地2000m", TOKYO_MILE="東京草地1600m";

    private String last="", candidate="", course="", event="", date="";
    private long lastAt, receiptAt, candidateAt, submittedAt=-1;
    private int frame, candidateFrame;
    private int maidenStart=-1, maidenSubmitted=-1;

    private enum Ink {
        GREEN, PINK, GOLD, BLUE, RED, DIM;
        boolean matches(int p) {
            int r=p>>16&255,g=p>>8&255,b=p&255;
            switch(this) {
                case GREEN: return g>160 && g-r>17 && g-b>68;
                case PINK: return r>214 && r-g>58 && b-g>26;
                case GOLD: return r>213 && g>83 && r-b>98;
                case BLUE: return b>200 && b-r>65 && g>92;
                case RED: return r>220 && r-g>126 && r-b>126;
                case DIM: return r>=111 && r<=139 && Math.abs(r-g)<7 && Math.abs(r-b)<7;
                default: return false;
            }
        }
    }

    private static boolean ink(UraFrame f,Ink color,int x,int y,int r,int t,int minimum) {
        int n=0,hit=0;
        for(int j=y;j<t;j+=5) for(int i=x;i<r;i+=5) {
            n++;
            if(color.matches(f.pixel(i,j)))hit++;
        }
        return 100*hit>=minimum*n;
    }
    private static boolean green(UraFrame f,int x,int y,int r,int t,int min) {
        return ink(f,Ink.GREEN,x,y,r,t,min);
    }
    private static String normal(String s) {
        return s.replace(" ","").replace('！','!').replace('？','?')
                .replace('级','級').replace('资','資').replace('后','後').replace('东','東').replace('经','經')
                .replace('场','場').replace('参','參').replace('赛','賽').replace('竞','競')
                .replace('确','確').replace('认','認').replace('标','標').replace('达','達')
                .replace('继','繼').replace('续','續').replace('战','戰').replace('数','數')
                .replace('还','還').replace('决','決').replace('丝','絲').replace('获','獲').replace('会','會')
                .replace('荐','薦').replace('条','條').replace('内','內').replace('吗','嗎')
                .replace('赏','賞').replace('胜','勝').replace('览','覽');
    }
    private static String read(UraFrame f,int x,int y,int r,int t) throws Exception {
        String s=f.text(x,y,r,t);
        return normal(s.isEmpty()?f.alt(x,y,r,t):s);
    }
    private static boolean is(UraFrame f,int x,int y,int r,int t,String label) throws Exception {
        return label.equals(normal(f.text(x,y,r,t))) || label.equals(normal(f.alt(x,y,r,t)));
    }
    private static String track(UraFrame f,int left,int top,int right,int bottom) throws Exception {
        String s=normal(f.text(left,top,right,bottom));
        if(COURSE.matcher(s).matches())return s;
        s=normal(f.alt(left,top,right,bottom));
        return COURSE.matcher(s).matches()?s:"";
    }

    // A repeated result after a tap only waits. Confirmations also require
    // two separately observed frames containing the same course and controls.
    private UraStep act(UraFrame f,int x,int y,String label,int delay,boolean verify) {
        if(last.equals(label))
            return f.receiptTime-receiptAt<35000 ? UraStep.waitFor("等待回执 · "+label,350)
                    : UraStep.stop("未见回执，已暂停 · "+label);
        if(verify) {
            boolean consecutive=frame==candidateFrame+1;
            candidateFrame=frame;
            if(!consecutive || !label.equals(candidate) || f.now-candidateAt>5000) {
                candidate=label;
                candidateAt=f.now;
                return UraStep.waitFor("复核 · "+label,175);
            }
            if(f.now-candidateAt<90)return UraStep.waitFor("等待下一帧 · "+label,120);
        }
        candidate="";
        last=label;
        lastAt=f.now;
        receiptAt=f.receiptTime;
        return UraStep.tap(x,y,label,delay);
    }

    private UraStep inFlight(UraFrame f) {
        if(submittedAt<0)return null;
        if(f.receiptTime-submittedAt>65000)return UraStep.stop("参赛已确认，未见赛果，未再次报名");
        return UraStep.waitFor("已确认参赛，等待比赛画面",400);
    }

    private UraStep popup(UraFrame f) throws Exception {
        String header=read(f,191,303,538,354);
        if(header.startsWith("目標") && header.endsWith("不足")) {
            if(!is(f,441,895,600,943,"前往競賽") || !is(f,145,892,260,944,"取消"))return null;
            String remaining=read(f,161,378,558,434);
            if(profile==UraProfile.SPECIAL && header.equals("目標競賽粉絲數不足")
                    && is(f,124,764,552,800,"參加目標競賽所需的粉絲數不足。")
                    && is(f,123,799,389,837,"參加競賽以獲得粉絲吧。")) {
                if(remaining.endsWith("距離目標競賽還剩3回合"))
                    return act(f,197,919,"粉丝不足，返回核对赛期与目标",800,true);
                if(remaining.endsWith("距離目標競賽還剩2回合") || remaining.endsWith("距離目標競賽還剩1回合"))
                    return act(f,518,916,"粉丝不足，核对可报名的补赛",1050,true);
            }
            if(profile==UraProfile.MCQUEEN && header.equals("目標粉絲數不足") &&
                    is(f,130,775,397,819,"參加競賽以獲得粉絲吧。")) {
                if(remaining.equals("距離目標期限還剩3回合"))
                    return act(f,518,916,"粉丝不足，核对京都中距离赛",1050,true);
                if(remaining.equals("距離目標期限還剩2回合"))
                    return act(f,197,919,"粉丝不足，避开一哩赛并核对下期",800,true);
                if(remaining.equals("距離目標期限還剩1回合"))
                    return act(f,518,916,"粉丝不足，核对中山中距离赛",1050,true);
            }
            if(oguri && header.equals("目標粉絲數不足")) {
                if(remaining.endsWith("還剩3回合"))
                    return act(f,197,919,"粉丝不足，留到阪神赛期",750,true);
                if(remaining.endsWith("還剩2回合"))
                    return act(f,518,916,"粉丝不足，前往阪神",1050,true);
            }
            if(oguri && header.equals("目標達成次數不足") && remaining.endsWith("還剩4回合"))
                return act(f,516,916,"GⅠ目标不足，前往维多利亚一哩赛",1050,true);
            return UraStep.waitFor("目标提醒，核对剩余回合与参赛条件",420);
        }
        if(!is(f,276,303,446,354,"確認參賽"))return null;
        if(!is(f,275,825,449,864,"要參加競賽嗎?") || !is(f,145,892,260,944,"取消")
                || !is(f,451,892,582,944,"參賽"))return UraStep.waitFor("核对参赛确认页",300);
        String actual=track(f,37,663,254,705);
        if(actual.isEmpty())return UraStep.waitFor("确认页未读到草地赛场及米数",300);
        if(course.isEmpty() || f.now-lastAt>20000) {
            // Cold resume on a modal. Re-check the target, date and selected
            // row first. The course alone does not uniquely identify a race.
            return act(f,201,919,"返回核对赛事列表 · "+actual,850,true);
        }
        if(!actual.equals(course))return UraStep.stop("确认页与报名赛场不一致，未参赛");
        String dates=read(f,311,712,572,744);
        if(dates.isEmpty())return UraStep.waitFor("复核参赛日期",350);
        if(!date.equals(dates) && !((date.startsWith("經典級") || date.startsWith("資深級"))
                && dates.equals("經典級·資深級"+date.substring(3))))
            return UraStep.stop("确认页与报名日期不一致，未参赛");
        boolean maiden=event.startsWith("未获胜战 ");
        if(maiden && (maidenStart<1 || !is(f,11,366,129,416,"未獲勝") ||
                !is(f,260,463,452,526,date.substring(0,3)) || !is(f,250,517,468,578,"未獲勝戰")))
            return UraStep.waitFor("确认页复核未获胜战和级别",350);
        String label="确认参赛 · "+event+" "+course;
        UraStep result=act(f,516,918,label,1980,true);
        if(result.kind==UraStep.TAP) {
            submittedAt=f.receiptTime;
            maidenSubmitted=maiden?maidenStart:-1;
        }
        return result;
    }

    private static boolean selected(UraFrame f,boolean second) {
        int top=second?861:705, bottom=second?963:816;
        return green(f,18,top,53,top+30,10) && green(f,666,top,700,top+34,10)
                && green(f,18,bottom,53,bottom+38,10) && green(f,666,bottom,700,bottom+38,8);
    }

    private int derbyGap(UraFrame f) throws Exception {
        return UraFans.derbyShortage(profile,read(f,230,73,569,103),
                read(f,399,102,522,130),read(f,526,100,614,134));
    }
    private boolean upperRace(UraFrame f)throws Exception {
        return mechanical && f.ugeClock()!=TrainingHud.Clock.NONE && is(f,12,60,151,126,"上場");
    }
    private boolean finalRow(UraFrame f,String day)throws Exception {
        if (!mechanical || !f.finalTuningDone() || !day.equals("決勝系列賽舉辦中") ||
                !DailyNavigation.at(f::pixel,190,95,0x0ce2d6) || !DailyNavigation.at(f::pixel,192,102,0x0ce2d6) ||
                !DailyNavigation.at(f::pixel,207,97,0x0ce2d6) || !DailyNavigation.at(f::pixel,271,743,0xecb20e) ||
                !is(f,12,60,151,126,"上場") || !is(f,0,0,142,36,"競賽一覽")) return false;
        String goal=f.text(230,73,603,103);
        String stage=goal.equals("於URA決勝系列賽決賽獲得第1名") ?
                f.text(115,805,175,831) : f.text(80,793,211,832);
        return TrainingHud.finalRow(f.text(28,134,137,181),f.text(163,82,227,118),
                f.text(153,34,373,67),goal,day,f.text(268,723,318,754),stage,f.text(369,96,628,135));
    }
    private int maidenGap(UraFrame f,String day)throws Exception {
        if(profile!=UraProfile.SPECIAL || !mechanical || UraFans.maidenTurns(day)<1 ||
                !is(f,153,34,373,67,day) || !is(f,91,91,147,122,"回合"))return -1;
        String condition=read(f,266,104,494,134);
        if(!"參賽條件未獲勝戰第1名·".equals(condition))return -1;
        String count=read(f,533,104,614,135), remaining=read(f,482,102,603,133);
        if(("還剩"+count).equals(remaining))remaining=read(f,467,102,610,136);
        return UraFans.maidenGap(profile,day,TrainingHud.turn(read(f,16,64,91,120),read(f,17,65,88,122)),
                read(f,234,73,483,103),condition,remaining,count);
    }
    private String maidenRow(UraFrame f,boolean second)throws Exception {
        String place=second?track(f,317,876,510,910):track(f,315,719,504,758);
        if(place.isEmpty())return "";
        String race=second?read(f,79,924,209,968):read(f,82,771,202,816);
        String tag=second?read(f,265,879,322,908):read(f,258,723,326,759);
        String prize=second?read(f,315,924,456,966):read(f,318,780,455,819);
        return UraFans.maidenRace(race,tag,place,prize)?place:"";
    }
    private static int juniorGap(UraFrame f)throws Exception {
        return UraFans.juniorGap(read(f,230,73,478,102),read(f,391,104,615,135),
                read(f,536,102,604,134));
    }
    private UraStep list(UraFrame f) throws Exception {
        if(!is(f,307,1055,418,1105,"參賽"))return null;
        boolean first=selected(f,false), second=selected(f,true);
        if(first==second)return UraStep.waitFor("等待唯一选中赛事",300);
        String day=read(f,207,610,527,677);
        if(day.isEmpty())return UraStep.waitFor("重读赛期",350);
        String category="自选赛";
        int fansBefore=-1;
        String place;
        if(first && is(f,101,706,189,735,"目標") && (is(f,13,98,143,171,"上場") || upperRace(f) || finalRow(f,day))) {
            category="目标赛";
            place=track(f,320,724,504,757);
        } else if(mechanical && profile==UraProfile.SPECIAL && UraFans.maidenTurns(day)>0) {
            int gap=maidenGap(f,day);
            if(gap<=0 || !is(f,13,4,101,38,"競賽一覽") ||
                    !UraFans.maidenTotal(gap,read(f,22,531,105,555),read(f,50,550,136,586)))
                return UraStep.waitFor("核对如月赏前未获胜战、回合与粉丝总数",370);
            place=maidenRow(f,false);
            boolean chooseSecond=place.isEmpty();
            if(chooseSecond)place=maidenRow(f,true);
            if(place.isEmpty())return UraStep.waitFor("未找到可核实的草地中距离未获胜战",385);
            if(chooseSecond!=second)return act(f,301,chooseSecond?930:786,"改选未获胜战 · "+day+" "+place,900,true);
            if(!is(f,330,543,570,587,day) || !is(f,430,330,574,377,"未獲勝戰"))
                return UraStep.waitFor("核对已选未获胜战的名称与赛期",390);
            category="未获胜战";
            fansBefore=1000-gap;
        } else if(!UraFans.juniorTrack(profile,day).isEmpty()) {
            int gap=juniorGap(f);
            if(!is(f,13,4,101,38,"競賽一覽") || !is(f,330,543,570,587,day) ||
                    !UraFans.juniorTotal(gap,read(f,22,531,105,555),read(f,49,551,174,585)))
                return UraStep.waitFor("核对新手级赛期、粉丝和差额是否合计 3000",340);
            String top=track(f,315,719,504,758),bottom=track(f,317,876,510,910);
            boolean a=UraFans.juniorRace(gap,day,top,read(f,318,780,455,819));
            boolean b=UraFans.juniorRace(gap,day,bottom,read(f,315,924,456,966));
            if(a==b)return UraStep.waitFor("未核实唯一的"+UraFans.juniorTrack(profile,day)+"及粉丝奖励",370);
            place=a?top:bottom;
            if(a!=first)return act(f,301,a?786:930,"改选补粉赛 · "+day+" "+place,900,true);
            category="补粉赛";
        } else if(HANS.equals(day) && (oguri && read(f,230,73,478,102).contains("3000名粉絲")
                || UraFans.beforeTulip(profile,day,read(f,230,73,569,103),debutFans))) {
            if(!oguri && !UraFans.sameTotal(debutFans,read(f,22,531,105,555),read(f,49,551,174,585)))
                return UraStep.waitFor("核对郁金香赏前的实际粉丝数",350);
            // The recommended first race grants only 1,000 fans. Choose
            // the second row and wait for its selection corners to move.
            place=track(f,317,876,510,910);
            if(!HANSHIN_MILE.equals(place))return UraStep.waitFor("未找到阪神草地一哩赛",300);
            if(!second)return act(f,301,930,"改选阪神新手级赛",900,true);
        } else if(profile==UraProfile.SPECIAL && !UraFans.qualifyingTrack(day).isEmpty()) {
            int gap=derbyGap(f);
            if(!UraFans.derbyTotal(gap,read(f,22,531,105,555),read(f,49,551,174,585)))
                return UraStep.waitFor("核对日本打比粉丝数和差额是否合计 6000",340);
            String top=track(f,315,719,504,758),bottom=track(f,317,876,510,910);
            boolean a=UraFans.qualifyingRace(gap,day,top,read(f,318,780,455,819));
            boolean b=UraFans.qualifyingRace(gap,day,bottom,read(f,315,924,456,966));
            if(a==b)return UraStep.waitFor("核对补赛场地、米数和粉丝奖励",370);
            place=a?top:bottom;
            if(a!=first)return act(f,301,a?786:930,"改选日本打比前补赛 · "+place,900,true);
            category="补粉赛";
        } else if(oguri && first && (OSAKA.equals(day) || VICTORIA.equals(day)) && missingWins(f)) {
            place=track(f,315,719,504,758);
            if(!(OSAKA.equals(day)?HANSHIN_2000:TOKYO_MILE).equals(place))
                return UraStep.waitFor("核对自选赛日期及草地距离",350);
        } else return UraStep.waitFor("未匹配目标赛或计划内自选赛",400);
        if(place.isEmpty())return UraStep.waitFor("赛事列表未读到场地及米数",350);
        String label="报名 · "+category+" "+day+" "+place;
        UraStep step=act(f,362,1082,label,750,true);
        if(step.kind==UraStep.TAP) {
            event=category+" "+day;
            date=day;
            course=place;
            maidenStart=fansBefore;
        }
        return step;
    }

    private static boolean missingWins(UraFrame f) throws Exception {
        return read(f,230,73,478,102).contains("上榜2次前3名")
            && read(f,391,104,615,135).matches("達成條件還剩[12]次");
    }

    private UraStep schedule(UraFrame f) throws Exception {
        // The extra laboratory button moves the mandatory race into the centre.
        // Both red banners, both neighbouring labels and the pink panel must agree.
        if(mechanical && ink(f,Ink.PINK,256,1102,466,1127,39) &&
                ink(f,Ink.RED,265,990,450,1023,28) && upperRace(f) && is(f,8,4,76,33,"培育") &&
                is(f,300,979,420,1030,"上場") && is(f,63,1080,177,1139,"技能") &&
                is(f,535,1083,670,1137,"實驗室"))
            return act(f,360,1107,"目标日 · 打开比赛",850,true);
        if(ink(f,Ink.PINK,419,1110,578,1130,38) && is(f,13,98,143,171,"上場")
                && is(f,8,4,76,33,"培育") && is(f,446,976,581,1032,"上場"))
            return act(f,511,1107,"目标日 · 打开比赛",850,true);
        if((!oguri && profile!=UraProfile.SPECIAL && profile!=UraProfile.MCQUEEN &&
                (profile!=UraProfile.SCARLET || debutFans<1000 || debutFans>=1750))
                || !ink(f,Ink.BLUE,284,1009,432,1031,45))return null;
        if(mechanical ? !ink(f,Ink.PINK,547,1147,673,1178,32) : !ink(f,Ink.PINK,470,1148,630,1176,40))return null;
        String date=mechanical && f.ugeClock()!=TrainingHud.Clock.NONE
                ?read(f,153,34,373,67):read(f,6,30,205,70);
        boolean maiden=mechanical && profile==UraProfile.SPECIAL && UraFans.maidenTurns(date)>0;
        String junior=UraFans.juniorTrack(profile,date);
        if(profile==UraProfile.MCQUEEN && junior.isEmpty())return null;
        if(junior.isEmpty() && !maiden && UraFans.qualifyingTrack(date).isEmpty() && !HANS.equals(date) &&
                !OSAKA.equals(date) && !VICTORIA.equals(date))return null;
        if(mechanical && !(is(f,319,990,399,1036,"訓練") && is(f,370,1134,510,1181,"實驗室") &&
                is(f,569,1135,650,1177,"競賽")))return null;
        int x=mechanical?608:554;
        if(!junior.isEmpty()) {
            if(!is(f,8,4,76,33,"培育") || !read(f,230,73,478,102).equals("累積3000名粉絲"))return null;
            int gap=juniorGap(f);
            if(gap>0)return act(f,x,1130,"补粉丝 · "+junior+" · 还差 "+gap+" 人",1050,true);
            return read(f,391,104,615,135).contains("還剩")?
                    UraStep.waitFor("核对新手级中距离补赛的粉丝缺口",360):null;
        }
        if(maiden && is(f,8,4,76,33,"培育")) {
            int gap=maidenGap(f,date);
            if(gap>0)return act(f,x,1127,"如月赏前核对未获胜战 · "+date+" · 还差 "+gap+" 人",1060,true);
            if(is(f,266,104,494,134,"參賽條件未獲勝戰第1名·"))
                return UraStep.waitFor("复核未获胜战的回合和粉丝缺口",330);
        }
        if(profile==UraProfile.SPECIAL) {
            if(UraFans.qualifyingTrack(date).isEmpty() || !is(f,8,4,76,33,"培育"))return null;
            int gap=derbyGap(f);
            if(gap<1)return null;
            return act(f,x,1130,"日本打比前补粉丝 · 还差 "+gap+" 人",1050,true);
        }
        if(!HANS.equals(date) && !OSAKA.equals(date) && !VICTORIA.equals(date))return null;
        if(!is(f,8,4,76,33,"培育"))return null;
        if(!oguri) {
            if(!UraFans.beforeTulip(profile,date,read(f,230,73,569,103),debutFans))return null;
            return act(f,x,1130,"郁金香赏前补粉丝 · "+debutFans+"/1750",1050,true);
        }
        if(HANS.equals(date)) {
            if(!read(f,230,73,478,102).contains("3000名粉絲") || !read(f,391,104,615,135).contains("還剩"))return null;
            return act(f,x,1130,"补粉丝 · 阪神",1050,true);
        }
        if(missingWins(f))return act(f,x,1130,OSAKA.equals(date)?"选择大阪杯":"选择维多利亚一哩赛",1050,true);
        return null;
    }

    private UraStep afterGoal(UraFrame f) throws Exception {
        if(!is(f,307,1087,414,1135,"繼續"))return null;
        if(is(f,43,975,165,1005,"目標達成數")) {
            if(read(f,138,162,480,200).contains("下一個目標"))
                return act(f,361,1112,"下一目标",1250,false);
            if(RacePageReader.nextGoalRow(720,1280,f::pixel))
                return act(f,361,1112,"下一目标",1250,true);
        }
        if(is(f,196,682,532,735,"已達成所有目標!"))
            return act(f,355,1110,"角色目标完成",1650,false);
        // Confetti occasionally covers the first glyph. Verify the red CLEAR
        // stamp too before accepting the remaining three characters.
        if(ink(f,Ink.RED,28,677,89,735,18) && (read(f,147,277,566,403).contains("標達成")
                || read(f,147,281,590,394).contains("標達成") || read(f,173,296,512,391).contains("標達成")))
            return act(f,360,1112,"目标达成",1400,true);
        return null;
    }

    private UraStep raceResult(UraFrame f) throws Exception {
        if(RacePageReader.centeredRanking(720,1280,f::pixel) &&
                RacePageReader.rankingLabels(read(f,574,454,691,491),read(f,310,1150,414,1207),read(f,562,710,688,746),
                        read(f,571,854,680,890),read(f,568,995,681,1030)))
            return act(f,360,1176,"排名表 · 继续",2100,true);
        RacePageReader.Page page=RacePageReader.read(720,1280,f::pixel);
        switch(page) {
            case WATCH:
                if(submittedAt<0)submittedAt=f.receiptTime;
                return act(f,249,1174,"观看结果",2950,true);
            case FIRST:
                return act(f,410,804,"赛果 · 第1名",2120,true);
            case RIVAL:
                return act(f,318,758,"对手赛果",1500,true);
            case SCORE:
                return act(f,360,830,"关闭比赛成绩",1250,true);
            case NEXT:
                return act(f,511,1176,"排名表 · 继续",2100,true);
            case REWARD:
                return act(f,510,1225,"比赛奖励 · 继续",2100,true);
            default:break;
        }
        // Rank other than first. The dark results overlay must say both
        // TAP and a placement. No gesture below ever touches the clock.
        if(ink(f,Ink.DIM,162,33,227,58,85) && is(f,307,1031,418,1087,"TAP")) {
            String rank=read(f,211,692,498,867);
            if(rank.matches("第(?:[1-9]|1[0-8])"))return act(f,410,804,"赛果 · "+rank+"名",2000,true);
        }
        // The title length on the final differs from the normal winner header.
        if(green(f,470,1148,630,1176,68) && is(f,139,1148,304,1203,"繼續挑戰")
                && is(f,469,1152,554,1196,"繼續"))
            return act(f,511,1176,"排名表 · 继续",2100,true);
        RacePageReader.RewardLayout layout=RacePageReader.rewardPanel(720,1280,f::pixel,
                (l,t,r,b,text)->is(f,l,t,r,b,text));
        if(layout==RacePageReader.RewardLayout.CONCERT_AND_NEXT)
            return act(f,510,1225,"比赛奖励 · 继续",2100,true);
        if(layout==RacePageReader.RewardLayout.NEXT_ONLY)
            return act(f,358,1222,"系列赛奖励 · 继续",2200,true);
        if((green(f,454,1222,579,1245,60)||green(f,244,1226,429,1245,70))
                && read(f,193,1076,532,1113).contains("上限的報酬將送至禮物盒")) {
            if(green(f,244,1226,429,1245,70) && is(f,310,1199,411,1249,"繼續"))
                return act(f,358,1222,"系列赛奖励 · 继续",2200,true);
            if(green(f,454,1222,579,1245,60) && is(f,460,1199,570,1249,"繼續"))
                return act(f,510,1225,"比赛奖励 · 继续",2100,true);
        }
        return null;
    }

    static String maidenResult(UraFrame f,int start)throws Exception {
        int total=UraFans.maidenReceipt(start,read(f,69,816,168,879),read(f,193,819,438,875));
        if(total<0)return "粉丝回执待核对";
        return "粉丝 "+start+"→"+total+(total>=1000?"，人数达标":"，仍差 "+(1000-total)+" 人");
    }
    UraStep read(UraFrame f) throws Exception {
        frame++;
        UraStep route=raceResult(f);
        if(route!=null) {
            if(maidenSubmitted>0 && route.kind==UraStep.TAP && route.msg.equals("比赛奖励 · 继续")) {
                String detail=maidenResult(f,maidenSubmitted);
                // This is a receipt only. The goal banner on the next turn
                // determines eligibility. Never infer a win from fan count.
                route=UraStep.tap(route.x,route.y,route.msg+" · 未获胜战"+detail,route.delay);
                maidenSubmitted=-1;
            }
            if(profile==UraProfile.SCARLET && route.kind==UraStep.TAP && route.msg.equals("比赛奖励 · 继续")) {
                debutFans=is(f,69,816,168,879,"粉絲數") ? UraFans.debut(read(f,193,819,438,875)) : -1;
            }
            if(route.kind==UraStep.TAP && !route.msg.equals("观看结果")) {
                course=event="";
                submittedAt=-1;
            }
            return route;
        }
        if(submittedAt>=0)return inFlight(f);
        if(!course.isEmpty() && !last.startsWith("报名 · "))course=event=date="";
        if(green(f,32,303,198,348,80) && green(f,406,892,630,946,63))return popup(f);
        if(green(f,243,1156,478,1205,76) && is(f,215,30,513,102,"競賽推薦功能")
                && is(f,302,1151,420,1204,"決定"))
            return act(f,365,1181,"保留竞赛推荐设置",980,true);
        if(green(f,254,1055,479,1100,80)) {
            UraStep registration=list(f);
            if(registration!=null)return registration;
        }
        if(green(f,284,1087,439,1137,75)) {
            UraStep completion=afterGoal(f);
            if(completion!=null)return completion;
        }
        if(ink(f,Ink.GOLD,303,995,411,1017,65) && ink(f,Ink.GOLD,284,1087,439,1137,65)
                && read(f,250,1010,474,1084).startsWith("因子繼承"))
            return act(f,357,1048,"因子继承",3220,false);
        return schedule(f);
    }
}
