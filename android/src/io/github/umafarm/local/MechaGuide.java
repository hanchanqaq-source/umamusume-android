package io.github.umafarm.local;

/** The opening and tuning slides are informational. Require one active indicator
 * and keep the position across the slide animation, never infer a tap from time. */
final class MechaGuide {
    private int sent;
    static final String ENTER="机械 · UGE 上场 ";
    static final String RESULT="机械 · UGE 评价 ";
    static final String SCHEDULE="机械 · UGE 日程 ";
    static final String UNLOCK="机械 · 关闭晶片开放提示 ";
    static final String REPORT="机械 · 发布研究报告给空中神宫 · 目标弯道灵巧";
    private static final String[] AUTHORS={
            "琵琶晨光","成田大進","空中神宮","克莉斯耶絲象徵","谷水琴蕾","燈光博士"};
    static int reportRow(String targets,String[] rows) {
        if(targets==null || !targets.contains("彎道靈巧") || rows==null || rows.length!=AUTHORS.length)return -1;
        int seen=0,choice=-1;
        for(int i=0;i<rows.length;i++) {
            int k=0;
            while(k<AUTHORS.length && !AUTHORS[k].equals(rows[i]))k++;
            if(k==AUTHORS.length || (seen & (1<<k))!=0)return -1;
            seen|=1<<k;
            if("空中神宮".equals(rows[i]))choice=i;
        }
        return choice;
    }
    static boolean unlocked(int done,String title,String message,String close) {
        return (done==2 || done==4) && "晶片開放!".equals(title) &&
                "晶片已開放!".equals(message) && "關閉".equals(close);
    }
    private static final String[] DATES={"新手級12月後半結束時","經典級6月後半結束時","經典級12月後半結束時",
            "資深級6月後半結束時","資深級12月後半結束時"};
    static int scheduled(int[] bands) {
        if(bands==null || bands.length!=5)return 0;
        int done=0;
        for(int j=0;j<5;j++) {
            int c=bands[j],g=c>>8&255,b=c&255;
            if((c>>>24)!=255 || (c>>16&255)>32)return 0;
            if(Math.abs(g-133)<=15 && Math.abs(b-130)<=15) {
                if(done!=j)return 0;
                done++;
            } else if(Math.abs(g-214)>15 || Math.abs(b-202)>15)return 0;
        }
        return done;
    }
    static boolean scheduleRow(int i,String row,String date) {
        return i>=0 && i<DATES.length && ("第"+(i+1)+"次UpgradeExam").equalsIgnoreCase(row) &&
                DATES[i].equals(date);
    }
    static String grade(String title,String rating,String next) {
        if(!"UpgradeExam".equals(title) || !"繼續".equals(next) || rating==null ||
                !rating.matches("[SABC]評價!{0,2}"))return "";
        return rating.substring(0,1);
    }
    private static boolean progressPanel(String title,String research,String progress) {
        return "UGE".equals(title) && "研究進度".equals(research) &&
                ("確切的成果".equals(progress) || "相當不錯的成果".equals(progress) ||
                 "還需努力的成果".equals(progress));
    }
    static boolean entering(String title,String research,String progress,String banner,String event) {
        return progressPanel(title,research,progress) && "上場".equals(banner) && "UGE".equals(event);
    }
    static boolean finalEntry(int stage,String title,String research,String progress,
                              String button,String replay,String history) {
        return stage==5 && progressPanel(title,research,progress) &&
                "舉辦!".equals(button) && "縮短版".equals(replay) && "履歷".equals(history);
    }
    static boolean finalColors(int top,int bottom) {
        int a=top>>8&255,b=bottom>>8&255;
        return (top>>16&255)>244 && (bottom>>16&255)>244 && a>217 && b>=170 && b<=221 &&
                a-b>21 && (top&255)>=55 && (top&255)<109 && (bottom&255)>30 && (bottom&255)<85;
    }
    static boolean logged(String trace,String prefix) {
        if(trace==null || prefix==null || prefix.isEmpty())return false;
        String tail=trace.trim();
        tail=tail.substring(tail.lastIndexOf('\n')+1);
        int action=tail.indexOf(prefix);
        if(action<0 || !tail.substring(0,action).matches("[0-9]{1,2}:[0-9]{2}:[0-9]{2}\\s+"))return false;
        String value=tail.substring(action+prefix.length());
        if(prefix.equals(RESULT))return value.matches("[SABC]");
        if(prefix.equals(SCHEDULE))return value.matches("[1-5]/5");
        if(prefix.equals(UNLOCK))return value.equals("2") || value.equals("4");
        return prefix.equals(ENTER) && entering("UGE","研究進度",value,"上場","UGE");
    }
    static boolean entryColors(int red,int pink) {
        return (red>>16&255)>225 && (red>>8&255)<97 && (red&255)<97 &&
                (pink>>16&255)>225 && (pink>>8&255)<159 && (pink&255)>111 && (pink&255)<197;
    }
    static boolean exam(String header,String first,String second,String close) {
        return "關閉".equals(close) && "以在UGE獲得S評價為目標!".equals(header) &&
                "UGE會依據研究進度而改變結果。".equals(first) &&
                "在「確切的成果」的狀態下進行UGE將獲得「S評價」".equals(second);
    }
    static int page(int... dots) {
        if(dots==null || (dots.length!=4 && dots.length!=2 && dots.length!=1))return 0;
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
