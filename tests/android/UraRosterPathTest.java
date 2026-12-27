package io.github.umafarm.local;

public final class UraRosterPathTest {
    private static void check(boolean ok) {if(!ok)throw new AssertionError("roster path");}
    public static void main(String[] args) {
        check(UraRosterPath.position(654,60)==-1);
        check(UraRosterPath.position(655,350)==-1);
        check(UraRosterPath.position(708,60)==180);
        check(UraRosterPath.position(948,60)==1000);
        check(UraRosterPath.position(655,58)==0);
        int checks=0;
        for(int start=0;start<=1000;start++) {
            UraRosterPath path=new UraRosterPath();
            int here=start,direction;
            boolean top=here==0,bottom=here==1000;
            while((direction=path.next(here))!=0) {
                if(path.count()==1)check((direction<0)==(start!=0 && (start<500 || start==1000)));
                here=Math.max(0,Math.min(1000,here+direction*150));
                top|=here==0;bottom|=here==1000;
            }
            check(top && bottom && path.count()<=11);
            checks++;
        }
        UraRosterPath p=new UraRosterPath();
        check(p.next(180)==-1 && p.next(180)==0);
        check(p.next(-1)==0);
        System.out.println("Nearer roster edge and coverage of both ends checked from "+checks+" offsets");
    }
}
