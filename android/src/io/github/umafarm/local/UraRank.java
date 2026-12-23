package io.github.umafarm.local;

/** Badge lookup for the displayed stat or the final evaluation score, never their sum.
 * Stat bands: https://wikiwiki.jp/vip_umamusu/育成全般
 * Score bands: https://daftuyda.moe/guides/rating-system
 * Cross-check: https://sakamoto-kouji.com/2021/05/03/uma-musume-hyoukaten-s-rnk-suuti/
 */
final class UraRank {
    private static final String[] BASE={
        "G","G+","F","F+","E","E+","D","D+","C","C+","B","B+","A","A+","S","S+","SS","SS+"
    };
    private static final String[] U={"UG","UF","UE","UD","UC","UB","UA","US"};
    private static final int[] STAT={
        1,51,100,150,200,250,300,350,400,500,600,700,800,900,1000,1050,1100,1150,1201
    };
    private static final int[] TOTAL={
        0,300,600,900,1300,1800,2300,2900,3500,4900,6500,8200,10000,12100,14500,15900,17500,19200,
        19600,20000,20400,20800,21200,21600,22100,22500,23000,23400,
        23900,24300,24800,25300,25800,26300,26800,27300,27800,28300,
        28800,29400,29900,30400,31000,31500,32100,32700,33200,33800,
        34400,35000,35600,36200,36800,37500,38100,38700,39400,40000,
        40700,41300,42000,42700,43400,44000,44700,45400,46200,46900,
        47600,48300,49000,49800,50500,51300,52000,52800,53600,54400,
        55200,55900,56700,57500,58400,59200,60000,60800,61700,62500,
        63400 // Exclusive end. Later US sub-tier cutoffs differ across published versions.
    };
    private static final String UNKNOWN="待核对";

    private static String badge(int index) {
        if (index<BASE.length) return BASE[index];
        int offset=index-BASE.length;
        return U[offset/10]+(offset%10==0?"":Integer.toString(offset%10));
    }

    private static String lookup(int value,int[] lower) {
        if (value<lower[0] || value>=lower[lower.length-1]) return UNKNOWN;
        int i=java.util.Arrays.binarySearch(lower,value);
        return badge(i>=0?i:-i-2);
    }

    static String stat(int value) {
        if (value>2000) return UNKNOWN;
        if (value<1201) return lookup(value,STAT);
        return badge(BASE.length+(value-1201)/10);
    }

    static String total(int value) {return lookup(value,TOTAL);}

    private static String bands(int[] lower) {
        StringBuilder text=new StringBuilder();
        for (int i=12;i<BASE.length;i++) {
            if (i>12) text.append(" · ");
            text.append(BASE[i]).append(' ').append(lower[i]).append('–').append(lower[i+1]-1);
        }
        return text.toString();
    }

    static String guide() {
        return "单项属性（表内 1–2000）\n"+bands(STAT)+
                "\nUG 从 1201 起，每 10 点升一小级。UF 从 1301 起，UE 从 1401 起，UD 从 1501 起，至 US9。"+
                "\n整马评分（表内 0–63399）\n"+bands(TOTAL)+
                "\n各组起分为 UG 19600、UF 23900、UE 28800、UD 34400、UC 40700、UB 47600、UA 55200。"+
                "每组到 9 级，评分各级间隔不等。表外显示待核对。";
    }

    private UraRank() {}
}
