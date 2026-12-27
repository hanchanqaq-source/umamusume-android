package io.github.umafarm.local;

import static io.github.umafarm.local.DailyFlow.*;

/** Classify detected text on the device. Keep only reason codes, never player text. */
final class DailyRecovery {
    private static final String NOTICE="公告|最新公告|最新消息|活動公告|營運公告|运营公告";
    private String header="",issue="";
    private int closeY,buttons;
    private boolean unsafe;
    void add(String raw,int x,int y) {
        String s=normalize(raw).replace('动','動').replace('闭','閉').replace('关','關');
        if (s.isEmpty()) return;
        if (y<430 && Math.abs(x-360)<=70 && s.matches(NOTICE)) header=s;
        if (s.matches("關閉|確認|確定|确定|取消|稍後|同意|不同意|下一步|重試|重试|前往.*|繼續|略過|下載|OK")) {
            buttons++;
            if (s.equals("關閉") && Math.abs(x-360)<=28 && y>=750 && y<=1210) closeY=y;
        }
        if (DailyText.sensitive(s) || s.matches(".*(條款|同意|隱私|個人資料|傳輸|下載|綁定|確認|確認要求|驗證|帳號|密碼).*")) unsafe=true;
        if (s.matches(".*(連線失敗|無法連線|連線(?:發生)?錯誤|连线发生错误|連線環境|連線逾時|網路錯誤|网络错误|通訊錯誤).*")) issue="网络异常，请检查连接";
        else if (s.matches(".*(下載|更新版本|強制更新|資料更新).*")) issue="游戏更新，请核对下载";
        else if (s.matches(".*(登入獎勵|登錄獎勵|登入獎金).*")) issue="登录奖励，等待游戏返回";
        else if (s.matches(".*(條款|隱私|驗證|綁定帳號|同意書).*")) issue="账号或条款，请手动核对";
        else if (s.matches(".*(限時特賣|限时特卖).*")) issue="限时特卖，请核对弹窗";
        else if (issue.isEmpty() && y>350 && s.matches(".*(消耗|確認購買|是否購買|是否兌換|確定要使用|支付).*")) issue="涉及消耗，请核对弹窗";
        else if (y<140 && issue.isEmpty() && s.matches("要求道具|每日競賽|隊伍競技場|任務|競賽詳情|確認要求|選擇參賽賽馬娘"))
            issue=s+"页 · 请核对当前步骤";
    }
    String reason() {return !issue.isEmpty()?issue:header.isEmpty() ? "" : "游戏公告，等待关闭";}
    int closeY() {return closeY;}
    Step close(int job,boolean lightButton) {
        if (!lightButton || unsafe || !issue.isEmpty() || header.isEmpty() || buttons!=1 || closeY==0) return null;
        return new Step(CLOSE_NOTICE,job,360,closeY,0,header);
    }
    static Step failedNotice(int job) {
        return new Step(CLOSE_NOTICE,job,360,1180,1,"公告加载失败");
    }
    static Step passReminder(int job) {
        return new Step(CLOSE_NOTICE,job,202,834,2,"训练通行证提醒");
    }
    static Step declinePass(int job) {
        return new Step(CLOSE_NOTICE,job,202,834,3,"高级通行证购买邀请");
    }
    static Step dateChange(int job) {
        return new Step(CLOSE_NOTICE,job,360,834,4,"游戏日期变更");
    }
    static Step returnTitle(int job) {
        return new Step(CLOSE_NOTICE,job,360,834,5,"资料更新 · 返回标题");
    }
    static Step drawReminder(int job) {
        return new Step(CLOSE_NOTICE,job,202,834,6,"转蛋保留次数通知");
    }
    enum DateNotice { NONE, CHECK, READY, RETURN_TITLE }
    // The 05:00 server rollover can cover a training turn. A green OK alone
    // is never actionable. Require the single-line message and empty margins.
    static DateNotice dateNotice(int w,int h,FrameHealth.Pixels p,DailyNavigation.Text caption) throws Exception {
        if (w!=720 || h!=1280 || !DailyNavigation.at(p,182,411,0x7dcd0c) ||
                !DailyNavigation.at(p,534,411,0x7dcd0c) || !DailyNavigation.at(p,350,460,0xf9f9f9))
            return DateNotice.NONE;
        String title=normalize(caption.read(265,383,455,438)).replace('变','變');
        boolean refresh=title.equals("資料更新");
        if (!refresh && !title.equals("變更日期")) return DateNotice.NONE;
        if (refresh) {
            if (!DailyNavigation.at(p,219,832,0x615c7d) || !DailyNavigation.at(p,500,832,0x615c7d) ||
                    !DailyNavigation.at(p,244,832,0xf2f1f7) || !DailyNavigation.at(p,467,832,0xfcfcfc))
                return DateNotice.CHECK;
        } else if (!DailyNavigation.at(p,244,815,0x9edd08) || !DailyNavigation.at(p,467,815,0x86cb04) ||
                !DailyNavigation.at(p,244,843,0x77c80c) || !DailyNavigation.at(p,467,843,0x8dd104))
            return DateNotice.CHECK;
        for (int y=467;y<=891;y+=8) for (int x=35;x<=685;x+=8) {
            if (y>=790 && y<=880 && x>=211 && x<=509) continue;
            if (refresh ? y>=602 && y<=678 && x>=236 && x<=488 :
                    y>=618 && y<=664 && x>=281 && x<=440) continue;
            if (!DailyNavigation.at(p,x,y,0xf9f9f9)) return DateNotice.CHECK;
        }
        // Not a download agreement. Both lines and the single neutral button must match.
        if (refresh) return normalize(caption.read(246,606,482,644)).equals("需要更新最新資料。") &&
                normalize(caption.read(248,638,471,672)).equals("將返回標題畫面。") &&
                normalize(caption.read(278,808,444,857)).equals("返回標題") ? DateNotice.RETURN_TITLE : DateNotice.CHECK;
        return normalize(caption.read(272,624,446,665)).replace('变','變').equals("日期已變更") &&
                normalize(caption.read(322,805,401,862)).equals("OK") ? DateNotice.READY : DateNotice.CHECK;
    }
    // Regular and offline variants are the same announcement. The two
    // pass prompts are independent and can follow that announcement.
    static int noticeBit(Step s) {return s.value>=2 && s.value<=6 ? 1<<(s.value-1) : 1;}
    static boolean valid(Step s) {
        if (s.value==6) return DailyNavigation.routable(s.job) && drawReminder(s.job).same(s);
        if (s.value==5) return DailyNavigation.routable(s.job) && returnTitle(s.job).same(s);
        if (s.value==4) return DailyNavigation.routable(s.job) && dateChange(s.job).same(s);
        if (s.value==3) return DailyNavigation.routable(s.job) && declinePass(s.job).same(s);
        if (s.value==2) return DailyNavigation.routable(s.job) && passReminder(s.job).same(s);
        if (s.value==1) return DailyNavigation.routable(s.job) && failedNotice(s.job).same(s);
        return s.type==CLOSE_NOTICE && DailyNavigation.routable(s.job) && s.x==360 &&
                s.y>=750 && s.y<=1210 && s.value==0 && s.key.matches(NOTICE);
    }
}
