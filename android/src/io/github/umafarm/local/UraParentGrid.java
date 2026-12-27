package io.github.umafarm.local;

import java.util.Arrays;

/** Only the owned, unfiltered parent list. Read the score strips, not the
 * overlaid rank, icon or sort control. No swipes, taps or persisted images. */
final class UraParentGrid {
    private static final int[] X={87,221,355,489,623};
    private static final int[] EDGE={-48,-44,-42,38,41,44};
    private static final int TOP=696,HEIGHT=266;
    final int bar,travel,x,y;
    final String page;
    final int[] portrait;
    final boolean selected;

    private UraParentGrid(int thumb,int[][] rows,int shift,int x,int y,int[] art,boolean picked) {
        this.bar=thumb;travel=shift;page=Arrays.deepToString(rows);
        this.x=x;this.y=y;portrait=art;selected=picked;
    }

    boolean sameCell(UraParentGrid other) {
        return other!=null && x>0 && other.x==x && Math.abs(other.y-y)<=2 &&
                Math.abs(other.bar-bar)<=1 && UraTeam.sameArt(portrait,other.portrait);
    }

    static boolean showing(UraFrame f,int side) throws Exception {
        if(side<0 || side>1)return false;
        int frame=side==0?0x23b2f6:0xff6fb3;
        for(int x:new int[]{8,711})for(int y:new int[]{711,793,900,997})
            if(!near(f.pixel(x,y),frame))return false;
        return f.green(31,655) && f.green(314,664) && near(f.pixel(439,658),0xf4f4f8) &&
                f.text(9,153,181,197).equals("選擇繼承賽馬娘") &&
                f.text(111,632,269,683).equals("賽馬娘") && f.text(457,637,573,679).equals("租借") &&
                f.text(306,1055,418,1102).equals("決定") && f.text(35,1054,115,1102).equals("返回");
    }

    private static boolean near(int a,int b) {
        return Math.abs((a>>16&255)-(b>>16&255))<11 &&
                Math.abs((a>>8&255)-(b>>8&255))<11 && Math.abs((a&255)-(b&255))<11;
    }
    private static int thumb(UraFrame f) {
        int top=-1,n=0,track=0;
        for(int y=706;y<=1005;y++) {
            int c=f.pixel(695,y);
            if(near(c,0x7c798d)) {
                if(top<0)top=y;
                if(top+n!=y)return -1;
                n++;
            } else if(near(c,0xd3d1d9))track++;
        }
        return n>=7 && n<296 && n+track>=295?top:-1;
    }

    // A duplicate runner is dimmed. Its score is still useful for scrolling,
    // but never long-press or select a cell without its own WHITE score panel.
    private static boolean white(int c) {
        return (c>>16&255)>=241 && (c>>8&255)>=241 && (c&255)>=241;
    }
    private static boolean digits(int[] p,int center) {
        int bright=0,dim=0,ink=0;
        for(int dx:EDGE) {
            int c=p[center+dx];
            if(white(c))bright++;
            else if(near(c,0xb0adb2))dim++;
        }
        if(bright<4 && dim<4)return false;
        for(int dx=-34;dx<34;dx++) {
            int c=p[center+dx],r=c>>16&255,g=c>>8&255,b=c&255;
            boolean digit=bright>=4 ? r>99 && r<209 && g>39 && g<157 && r-g>=27 && r-g<=85 && g-b>=9 && g-b<=59
                    : r>44 && r<140 && g>=21 && g<115 && r-g>=17 && r-g<=43 && g-b>=7 && g-b<=34;
            if(digit && ++ink>=4)return true;
        }
        return false;
    }
    private static boolean selectable(UraFrame f,int x,int y,boolean selected) {
        int count=0;
        for(int dy=-4;dy<=4;dy+=2)for(int dx:EDGE) {
            int c=f.pixel(x+dx,y+dy);
            // On a confirmed two-corner selection, a pale green glow can
            // extend across both ends of the white strip. Disabled cells
            // have a grey strip with every channel below 190 instead.
            if(white(c) || selected && (c>>16&255)>=219 && (c>>8&255)>=230 && (c&255)>=205)count++;
        }
        return count>=24;
    }

    private static int[][] scores(UraFrame f) throws Exception {
        int[] p=new int[720*HEIGHT];
        f.b.getPixels(p,0,720,0,TOP,720,HEIGHT);
        int[][] rows=new int[2][6];
        int first=0,last=0,n=0,size=0;
        for(int y=0;y<HEIGHT+2;y++) {
            int hits=0;
            if(y<HEIGHT)for(int x:X)if(digits(p,720*y+x))hits++;
            if(hits>=3) {
                if(n++==0)first=y;
                last=y;
            } else if(n!=0 && y-last>1) {
                if(n>=7 && last-first<=17) {
                    int cy=TOP+(first+last)/2;
                    if(cy>=708 && cy<=953) {
                        if(size==2 || size==1 && Math.abs(cy-rows[0][0]-157)>4)return null;
                        rows[size++][0]=cy;
                    }
                }
                n=0;
            }
        }
        for(int j=0;j<size;j++)for(int k=0;k<5;k++) {
            int x=X[k],cy=rows[j][0];
            rows[j][k+1]=UraParentDetails.rating(f.text(x-53,cy-12,x+53,cy+14));
        }
        return Arrays.copyOf(rows,size);
    }

    // Both lower corners are outside the artwork. The upper corners may be
    // obscured by an existing favourite icon or rank.
    private static int corners(UraFrame f,int x,int y) {
        int both=0;
        for(int sign:new int[]{-1,1}) {
            int lime=0;
            for(int dy=-40;dy< -10;dy++)for(int dx=38;dx<=68;dx++) {
                int c=f.pixel(x+dx*sign,y+dy),r=c>>16&255,g=c>>8&255,b=c&255;
                if(g>185 && r>138 && g-r>20 && b<75)lime++;
            }
            if(lime>130)both++;
            else if(lime>25)return -1;
        }
        return both==0?0:both==2?1:-1;
    }

    static UraParentGrid read(UraFrame f,int side,UraParentPath path,int target) throws Exception {
        if(!showing(f,side) || !f.text(22,974,204,1014).equals("顯示因子OFF") ||
                !f.text(272,974,373,1011).matches("[篩筛]選:OFF") ||
                !f.text(415,978,532,1014).equals("登錄日期") || !f.text(596,981,652,1013).equals("升序"))
            return null;
        int bar=thumb(f);
        if(bar<0)return null;
        int[][] rows=scores(f);
        if(rows==null || rows.length==0)return null;
        int travel=path.travel(rows,target);
        if(travel==UraParentPath.UNKNOWN)return null;
        if(travel!=0)return new UraParentGrid(bar,rows,travel,0,0,null,false);
        for(int[] row:rows)for(int k=0;k<5;k++)if(row[k+1]==target) {
            int x=X[k],y=row[0];
            if(y<782 || y>951 || bar<=708 && y<=851 && k==0)return null;
            if(UraParentDetails.rating(f.alt(x-53,y-12,x+53,y+14))!=target)return null;
            int mark=corners(f,x,y);
            int[] art=UraTeam.parentArt(f,x,y);
            if(mark<0 || art==null || !selectable(f,x,y,mark==1))return null;
            return new UraParentGrid(bar,rows,0,x,y,art,mark==1);
        }
        return null;
    }
}
