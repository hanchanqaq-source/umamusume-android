package io.github.umafarm.local;

/** 720 × 1280 Traditional Chinese career HUD. Unknown values never become zero. */
final class TrainingHud {
    static int turn(String wide,String narrow) {
        return wide!=null && wide.equals(narrow) && wide.matches("[1-9][0-9]?") ? Integer.parseInt(wide) : -1;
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
