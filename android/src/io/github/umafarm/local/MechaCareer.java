package io.github.umafarm.local;

/** Extra observations for an already opened mechanical career. */
final class MechaCareer {
    private boolean tutorialSent,examGuideSent;
    private final MechaGuide guide=new MechaGuide();
    private final MechaGuide tuningGuide=new MechaGuide();
    private final MechaPanel panel;
    private int drive;
    private boolean enteredExam,graded,legacyExam,scheduleSent,unlockSent,reported;
    private final String targets;
    void restoreExam(String trace,int checkpoint,int decisions) {
        reported=checkpoint==5;
        unlockSent=checkpoint==4 || checkpoint<0 && MechaGuide.logged(trace,MechaGuide.UNLOCK);
        scheduleSent=unlockSent || checkpoint==3 || checkpoint<0 && MechaGuide.logged(trace,MechaGuide.SCHEDULE);
        graded=scheduleSent || checkpoint==2 || checkpoint<0 && MechaGuide.logged(trace,MechaGuide.RESULT);
        enteredExam=graded || checkpoint==1 || checkpoint<0 && MechaGuide.logged(trace,MechaGuide.ENTER);
        // A run saved before the typed exam receipt existed. Recover only
        // the free Continue button on the independent result, never Entry.
        legacyExam=checkpoint<0 && !enteredExam && decisions>=8 &&
                panel.checkpoint()>=1 && panel.checkpoint()<=5;
        if(checkpoint<0 && decisions>=8)android.util.Log.i("UmaUra","机械旧进度 · 调校 "+panel.checkpoint()+
                " · 上场 "+enteredExam+" · 已继续 "+graded+" · 记录含上场 "+trace.contains(MechaGuide.ENTER));
    }
    int examCheckpoint(){return reported?5:unlockSent?4:scheduleSent?3:graded?2:enteredExam?1:0;}
    boolean finalTuningDone(){return panel.finalTuningDone();}
    void restoreDrive(int value) {drive=value;}
    int driveCheckpoint(){return drive;}
    private long observed=-1;
    private String candidate="";

    MechaCareer(int saved,MechaTuning.Plan strategy,String targets) {
        panel=new MechaPanel(saved,strategy);
        this.targets=targets;
    }
    void interrupted() {observed=-1;candidate="";panel.interrupted();}
    int checkpoint(String gesture) {
        if(MechaGuide.REPORT.equals(gesture))reported=true;
        if(gesture.startsWith(MechaGuide.ENTER))enteredExam=true;
        if(gesture.startsWith(MechaGuide.RESULT))enteredExam=graded=true;
        legacyExam=false;
        if(gesture.startsWith(MechaGuide.SCHEDULE))scheduleSent=true;
        if(gesture.startsWith(MechaGuide.UNLOCK))unlockSent=true;
        if(gesture.startsWith(MechaPanel.SENT))enteredExam=graded=scheduleSent=unlockSent=false;
        if(gesture.startsWith(MechaGear.OPEN))drive=MechaGear.OPENED;
        else if(gesture.startsWith(MechaGear.SENT))drive=MechaGear.CONFIRMED;
        else if(gesture.startsWith("训练 "))drive=MechaGear.TRAINING;
        else if(gesture.equals(MechaGear.OVERFLOW))drive=MechaGear.ACCEPTED;
        else if(!MechaGear.reserved(drive) || gesture.startsWith("休息 ") ||
                gesture.startsWith("目标日 · "))drive=MechaGear.IDLE;
        if(gesture.startsWith("查看 ") || gesture.startsWith("训练 ") || gesture.startsWith("休息 ") ||
                gesture.startsWith("目标日 · "))panel.acknowledge();
        return panel.checkpoint();
    }
    private boolean stable(UraFrame f,String key) {
        if(!candidate.equals(key) || observed<0 || f.now<observed || f.now-observed>4000) {
            candidate=key;
            observed=f.now;
        }
        return f.now-observed>=100;
    }
    private static boolean button(UraFrame f,boolean last) {
        if(last) {
            for(int x:new int[]{251,275,446,466}) {
                int c=f.pixel(x,1201);
                if((c>>16&255)<227 || (c>>8&255)<227 || (c&255)<227)return false;
            }
            return true;
        }
        return f.green(251,1201) && f.green(466,1202);
    }
    private static String content(UraFrame f,int page)throws Exception {
        if(page==1)return f.text(22,981,562,1018)+f.text(130,823,597,873);
        return f.text(35,987,650,1019)+f.text(31,1017,661,1046)+f.text(30,1044,665,1073)+
                f.text(30,1073,665,1104)+f.text(30,1099,657,1134);
    }

