package io.github.umafarm.local;

import static io.github.umafarm.local.UraWeights.*;

/**
 * Ordinary URA pilot. Race, skill and global interruption handlers run before this one.
 * No Bitmap or game OCR text escapes the current task. Only the caller can dispatch a gesture.
 */
final class UraTraining {
    private final UraPolicy policy;
    private final boolean mechanical;
    private volatile int decisions;
    int decisions() {return decisions;}
    int decisionCompleted() {return ++decisions;}
    private UraWeights round;
    private int[] hud, lastCommitted, pendingMenu, pendingEvent, sentEvent;
    private int requested=-1, confirming=-1, misses;
    private long changedAt, committedAt, eventAt;
    private boolean opening, returning, summerSent;
    private int driveDecision=-1;
    void driveReserved(){driveDecision=decisions;}
    private long driveAt;
    private boolean pendingDrive,pendingFull;
    private boolean exam;
    private int research(UraFrame f)throws Exception {
        if(!exam && (round==null || !round.trackingExam()))return -1;
        String a=f.text(13,576,146,605),b=f.text(38,576,146,606);
        int n=TrainingHud.research(a,b);
        if(n>=0)return n;
        return TrainingHud.research(a,b,f.text(43,578,144,605),f.text(52,578,146,606));
    }

    UraTraining() {this(UraPolicy.DEFAULT);}
    UraTraining(UraPolicy policy) {this(policy,0);}
    UraTraining(UraPolicy policy,int decisions) {
        this(policy,decisions,false);
    }
    UraTraining(UraPolicy policy,int decisions,boolean mechanical) {
        this.policy=policy;
        this.mechanical=mechanical;
        // 66 is the end of the planning curve, not a cap on completed gestures.
        this.decisions=Math.max(0,decisions);
    }

