package io.github.umafarm.local;

/** The opening and tuning slides are informational. Require one active indicator
 * and keep the position across the slide animation, never infer a tap from time. */
final class MechaGuide {
    private int sent;
    static int page(int... dots) {
        if(dots==null || (dots.length!=4 && dots.length!=2))return 0;
        int active=0;
        for(int i=0;i<dots.length;i++) {
            int c=dots[i],r=c>>16&255,g=c>>8&255,b=c&255;
            if((c>>>24)!=255)return 0;
            if(r>=136 && r<=179 && g>=199 && g<=241 && b<48) {
                if(active!=0)return 0;
                active=i+1;
            }
            else if(r<104 || r>137 || g<47 || g>83 || b>43)return 0;
        }
        return active;
    }
    boolean seen(int page) {return page>0 && page<=sent;}
    void sent(int page) {if(page>=1 && page<=4 && (sent==0 || page==sent+1))sent=page;}
    boolean tuning(int page,String button,String back,String first,String second) {
        if(sent>0 && page!=sent+1)return false;
        if(page==1)return "繼續".equals(button) &&
                "調整是透過在頭部胸部腳部的核心所設置的晶片中".equals(first) &&
                "分配機械EN,來強化機械賽馬娘的性能。".equals(second);
        return page==2 && "關閉".equals(button) && "往前".equals(back) &&
                "根據分配至各核心的機械EN總量".equals(first) &&
                "驅動加速發動時的效果會有所變化。".equals(second);
    }
    boolean matches(int page,String button,String back,String text) {
        if(page<1 || page>4 || text==null || sent>0 && page!=sent+1)return false;
        if(!(page==4?"關閉":"繼續").equals(button))return false;
        if(page==1)return "用於評價機械賽馬娘完成度的測驗UGE提高機械賽馬娘的研究進度".equals(text);
        if(!"往前".equals(back) || text.matches(".*(寶石|購買|消耗|確認參賽|放棄|轉籍|TP|租借).*"))return false;
        if(page==2)return text.contains("機械齒輪") && text.contains("驅動加速量條");
        if(page==3)return text.contains("UGE") && text.contains("機械EN") && text.contains("調整");
        return text.contains("驅動加速量條") && text.contains("發動驅動加速");
    }
}
