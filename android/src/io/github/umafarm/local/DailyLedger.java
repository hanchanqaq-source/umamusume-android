package io.github.umafarm.local;

import android.content.SharedPreferences;

import static io.github.umafarm.local.DailyChecklist.*;

/** Day-scoped reservations shared by batch, single-job and legacy claim entry points. */
final class DailyLedger {
    private DailyLedger() {}

    static int remaining(SharedPreferences p,long day) {
        if (p.getLong("ticketsDay",-1)!=day) return -1;
        int before=p.getInt("ticketsBefore",-1),spent=p.getInt("ticketsCharge",-1);
        return DailyRace.matchesBill(p.getBoolean("dailySupport",false),p.getInt("dailyTickets",0),
                p.getString("ticketsTarget",""),p.getInt("ticketsLimit",-1),before,spent) ? before-spent : -1;
    }

    static int open(SharedPreferences p,long day) {
        long saved=p.getLong("claimDay",-1);
        if (saved<day) return 0;
        int bit=p.getInt("claimOpen",0);
        if (saved>day || (bit & ~15)!=0 || Integer.bitCount(bit)>1) return -1;
        return bit;
    }

    static int checked(SharedPreferences p,long day) {
        return p.getLong("rewardDay",-1)==day ? p.getInt("noRewards",0)&15 : 0;
    }

    static boolean reserve(SharedPreferences p,long day,int bit) {
        long now=System.currentTimeMillis();
        if (day!=day(now) || Math.floorMod(now+10800000L,86400000L)>=86370000L ||
                Integer.bitCount(bit)!=1 || (bit & p.getInt("rewardMask",15) & 15)==0 ||
                open(p,day)!=0 || (checked(p,day)&bit)!=0 || !DailyDialog.read(p).pending(REWARD)) return false;
        return p.edit().putLong("claimDay",day).putInt("claimOpen",bit).remove("mailBatchClosed").commit();
    }

    // Keep the claim open until the empty mailbox is seen. A verified previous
    // receipt permits one fresh, independently checked list, never a blind retry.
    static boolean mailClosed(SharedPreferences p,long day) {
        return open(p,day)==4 && p.getLong("mailBatchClosed",-1)==day;
    }
    static boolean closeBatch(SharedPreferences p,long day) {
        return day==day(System.currentTimeMillis()) && open(p,day)==4 && !mailClosed(p,day) &&
                p.edit().putLong("mailBatchClosed",day).commit();
    }
    static boolean nextBatch(SharedPreferences p,long day) {
        long now=System.currentTimeMillis();
        return day==day(now) && Math.floorMod(now+10800000L,86400000L)<86370000L &&
                mailClosed(p,day) && (p.getInt("rewardMask",15)&4)!=0 &&
                (checked(p,day)&4)==0 && DailyDialog.read(p).pending(REWARD) &&
                p.edit().remove("mailBatchClosed").commit();
    }

    // Keep the confirmed page and its reservation in the same preferences write.
    static boolean confirm(SharedPreferences p,long day,int bit) {
        if (day!=day(System.currentTimeMillis()) || Integer.bitCount(bit)!=1 || (bit&15)==0) return false;
        int pending=open(p,day);
        if (pending!=0 && pending!=bit) return false;
        return p.edit().putLong("claimDay",day).putInt("claimOpen",0).remove("mailBatchClosed")
                .putLong("rewardDay",day).putInt("noRewards",checked(p,day)|bit).commit();
    }
}
