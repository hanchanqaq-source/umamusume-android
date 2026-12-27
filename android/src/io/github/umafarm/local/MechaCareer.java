package io.github.umafarm.local;

/** Extra observations for an already opened mechanical career. */
final class MechaCareer {
    private boolean tutorialSent;
    private final MechaGuide guide=new MechaGuide();
    private long observed=-1;
    private String candidate="";

    void interrupted() {observed=-1;candidate="";}
    private boolean stable(UraFrame f,String key) {
        if(!candidate.equals(key) || observed<0 || f.now<observed || f.now-observed>4000) {
            candidate=key;
            observed=f.now;
        }
        return f.now-observed>=100;
    }
    private static int slide(UraFrame f) {
        int page=MechaGuide.page(f.pixel(336,1156),f.pixel(352,1156),f.pixel(368,1156),f.pixel(384,1156));
        if(page==4) {
            for(int x:new int[]{251,275,446,466}) {
                int c=f.pixel(x,1201);
                if((c>>16&255)<227 || (c>>8&255)<227 || (c&255)<227)return 0;
            }
            return page;
        }
        return page>0 && f.green(251,1201) && f.green(466,1202)?page:0;
    }
    private static String content(UraFrame f,int page)throws Exception {
        if(page==1)return f.text(22,981,562,1018)+f.text(130,823,597,873);
        return f.text(35,987,650,1019)+f.text(31,1017,661,1046)+f.text(30,1044,665,1073)+
                f.text(30,1073,665,1104)+f.text(30,1099,657,1134);
    }

    UraStep read(UraFrame f)throws Exception {
        int page=slide(f);
        if(page>0) {
            if(guide.seen(page))return UraStep.waitFor("等待机械剧本说明翻页",420);
            String label=f.text(300,1179,415,1231);
            if(!guide.matches(page,label,page==1?"":f.text(36,1184,137,1236),content(f,page))) {
                interrupted();
                return UraStep.waitFor("核对机械剧本说明 "+page+"/4 和按钮",360);
            }
            if(!stable(f,"guide"+page+label))return UraStep.waitFor("复核 UGE 说明 "+page+"/4",160);
            guide.sent(page);
            return UraStep.tap(360,1203,"机械剧本说明 "+page+"/4 · "+label,1000);
        }
        if(UraTraining.option(f,718,0x98dc2e) && UraTraining.option(f,830,0xffcc17) &&
                f.text(109,243,535,278).equals("教學")) {
            if(tutorialSent)return UraStep.waitFor("等待教学结束，未重复选择",450);
            if(!UraEvent.mechanicalTutorial(f.text(35,139,145,161),f.text(109,205,358,237),"教學",
                    f.text(82,688,191,748),f.text(75,814,283,846))) {
                interrupted();
                return UraStep.waitFor("核对机械教学的两项文字",360);
            }
            if(!stable(f,"tutorial"))return UraStep.waitFor("复核机械教学",170);
            tutorialSent=true;
            return UraStep.tap(287,829,"机械教学 · 不听说明",1300);
        }
        interrupted();
        return null;
    }
}
