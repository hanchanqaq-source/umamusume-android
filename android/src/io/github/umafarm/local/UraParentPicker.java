package io.github.umafarm.local;

/** One tentative pairing inside the single-run setup. No global settings,
 * rental tabs, payment actions or blind retries. */
final class UraParentPicker {
    private enum Phase { OPEN, FIND, DETAIL, CLOSE, MARK, CHECK, RETURN, DONE }
    private Phase phase=Phase.OPEN;
    private final HallBook hall;
    private final UraLineup.Plan plan;
    private final UraTeam.Pair initial;
    private UraTeam.Pair before,receipt;
    private UraParentPath path;
    private UraParentGrid inspected;
    private final int[][] art=new int[2][];
    private long observed,unreadable,affinitySince;
    private int slot;
    private boolean detailTab,discarding;
    private String previous="",skip="";

    UraParentPicker(HallBook book,UraLineup.Plan p,UraTeam.Pair current) {
        hall=book;plan=p;initial=before=current;path=new UraParentPath(hall);
    }
    boolean done() {return phase==Phase.DONE;}
    boolean applied() {return done() && skip.isEmpty();}
    boolean confirmed(UraTeam.Pair pair) {return done() && pair!=null && pair.same(receipt);}
    String fallback() {return skip;}
    void interrupted() {previous="";observed=unreadable=affinitySince=0;}
    private boolean twice(UraFrame f,String note) {
        if(!previous.equals(note) || f.now<=observed || f.now-observed>5500) {
            previous=note;observed=f.now;return false;
        }
        interrupted();
        return true;
    }
    private UraStep pending(String msg) {
        previous="";
        return UraStep.waitFor("双亲 · "+msg,360);
    }
    private UraStep blocked(String msg) {
        return UraStep.stop("双亲第 "+(slot+1)+" 人 · "+msg+"，未提交开局。请核对编组再启动");
    }
    private UraStep verify(String msg) {return UraStep.waitFor("复核双亲 · "+msg,215);}

