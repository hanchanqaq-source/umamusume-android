package io.github.umafarm.local;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.github.umafarm.local.UraFinish.*;

/**
 * TW normal URA skill list, in-run and at settlement. Every decision consumes a fresh
 * frame. Only the reviewed list of local skill points may be submitted. No resets.
 */
final class UraSkills {
    private enum Phase { IDLE, OPEN, COMPACT, SCAN, SELECT, REVIEW, SUBMITTED, RETURN, EXITING, END, ADOPT, REOPEN }
    private Phase phase=Phase.IDLE;
    private final UraFinish finish;
    private final Set<String> wanted=new LinkedHashSet<>(), learned=new LinkedHashSet<>();
    private final Map<String,Item> seen=new LinkedHashMap<>(), chosen=new LinkedHashMap<>();
    private final Map<String,String> overBudget=new LinkedHashMap<>(), unpriced=new LinkedHashMap<>();
    private String notes="";
    private final Set<String> marked=new LinkedHashSet<>();
    private boolean finalPass,midOpened,restoreOff,restoring;
    private boolean finalSent,sawReceipt,uncertain;
    private long toggleAt,closedAt=-1;
    private boolean closeRetried;
    private int receiptFrames;
    private int unchanged;
    private boolean retried,deferred;
    private int initialPoints=-1;
    private int budget,scrolls,position=-1,timeout;
    private final int[] sample=new int[2880];
    private int stableTop;
    private boolean settling;
    private Item pending;
    private int pendingY;
    private int style=1;
    private final UraProfile runner;
    private String warmup="";
    private String entryKey="";
    private final UraSkillWindow.Opening warmupMenu=new UraSkillWindow.Opening();

    private static final class Item {
        final String name,id;
        final int price,priority;
        Item(String name,int price,int priority) {
            this.name=name;
            this.id=id(name);
            this.price=price;
            this.priority=priority;
        }
    }

    UraSkills(String targets) {
        this(targets,UraProfile.OGURI);
    }
    private final boolean mechanical;
    UraSkills(String targets,UraProfile runner) {
        this(targets,runner,false);
    }
    UraSkills(String targets,UraProfile runner,boolean mechanical) {
        this.runner=runner;
        this.mechanical=mechanical;
        finish=new UraFinish(targets,runner);
        if (targets!=null) for (String name:SkillPlan.parse(targets).values()) wanted.add(id(name));
        for (String name:wanted) {
            int g=SkillGroups.group(name);
            if (g<0) g=SkillGroups.group(name+"○");
            if (g>=0 && g<4) {style=g;break;}
        }
    }

    String result() {return finish.result();}
    String planNotes() {return notes;}
    boolean active() {return phase!=Phase.IDLE;}
    boolean returningHome() {return phase==Phase.END && finish.returningHome();}
    boolean readingFactors() {return phase==Phase.END && finish.readingFactors();}

    private static String id(String name) {
        return key(name).replace("〇","○").replaceAll("[○◎]$","");
    }

    private UraStep waitForPage(String why) {
        if (++timeout>62) return UraStep.stop("未确认"+why+"，没有重复提交");
        // Poll through the settling tail. Still require two matching frames
        // and verify points, the visible rows and scroll overlap separately.
        return UraStep.waitFor("等待"+why,"技能列表稳定".equals(why) && timeout<7 ? 180 : 580);
    }

    private UraStep enter(boolean end) {
        midOpened=true;
        sawReceipt=uncertain=false;
        finalPass=end;
        position=-1;
        budget=-1;
        scrolls=timeout=unchanged=0;
        retried=deferred=false;
        initialPoints=-1;
        settling=false;
        pending=null;
        seen.clear();
        chosen.clear();
        overBudget.clear();
        unpriced.clear();
        notes="";
        marked.clear();
        phase=Phase.OPEN;
        return end ? UraStep.tap(192,1057,"检查最终技能",995)
                : UraStep.tap(592,1006,warmup+" · 赛前补技能",970);
    }

