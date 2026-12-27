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
        check(TrainingHud.examIn("UGE舉辦剩餘","6","6","回合")==6);
        check(TrainingHud.examIn("UGE舉辦剩餘","6","8","回合")==-1);
        check(TrainingHud.examIn("UGE舉辦剩餘","0","0","回合")==-1);
        check(TrainingHud.examIn("還有","3","3","回合")==-1);
        check(TrainingHud.examIn("UGE舉辦剩餘","13","13","回合")==-1);
        for(int i=0;i<9;i++){
            UraWeights lead=new UraWeights(i==5?45:85,new int[]{190,195,135,101,105});
            lead.beforeExam(i==1?13:4,i==2?150:191,false);
            check(lead.trackingExam()==(i!=1 && i!=2));
            lead.research(0,i==7?135:166);
            lead.observe(0,0,new int[]{12,i==6?3:0,4,0,0,6});
            lead.research(1,i==3?164:149);
            lead.observe(1,i==4?1:0,new int[]{0,i==6?2:i==8?16:17,0,4,0,6});
            if(lead.best()!=(i==0?1:0))throw new AssertionError("case "+i+" "+lead.summary());
            if(i==0)check(lead.summary().contains("UGE前4回合差额191→149"));
        }
        check(TrainingHud.raceBeforeExam(7,11,"於天皇賞(春)跑入前3名以內","於天皇賞(春)跑入前3名以内"));
        check(TrainingHud.raceBeforeExam(6,6,"於有馬紀念獲得第1名","於有馬紀念獲得第1名"));
        check(!TrainingHud.raceBeforeExam(13,3,"於日本C跑入前2名以内","於日本C跑入前2名以内"));
        check(!TrainingHud.raceBeforeExam(2,6,"於天皇賞跑入前3名以內","於天皇賞跑入前2名以內"));
        check(!TrainingHud.raceBeforeExam(1,2,"獲得5000名粉絲","獲得5000名粉絲"));
        check(!TrainingHud.raceBeforeExam(0,3,"於日本C跑入前2名以内","於日本C跑入前2名以内"));
        for(int i=0;i<5;i++) {
            UraWeights u=new UraWeights(i==4?51:86,new int[]{190,195,135,101,105});
            u.beforeExam(11,i==2?330:357,i!=1);
            check(u.trackingExam()==(i!=1 && i!=2));
            u.research(0,i==3?324:327);
            u.observe(0,0,new int[]{12,0,4,0,0,6});
            u.research(1,315);
            u.observe(1,0,new int[]{0,17,0,4,0,6});
            check(u.best()==(i==0?1:0));
            if(i==0)check(u.summary().contains("可练≤11"));
        }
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
        check(!MechaGear.drive(49,40,"可發動","加速") && MechaGear.drive(49,40,"可發動","加速",true));
        check(!MechaGear.drive(49,50,"可發動","加速",true));
        check(TrainingHud.exam("回合結束後","舉辦UGE") && !TrainingHud.exam("回合結束後",""));
        check(TrainingHud.research("還剩Lv36","還剩Lv36")==36);
        check(TrainingHud.research("","","還剩Lv0","還剩Lv0")==0);
        check(TrainingHud.research("還剩Lv4","","還剩Lv4","")==4);
        check(TrainingHud.research("還剩Lv0","","還剩Lv4","還剩Lv4")==-1);
        check(TrainingHud.research("","","還剩Lv0","")==-1);
        check(TrainingHud.research("還剩Lv36","還剩Lv6")==-1 && TrainingHud.research("","")==-1);
        UraWeights e=new UraWeights(49,new int[]{363,293,279,177,326});
        e.exam(36);
        e.research(0,0);e.observe(0,12,new int[]{50,0,5,0,0,7});
        e.research(4,12);e.observe(4,0,new int[]{2,0,0,0,14,7});
        check(e.best()==4 && e.next()==1);
        e.research(1,0);e.observe(1,0,new int[]{0,15,0,4,0,7});
        check(e.best()==1 && !e.sameResearch(1,3) && e.sameResearch(1,0));
        check(e.summary().contains("UGE差额36→0"));
        check(MechaGear.lastDrive("start\n07:09:00  "+MechaGear.OPEN+"86%\n")==MechaGear.OPENED);
        check(MechaGear.drive(42,40,"可發動","加速",false,true));
        check(!MechaGear.drive(42,40,"可發動","加速",false,false));
        check(!MechaGear.drive(42,50,"可發動","加速",true,true));
        check(!MechaGear.drive(39,40,"可發動","加速",false,true));
        check(MechaGear.lastDrive("09:00:01  "+MechaGear.OPEN+"42%")==MechaGear.OPENED);
        String tapped="07:09:00  训练 智 42% [505, 605, 400, 345, 369] 进度50% 阶段目标[522, 569, 404, 321, 436]";
        check(MechaGear.lastDrive(tapped)==MechaGear.TRAINING);
        check(MechaGear.lastDrive(tapped+"\n07:09:04  "+MechaGear.OVERFLOW)==MechaGear.ACCEPTED);
        check(MechaGear.lastDrive(tapped+"\n07:09:01  因子继承")==MechaGear.IDLE);
        check(!MechaGear.reserved(MechaGear.TRAINING) && !MechaGear.reserved(MechaGear.ACCEPTED));
        String meter="驅動加速量條已達到最大",warning="無法獲得驅動加速量條",prompt="確定要進行訓練嗎?";
        check(MechaGear.overflow("訓練",meter,prompt,warning,"取消","OK"));
        check(!MechaGear.overflow("訓練",meter,"確定要購買嗎?",warning,"取消","OK"));
        check(!MechaGear.overflow("訓練",meter,prompt,warning,"取消",""));
        check(!MechaGear.overflow("訓練",meter,prompt,"","取消","OK"));
        check(MechaGear.lastDrive("07:09:00  "+MechaGear.OPEN+"86%\n07:09:01  训练 速")==MechaGear.IDLE);
        check(MechaGear.lastDrive("07:09:00  "+MechaGear.SENT+"2→1")==MechaGear.CONFIRMED);
        check(MechaGear.spend("2次","1次").equals("2→1"));
        check(MechaGear.spend("1次","0次").equals("1→0"));
        check(MechaGear.spend("2次","0次").isEmpty() && MechaGear.spend("1次","1次").isEmpty());
        check(MechaGear.spend("10次","9次").isEmpty() && MechaGear.spend("2TP","1TP").isEmpty());
        check(MechaGear.reward(100,6,20)==0 && MechaGear.reward(-999,0,0)==0 &&
                MechaGear.reward(55,0,10)<=8 && MechaGear.reward(55,0,100)==0);
        check(sample(0,0).best()==0);
        check(sample(2,0).best()==1);
        check(sample(2,6).best()==0);
        check(!sample(0,0).summary().contains("齿轮") && sample(2,0).summary().contains("齿轮耐命中"));
        System.out.println("Mechanical training cog combinations and risk limits OK");
    }
}
