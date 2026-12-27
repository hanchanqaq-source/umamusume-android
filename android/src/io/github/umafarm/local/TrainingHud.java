package io.github.umafarm.local;

/** 720 × 1280 Traditional Chinese career HUD. Unknown values never become zero. */
final class TrainingHud {
    interface Pixel {int get(int x,int y);}
    static boolean statsBand(Pixel p) {
        // Floating +gains overlap the top edge in several columns at once.
        // The column gutters stay clear, even with three or four gains.
        return ribbon(p.get(40,841),p.get(261,841),p.get(374,841),p.get(580,841))
                && ribbon(p.get(40,846),p.get(147,846),p.get(487,846),p.get(580,846));
    }
    // Each character has a different accent colour. Require a consistent,
    // bright ribbon across the stats without using a particular hue as a key.
    static boolean ribbon(int... samples) {
        if(samples==null || samples.length!=4)return false;
        for(int p:samples) {
            int r=p>>16&255,g=p>>8&255,b=p&255;
            int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
            if(max<168 || max-min<42)continue;
            int count=0;
            for(int q:samples) {
                if(Math.abs(r-(q>>16&255))<=21 && Math.abs(g-(q>>8&255))<=21
                        && Math.abs(b-(q&255))<=21)count++;
            }
            if(count>=3)return true;
        }
        return false;
    }
    static int turn(String wide,String narrow) {
        return wide!=null && wide.equals(narrow) && wide.matches("[1-9][0-9]?") ? Integer.parseInt(wide) : -1;
    }
    static boolean uge(String label) {
        return "UGE舉辦剩餘".equals(label) || "UGE举办剩余".equals(label);
    }
    static int mechanicalTurn(String goalUnit,String upperWide,String upperNarrow) {
        return "回合".equals(goalUnit)?turn(upperWide,upperNarrow):-1;
    }
    static boolean summer(String first,String second) {
        return "休息&".equals(first) && "外出".equals(second);
    }
    static boolean decision(String label) {
        return label!=null && label.matches("[決决確确]定");
    }

    // Current energy includes the darker projected cost. The pale preview at
    // the end of the bar is future recovery and must never satisfy a minimum.
    static int fill(int[] row,boolean preview) {
        int filled=0,bonus=0;
        boolean empty=false;
        for(int c:row) {
            int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
            int high=Math.max(r,Math.max(g,b)),low=Math.min(r,Math.min(g,b));
            if (!empty && bonus==0 && high-low>=55 && low<100) filled++;
            else if (preview && !empty && high>=240 && low>=118 && low<175) bonus++;
            else if (high<=137 && low>=97 && high-low<12) empty=true;
            else return -1;
        }
        return bonus>row.length/4 ? -1 : filled;
    }
}