    private boolean beforeRace(UraFrame f) throws Exception {
        // Costly OCR is gated by the training menu's right-hand skill button.
        int c=f.pixel(543,1018);
        if(red(c)>=95 || green(c)<=164 || blue(c)<=181)return false;
        boolean upper=mechanical && f.ugeClock()!=TrainingHud.Clock.NONE;
        String date=upper?f.text(153,34,373,67):f.text(6,30,205,70);
        if(!UraSkillWindow.date(runner,date))date=upper?f.alt(153,34,373,67):f.alt(6,30,205,70);
        if(!UraSkillWindow.date(runner,date))return false;
        warmup=UraSkillWindow.match(runner,date,f.text(171,77,451,119));
        if(warmup.isEmpty())warmup=UraSkillWindow.match(runner,date,f.alt(171,77,451,119));
        if(warmup.isEmpty())warmup=UraSkillWindow.match(runner,date,f.text(226,68,595,104));
        if(warmup.isEmpty() || !has(f,566,989,644,1039,"技能") ||
                !has(f,4,0,130,37,"培育") ||
                !f.text(322,998,402,1034).matches("[訓训][練练]"))return false;
        entryKey=date+"/"+warmup;
        return true;
    }

    private static boolean skillPage(UraFrame f) throws Exception {
        return enabled(f,313,423) && enabled(f,456,420) &&
                has(f,4,0,130,37,"获得技能") && has(f,311,400,472,440,"现有技能") &&
                has(f,580,1054,671,1109,"重置");
    }

    private static boolean review(UraFrame f) throws Exception {
        return heading(f,56) && enabled(f,616,1184) &&
                has(f,224,40,498,90,"技能获得确") && has(f,196,1084,530,1133,"获得以上技能") &&
                key(f.text(444,1155,599,1208)).equals("获得技能");
    }

    private static boolean completed(UraFrame f) throws Exception {
        return heading(f,412) && has(f,232,389,510,439,"技能获得完") &&
                has(f,283,742,438,784,"已获得技能") && has(f,293,812,426,854,"关闭");
    }

    private UraStep closeReceipt(UraFrame f,String text) {
        closedAt=f.now;
        receiptFrames=0;
        closeRetried=false;
        return UraStep.tap(360,834,text,900);
    }

    // Only the read-only "obtained" receipt can be dismissed twice. Re-check
    // its title, body and Close button, never the dialog which spends points.
    private UraStep closing(UraFrame f) throws Exception {
        if (closedAt<0) return null;
        if (!completed(f)) {
            receiptFrames=0;
            if (skillPage(f)) closedAt=-1;
            return null;
        }
        if (!closeRetried && f.now-closedAt>=1600 && ++receiptFrames>=2) {
            closeRetried=true;
            return UraStep.tap(360,834,"技能已到账 · 再次关闭回执",950);
        }
        return waitForPage("技能获得回执关闭");
    }

    // Called only when re-attaching to a previously reserved career. Keep the
    // initial IDLE detector restricted to the two regular training menu entries.
    UraStep recover(UraFrame f) throws Exception {
        if (active()) return read(f);
        SharedPreferences prefs=history(f);
        long run=prefs.getLong("sent",0);
        if (run<=0) return null;
        midOpened=prefs.getLong("midSkillsSent",0)==run;
        finalSent=prefs.getLong("finalSkillsSent",0)==run;
        restoreOff=prefs.getLong("compactChanged",0)==run;
        UraStep step=finish.recover(f);
        if (step!=null) {
            phase=Phase.END;
            return step;
        }
        if (skillPage(f) || review(f) || completed(f)) {
            phase=Phase.ADOPT;
            return adopt(f);
        }
        if (finalSent && finalMenu(f)) return endRun();
        return null;
    }

    private UraStep endRun() {
        phase=Phase.END;
        timeout=0;
        return UraStep.tap(521,1066,"完成本次培育 · 留存因子",1010);
    }

