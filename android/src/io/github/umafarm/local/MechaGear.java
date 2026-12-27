package io.github.umafarm.local;

/** Optional mechanical gear marks. They only break close training decisions.
 * Call this after the preview, tab, risk and stat regions have been identified. */
final class MechaGear {
    interface Pixel {int get(int x,int y);}
    private static boolean pink(int c) {
        int r=c>>16&255,g=c>>8&255,b=c&255;
        return r>222 && g<85 && b>=85 && b<151;
    }
    static boolean charged(Pixel p) {
        if(!pink(p.get(48,710)) || !pink(p.get(127,709)))return false;
        for(int x=69;x<=73;x+=2) {
            int light=p.get(x,682);
            if((light>>16&255)<230 || (light>>8&255)<119 || (light>>8&255)>192 || (light&255)>50)
                return false;
        }
        return true;
    }
    static boolean drive(int energy,int rest,String badge,String effect) {
        return energy>=Math.max(55,rest+8) && energy<=100 &&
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
