package io.github.umafarm.local;

final class UraLineageTest {
    private static final int[] centers={54,63,72,165,173,180,260,267,275};
    private static final int gold=0xffffcf00, gray=0xffe8e3e0;
    private static int count=0;
    private static void check(boolean ok) {
        if(!ok)throw new AssertionError("blue stars "+count);
        count++;
    }
    private static UraLineage.Pixel screen(int side,int a,int b,int c,int block,int fill) {
        int[] n={a,b,c};
        return (x,y)->{
            if(y<832 || y>834)return 0;
            for(int i=0;i<9;i++)if(Math.abs(x-side*340-centers[i])<=1)
                return i==block?fill:i%3<n[i/3]?gold:gray;
            return 0;
        };
    }
    public static void main(String[] args)throws Exception {
        UraLineage.Attribute same=(x,b)->"持久力";
        for(int side=0;side<=1;side++)for(int a=1;a<=3;a++)for(int b=1;b<=3;b++)for(int c=1;c<=3;c++) {
            UraLineage.Pixel px=screen(side,a,b,c,-1,0);
            UraLineage line=UraLineage.read(side,px,same);
            check(line.body.equals(a+"耐") && line.family.equals((a+b+c)+"耐"));
            check(UraLineage.read(1-side,px,same)==null);
        }
        UraLineage.Pixel px=screen(0,3,2,1,-1,0);
        UraLineage branch=UraLineage.read(0,px,(x,b)->x==64?"速度":x==174?"力量":"持久力");
        check(branch.body.equals("3速") && branch.family.equals("3速2力1耐"));
        check(UraLineage.read(0,px,(x,b)->b?"速度":"力量")==null);
        check(UraLineage.read(0,px,(x,b)->x==268 && b?"":"速度").family.isEmpty());
        check(UraLineage.read(0,px,(x,b)->"草地")==null);
        check(UraLineage.read(0,screen(0,3,2,1,1,gray),same)==null);
        check(UraLineage.read(0,screen(0,3,2,1,0,0),same)==null);
        check(UraLineage.read(0,screen(0,3,2,1,7,0xff202020),same).family.isEmpty());
        check(UraLineage.read(0,screen(0,0,2,3,-1,0),same)==null);
        check(UraLineage.read(2,px,same)==null);
        check(UraLineage.describe(null).contains("待核对"));
        System.out.println("Separate body and family blue stars, gray, covered and mismatched fields "+count);
    }
}