    private UraStep adopt(UraFrame f) throws Exception {
        if (!sawReceipt && completed(f)) {
            sawReceipt=true;
            timeout=0;
            return closeReceipt(f,"接续已获得技能回执，跳过本次学习");
        }
        if (review(f) || (skillPage(f) && enabled(f,287,1079))) {
            uncertain=true;
            return waitForPage("重启前技能勾选或扣点的回执，请核对");
        }
        if (!skillPage(f)) return waitForPage("接续技能列表");
        int c=f.pixel(287,1079);
        if (red(c)<70 || red(c)>104 || green(c)<110 || green(c)>149 || blue(c)>30 ||
                !has(f,292,1057,427,1106,"决定") || !settled(f,0))
            return waitForPage("确认技能页没有勾选");
        boolean mid=has(f,42,1214,132,1258,"返回"), end=has(f,42,1152,132,1196,"返回");
        if (mid==end) return waitForPage("辨别回合内或终局技能页");
        finalPass=end;
        if (!uncertain && !sawReceipt && !(end?finalSent:midOpened)) {
            phase=Phase.REOPEN;
            timeout=0;
            return UraStep.tap(76,end?1172:1234,"技能页没有勾选 · 返回菜单重新核对",925);
        }
        midOpened=true;
        phase=Phase.RETURN;
        return leave(f);
    }

    private boolean reserveSkills(UraFrame f) {
        SharedPreferences prefs=history(f);
        long run=prefs.getLong("sent",0);
        String key=finalPass?"finalSkillsSent":"midSkillsSent";
        return run>0 && prefs.getLong(key,0)!=run && prefs.edit().putLong(key,run).commit();
    }

