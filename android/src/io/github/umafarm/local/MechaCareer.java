package io.github.umafarm.local;

/** Extra observations for an already opened mechanical career. */
final class MechaCareer {
    private boolean tutorialSent;
    private final MechaGuide guide=new MechaGuide();
    private final MechaGuide tuningGuide=new MechaGuide();
    private final MechaPanel panel;
    private long observed=-1;
    private String candidate="";

    MechaCareer(int saved,boolean stamina) {panel=new MechaPanel(saved,stamina);}
    void interrupted() {observed=-1;candidate="";panel.interrupted();}
    int checkpoint(String gesture) {
        if(gesture.startsWith("查看 ") || gesture.startsWith("训练 ") || gesture.startsWith("休息 ") ||
                gesture.startsWith("目标日 · "))panel.acknowledge();
        return panel.checkpoint();
    }
    private boolean stable(UraFrame f,String key) {
        if(!candidate.equals(key) || observed<0 || f.now<observed || f.now-observed>4000) {
            candidate=key;
            observed=f.now;
        }
        return f.now-observed>=100;
    }
    private static boolean button(UraFrame f,boolean last) {
        if(last) {
            for(int x:new int[]{251,275,446,466}) {
                int c=f.pixel(x,1201);
                if((c>>16&255)<227 || (c>>8&255)<227 || (c&255)<227)return false;
            }
            return true;
        }
        return f.green(251,1201) && f.green(466,1202);
    }
    private static String content(UraFrame f,int page)throws Exception {
        if(page==1)return f.text(22,981,562,1018)+f.text(130,823,597,873);
        return f.text(35,987,650,1019)+f.text(31,1017,661,1046)+f.text(30,1044,665,1073)+
                f.text(30,1073,665,1104)+f.text(30,1099,657,1134);
    }

    UraStep read(UraFrame f)throws Exception {
        int left=f.pixel(352,1156),right=f.pixel(368,1156);
        int page=MechaGuide.page(f.pixel(336,1156),left,right,f.pixel(384,1156));
        boolean tuning=page==0;
        if(tuning)page=MechaGuide.page(left,right);
        int count=tuning?2:4;
        if(page>0 && button(f,page==count)) {
            MechaGuide slides=tuning?tuningGuide:guide;
            String name=tuning?"机械调整说明":"机械剧本说明";
            if(slides.seen(page))return UraStep.waitFor("等待"+name+"翻页",420);
            String label=f.text(300,1179,415,1231);
            String back=page==1?"":f.text(36,1184,137,1236);
            boolean ok=tuning?slides.tuning(page,label,back,
                    page==1?f.text(22,978,630,1022):f.text(34,982,654,1023),
                    page==1?f.text(25,1018,617,1047):f.text(34,1018,661,1047))
                    :slides.matches(page,label,back,content(f,page));
            if(!ok) {
                interrupted();
                return UraStep.waitFor("核对"+name+" "+page+"/"+count+" 和按钮",360);
            }
            if(!stable(f,name+page+label))return UraStep.waitFor("复核"+name+" "+page+"/"+count,160);
            slides.sent(page);
            return UraStep.tap(360,1203,name+" "+page+"/"+count+" · "+label,1000);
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
        observed=-1;candidate="";
        return panel.read(f);
    }
}