    UraStep read(UraFrame f) throws Exception {
        if(done())return null;
        UraLineup.Option want=slot==0?plan.first:plan.second;
        String title="双亲第 "+(slot+1)+" 人 · "+want.entry.role+" "+want.entry.race.rating;
        if(phase==Phase.OPEN || phase==Phase.RETURN) {
            UraTeam.Pair now=UraParents.pairPage(f);
            if(now==null)return pending(phase==Phase.RETURN?"等待返回编组、相性◎和另一侧回执":"核对编组与相性◎");
            if(phase==Phase.OPEN) {
                if(!before.same(now))return pending("原编组有变化，未选人");
                int x=slot==0?193:531;
                if(!f.text(x-59,852,x+70,899).equals("變更"))return pending("核对第 "+(slot+1)+" 人变更按钮");
                if(!twice(f,"open"+slot))return verify(title);
                phase=Phase.FIND;
                return UraStep.tap(x,876,title+" · 查看本人列表",1240);
            }
            if(discarding) {
                if(slot!=0 || !initial.same(now))return blocked("原编组未能复核");
            } else {
                if(!before.keeps(now,1-slot) || !now.shows(slot,art[slot]))return pending("复核换入的头像和未改动的另一侧");
                if(!matchesBlue(f,slot,want))return pending("核对换入的本体蓝因子与星数");
                if(slot==1 && (!now.shows(0,art[0]) || !matchesBlue(f,0,plan.first)))
                    return pending("再次核对第一人的头像和蓝因子");
            }
            if(!now.same(receipt))previous="";
            receipt=now;
            if(!twice(f,"return"+slot))return verify("两侧回执与相性◎");
            if(slot==0 && !discarding) {
                slot=1;before=now;path=new UraParentPath(hall);
                inspected=null;detailTab=false;phase=Phase.OPEN;
                return verify("第 1 人已核对，准备第 2 人");
            }
            phase=Phase.DONE;
            return verify(discarding?"已返回原编组":"两位本人双亲已核对");
        }
        if(phase==Phase.DETAIL) {
            if(!UraParentDetails.showing(f))return pending("长按后等待个人详情");
            if(!UraParentDetails.identity(f,want))return pending("核对角色、衣装和评分");
            if(!f.green(288,549) && UraParentDetails.tab(f) && !detailTab) {
                if(!twice(f,"tab"+slot))return verify("个人详情中的继承页");
                detailTab=true;
                return UraStep.tap(359,552,title+" · 核对个人继承",690);
            }
            if(!UraParentDetails.matches(f,want))return pending("核对本体蓝因子和目标白因子");
            if(!twice(f,"detail"+slot))return verify("本体因子和目标白因子");
            phase=Phase.CLOSE;
            return UraStep.tap(360,1178,title+" · 已核对个人详情",780);
        }

        UraParentGrid grid=UraParentGrid.read(f,slot,path,want.entry.race.rating);
        if(grid==null) {
            if(phase==Phase.FIND && UraParentGrid.showing(f,slot)) {
                if(unreadable==0)unreadable=f.now;
                if(f.now-unreadable>7200)return cancel(f,"未核实可选评分行，请核对遮挡、筛选与登记顺序");
            }
            return pending("等待本人列表和评分停稳，未进入租借");
        }
        unreadable=0;
        String signature=grid.bar+":"+grid.page+":"+grid.selected;
        if(phase==Phase.FIND) {
            if(grid.travel!=0) {
                if(!path.canMove(grid.bar,grid.page,grid.travel))
                    return cancel(f,"列表未前进或查找已达上限");
                if(!twice(f,"move"+signature))return verify("第 "+(slot+1)+" 人登记位置");
                path.moved(grid.bar,grid.page,grid.travel);
                return UraStep.scrollParents(grid.travel,title+" · 定位 "+path.moves());
            }
            if(!grid.sameCell(inspected))previous="";
            inspected=grid;
            if(!twice(f,"hold"+signature))return verify("长按前的评分和头像");
            phase=Phase.DETAIL;
            return UraStep.inspectParent(grid.x,grid.y-70,title+" · 长按查看因子");
        }

        if(!grid.sameCell(inspected))return pending("返回后候选的位置或头像有变化");
        if(phase==Phase.CLOSE) {
            if(grid.selected!=inspected.selected)return pending("核实候选选中状态");
            if(!twice(f,"back"+signature))return verify("返回后的同一条记录");
            if(grid.selected) {
                phase=Phase.CHECK;
                return verify("候选已选中，核对相性");
            }
            phase=Phase.MARK;
            return UraStep.tap(grid.x,grid.y-70,title+" · 预览",890);
        }
        if(!grid.selected)return pending("等待对应评分的绿色选框，不重复选择");
        if(!UraTeam.excellent(f)) {
            if(affinitySince==0)affinitySince=f.now;
            if(f.now-affinitySince>=5600)return cancel(f,"预览未确认相性◎");
            return pending("等待相性◎，未决定人选");
        }
        affinitySince=0;
        if(!f.green(250,1070))return pending("待核对决定按钮");
        if(!twice(f,"pick"+signature))return verify("绿色选框、相性◎与决定按钮");
        art[slot]=inspected.portrait;
        phase=Phase.RETURN;
        return UraStep.tap(360,1078,title+" · 决定本人双亲",1150);
    }

    private UraStep cancel(UraFrame f,String why) throws Exception {
        if(slot!=0)return blocked(why);
        if(!UraParentGrid.showing(f,0) || !twice(f,"cancel"+why))return verify("返回原编组");
        discarding=true;skip=why;phase=Phase.RETURN;
        return UraStep.tap(76,1077,"双亲 · "+why+"，返回核对原编组",1100);
    }

    private static boolean matchesBlue(UraFrame f,int slot,UraLineup.Option want) throws Exception {
        UraLineage line=UraParents.side(f,slot);
        if(line==null || !want.body.label().equals(line.body))return false;
        if(line.family.isEmpty())return true;
        BlueFactors have=BlueFactors.parse(line.family),expected=BlueFactors.parse(want.entry.family);
        return have!=null && expected!=null && java.util.Arrays.equals(have.values,expected.values);
    }
}
