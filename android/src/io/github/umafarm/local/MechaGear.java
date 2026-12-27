package io.github.umafarm.local;

/** Optional mechanical gear marks. They only break close training decisions.
 * Call this after the preview, tab, risk and stat regions have been identified. */
final class MechaGear {
    static final String OPEN="机械 · 发动驱动加速 ", SENT="机械 · 确认驱动加速 ";
    static final String OVERFLOW="机械 · 已满仍继续已选训练";
    static final int IDLE=0, OPENED=1, CONFIRMED=2, TRAINING=3, ACCEPTED=4;
    static boolean reserved(int action){return action==OPENED || action==CONFIRMED;}
    static int lastDrive(String trace) {
        if(trace==null)return IDLE;
        String s=trace.trim();
        String last=s.substring(s.lastIndexOf('\n')+1);
        if(last.matches("[0-9]{2}:[0-9]{2}:[0-9]{2}  "+OPEN+"([4-9][0-9]|100)%"))return OPENED;
        if(last.matches("[0-9]{2}:[0-9]{2}:[0-9]{2}  "+SENT+"(2→1|1→0)"))return CONFIRMED;
        if(last.endsWith(OVERFLOW))return ACCEPTED;
        int i=last.indexOf("训练 ");
        if(i>0 && last.substring(0,i).trim().matches("[0-9]{1,2}:[0-9]{2}:[0-9]{2}") &&
                last.substring(i).matches("训练 [速耐力毅智] ([4-9][0-9]|100)% \\[[0-9, ]+\\] 进度[0-9]{1,3}% 阶段目标\\[.*"))
            return TRAINING;
        return IDLE;
    }
    static String spend(String available,String resulting) {
        if("2次".equals(available) && "1次".equals(resulting))return "2→1";
        if("1次".equals(available) && ("0次".equals(resulting) || "O次".equals(resulting)))return "1→0";
        return "";
    }
    interface Pixel {int get(int x,int y);}
    private static boolean pink(int c) {
        int r=c>>16&255,g=c>>8&255,b=c&255;
        return r>222 && g<85 && b>=85 && b<151;
    }
    static boolean charged(Pixel p) {
        if(!pink(p.get(48,710)) || !pink(p.get(127,709)))return false;
        return bead(p,69,682);
    }
    private static boolean bead(Pixel p,int start,int y) {
        for(int x=start;x<=start+4;x+=2) {
            int light=p.get(x,y);
            if((light>>16&255)<230 || (light>>8&255)<119 || (light>>8&255)>192 || (light&255)>50)
                return false;
        }
        return true;
    }
    static boolean full(Pixel p) {return charged(p) && bead(p,90,682);}
    static boolean bothLit(Pixel p) {return bead(p,342,585) && bead(p,377,580);}
    static boolean overflow(String title,String meter,String prompt,String warning,String cancel,String ok) {
        return "訓練".equals(title) && "驅動加速量條已達到最大".equals(meter) &&
                "確定要進行訓練嗎?".equals(prompt) && "無法獲得驅動加速量條".equals(warning) &&
                "取消".equals(cancel) && "OK".equalsIgnoreCase(ok);
    }
    static boolean drive(int energy,int rest,String badge,String effect) {
        return drive(energy,rest,badge,effect,false);
    }
    static boolean drive(int energy,int rest,String badge,String effect,boolean finalChance) {
        return drive(energy,rest,badge,effect,finalChance,false);
    }
    static boolean drive(int energy,int rest,String badge,String effect,boolean finalChance,boolean full) {
        int minimum=full?Math.max(40,rest):finalChance?Math.max(45,rest):Math.max(55,rest+8);
        return energy>=minimum && energy<=100 &&
                "可發動".equals(badge) && "加速".equals(effect);
    }
    static int mask(Pixel p) {
        int result=0;
        for(int j=0;j<5;j++) {
            int center=UraWeights.X[j]-42,total=0,wide=0,first=-1,last=-1;
            // The blue cog bobs independently of the selected tab.
            for(int y=952;y<1074;y+=2) {
                int row=0;
                for(int x=center-20;x<=center+20;x+=2) {
                    int c=p.get(x,y),r=c>>16&255,g=c>>8&255,b=c&255;
                    if(r<70 && g-r>76 && b-r>105 && b>150 && g>101 && g<207 && b-g<84)row++;
                }
                total+=row;
                if(row>=6) {
                    wide++;
                    if(first<0)first=y;
                    last=y;
                }
            }
            if(total>=90 && total<=241 && wide>=9 && last-first>=18 && last-first<=46)result|=1<<j;
        }
        return result;
    }
    static double reward(double base,int risk,int progress) {
        if(base<=0 || risk<0 || risk>UraWeights.MAX_RISK || progress>=100)return 0;
        return Math.min(progress<75?8:5,.24*base);
    }
}
