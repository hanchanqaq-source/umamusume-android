package io.github.umafarm.local;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;

/** Worker owns the classifier. The main thread publishes only finished snapshots. */
final class LiveRoster {
    private static RosterScan.Batch recent;
    private static long at;
    private RosterScan scanner;
    private final RosterScan.Batch batch=new RosterScan.Batch();

    static RosterScan.Batch result() {
        if (SystemClock.elapsedRealtime()-at>300000) recent=null;
        return recent;
    }

    static void reset() { recent=null; }
    static void publish(RosterScan.Batch result) {
        recent=result;
        at=SystemClock.elapsedRealtime();
    }

    RosterScan.Batch scan(Context context,Bitmap image) throws Exception {
        if (scanner==null) scanner=RosterImport.liveTemplates(context);
        Bitmap scaled=Bitmap.createScaledBitmap(image,720,1280,true);
        int[] pixels=new int[720*1280];
        try {scaled.getPixels(pixels,0,720,0,0,720,1280);}
        finally {if (image!=scaled) scaled.recycle();}
        batch.images++;
        if (!scanner.read(pixels,batch)) batch.unreadable++;
        RosterScan.Batch copy=new RosterScan.Batch();
        copy.seen.putAll(batch.seen);
        copy.conflicts.addAll(batch.conflicts);
        copy.unreadable=batch.unreadable;
        copy.skipped=batch.skipped;
        copy.images=batch.images;
        return copy;
    }
}
