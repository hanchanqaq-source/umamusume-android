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
    // Regular and offline variants are the same announcement. The two
    // pass prompts are independent and can follow that announcement.
    static int noticeBit(Step s) {return s.value==3 ? 4 : s.value==2 ? 2 : 1;}
    static boolean valid(Step s) {
        if (s.value==3) return DailyNavigation.routable(s.job) && declinePass(s.job).same(s);
        if (s.value==2) return DailyNavigation.routable(s.job) && passReminder(s.job).same(s);
        if (s.value==1) return DailyNavigation.routable(s.job) && failedNotice(s.job).same(s);
        return s.type==CLOSE_NOTICE && DailyNavigation.routable(s.job) && s.x==360 &&
                s.y>=750 && s.y<=1210 && s.value==0 && s.key.matches(NOTICE);
    }
}