    UraStep read(UraFrame f) throws Exception {
        UraStep closingStep=closing(f);
        if (closingStep!=null) return closingStep;
        if (phase==Phase.ADOPT) return adopt(f);
        if (phase==Phase.REOPEN) {
            if (skillPage(f)) return waitForPage("接续技能菜单");
            if (finalPass && !finalMenu(f)) return waitForPage("接续培育结束页");
            phase=Phase.IDLE;
        }
        if (phase==Phase.END) {
            UraStep step=finish.read(f);
            if (step==null) return waitForPage(finish.waitingFor());
            timeout=0;
            return step;
        }
        if (phase==Phase.EXITING) {
            if (!finalPass) {
                if (skillPage(f)) return waitForPage("返回训练菜单");
                phase=Phase.IDLE;
            } else {
                if (!finalMenu(f)) return waitForPage("返回培育结束页");
                return endRun();
            }
        }
        if (phase==Phase.IDLE) {
            if (finalMenu(f)) return finalSent?endRun():enter(true);
            if (!midOpened && beforeRace(f)) {
                if(!warmupMenu.ready(entryKey,f.now))return UraStep.waitFor("核对赛前技能入口",590);
                return enter(false);
            }
            warmupMenu.clear();
            return null;
        }
        if (phase==Phase.REVIEW) {
            if (review(f)) {
                if (!reserveSkills(f)) return UraStep.stop("本阶段已提交或未能保存技能进度，未重发扣点");
                phase=Phase.SUBMITTED;
                timeout=0;
                return UraStep.tap(516,1180,"仅使用技能点 · 确认 "+String.join("、",marked),2180);
            }
            return waitForPage("技能获得确认");
        }
        if (phase==Phase.SUBMITTED) {
            if (completed(f)) {
                learned.addAll(marked);
                phase=Phase.RETURN;
                timeout=0;
                return closeReceipt(f,"已确认习得 · "+String.join("、",marked));
            }
            return waitForPage("技能扣点回执");
        }
        if (!skillPage(f)) {
            unchanged=0;
            if(phase==Phase.OPEN && !finalPass && beforeRace(f)) {
                if(warmupMenu.ready(entryKey,f.now))
                    return UraStep.tap(592,1006,warmup+" · 仍在原主页，重试一次打开技能",1120);
            } else warmupMenu.clear();
            return waitForPage("技能列表");
        }
        warmupMenu.seal();
        if (phase==Phase.RETURN) return leave(f);
        if (!enabled(f,99,979)) {
            boolean off=has(f,37,971,177,1008,"省略") && has(f,37,971,177,1008,"OFF");
            if (phase==Phase.OPEN && off && !enabled(f,287,1079)) {
                if (++unchanged<2) return waitForPage("技能说明开关稳定");
                initialPoints=points(f);
                SharedPreferences prefs=history(f);
                if (!prefs.edit().putLong("compactChanged",prefs.getLong("sent",0)).commit())
                    return UraStep.stop("没能记录说明开关，未切换简表");
                restoreOff=true;
                phase=Phase.COMPACT;
                toggleAt=f.now;
                timeout=unchanged=0;
                return UraStep.displayToggle(95,"切换省略说明");
            }
            // Only retry the presentation toggle. Never replay a choice or a point purchase.
            if (!off || f.now-toggleAt<1550 || enabled(f,287,1079)) unchanged=0;
            else if (phase==Phase.COMPACT && ++unchanged>=2) {
                if(!retried) {
                    retried=true;
                    unchanged=0;
                    toggleAt=f.now;
                    return UraStep.displayToggle(130,"说明仍为 OFF · 重试一次");
                }
                // Only a clean mid-career list can be deferred. No selections,
                // no lost points, and never skip the last chance to spend them.
                if(!finalPass && f.now-toggleAt>=3200 && initialPoints>0 &&
                        pending==null && marked.isEmpty() && chosen.isEmpty() &&
                        points(f)==initialPoints && has(f,292,1057,427,1106,"决定") &&
                        !enabled(f,287,1079) && settled(f,0)) {
                    deferred=true;
                    phase=Phase.RETURN;
                    timeout=0;
                    notes="赛前简表未切换，未学技能，保留 "+initialPoints+" Pt 到终局";
                    return leave(f);
                }
            }
            return waitForPage("技能简表");
        }
        unchanged=0;
        if (!has(f,37,971,177,1008,"省略")) return waitForPage("技能简表标题");
        int top=1012,bottom=478;
        for (int y=479;y<1012;y++) if (green(f.pixel(700,y))<167) {
            if (top==1012) top=y;
            else if (y-bottom>2) return waitForPage("技能滚动条");
            bottom=y;
        }
        if (bottom>=top && bottom-top<10) return waitForPage("技能滚动条");
        if (!settled(f,top)) return waitForPage("技能列表稳定");
        int pt=points(f);
        if (pt<0) return waitForPage("剩余技能点");
        if (pending!=null) return receipt(f,pt);
        if (phase==Phase.OPEN || phase==Phase.COMPACT) {
            if (enabled(f,287,1079)) return UraStep.stop("进入时已有未提交的技能选择，请先核对");
            if (bottom>=top && top>487) return UraStep.stop("技能列表不在顶部，未开始勾选");
            budget=pt;
            phase=Phase.SCAN;
        }
        if (budget!=pt) return UraStep.stop("技能点发生变化，停止提交");
        boolean down=phase==Phase.SCAN;
        if (position>=0 && (bottom<top || (down ? top<=position : top>=position)))
            return waitForPage("技能滑动回执");
        if (position>=0 && Math.abs(top-position)*4>(bottom-top+3)*3)
            return UraStep.stop("技能列表滑动过远，未能核实连续性");
        position=-1;
        if (down && budget<30) return leave(f);
        List<Integer> rows=buttons(f);
        if (down) {
            for (int y:rows) {
                String name=name(f,y);
                int rank=priority(name);
                String token=id(name);
                if (rank<=0 || seen.containsKey(token)) continue;
                int price=price(f,y);
                if (price>0 && price<=budget) seen.put(token,new Item(name,price,rank));
                if (isTarget(token)) {
                    // Overlapping pages may give us a verified price on a later frame.
                    if (price>0) unpriced.remove(token);
                    if (price>budget) overBudget.put(token,name);
                    else if (price>0) overBudget.remove(token);
                    else if (!overBudget.containsKey(token)) unpriced.put(token,name);
                }
            }
            if (bottom>=top && bottom<1007) return scroll(top,true);
            plan();
            phase=Phase.SELECT;
        }
        // Reverse scan. Never trust a saved y-coordinate after a swipe.
        if (budget>=30 && !chosen.isEmpty()) {
            for (int i=rows.size()-1;i>=0;i--) {
                int y=rows.get(i);
                String name=name(f,y);
                Item item=chosen.get(id(name));
                if (item==null || item.price>budget || !available(f,y)) continue;
                if (!item.name.equals(name)) {
                    String second=f.alt(128,y-43,479,y-6);
                    // A blank alternate reader may be checked with a distinct
                    // crop. An explicit conflicting result blocks this row.
                    if(second.isEmpty())second=f.text(133,y-39,431,y-8);
                    if(!UraSkillReceipt.circleVariant(item.name,name,second))continue;
                }
                if (price(f,y)!=item.price)continue;
                timeout=0;
                pending=item;
                pendingY=y;
                settling=false;
                return UraStep.tap(650,y,"勾选 "+name+" · "+item.price+" Pt",680);
            }
            if (bottom>=top && top>481) return scroll(top,false);
        }
        if (!chosen.isEmpty()) {
            List<String> skipped=new ArrayList<>();
            for(Item item:chosen.values())skipped.add(item.name);
            notes=(finalPass?"终局":"赛前")+"回查 · 未核实，未勾选 "+names(skipped)+" · 余 "+budget+" Pt";
        }
        if (marked.isEmpty()) return leave(f);
        if (!enabled(f,287,1079) || !has(f,292,1057,427,1106,"决定"))
            return waitForPage("技能决定按钮");
        timeout=0;
        phase=Phase.REVIEW;
        return UraStep.tap(354,1081,"核对 "+marked.size()+" 个技能 · 余 "+budget+" Pt",800);
    }

