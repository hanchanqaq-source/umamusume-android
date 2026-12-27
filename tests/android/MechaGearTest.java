package io.github.umafarm.local;
final class MechaGearTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static UraWeights sample(int gear,int risk){
        UraWeights u=new UraWeights(85,new int[]{190,195,135,101,105});
        u.mechanicalGears(gear);
        u.observe(0,0,new int[]{12,0,4,0,0,6});
        u.mechanicalGears(0);
        u.observe(1,risk,new int[]{0,16,0,4,0,6});
        return u;
    }
    public static void main(String[] args) {
        for(int m=0;m<32;m++) {
            final int flags=m;
            for(int y:new int[]{978,1014,1046}) {
                int mask=MechaGear.mask((x,v)->{
                    for(int j=0;j<5;j++) {
                        int dx=x-(UraWeights.X[j]-42),dy=v-y,d=dx*dx+dy*dy;
                        if(d<=295 && d>=78 && (flags&(1<<j))!=0)return 0xff129dc3;
                    }
                    return 0xffffffff;
                });
                check(mask==m);
            }
        }
        check(MechaGear.mask((x,y)->0xff129dc3)==0);
        check(MechaGear.mask((x,y)->0xffee55d5)==0);
        check(MechaGear.charged((x,y)->y>700?0xffff3275:0xffff9a00));
        check(!MechaGear.charged((x,y)->y>700?0xffff3275:0xff406969));
        check(!MechaGear.charged((x,y)->0xffff9a00));
        check(MechaGear.drive(64,40,"可發動","加速"));
        check(!MechaGear.drive(35,40,"可發動","加速") && !MechaGear.drive(55,50,"可發動","加速"));
        check(!MechaGear.drive(80,40,"","加速") && !MechaGear.drive(90,40,"可發動",""));
        check(MechaGear.reward(100,6,20)==0 && MechaGear.reward(-999,0,0)==0 &&
                MechaGear.reward(55,0,10)<=8 && MechaGear.reward(55,0,100)==0);
        check(sample(0,0).best()==0);
        check(sample(2,0).best()==1);
        check(sample(2,6).best()==0);
        check(!sample(0,0).summary().contains("齿轮") && sample(2,0).summary().contains("齿轮耐命中"));
        System.out.println("Mechanical training cog combinations and risk limits OK");
    }
}
