package io.github.umafarm.local;

/** Only a visible, positively identified collect-all control is eligible. No follow-up taps. */
final class RewardPolicy {
    static final String[] MODES={"claim_daily","claim_limited","claim_mail","claim_event"};
    static final String[] NAMES={"每日任务","限定任务","邮箱礼物","活动任务"};
    static int index(String mode) {
        for (int i=0;i<MODES.length;i++) if (MODES[i].equals(mode)) return i;
        return -1;
    }

    static boolean enabled(String mode,int mask) {
        int index=index(mode);
        return index>=0 && (mask & (1<<index))!=0;
    }

    static final class Frame {
        final int x,y;
        final String mark;
        private Frame(int x,int y,String mark) { this.x=x;this.y=y;this.mark=mark; }
        boolean same(Frame other) {
            return other!=null && this!=other && x==other.x && y==other.y && mark.equals(other.mark);
        }
    }

    static String canonical(String text) {
        return text.replace('务','務').replace('礼','禮').replace('动','動')
                .replace('键','鍵').replace('领','領').replace('并','併').replace('奖','獎').replace('励','勵');
    }

    static Frame verify(String mode,String title,String tab,String action,int x,int y) {
        if (title==null || tab==null || action==null) return null;
        title=canonical(title);
        tab=canonical(tab);
        action=canonical(action);
        if (x<105 || x>615 || y<940 || y>1235 ||
                !action.matches("一鍵領取|一併領取|全部領取|一鍵領取獎勵")) return null;
        switch(index(mode)) {
            case 0: if (!"任務".equals(title) || !tab.matches("每日|每日任務")) return null;break;
            case 1: if (!"任務".equals(title) || !tab.matches("限定|期間限定|限定任務")) return null;break;
            case 2: if (!title.matches("禮物盒|禮物箱|禮物|信箱") || !tab.isEmpty()) return null;break;
            case 3: if (!"任務".equals(title) || !tab.matches("活動|活動任務")) return null;break;
            default:return null;
        }
        return new Frame(x,y,title+"|"+tab+"|"+action);
    }
}