    private UraStep leave(UraFrame f) throws Exception {
        int y=finalPass?1172:1234;
        if (!has(f,42,y-20,132,y+24,"返回") || enabled(f,287,1079))
            return waitForPage("技能返回按钮");
        if (finalPass && restoreOff) {
            if (!restoring && enabled(f,99,979) && has(f,37,971,177,1008,"省略")) {
                phase=Phase.RETURN;
                restoring=true;
                timeout=0;
                return UraStep.displayToggle(95,"还原技能说明显示");
            }
            if (enabled(f,99,979) || !has(f,37,971,177,1008,"OFF"))
                return waitForPage("技能说明还原");
        }
        phase=Phase.EXITING;
        timeout=0;
        return UraStep.tap(76,y,"退出技能列表 · "+(deferred?notes:sawReceipt||uncertain?"接续上次操作":
                marked.isEmpty()?"没有可核实的候选":"习得 "+marked.size()+" 项"),925);
    }

    private UraStep scroll(int top,boolean down) {
        if (++scrolls>96) return UraStep.stop("技能列表超过可验证范围");
        timeout=0;
        position=top;
        settling=false;
        return UraStep.skillScroll(down,down?"扫描技能 · 已收录 "+seen.size():"回查技能 · 尚余 "+chosen.size());
    }

    private UraStep receipt(UraFrame f,int pt) throws Exception {
        if (pt==budget) return waitForPage("技能点变化 · "+pending.name);
        if (!UraSkillReceipt.delta(budget,pt,pending.price)) return UraStep.stop("技能价签与实际扣点不一致，未提交");
        boolean sameName=id(name(f,pendingY)).equals(pending.id);
        boolean minus=brightness(f.pixel(510,pendingY-8))>=217;
        if ((!sameName || !minus) && !markedRow(f,pendingY,pending.id))
            return waitForPage("技能"+(!sameName?"名称":"减号")+" · "+pending.name+"，余 "+pt+" Pt，未确认学习");
        marked.add(pending.name);
        chosen.remove(pending.id);
        pending=null;
        budget=pt;
        timeout=0;
        return UraStep.waitFor("勾选已核对 · 余 "+budget+" Pt",80);
    }

