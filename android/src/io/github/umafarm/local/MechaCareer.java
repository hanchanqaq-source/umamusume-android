package io.github.umafarm.local;

/** Extra observations for an already opened mechanical career. */
final class MechaCareer {
    private boolean tutorialSent,guideSent;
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
    private static boolean guide(UraFrame f)throws Exception {
        if(!f.green(251,1201) || !f.green(466,1202) || !f.green(336,1156))return false;
        for(int x=352;x<=384;x+=16) {
            int c=f.pixel(x,1156),r=c>>16&255,g=c>>8&255,b=c&255;
            if(r<104 || r>137 || g<47 || g>83 || b>43)return false;
        }
        return f.text(300,1179,415,1231).equals("繼續") &&
                f.text(22,981,562,1018).equals("用於評價機械賽馬娘完成度的測驗UGE") &&
                f.text(130,823,597,873).equals("提高機械賽馬娘的研究進度");
    }

    UraStep read(UraFrame f)throws Exception {
        if(guide(f)) {
            if(guideSent)return UraStep.waitFor("等待机械剧本介绍关闭",450);
            if(!stable(f,"guide"))return UraStep.waitFor("复核 UGE 介绍与继续按钮",160);
            guideSent=true;
            return UraStep.tap(360,1203,"机械剧本 · 关闭 UGE 介绍",1200);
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
