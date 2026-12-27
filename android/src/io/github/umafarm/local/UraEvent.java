package io.github.umafarm.local;

/** Require the full event and the exact decline option, never assume the last row is safe. */
final class UraEvent {
    private UraEvent() {}

    static boolean mechanicalTutorial(String header,String category,String title,String yes,String no) {
        return "UGE舉辦剩餘".equals(header) && "主要劇情事件".equals(category) && "教學".equals(title) &&
                ("聽說明".equals(yes) || "聽説明".equals(yes)) &&
                ("不聽說明".equals(no) || "不聽説明".equals(no));
    }

    /** One cancellation on entry and one on return. A tap is never a home receipt. */
    static final class MailNotice {
        enum Action { NONE, CHECK, CANCEL, WAIT }
        private int sent;
        private int pending;
        private long since;

        Action observe(boolean detected,boolean returning,long now) {
            int phase=returning?2:1;
            if (!detected) {pending=0;return Action.NONE;}
            if ((sent&phase)!=0) return Action.WAIT;
            if (pending!=phase || now<since || now-since>3200) {
                pending=phase;
                since=now;
                return Action.CHECK;
            }
            if(now-since<100) return Action.CHECK;
            pending=0;
            sent|=phase;
            return Action.CANCEL;
        }
    }

    static boolean needles(String title) {
        return title!=null && title.matches("安心[~～〜]竹[針针][師师]登[☆★][場场]");
    }

    static boolean confirmDecline(String title,String first,String second) {
        return needles(title) && first!=null && second!=null &&
                first.matches("[還还]是算了") && second.matches("重新考[慮虑]");
    }

    static boolean declineNeedles(String title,String[] rows) {
        if (rows==null || rows.length!=5 || !needles(title)) return false;
        for (String row:rows) if(row==null)return false;
        String end="的[祕秘]密穴位";
        return rows[0].matches("能[變变]成[強强]大[賽赛][馬马]娘"+end)
                && rows[1].matches("能在[競竞][賽赛][獲获][勝胜]"+end)
                && rows[2].matches("能[變变]得活力又健康"+end)
                && rows[3].matches("能提升魅力"+end)
                && rows[4].matches("[覺觉]得不安[,，][還还]是算了");
    }
}