    private static boolean examTitle(UraFrame f)throws Exception {
        return "UpgradeExam".equalsIgnoreCase(f.text(41,275,681,389)) ||
                "UpgradeExam".equalsIgnoreCase(f.alt(41,275,681,389));
    }
    String examHint(UraFrame f)throws Exception {
        if(examTitle(f)) {
            if(!enteredExam)return "已看到 UGE 评价，缺本局上场回执";
            if(graded)return "UGE 评价已继续，等待下一页";
            return "已看到 UGE 评价，等待继续按钮就绪";
        }
        if(enteredExam && !graded && "繼續".equals(f.text(289,1085,438,1143)))
            return "UGE 已上场，等待核对评分标题";
        if("UGE".equals(f.text(3,2,107,40)))return panel.checkpoint()==5?
                "最后一次 UGE，等待核对研究进度和举办按钮":"UGE 考核页，等待核对研究进度和上场按钮";
        return "";
    }
    UraStep read(UraFrame f)throws Exception {
        // The report is a named six-way event, not a generic two-choice story.
        // Resolve all six names before using a row, even when the order changes.
        if(finalTuningDone() && white(f,449,371) && white(f,449,831) &&
                "發布研究報告書".equals(f.text(166,239,455,281))) {
            if(reported)return UraStep.waitFor("已选择报告对象，等待事件结果",420);
            if(f.ugeClock()!=TrainingHud.Clock.FINALS || !"主要劇情事件".equals(f.text(105,202,346,240)) ||
                    !"選項效果".equals(f.text(560,910,690,956))) {
                interrupted();
                return UraStep.waitFor("核对研究报告的剧本、标题和选项",360);
            }
            String[] names=new String[6];
            for(int i=0;i<6;i++) {
                int dy=92*i;
                if(white(f,449,371+dy) && white(f,541,378+dy))
                    names[i]=f.text(156,360+dy,405,402+dy);
            }
            int index=MechaGuide.reportRow(targets,names);
            if(index<0) {
                interrupted();
                return UraStep.waitFor("核对六名报告对象和目标弯道技能",400);
            }
            if(!stable(f,"report"+java.util.Arrays.toString(names)))return UraStep.waitFor("复核研究报告对象",170);
            reported=true;
            return UraStep.tap(288,380+92*index,MechaGuide.REPORT,1300);
        }
        // The warning appears after a training choice. This OK consumes no
        // currency: the game warns it cannot add any charge to a full gauge.
        if(f.green(65,418) && f.green(646,414) && f.green(395,831) && f.green(636,833) &&
                MechaGear.bothLit(f::pixel) && "訓練".equals(f.text(275,382,445,442))) {
            if(drive==MechaGear.ACCEPTED)return UraStep.waitFor("等待本次训练，不重复确认",390);
            if(drive!=MechaGear.TRAINING)return UraStep.waitFor("驱动已满，缺本局已选训练的回执",410);
            if(!MechaGear.overflow("訓練",f.text(185,657,532,705),f.text(175,703,549,742),
                    f.text(234,735,512,778),f.text(122,801,270,869),f.text(477,808,565,858))) {
                interrupted();
                return UraStep.waitFor("核对驱动已满提示与训练按钮",410);
            }
            if(!stable(f,"fullGauge"))return UraStep.waitFor("复核已选训练与已满量条",190);
            drive=MechaGear.ACCEPTED;
            return UraStep.tap(517,836,MechaGear.OVERFLOW,1800);
        }
        if(scheduleSent && f.green(48,399) && f.green(650,425) &&
                "晶片開放!".equals(f.text(144,343,573,459))) {
            if(unlockSent)return UraStep.waitFor("等待已开放的晶片显示",400);
            int done=panel.checkpoint();
            if(!MechaGuide.unlocked(done,"晶片開放!",f.text(196,654,510,729),f.text(272,790,444,875)) ||
                    !white(f,242,833) || !white(f,481,831) || !white(f,63,488) || !white(f,660,684)) {
                interrupted();
                return UraStep.waitFor("核对晶片开放提示与关闭按钮",430);
            }
            if(!stable(f,"unlock"+done))return UraStep.waitFor("复核晶片开放",170);
            unlockSent=true;
            return UraStep.tap(360,834,MechaGuide.UNLOCK+done,1080);
        }
        if(graded && f.green(232,1106) && f.green(475,1119)) {
            int done=MechaGuide.scheduled(new int[]{f.pixel(111,320),f.pixel(111,457),
                    f.pixel(111,594),f.pixel(111,731),f.pixel(111,867)});
            if(done>0) {
                if(scheduleSent)return UraStep.waitFor("等待 UGE 日程关闭",410);
                if(done!=panel.checkpoint() || !"繼續".equals(f.text(304,1087,430,1141))) {
                    interrupted();
                    return UraStep.waitFor("核对已考核次数与日程继续按钮",430);
                }
                for(int i=0;i<5;i++) {
                    int dy=137*i;
                    if(!MechaGuide.scheduleRow(i,f.text(156,294+dy,565,346+dy),
                            f.text(157,354+dy,437,399+dy))) {
                        interrupted();
                        return UraStep.waitFor("核对第 "+(i+1)+" 次 UGE 日程与日期",390);
                    }
                }
                if(!stable(f,"schedule"+done))return UraStep.waitFor("复核 UGE 日程",170);
                scheduleSent=true;
                return UraStep.tap(360,1112,MechaGuide.SCHEDULE+done+"/5",1250);
            }
        }
        if((enteredExam || legacyExam) && f.green(232,1106) && f.green(475,1119) && examTitle(f)) {
            if(graded)return UraStep.waitFor("等待考核奖励，不重复继续",440);
            if(!enteredExam && (!f.green(247,1127) || !f.green(477,1096) ||
                    !"UpgradeExam".equalsIgnoreCase(f.text(48,286,680,388)) ||
                    !"繼續".equals(f.text(286,1089,436,1142)))) {
                interrupted();
                return UraStep.waitFor("核对旧存档的独立 UGE 成绩单和继续按钮",450);
            }
            String grade=MechaGuide.grade("UpgradeExam",f.text(167,374,560,496),f.text(289,1085,438,1143));
            if(grade.isEmpty()) {
                interrupted();
                return UraStep.waitFor("繼續".equals(f.text(289,1085,438,1143))?
                        "核对 UGE 实际评价字样":"核对 UGE 继续按钮",390);
            }
            if(!stable(f,"result"+grade) || !enteredExam && f.now-observed<440)
                return UraStep.waitFor("复核 UGE 评价",240);
            if(!enteredExam)android.util.Log.i("UmaUra","机械旧进度 · 从独立成绩页恢复");
            graded=true;
            return UraStep.tap(360,1111,MechaGuide.RESULT+grade,1300);
        }
        // The last exam replaces the pink race panel with a round gold button.
        // Reuse the persisted entry receipt and the existing result reader.
        if(panel.checkpoint()==5 && MechaGuide.finalColors(f.pixel(290,990),f.pixel(290,1102)) &&
                MechaGuide.finalColors(f.pixel(430,990),f.pixel(430,1102)) &&
                "UGE".equals(f.text(3,2,107,40))) {
            if(enteredExam)return UraStep.waitFor("已举办最后一次考核，等待结果",420);
            String progress=f.text(248,748,470,798);
            if(!MechaGuide.finalEntry(panel.checkpoint(),"UGE",f.text(308,713,414,746),progress,
                    f.text(277,1005,455,1083),f.text(332,1225,491,1268),f.text(522,1236,576,1267))) {
                interrupted();
                return UraStep.waitFor("核对最后一次考核研究进度、举办和底部栏",420);
            }
            if(!stable(f,"final"+progress))return UraStep.waitFor("复核最后一次 UGE",170);
            enteredExam=true;
            return UraStep.tap(360,1043,MechaGuide.ENTER+progress,1600);
        }
        if(MechaGuide.entryColors(f.pixel(268,993),f.pixel(265,1111)) &&
                MechaGuide.entryColors(f.pixel(448,993),f.pixel(471,1111)) &&
                "UGE".equals(f.text(3,2,107,40))) {
            if(enteredExam)return UraStep.waitFor("等待考核演出，不重复上场",420);
            String progress=f.text(267,351,454,402);
            if(!MechaGuide.entering("UGE",f.text(299,322,425,352),progress,
                    f.text(304,978,416,1025),f.text(301,1085,415,1130))) {
                interrupted();
                return UraStep.waitFor("核对 UGE 研究进度和上场按钮",420);
            }
            if(!stable(f,"enter"+progress))return UraStep.waitFor("复核 UGE 上场",170);
            enteredExam=true;
            return UraStep.tap(359,1083,MechaGuide.ENTER+progress,1600);
        }
        if(MechaGear.reserved(drive) && f.green(132,53) && f.green(612,54) &&
                f.green(411,1180) && f.green(611,1180) &&
                "驅動加速發動確認".equals(f.text(202,39,522,86))) {
            if(drive==MechaGear.CONFIRMED)return UraStep.waitFor("等待加速，不重复发动",390);
            String cost=MechaGear.spend(f.text(415,1031,491,1074),f.text(532,1031,612,1074));
            if(cost.isEmpty() || !"驅動加速效果".equals(f.text(14,108,168,139)) ||
                    !"限定1回合".equals(f.text(267,980,450,1020)) ||
                    !"驅動加速次數".equals(f.text(86,1030,274,1072)) ||
                    !"要發動驅動加速嗎?".equals(f.text(213,1083,508,1132)) ||
                    !"關閉".equals(f.text(140,1154,254,1209)) || !"發動".equals(f.text(453,1151,586,1206))) {
                interrupted();
                return UraStep.waitFor("核对驱动加速次数、提示和按钮",420);
            }
            if(!stable(f,"drive"+cost))return UraStep.waitFor("复核驱动加速 "+cost,170);
            drive=MechaGear.CONFIRMED;
            return UraStep.tap(518,1181,MechaGear.SENT+cost,2300);
        }
        int left=f.pixel(352,1156),right=f.pixel(368,1156);
        int page=MechaGuide.page(f.pixel(336,1156),left,right,f.pixel(384,1156));
        boolean tuning=page==0;
        if(tuning)page=MechaGuide.page(left,right);
        int count=tuning?2:4;
        if(page>0 && button(f,page==count)) {
            MechaGuide slides=tuning?tuningGuide:guide;
            String name=tuning?"机械调整说明":"机械剧本说明";
            if(slides.seen(page))return UraStep.waitFor("等待"+name+"翻页",420);
            String label=f.text(300,1179,415,1231);
            String back=page==1?"":f.text(36,1184,137,1236);
            boolean ok=tuning?slides.tuning(page,label,back,
                    page==1?f.text(22,978,630,1022):f.text(34,982,654,1023),
                    page==1?f.text(25,1018,617,1047):f.text(34,1018,661,1047))
                    :slides.matches(page,label,back,content(f,page));
            if(!ok) {
                interrupted();
                return UraStep.waitFor("核对"+name+" "+page+"/"+count+" 和按钮",360);
            }
            if(!stable(f,name+page+label))return UraStep.waitFor("复核"+name+" "+page+"/"+count,160);
            slides.sent(page);
            return UraStep.tap(360,1203,name+" "+page+"/"+count+" · "+label,1000);
        }
        // The first exam has a standalone help page, not the actual grade.
        if(page==0 && MechaGuide.page(f.pixel(360,1155))==1 && button(f,true)) {
            if(!MechaGuide.exam(f.text(40,868,658,945),f.text(31,986,653,1020),
                    f.text(34,1015,658,1047),f.text(293,1179,421,1231))) {
                interrupted();
                return panel.read(f);
            }
            if(examGuideSent)return UraStep.waitFor("等待考核说明关闭",450);
            if(!stable(f,"examGuide"))return UraStep.waitFor("复核考核说明",170);
            examGuideSent=true;
            return UraStep.tap(360,1203,"机械 · 关闭 UGE 考核说明",1100);
        }
        if(UraTraining.option(f,718,0x98dc2e) && UraTraining.option(f,830,0xffcc17) &&
                f.text(109,243,535,278).equals("教學")) {
            if(tutorialSent)return UraStep.waitFor("等待教学结束，未重复选择",450);
            if(!UraEvent.mechanicalTutorial(f.text(35,139,145,161),f.text(109,205,358,237),"教學",
                    f.text(82,688,191,748),f.text(75,814,283,846))) {
                interrupted();
                return UraStep.waitFor("核对机械教学的两项文字",360);
            }
            if(!stable(f,"tutorial"))return UraStep.waitFor("复核机械教学",170);
            tutorialSent=true;
            return UraStep.tap(287,829,"机械教学 · 不听说明",1300);
        }
        observed=-1;candidate="";
        return panel.read(f);
    }
    private static boolean white(UraFrame f,int x,int y) {
        int c=f.pixel(x,y);
        return (c>>16&255)>=225 && (c>>8&255)>=225 && (c&255)>=225;
    }
}