    // Selected rows are dimmed. Re-check the label in three overlapping crops,
    // with a separate receipt badge, disabled plus and active minus. A change of
    // points alone cannot authorise the next selection or the learn button.
    private static boolean markedRow(UraFrame f,int y,String expected) throws Exception {
        boolean badge=key(f.text(540,y-23,630,y+21)).equals("已获得") ||
                key(f.alt(540,y-23,630,y+21)).equals("已获得");
        if(!badge || enabled(f,641,y-7) || enabled(f,660,y+7))return false;
        int light=0,total=0;
        for(int x=507;x<=534;x+=4)for(int j=-10;j<=10;j+=4) {
            if(Math.abs(j)<4)continue;
            total++;
            if(brightness(f.pixel(x,y+j))>=211)light++;
        }
        String a=id(f.text(138,y-46,469,y-5));
        String b=id(f.text(126,y-39,456,y-6));
        String c=id(f.text(132,y-43,454,y-6));
        return UraSkillReceipt.secondRead(expected,a,b,c,badge,light,total,false);
    }

    // Sample only the static text, scrollbar and numeric fields. The character and
    // skill hints keep moving while the choices are already actionable.
    private boolean settled(UraFrame f,int top) {
        int i=0,changed=0;
        for (int y=485;y<951;y+=8) for (int x=145;x<670;x+=12) {
            int c=f.pixel(x,y),prev=sample[i];
            if (different(c,prev)) changed++;
            sample[i++]=c;
        }
        boolean ready=settling && top==stableTop && changed*100<i;
        for (int y=408;y<435;y+=4) for (int x=552;x<629;x+=4) {
            int c=f.pixel(x,y);
            if (different(c,sample[i])) ready=false;
            sample[i++]=c;
        }
        stableTop=top;
        settling=true;
        return ready;
    }

    private static boolean different(int a,int b) {
        return Math.abs(red(a)-red(b))>34 || Math.abs(green(a)-green(b))>34 ||
                Math.abs(blue(a)-blue(b))>34;
    }

    private static int brightness(int c) {return (red(c)+green(c)+blue(c))/3;}
    private static boolean available(UraFrame f,int y) {
        int minus=brightness(f.pixel(510,y-8));
        return enabled(f,641,y-7) && enabled(f,660,y+7) && minus>135 && minus<182;
    }

    private static List<Integer> buttons(UraFrame f) {
        List<Integer> hits=new ArrayList<>();
        for (int y=512;y<=944;y++) {
            if (!available(f,y)) continue;
            int fill=0;
            for (int x=639;x<=660;x++) {
                int c=f.pixel(x,y);
                if (red(c)>204 && green(c)>204 && blue(c)>199) fill++;
            }
            if (fill>=13) {
                if (brightness(f.pixel(648,y+2))>205) y++;
                hits.add(y);
                y+=55;
            }
        }
        return hits;
    }

    private static int points(UraFrame f) throws Exception {
        String v=f.alt(522,401,634,440);
        if (!v.matches("[0-9]{1,4}")) v="";
        String caption=f.text(511,402,634,440);
        if (caption.isEmpty()) caption=f.text(511,403,634,440);
        if (!caption.matches("[0-9]{1,4}")) return -1;
        if (caption.equals(v) || caption.length()<=2 && caption.equals(f.alt(560,401,634,440)))
            return Integer.parseInt(caption);
        return -1;
    }