    private static int r(int p) {return p>>16 & 255;}
    private static int g(int p) {return p>>8 & 255;}
    private static int b(int p) {return p & 255;}
    private static int lo(int p) {return Math.min(r(p),Math.min(g(p),b(p)));}
    private static boolean close(int p,int q,int tolerance) {
        return Math.abs(r(p)-r(q))<=tolerance && Math.abs(g(p)-g(q))<=tolerance && Math.abs(b(p)-b(q))<=tolerance;
    }
    private static boolean near(int[] before,int[] after) {
        if (before==null || after==null || before.length!=after.length) return false;
        int budget=after.length/100;
        for (int i=0;i<after.length;i++) if (!close(before[i],after[i],34) && --budget<0) return false;
        return true;
    }
    // Ignore moving characters, projected energy, seasonal background and transient notifications.
    private static boolean sameTurn(int[] before,int[] after) {
        return before!=null && after!=null && before[0]==after[0] && near(before,after);
    }
    private static int[] hud(UraFrame f,int goal) {
        // The space between both mechanical clocks changes with the scenery.
        // Keep the exact goal and the inside of its panel, excluding the border.
        int[] out=new int[1+276*10+(goal>0?58*18:64*30)];
        out[0]=goal;
        int n=1;
        for (int y=856;y<886;y+=3) for (int x=30;x<582;x+=2) out[n++]=f.pixel(x,y);
        if(goal>0) {
            for (int y=66;y<120;y+=3) for (int x=22;x<138;x+=2) out[n++]=f.pixel(x,y);
        } else {
            for (int y=88;y<178;y+=3) for (int x=14;x<142;x+=2) out[n++]=f.pixel(x,y);
        }
        return out;
    }
    // -1 unverified, 0 standard HUD, positive for the two-clock layout.
    private int header(UraFrame f) throws Exception {
        exam=false;
        if (lo(f.pixel(480,898))<203 || !TrainingHud.statsBand(f::pixel))return -1;
        if(!mechanical && f.diff("ot40",170,148,216,176)<.065 && f.diff("ot40",43,828,563,850)<.08)return 0;
        if(!f.alt(166,146,224,176).matches("[體体]力"))return -1;
        int goal=0;
        // During UGE the ordinary countdown slot contains the exam timer.
        // Use only the upper two crops for the career goal.
        TrainingHud.Clock clock=mechanical?f.ugeClock():TrainingHud.Clock.NONE;
        exam=clock==TrainingHud.Clock.EXAM;
        if(clock!=TrainingHud.Clock.NONE) {
            goal=TrainingHud.mechanicalTurn(f.text(91,91,147,122),f.text(16,64,91,120),
                    f.text(17,65,88,122));
            if(goal<1)return -1;
        } else if(!f.alt(45,155,111,181).equals("回合"))return -1;
        boolean labels=f.alt(33,822,572,854).equals("速度持久力力量意志力智力")
                || f.alt(70,825,132,852).equals("速度") && f.alt(515,825,584,852).equals("智力");
        return labels?goal:-1;
    }
    private static boolean menu(UraFrame f) throws Exception {
        if (!close(f.pixel(291,1034),0x2978ce,38) || !close(f.pixel(530,1021),0x29c2d6,45)) return false;
        return f.diff("ot40",8,10,62,29)<.11 && f.diff("ot40",317,995,396,1031)<.14 &&
                f.diff("ot40",557,999,644,1031)<.13 ||
                f.text(319,990,399,1036).matches("[訓训][練练]") && f.alt(555,990,650,1042).equals("技能");
    }
    private static boolean rest(UraFrame f) throws Exception {
        return f.diff("ot40",79,993,151,1032)<.105 || f.diff("usumRest",65,947,155,1036)<.075 ||
                f.alt(72,991,169,1040).equals("休息") ||
                TrainingHud.summer(f.alt(69,987,149,1014),f.alt(102,1012,159,1040));
    }
    private static int selected(UraFrame f) throws Exception {
        int selected=-1;
        for (int i=0;i<5;i++) {
            int x=X[i],blue=0;
            for (int y=918;y<947;y+=2) for (int u=x-43;u<x+43;u+=2) {
                int p=f.pixel(u,y);
                if (b(p)>225 && g(p)>108 && g(p)<207 && r(p)<58) blue++;
            }
            if (blue<380) continue;
            if (selected>=0) return -1;
            selected=i;
        }
        if (selected<0) return -1;
        if (!(f.diff("ot33",49,1213,120,1255)<.1 && f.diff("ot33",11,9,61,30)<.1) &&
                !f.alt(48,1212,122,1254).equals("返回")) return -1;
        int x=X[selected];
        if (!TrainingHud.decision(f.alt(x-37,1120,x+36,1152)) &&
                !TrainingHud.decision(f.text(x-37,1120,x+36,1152))) return -1;
        return selected;
    }
    private static int energy(UraFrame f,boolean preview) {
        int min=101,max=-1;
        for (int y=159;y<=163;y+=2) {
            int end=228;
            while (end<568 && lo(f.pixel(end,y))<=185) end++;
            if (end<=498 || end>=567) return -1;
            int[] bar=new int[end-228];
            for (int i=0;i<bar.length;i++) bar[i]=f.pixel(228+i,y);
            int fill=TrainingHud.fill(bar,preview);
            if (fill<0) return -1;
            int pct=(int)Math.rint(fill*100.0/bar.length);
            min=Math.min(min,pct); max=Math.max(max,pct);
        }
        return max-min<=2?min:-1;
    }
    private int[] stats(UraFrame f) throws Exception {
        int[] stats=new int[5];
        for (int i=0;i<5;i++) {
            int x=82+113*i;
            String s=f.alt(x-6,855,x+54,882);
            String t=f.alt(x-7,854,x+55,883);
            if (!s.equals(t) || !s.matches("[1-9][0-9]{0,3}")) {
                String u=f.text(x-6,855,x+54,882);
                if (!u.matches("[1-9][0-9]{0,3}") || !u.equals(s) && !u.equals(t)) return null;
                s=u;
            }
            stats[i]=Integer.parseInt(s);
            if (stats[i]>UraScenario.statLimit(mechanical?UraScenario.MECHA:UraScenario.NORMAL)) return null;
        }
        return stats;
    }
    private static int risk(UraFrame f,int x) throws Exception {
        int risk=Rules.risk(f.alt(x-60,912,x+66,950));
        if (risk<0) risk=Rules.risk(f.alt(x-72,913,x+72,950));
        if (risk<0) risk=Rules.risk(f.text(x-72,913,x+72,950));
        if (risk<0) risk=Rules.risk(f.text(x-64,916,x+63,950));
        return risk;
    }
    static int[] gains(UraFrame f,boolean mechanical) throws Exception {
        int[] out=new int[6];
        for (int i=0;i<6;i++) {
            int u=i==5?648:82+113*i;
            int ink=0;
            for (int y=779;y<820;y+=2) for (int x=u-32;x<u+32;x+=2) {
                int p=f.pixel(x,y);
                if (r(p)>225 && g(p)>75 && g(p)<216 && b(p)<115) ink++;
            }
            if (ink<12) continue;
            boolean band=mechanical && TrainingHud.bonusBand(f::pixel,u);
            if (ink<22 && !band)continue;
            // Skip the chevron next to a stat that reached 1200. Keep the
            // skill Pt crop inside the column to avoid counting outfit trim.
            int base=mechanical && i==5?TrainingHud.gain(f.alt(u-35,788,u+33,829)):0;
            if(mechanical && i==5 && base==0)base=TrainingHud.gain(f.text(u-39,787,u+39,830));
            if(mechanical && base==0)base=TrainingHud.gain(f.alt(u-39,787,u+39,830));
            if(mechanical && i!=5 && base==0)base=TrainingHud.gain(f.text(u-39,787,u+39,830));
            if(band && i!=5 && base==0) {
                String a=f.alt(u-17,788,u+46,829);
                if(TrainingHud.gain(a)>0 && a.equals(f.text(u-17,788,u+46,829)))base=TrainingHud.gain(a);
            }
            if(base==0)base=TrainingHud.gain(f.alt(u-39,775,u+39,824));
            if(base==0)base=TrainingHud.gain(f.text(u-39,775,u+39,824));
            out[i]=base;
            if(band && base>0) {
                String narrow=f.alt(u-35,747,u+35,788);
                int bonus=TrainingHud.gain(narrow);
                if(i==5 && bonus==0 && TrainingHud.hundred(narrow,f.alt(u-45,747,u+45,788)))bonus=100;
                if(bonus==0)bonus=TrainingHud.gain(f.text(u-35,747,u+35,788));
                out[i]+=bonus;
            }
        }
        return out;
    }
    private UraStep delay(UraFrame f,String reason) {
        if (changedAt==0) changedAt=f.receiptTime;
        if (f.receiptTime-changedAt>13000) return UraStep.stop((mechanical?"机械":"URA")+" · "+reason+"，已暂停");
        return UraStep.waitFor(reason,190);
    }
    private void clearPreview() {
        round=null;hud=null;requested=confirming=-1;opening=false;misses=0;
    }
    private UraStep commit(UraFrame f,int x,int y,String msg) {
        // Advance the curve only when the gesture callback confirms the tap.
        lastCommitted=hud;committedAt=f.receiptTime;clearPreview();returning=false;
        return UraStep.tap(x,y,msg,1900);
    }
    private UraStep home(UraFrame f,int[] now) throws Exception {
        if (opening && sameTurn(hud,now)) return delay(f,"等待训练预览打开");
        boolean charged=mechanical && now[0]>0 && !returning && MechaGear.charged(f::pixel);
        if (!sameTurn(pendingMenu,now)) {
            pendingMenu=now;changedAt=f.receiptTime;pendingDrive=charged;pendingFull=charged && MechaGear.full(f::pixel);
            return UraStep.waitFor("核对回合与五维",110);
        }
        int energy=energy(f,false);
        if(mechanical && energy>0)
            energy=TrainingHud.menuEnergy(energy,f.alt(316,164,356,194),f.alt(322,167,354,193),
                    f.alt(370,166,418,193),f.alt(369,165,419,195));
        int[] values=stats(f);
        if (energy<0 || values==null) return delay(f,"核对体力和属性");
        // A low energy boost requires the original two full width readings.
        // Narrow alternatives are reserved for non-spending preview scores.
        int remaining=exam?TrainingHud.research(f.text(13,576,146,605),f.text(38,576,146,606)):-1;
        // Only from the verified menu. Rebuild the entire preview after the
        // effect to avoid comparing gains from before and after activation.
        if(charged && pendingDrive && driveDecision!=decisions &&
                MechaGear.drive(energy,policy.rest,f.text(35,696,134,723),f.text(60,655,104,674),remaining>0,
                        pendingFull && MechaGear.full(f::pixel))) {
            driveDecision=decisions;driveAt=f.now;pendingMenu=null;pendingDrive=false;
            clearPreview();
            return UraStep.tap(81,658,MechaGear.OPEN+energy+"%",1200);
        }
        if(driveDecision==decisions && f.now-driveAt<2500)
            return UraStep.waitFor("等待驱动加速效果",340);
        hud=now;round=new UraWeights(energy,values,policy,decisions);
        round.exam(remaining);
        if(mechanical && now[0]>0 && energy>=UraWeights.MIN_ENERGY && !returning &&
                f.ugeClock()==TrainingHud.Clock.COUNTDOWN) {
            int days=TrainingHud.examIn(f.text(35,139,145,161),f.text(21,154,83,184),
                    f.text(24,155,87,186),f.text(84,154,145,185));
            if(days>0) {
                boolean race=now[0]<=days && TrainingHud.raceBeforeExam(now[0],days,
                        f.text(230,73,575,103),f.text(230,73,603,103));
                round.beforeExam(days,TrainingHud.research(f.text(13,576,146,605),f.text(38,576,146,606)),race);
            }
        }
        if (returning || energy<policy.rest) {
            if (!rest(f)) return delay(f,"核对休息入口");
            pendingMenu=null;
            return commit(f,118,1016,"休息 "+round.state());
        }
        pendingMenu=null;requested=confirming=-1;misses=0;opening=true;changedAt=f.receiptTime;
        return UraStep.tap(363,1011,"查看 "+round.state(),400);
    }
    private UraStep closePreview(UraFrame f,String msg) {
        returning=true;changedAt=f.receiptTime;
        return UraStep.tap(80,1232,msg,460);
    }
    private UraStep switchTo(UraFrame f,int i) {
        requested=i;changedAt=f.receiptTime;misses=0;
        return UraStep.tap(X[i],1081,"预览 "+LABEL[i],265);
    }
    private UraStep preview(UraFrame f,int[] now,int i) throws Exception {
        if (returning) return delay(f,"等待返回休息");
        if (round==null) {
            int energy=energy(f,true);
            int[] values=stats(f);
            if (energy<0 || values==null) return delay(f,"核对当前训练预览");
            hud=now;round=new UraWeights(energy,values,policy,decisions);changedAt=f.receiptTime;
            if (energy<policy.rest) return closePreview(f,"预览体力低，返回休息");
        }
        if (!sameTurn(hud,now)) return delay(f,"预览与回合不符");
        if (requested>=0 && i!=requested) return delay(f,"等待切至"+LABEL[requested]);
        opening=false;requested=-1;
        int risk=risk(f,X[i]);
        int[] gain=risk>=0 && risk<=policy.risk ? gains(f,mechanical) : new int[6];
        if ((risk<0 || risk<=policy.risk && gain[i]<=0) && ++misses<=2)
            return delay(f,"复核"+LABEL[i]+"训练与失败率");
        if (confirming==i) {
            int left=research(f);
            if (risk<0 || risk>policy.risk || gain[i]<=0 || !round.same(i,risk,gain) ||
                    !round.sameResearch(i,left)) {
                if(risk>=0 && risk<=policy.risk && gain[i]>0 && !round.same(i,risk,gain) &&
                        !java.util.Arrays.equals(round.stats,stats(f)))return delay(f,"训练预览五维变化");
                String why=LABEL[i]+"预览 · "+round.difference(i,risk,gain,left);
                if(round.recheck(i,risk,gain,left,f.now)) {
                    confirming=-1;misses=0;changedAt=f.receiptTime;
                    return UraStep.waitFor(why+"，重新比较本回合",245);
                }
                return delay(f,why);
            }
            return commit(f,X[i],1047,"训练 "+LABEL[i]+" "+round.summary());
        }
        if(mechanical && now[0]>0 && !round.started())round.mechanicalGears(MechaGear.mask(f::pixel));
        if(round.trackingExam() && risk>=0 && risk<=policy.risk)round.research(i,research(f));
        round.observe(i,risk,gain);
        int next=round.next();
        if (next>=0) return switchTo(f,next);
        int best=round.best();
        if (best<0) {
            if (round.energy>60) return UraStep.stop((mechanical?"机械":"URA")+" · 所有训练收益或风险未达要求");
            return closePreview(f,"没有合格训练，返回休息");
        }
        confirming=best;
        if (best!=i) return switchTo(f,best);
        changedAt=f.receiptTime;
        return UraStep.waitFor("确认"+LABEL[best]+"收益与失败率",110);
    }

