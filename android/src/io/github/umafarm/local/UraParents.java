package io.github.umafarm.local;

/** Read-only observations during setup. Never change a slot or dismiss a detail page. */
final class UraParents {
    private final UraLineup.Plan plan;
    private UraTeam.Pair preview;
    private String prior="",summary="";
    private long seen;
    void interrupted() {preview=null;prior="";seen=0;}

    UraParents(HallBook hall,UraProfile profile) {
        plan=UraLineup.automatic(hall,profile);
    }

    String summary() {return summary;}

    // The formation screen omits the individual rating. Record only visible
    // body triples, with both recognizers agreeing on the full attribute.
    private static String triple(UraFrame f,int offset) throws Exception {
        for (int x=53+offset;x<=71+offset;x+=9) {
            int gold=0;
            for(int i=x;i<x+3;i++)for(int y=832;y<=834;y++) {
                int c=f.pixel(i,y);
                if ((c>>16&255)>228 && (c>>8&255)>174 && (c&255)<86)gold++;
            }
            if(gold<7)return "";
        }
        String name=f.text(46+offset,812,81+offset,830);
        if (!name.matches("速度|持久力|力量|意志力|智力")
                || !name.equals(f.alt(46+offset,812,81+offset,830)))return "";
        return BlueFactors.parse("3"+name).label();
    }

    private void observe(UraFrame f,UraTeam.Pair pair) throws Exception {
        String left=triple(f,0),right=triple(f,340);
        String text=left.isEmpty() || right.isEmpty()?"本局双亲 · 本体蓝因子待核对":
                "本局双亲 · 第1人 "+left+" ＋ 第2人 "+right+" · 个体待核对";
        if(plan!=null) {
            String a=plan.first.body.label(),b=plan.second.body.label();
            if(!left.isEmpty() && !right.isEmpty() &&
                    !(a.equals(left) && b.equals(right) || a.equals(right) && b.equals(left)))
                text="本局双亲 · 第1人 "+left+" ＋ 第2人 "+right+" · 蓝因子与建议不同";
            text="马库建议（未自动替换） · "+plan.first.label()+" ＋ "+plan.second.label()+"\n"+text;
        }
        summary=pair.same(preview) && text.equals(prior) && f.now>seen && f.now-seen<=5500 ? text : "";
        preview=pair;
        prior=text;
        seen=f.now;
    }

    UraStep read(UraFrame f) throws Exception {
        UraTeam.Pair active=UraTeam.pair(f);
        if (active!=null && f.green(250,1070) && f.text(3,148,188,198).contains("選擇繼承")
                && f.text(36,683,153,724).equals("第1人")
                && f.text(368,683,477,724).equals("第2人")
                && f.text(315,1050,402,1100).equals("繼續")) {
            observe(f,active);
        } else if (plan!=null && f.green(43,50) && f.green(288,549) && f.green(112,615)) {
            // Only provide feedback when the user opens a matching detail.
            // Seeing a candidate here never proves it was put in either slot.
            UraLineup.Option found=UraParentDetails.matches(f,plan.first)?plan.first:
                    UraParentDetails.matches(f,plan.second)?plan.second:null;
            if (found!=null) {
                String evidence=found.hits==0?"本体蓝因子":"本体蓝因子和目标白因子";
                return UraStep.waitFor("与候选 "+found.label()+" 的评分、"+evidence+"相符，请返回编组页继续",550);
            }
        }
        return null;
    }
}