    private static int price(UraFrame f,int y) throws Exception {
        for (int d:new int[]{0,-1,1}) {
            int q=y+d;
            String a=f.alt(550,q-20,621,q+19), b=f.text(551,q-15,621,q+17);
            if(a.matches("[0-9]+") && b.matches("[0-9]+") && !a.equals(b))return -1;
            boolean retry=a.isEmpty() && b.matches("[1-9][0-9]{1,2}");
            int value=UraSkillReceipt.price(a,b,retry?f.alt(551,q-17,620,q+17):null,
                    retry?f.text(548,q-15,617,q+16):null);
            if(value>0)return value;
        }
        return -1;
    }

    private static String name(UraFrame f,int y) throws Exception {
        String title=f.text(130,y-42,455,y-8);
        if (title.isEmpty()) title=f.text(134,y-43,482,y-7);
        if (title.isEmpty()) title=f.text(136,y-38,406,y-9);
        if (title.isEmpty()) title=f.alt(136,y-38,406,y-9);
        if (title.isEmpty()) title=f.alt(132,y-43,454,y-6);
        return title;
    }

    // Order follows the current front-running URA run's survival requirement,
    // then the inherited wish list, then known race-appropriate fallback skills.
    private int priority(String name) {
        if (name.isEmpty() || name.endsWith("◎")) return 0;
        String token=id(name);
        for (String skill:learned) if (id(skill).equals(token)) return 0;
        if (token.equals("贪吃鬼")) return finalPass?0:500;
        if (!finalPass && runner!=null && runner.mask!=2 &&
                (token.equals("弯道回复") || token.equals("直线回复")))return 325;
        if (isTarget(token)) {
            int g=SkillGroups.group(token);
            if (g<0) g=SkillGroups.group(token+"○");
            if (g==style) return 420;
            if (g<0) return 400;
            if (g==4) return 350;
            return finalPass?200:0;
        }
        switch (token) {
            case "正面对决": case "前列弯道": case "前列直线": return 180;
            case "一哩弯道": case "一哩直线": return runner==null || runner.mask==2 ? 180 : 0;
            case "弯道回复":
            case "直线回复": case "中期灵巧": case "竖起尾巴":
                return 180;
            case "初期灵巧": case "中距离直线": case "中距离弯道":
            case "弯道灵巧": case "直线灵巧": case "弯道加速":
            case "下坡灵巧": case "避开力竭赛马娘": case "滑流":
            case "上昇气流": case "游戏到此为止了!": case "遊戲到此為止了!":
            case "变速": case "變速": case "集中力": case "喜爱赛马娘":
            case "快速": case "探求心":
                return 130;
            case "良好场地": case "路况差劲":
            case "秋赛马娘": case "晴天": case "陰天": case "中山赛场":
            case "东京赛场": case "京都赛场": case "阪神赛场":
            case "直线滑下": case "加快节奏": case "無所迷惘":
            case "邁向更高的境界": case "青春点火.力量": case "倾注一切": case "深呼吸":
                return finalPass?60:0;
            default:return finalPass?UraSeedSkills.extra(name):0;
        }
    }

    private boolean isTarget(String token) {
        return wanted.contains(token) || wanted.contains(token+"○");
    }

    private static String names(java.util.Collection<String> values) {
        return values.isEmpty()?"—":String.join("、",values);
    }

    private void plan() {
        List<Item> items=new ArrayList<>(seen.values());
        items.sort(Comparator.comparingInt((Item i)->i.priority).reversed().thenComparingInt(i->i.price));
        int remaining=budget;
        for (Item i:items) if (remaining>=i.price) {
            remaining-=i.price;
            chosen.put(i.id,i);
        }
        // Keep the initial plan separate from the mutable queue and purchase receipts.
        List<String> available=new ArrayList<>(), planned=new ArrayList<>();
        for (Item i:items) if (isTarget(i.id)) {
            available.add(i.name);
            if (chosen.containsKey(i.id)) planned.add(i.name);
        }
        notes=(finalPass?"终局":"赛前")+"目标 · 可学 "+names(available)+
                " · 超预算 "+names(overBudget.values())+" · 价格待核对 "+names(unpriced.values())+
                " · 计划学 "+names(planned);
    }
}