    private static boolean summer(UraFrame f) throws Exception {
        if (!close(f.pixel(64,419),0x7dce08,36) || !close(f.pixel(580,829),0x66b801,35)) return false;
        return f.diff("usum1",253,393,461,433)<.065 && f.diff("usum1",232,624,479,654)<.065 &&
                f.diff("usum1",314,492,426,549)<.065 && f.diff("usum1",490,814,546,852)<.065 ||
                f.text(231,389,489,435).matches("[確确][認认]休息&外出") &&
                f.text(219,614,506,660).matches("[確确]定要休息[並并]且外出[嗎吗]\\?") &&
                f.text(480,812,558,854).equals("OK");
    }
    static boolean option(UraFrame f,int y,int color) {
        int mark=0,white=0;
        for (int x=32;x<71;x+=2) for (int v=y-21;v<y+19;v+=2)
            if (close(f.pixel(x,v),color,36)) mark++;
        if (mark<103 || mark>202) return false;
        for (int x=88;x<609;x+=6) for (int v=y-22;v<y+23;v+=5)
            if (lo(f.pixel(x,v))>235) white++;
        // The longer single-line translations occupy up to 42% of this band.
        return white>410;
    }
    private static int options(UraFrame f) throws Exception {
        int count;
        if (option(f,718,0x98dc2e) && option(f,830,0xffcc17)) count=2;
        else if (option(f,606,0x98dc2e) && option(f,718,0xffcc17) && option(f,830,0xff83b7)) count=3;
        else if (option(f,382,0x98dc2e) && option(f,494,0xffcc17) && option(f,606,0xff83b7)
                && option(f,718,0x56cbfb) && option(f,830,0x919dfb)) count=5;
        else return 0;
        if (f.diff("ot39",578,907,680,937)<.055 && f.diff("ot39",172,150,211,171)<.055 &&
                f.diff("ot39",358,1227,484,1264)<.055) return count;
        if (!f.alt(166,146,224,176).matches("[體体]力")) return 0;
        if (f.text(572,905,684,942).matches("[選选][項项]效果")) return count;
        // The needle event's follow-up has no effects button. Require its full
        // title and both labels before treating it as an event at all.
        return count==2 && UraEvent.confirmDecline(f.text(109,243,535,278),
                f.text(80,696,631,738),f.text(80,808,631,850)) ? count : 0;
    }
    private static int[] eventKey(UraFrame f,int count) {
        int[] key=new int[225*12*(count+1)];
        int n=0;
        for (int i=0;i<=count;i++) {
            int y=i==0 ? 260 : 830-112*(count-i);
            for (int v=y-18;v<y+18;v+=3) for (int x=80;x<530;x+=2) key[n++]=f.pixel(x,v);
        }
        return key;
    }
    private static boolean has(String s,String... words) {
        for (String word:words) if (s.contains(word)) return true;
        return false;
    }
    private static int duel(UraFrame f,String[] lines) {
        int chosen=-1,best=0;
        for (int i=0;i<3;i++) {
            if (!has(lines[i],"對","对")) return -1;
            int y=605+112*i,ink=0;
            for (int v=y-13;v<y+13;v++) for (int x=637;x<663;x++) if (b(f.pixel(x,v))<130) ink++;
            int score=(ink>330?2000:ink>280?1000:0)+
                    (has(lines[i],"速度")?7:has(lines[i],"持久")?5:has(lines[i],"智力")?4:3);
            if (score>best) {chosen=i;best=score;}
        }
        return chosen;
    }
    private static int pickEvent(String title,String[] rows,int energy) {
        String first=rows[0],second=rows[1];
        if (rows.length==3) {
            if (has(first,"健康") && has(rows[2],"技術","技术")) return energy>=0 && energy<80?0:2;
            if (has(second,"大吃特吃") && has(rows[2],"擅長","擅长")) return energy>=0 && energy<80?1:2;
            return 0;
        }
        if (has(first,"休息","量力而為","吃飽","回去吧","不要緊","早點回")) return 0;
        if (has(second,"休息","早點睡","早點回","量力而為","吃飽","算了吧")) return 1;
        return has(title+first+second,"自主訓","自主训","附近人家","不要被其他人","跳過","不聽說明","不需要說明")?1:0;
    }
    // The second option in this support event is four symbols and an ellipsis.
    // Keep the chain alive only when both the full first option and the symbol layout match.
    private static boolean symbolChoice(UraFrame f,String title,String first) {
        if(!title.matches("宇宙大冒[險险]\\([當当]天[來来]回\\)") ||
                !first.matches("[應应][該该][.…]+是一趟不[錯错]的旅行吧\\?")) return false;
        int[] centers={100,130,159,188,208,218,228,238,247,257};
        int spans=0,start=-1;
        for(int x=80;x<=550;x++) {
            boolean ink=false;
            for(int y=811;y<=847;y++) if(g(f.pixel(x,y))<126) {ink=true;break;}
            if (ink && start<0) start=x;
            if (!ink && start>=0) {
                if(spans>=centers.length || Math.abs((x+start)/2-centers[spans])>3 ||
                        (spans<4 ? x-start<16 || x-start>28 : x-start>6)) return false;
                spans++;start=-1;
            }
        }
        return spans==centers.length && start<0;
    }
    private UraStep event(UraFrame f,int count) throws Exception {
        int[] key=eventKey(f,count);
        if (near(key,sentEvent))
            return f.receiptTime-eventAt<13000 ? UraStep.waitFor("等候事件结束",410)
                    : UraStep.stop((mechanical?"机械":"URA")+" · 事件选项没有变化，未重复提交");
        if (!near(pendingEvent,key)) {
            pendingEvent=key;changedAt=f.receiptTime;
            return UraStep.waitFor("核对事件选项",125);
        }
        String[] rows=new String[count];
        boolean duel=count==3 && f.diff("ur1a",111,243,297,277)<.045;
        String title=f.text(109,243,535,278);
        if (title.isEmpty()) title=f.alt(109,243,535,278);
        if (count==3 && has(title,"對決","对决")) duel=true;
        String all=title;
        for (int i=0;i<count;i++) {
            int y=829-112*(count-1-i),right=duel?322:631;
            String row=f.text(80,y-21,right,y+21);
            if (row.isEmpty()) row=f.alt(80,y-21,right,y+21);
            if (row.isEmpty()) {
                int end=right;
                while (end>100) {
                    int y1=y-15;
                    while (y1<y+16 && g(f.pixel(end,y1))>135) y1++;
                    if (y1<y+16) break;
                    end--;
                }
                if (end>100) row=f.text(80,y-21,Math.min(right,end+10),y+21);
            }
            if (row.isEmpty() && count==2 && i==1 && symbolChoice(f,title,rows[0])) row="符号选项";
            if (row.isEmpty()) return delay(f,"核对事件选项文字");
            rows[i]=row;
            all+=row;
        }
        if (has(all,"寶石","宝石","購買","购买","鬧鐘","闹钟","轉籍","转籍","TP","靈藥","灵药","道具","放棄培育","放弃培育"))
            return UraStep.stop("URA · 事件涉及消耗或退出，已暂停");
        if (count==5) {
            if (!UraEvent.declineNeedles(title,rows)) return delay(f,"五项事件与竹针师选项不符");
            sentEvent=key;eventAt=f.receiptTime;pendingEvent=null;
            return UraStep.tap(287,829,"竹针师 · 选择算了，跳过针灸",1520);
        }
        if (UraEvent.needles(title)) {
            if (count!=2 || !UraEvent.confirmDecline(title,rows[0],rows[1]))
                return delay(f,"核对竹针师的确认选项");
            sentEvent=key;eventAt=f.receiptTime;pendingEvent=null;
            return UraStep.tap(287,717,"竹针师 · 确认还是算了",1520);
        }
        int pick=duel?duel(f,rows):pickEvent(title,rows,energy(f,false));
        if (pick<0) return delay(f,"复核对决项目");
        sentEvent=key;eventAt=f.receiptTime;pendingEvent=null;
        return UraStep.tap(duel?217:287,829-112*(count-1-pick),(duel?"对决":count==2?"二选":"三选")+" 第"+(pick+1)+"项",1520);
    }

    UraStep read(UraFrame f) throws Exception {
        if (summer(f)) {
            if (summerSent) return delay(f,"等待合宿休息完成");
            summerSent=true;changedAt=f.receiptTime;
            return UraStep.tap(521,828,"确认合宿休息和外出",1800);
        }
        int count=options(f);
        if (count>0) return event(f,count);
        pendingEvent=null;
        int goal=header(f);
        if (goal<0) return null;
        boolean menu=menu(f);
        int tab=menu ? -1 : selected(f);
        if (!menu && tab<0) return null;
        int[] now=hud(f,goal);
        if (sameTurn(lastCommitted,now)) {
            if (f.receiptTime-committedAt>18000) return UraStep.stop((mechanical?"机械":"URA")+" · 回合没有变化，未重复提交");
            return UraStep.waitFor("等待回合推进",400);
        }
        summerSent=false;sentEvent=null;
        return menu ? home(f,now) : preview(f,now,tab);
    }
}
