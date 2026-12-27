package io.github.umafarm.local;

/** Observe by default. Automatic matching requires a fresh runner confirmation. */
final class UraParents {
    private final UraLineup.Plan plan;
    private final HallBook hall;
    private UraParentPicker picker;
    private boolean armed;
    private UraTeam.Pair preview;
    private String prior="",summary="";
    private long seen;
    void interrupted() {preview=null;prior="";seen=0;if(picker!=null)picker.interrupted();}
    void arm() {if(plan!=null && picker==null)armed=true;}
    boolean complete(UraTeam.Pair pair) {return !armed || picker!=null && picker.confirmed(pair);}
    boolean selecting() {return picker!=null && !picker.done();}

    UraParents(HallBook hall,UraProfile profile) {
        this.hall=hall;
        plan=UraLineup.automatic(hall,profile);
    }

    String summary() {return summary;}

    // Require both recognizers on the parent. On smaller ancestor text use
    // two different crops, and reject an explicit conflicting second reading.
    static UraLineage side(UraFrame f,int side) throws Exception {
        return UraLineage.read(side,f::pixel,(x,second)->{
            // Narrow an unreadable crop to exclude the adjacent red factor.
            // Never override a complete (even conflicting) attribute.
            if(!second) {
                String name=f.text(x-19,812,x+19,830);
                return attribute(name)?name:f.text(x-17,812,x+17,830);
            }
            String alternate=f.alt(x-18,812,x+20,830);
            if(attribute(alternate))return alternate;
            alternate=f.alt(x-16,812,x+16,830);
            if(x==64 || x==404 || attribute(alternate))return alternate;
            return f.text(x-17,812,x+17,830);
        });
    }
    private static boolean attribute(String name) {
        return name.matches("速度|持久力|力量|意志力|智力");
    }

    private void observe(UraFrame f,UraTeam.Pair pair) throws Exception {
        UraLineage first=side(f,0),second=side(f,1);
        String left=first==null?"":first.body,right=second==null?"":second.body;
        String text="本局双亲 · 蓝因子，个体待核对\n第1人 "+UraLineage.describe(first)+
                "\n第2人 "+UraLineage.describe(second);
        if(plan!=null) {
            String a=plan.first.body.label(),b=plan.second.body.label();
            if(!left.isEmpty() && !right.isEmpty() &&
                    !(a.equals(left) && b.equals(right) || a.equals(right) && b.equals(left)))
                text+="\n本体蓝因子与建议不同";
            if(picker!=null && picker.applied())
                text="已核对本人双亲 · "+plan.first.label()+" ＋ "+plan.second.label()+"\n"+
                        text.replace("，个体待核对","");
            else {
                text="马库建议（未自动替换） · "+plan.first.label()+" ＋ "+plan.second.label()+"\n"+text;
                if(picker!=null && !picker.fallback().isEmpty())text+="\n沿用原编组 · "+picker.fallback();
            }
        }
        summary=pair.same(preview) && text.equals(prior) && f.now>seen && f.now-seen<=5500 ? text : "";
        preview=pair;
        prior=text;
        seen=f.now;
    }

    static UraTeam.Pair pairPage(UraFrame f) throws Exception {
        UraTeam.Pair active=UraTeam.pair(f);
        return active!=null && f.green(250,1070) && f.text(3,148,188,198).contains("選擇繼承")
                && f.text(36,683,153,724).equals("第1人")
                && f.text(368,683,477,724).equals("第2人")
                && f.text(315,1050,402,1100).equals("繼續")?active:null;
    }

    UraStep read(UraFrame f) throws Exception {
        if(selecting())return picker.read(f);
        UraTeam.Pair active=pairPage(f);
        if (active!=null) {
            if(armed && picker==null) {
                picker=new UraParentPicker(hall,plan,active);
                return picker.read(f);
            }
            if(!complete(active))return UraStep.waitFor("双亲编组和核对结果不一致，未开局",400);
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
