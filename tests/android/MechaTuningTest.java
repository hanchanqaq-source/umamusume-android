package io.github.umafarm.local;

import java.util.Random;

class MechaTuningTest {
    static int checks=0;
    static void test(boolean b) {if(!b)throw new AssertionError("check "+checks);checks++;}
    static final int[][] BASE={{3,0,3},{9,3,0},{15,3,0},{15,9,0},{0,15,15},{6,15,15}};
    static void one(int s,int n,MechaTuning.Plan plan,Random r) {
        boolean[] avail={true,true,s>=2,true,true,s>=4,true,true,s>=4};
        MechaTuning p=MechaTuning.recommend(s,n,avail,plan);
        test(p!=null);
        if(plan==MechaTuning.Plan.EARLY_PAIR) {
            MechaTuning base=MechaTuning.recommend(s,n,avail,MechaTuning.Plan.STANDARD);
            if(s==1 && n==11) {
                test(p.equalsReadback(new int[]{5,4,0,1,0,0,1,0,0},0));
                test(base.equalsReadback(new int[]{5,4,0,0,2,0,0,0,0},0));
            } else for(int j=0;j<9;j++)test(p.level(j)==base.level(j));
        }
        if(n==6*(s+1)) {
            for(int col=0;col<3;col++)test(p.core(col)==BASE[s][col]);
            if(plan==MechaTuning.Plan.STANDARD)System.out.println(p);
        }
        int sum=0;
        for(int j=0;j<9;j++) {
            int x=p.level(j);
            test(x>=0 && x<=5 && (avail[j] || x==0));
            sum+=x;
            avail[j]=!avail[j];
            test(MechaTuning.recommend(s,n,avail,plan)==null);
            avail[j]=!avail[j];
        }
        test(sum==n);
        int[] target=new int[9];for(int j=0;j<9;j++)target[j]=p.level(j);
        test(p.equalsReadback(target,0));
        test(!p.equalsReadback(target,1));
        test(p.edit(target,1)==-10);
        test(p.edit(null,0)==-10);
        test(p.edit(new int[9],-1)==-10);
        test(p.edit(new int[]{0,0,0,-1,0,0,0,0,0},n)==-10);
        for(int it=0;it<120;it++) {
            int remain=n;int[] read=new int[9];
            int k=r.nextInt(n+1);
            for(int t=0;t<k;t++){
                int j=r.nextInt(9);
                if(avail[j] && read[j]<5){read[j]++;remain--;}
            }
            int m;
            for(m=0;m<=2*n;m++){
                int move=p.edit(read,remain);
                test(move>=-9 && move<=9);
                if(move==0)break;
                int sign=move<0?-1:1,chip=Math.abs(move)-1;
                remain-=sign;
                read[chip]+=sign;
                test(remain>=0 && remain<=n && read[chip]>=0 && read[chip]<=5 && avail[chip]);
            }
            test(m<=2*n && p.equalsReadback(read,remain));
        }
    }
    public static void main(String[] args){
        for(int stage=-1;stage<=6;stage++) {
            test(MechaTuning.matchesWarning(stage,"在這之後將無法調整")==(stage==5));
            test(MechaTuning.matchesWarning(stage,"在結束下次UGE前將無法變更")==(stage>=0 && stage<5));
            test(!MechaTuning.matchesWarning(stage,null));
            test(!MechaTuning.matchesWarning(stage,"無法調整"));
        }
        Random r=new Random(20261227);
        for(int s=0;s<6;s++) {
            boolean[] a={true,true,s>=2,true,true,s>=4,true,true,s>=4};
            test(MechaTuning.recommend(s,8+6*s,a,MechaTuning.Plan.STANDARD)==null);
            test(MechaTuning.recommend(s,0,a,MechaTuning.Plan.STANDARD)==null);
            test(MechaTuning.recommend(s,6+s*6,a,null)==null);
            for(int n=5+s*2;n<=7+s*6;n++)for(MechaTuning.Plan plan:MechaTuning.Plan.values())one(s,n,plan,r);
        }
        System.out.println("OK "+checks);
    }
}
