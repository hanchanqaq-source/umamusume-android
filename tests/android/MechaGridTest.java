package io.github.umafarm.local;

import java.util.Arrays;
import java.util.Random;

class MechaGridTest {
    private static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("grid "+checks);}
    static boolean[] open(int stage,int tab) {
        return new boolean[]{true,true,stage>=(tab==0?2:4)};
    }
    static void run(int stage,int en,int tab,MechaTuning.Plan plan,Random rng) {
        boolean[] allowed=new boolean[9];
        int[] cores=new int[3],board=new int[9];
        for(int j=0;j<9;j++)allowed[j]=MechaTuning.unlocked(stage,j);
        MechaTuning target=MechaTuning.recommend(stage,en,allowed,plan);
        check(target!=null);
        MechaGrid grid=new MechaGrid(stage,plan);
        int n=rng.nextInt(en+1);
        for(int j=0;j<n;j++) {
            int slot=rng.nextInt(9);
            if(!allowed[slot] || board[slot]>=5)continue;
            board[slot]++;cores[slot/3]++;en--;
        }
        for(int k=0;k<120;k++){
            boolean[] active=open(stage,tab);
            int[] selected=Arrays.copyOfRange(board,tab*3,tab*3+3);
            int code=grid.observe(tab,en,cores,selected,active,en==0);
            check(code!=MechaGrid.BLOCK && code!=MechaGrid.WAIT);
            // No receipt yet. The same frame must never cause a second gesture.
            check(grid.observe(tab,en,cores,selected,active,en==0)==MechaGrid.WAIT);
            if(code==MechaGrid.SUBMIT) {
                check(grid.submitted() && target.equalsReadback(board,en));
                return;
            }
            if(code>=MechaGrid.TAB) {tab=code-MechaGrid.TAB;continue;}
            int slot=Math.abs(code)-1,sign=Integer.signum(code);
            check(allowed[slot] && slot/3==tab);
            board[slot]+=sign;en-=sign;cores[tab]+=sign;
            check(en>=0 && board[slot]>=0 && board[slot]<=5);
        }
        throw new AssertionError("unbounded");
    }
    public static void main(String[]args) {
        check(MechaGrid.points("Opt",5)==0 && MechaGrid.points("0pt",5)==0);
        check(MechaGrid.points("15pt",15)==15);
        for(String x:new String[]{"6pt","-1pt","05pt","5","1TP","5pt寶石","O5pt","",null})
            check(MechaGrid.points(x,5)<0);
        MechaGrid g=new MechaGrid(0,MechaTuning.Plan.STAMINA);
        int[] zero={0,0,0};
        check(g.observe(0,4,zero,zero,open(0,0),false)==MechaGrid.BLOCK);
        check(g.observe(0,5,zero,zero,open(2,0),false)==MechaGrid.BLOCK);
        check(g.observe(0,5,zero,new int[]{1,0,0},open(0,0),false)==MechaGrid.BLOCK);
        check(g.observe(0,5,zero,zero,open(0,0),false)==11);
        check(g.observe(1,6,zero,zero,open(0,1),false)==MechaGrid.WAIT);
        Random r=new Random(20261228);
        for(int stage=0;stage<6;stage++)for(int n=5+2*stage;n<=7+6*stage;n++)
            for(int i=0;i<90;i++)run(stage,n,i%3,MechaTuning.Plan.values()[(i/3)%3],r);
        System.out.println("Mechanical core readback, duplicate frames and interrupted reallocation "+checks);
    }
}
