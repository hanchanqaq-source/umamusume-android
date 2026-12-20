package io.github.umafarm.local;

/** A user-selected subset never implies permission to use Select All, even when all boxes are checked. */
final class SaleItems {
    static final String[] LABELS={"角色碎片 · 第 1 格","角色碎片 · 第 2 格","鬧鐘","幹勁 UP 甜點","支援 Pt",
            "短距離運動鞋","一哩運動鞋","中距離運動鞋","長距離運動鞋","沙地運動鞋","優勝錦旗"};
    static final int[] ICONS={0,0,95,116,110,1,4,7,10,13,103};
    static final int ALL=-1, VALID=(1<<LABELS.length)-1;
    static int policy(boolean all,int choices) {
        if (all) return ALL;
        return (choices & ~VALID)==0 ? choices : 0;
    }
    static boolean includes(int mask,int index) {
        return mask>0 && mask<=VALID && index>=0 && index<LABELS.length && (mask & (1<<index))!=0;
    }
    static String summary(int mask) {
        if (mask==ALL) return "可能用完普通金币";
        if (mask==0) return "先选商品，或开启全部购买";
        java.util.List<String> names=new java.util.ArrayList<>();
        for (int i=0;i<LABELS.length;i++) if (includes(mask,i)) names.add(LABELS[i]);
        String first=String.join("、",names.subList(0,Math.min(names.size(),2)));
        return first+(names.size()>2 ? "等 "+names.size()+" 项" : "")+" · 手动结账";
    }
    static int icon(int[] live,int[][] reference) {
        int best=Integer.MAX_VALUE,next=best,match=-1;
        if (live==null || live.length!=96*96 || reference.length!=LABELS.length) return -1;
        for (int i=2;i<=9;i++) {
            int[] p=reference[i];
            if (p==null || p.length!=live.length) continue;
            int score=0;
            // Ignore the quantity badge and compare only the interior of the printed item.
            for (int y=6;y<66;y++) for (int x=6;x<90;x++) {
                int a=p[y*96+x],b=live[y*96+x];
                for (int shift=0;shift<=16;shift+=8)
                    score+=Math.abs((a>>shift&255)-(b>>shift&255));
            }
            score/=60*84*3;
            if (score<best) {next=best;best=score;match=i;}
            else if (score<next) next=score;
        }
        return match>=0 && best<=16 && next-best>=9 ? match : -1;
    }
    static int item(String name,int slot,int icon,long price) {
        if (price<=0) return -1;
        if ((slot==0 || slot==1) && name.matches(".{2,20}的碎片") &&
                (price==5000 || price==10000 || price==15000)) return slot;
        if (icon==2 && price==2000) return 2;
        if (icon>=3 && icon<=9) return icon;
        if (name.matches(".{2,24}優勝錦旗")) return 10;
        return -1;
    }
}
