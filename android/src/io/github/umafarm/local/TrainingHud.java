package io.github.umafarm.local;

/** 720 × 1280 Traditional Chinese career HUD. Unknown values never become zero. */
final class TrainingHud {
    interface Pixel {int get(int x,int y);}
    // On mechanical previews each actual bonus has its own turquoise top edge.
    // Never turn a second OCR reading of the lower number into an extra gain.
    static boolean bonusBand(Pixel p,int center) {
        int columns=0;
        for(int x=center-31;x<=center+25;x+=4) {
            for(int y=752;y<=758;y++) {
                int c=p.get(x,y),r=c>>16&255,g=c>>8&255,b=c&255;
                if(r<=74 && g>=149 && b>=137 && Math.abs(g-b)<40) {columns++;break;}
            }
        }
        if(columns>=12)return true;
        // The main stat of a friendship drill may have a gold-to-green
        // border instead of cyan. Require the gradient on both edges of
        // this one field. The caller still requires two distinct +numbers.
        // The glow can saturate a single scanline, especially on skill Pt.
        // Check the adjacent line of the same border, never the digit area.
        return (stripe(p,center,756) || stripe(p,center,755)) &&
                (stripe(p,center,791) || stripe(p,center,790));
    }
    private static boolean stripe(Pixel p,int center,int y) {
        return grad(p.get(center-28,y),p.get(center-6,y),p.get(center+21,y));
    }
    private static boolean grad(int left,int mid,int right) {
        int l=left>>16&255,m=mid>>16&255,r=right>>16&255;
        return l>211 && (left>>8&255)>=149 && (left&255)<=42 &&
                m>=130 && m<l && (mid>>8&255)>=188 && (mid&255)<66 &&
                r<=119 && m-r>=80 && (right>>8&255)>=175 && (right&255)>=64 &&
                (right&255)-(mid&255)>45;
    }
    // A three-digit Pt bonus fills the narrow area. A bare number cannot
    // count without a second crop showing the entire signed value.
    static boolean hundred(String narrow,String wide) {
        return ("100".equals(narrow) || "+100".equals(narrow)) && "+100".equals(wide);
    }
    static int gain(String value) {
        return value!=null && value.matches("\\+[1-9][0-9]?")?Integer.parseInt(value.substring(1)):0;
    }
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
    static boolean exam(String upper,String lower) {
        return "回合結束後".equals(upper) && "舉辦UGE".equals(lower);
    }
    enum Clock { NONE, COUNTDOWN, EXAM, FINALS }
    static Clock clock(String upper,String lower) {
        if(uge(upper))return Clock.COUNTDOWN;
        return exam(upper,lower)?Clock.EXAM:Clock.NONE;
    }
    static boolean finals(String label,String kind,String date,String goal) {
        return "結束".equals(label) && "EX".equals(kind) && "決勝系列賽舉辦中".equals(date) &&
                goal!=null && goal.matches("於URA決勝系列賽(?:預賽|準決賽|決賽)獲得第1名");
    }
    // In the race list only, the EX badge can move to the selected row.
    // An explicit, different badge in the header is never a fallback case.
    static boolean finalRow(String label,String badge,String date,String goal,String rowDate,
                            String rowBadge,String round,String condition) {
        return "".equals(badge) && finals(label,rowBadge,date,goal) && date.equals(rowDate) &&
                "達成參賽條件!".equals(condition) && goal.equals("於URA決勝系列賽"+round+"獲得第1名");
    }
    static int examIn(String title,String a,String b,String unit) {
        if(!uge(title) || !"回合".equals(unit) || a==null || !a.equals(b) ||
                !a.matches("[1-9]|1[0-2]"))return -1;
        return Integer.parseInt(a);
    }
    static int research(String first,String second) {
        if(first==null || !first.equals(second) || !first.matches("還剩Lv(0|[1-9][0-9]{0,3})"))return -1;
        int left=Integer.parseInt(first.substring(4));
        return left<=5000?left:-1;
    }
    // Short counters have more blank space on the left. Allow narrower
    // crops only when two complete labels agree and no other number conflicts.
    static int research(String a,String b,String c,String d) {
        int count=0,answer=-1;
        for(String s:new String[]{a,b,c,d}) {
            if(s==null || s.isEmpty())continue;
            int n=research(s,s);
            if(n<0 || answer>=0 && answer!=n)return -1;
            answer=n;
            count++;
        }
        return count>=2?answer:-1;
    }
    static int mechanicalTurn(String goalUnit,String upperWide,String upperNarrow) {
        return "回合".equals(goalUnit)?turn(upperWide,upperNarrow):-1;
    }
    static boolean raceBeforeExam(int turn,int days,String first,String second) {
        if(turn<=0 || turn>days || days>12 || first==null || second==null)return false;
        String goal=first.replace('內','内');
        return goal.equals(second.replace('內','内')) &&
                goal.matches("於.{1,15}(?:跑入前[1-9]名以内|獲得第1名)");
    }
    // Menu only. Training previews show the energy after a potential
    // action. Never let a single OCR value raise the available reserve.
    static int menuEnergy(int bar,String a,String b,String total,String other) {
        if(bar<0 || bar>100 || a==null || !a.equals(b) || !a.matches("0|[1-9][0-9]?|1[01][0-9]|120") ||
                total==null || !total.equals(other) || !total.matches("1[01][0-9]|120"))return bar;
        int now=Integer.parseInt(a),max=Integer.parseInt(total);
        if(now>max)return bar;
        int pct=100*now/max;
        return pct<bar && bar-pct<=3 ? pct : bar;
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
