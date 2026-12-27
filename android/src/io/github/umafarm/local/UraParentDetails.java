package io.github.umafarm.local;

/** Read the unscrolled inheritance tab of the runner under consideration.
 * Never consult the learned skills tab or a grandparent's factors. */
final class UraParentDetails {
    private UraParentDetails() {}

    static boolean showing(UraFrame f) throws Exception {
        return f.green(43,50) && f.text(255,41,457,90).equals("賽馬娘詳情")
                && f.text(289,1151,431,1202).equals("關閉");
    }

    static boolean tab(UraFrame f) throws Exception {
        return f.text(308,533,412,570).equals("繼承");
    }

    static int rating(String value) {
        if (!value.matches("[1-9][0-9]{2,5}|[1-9][0-9]{0,2},[0-9]{3}"))return -1;
        return Integer.parseInt(value.replace(",",""));
    }

    static boolean identity(UraFrame f,UraLineup.Option target) throws Exception {
        int a=rating(f.text(79,261,210,294)), b=rating(f.alt(79,261,210,294));
        if (a!=target.entry.race.rating || a!=b)return false;
        String name=f.text(391,138,560,177);
        if (name.isEmpty())name=f.text(317,142,635,175);
        if(!target.matchesIdentity(name,a))return false;
        String title=f.text(357,108,595,146);
        if(title.isEmpty())title=f.text(311,106,629,148);
        return target.matchesOutfit(title);
    }

    static boolean matches(UraFrame f,UraLineup.Option target) throws Exception {
        if (!showing(f) || !identity(f,target) || !tab(f) || !f.green(288,549))return false;
        // In the inheritance picker the factor section starts one line
        // higher than in the hall. Require the complete heading strip.
        int start=-1,end=-1;
        for(int y=580;y<648;y++)if(f.green(112,y)) {
            if(start<0)start=y;
            if(end>=0 && end+1!=y)return false;
            end=y;
        }
        if(end-start<21 || end-start>25)return false;
        int dy;
        if(Math.abs(start-613)<=1)dy=0;
        else if(Math.abs(start-595)<=1)dy=-19;
        else return false;
        if(!f.text(31,611+dy,94,642+dy).equals("因子"))return false;
        int blue=f.pixel(312,668+dy),red=f.pixel(609,665+dy);
        if ((blue&255)<201 || (blue>>16&255)>102 || (red>>16&255)<218 ||
                (red>>8&255)>172 || (red&255)<141)return false;
        if (!target.matchesBlue(f.text(174,663+dy,255,694+dy),stars(f,dy)))return false;
        if (target.hits==0)return true;
        // The white list ends at the first missing row. A separate "inheritance
        // source" heading precedes grandparents and breaks the grid.
        for(int y=738+dy;y<=1033+dy;y+=59) {
            for (int x=157;x<=434;x+=277) {
                int dot=f.pixel(x,y);
                if (x==157 && y==738+dy && f.green(348,y))continue; // unique skill
                if ((dot&255)<208 || (dot&255)-(dot>>16&255)<27 || (dot>>8&255)>220)return false;
                int left=x==157?173:449;
                String name=f.text(left,y-13,left+141,y+13);
                if(name.isEmpty() && dy!=0)name=f.text(left,y-14,left+141,y+12);
                if(target.matchesWhite(name))return true;
            }
        }
        return false;
    }

    private static int stars(UraFrame f,int dy) {
        int n=0;
        int[] centers={251,273,296};
        for (int x:centers) {
            int gold=0,empty=0;
            for (int j=695+dy;j<702+dy;j++)for (int i=x-3;i<=x+3;i++) {
                int c=f.pixel(i,j),r=c>>16&255,g=c>>8&255,b=c&255;
                if (r>235 && g>140 && b<160)gold++;
                if (r>170 && r<250 && Math.abs(r-b)<20 && Math.abs(g-b)<15)empty++;
            }
            if (gold>=39) {
                if (x!=centers[n])return -1;
                n++;
            } else if (empty<39)return -1;
        }
        return n;
    }
}
