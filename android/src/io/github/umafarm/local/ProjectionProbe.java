package io.github.umafarm.local;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.WindowManager;

/** One consent-based capture. Read-only checks and explicitly started daily runs have distinct limits. No audio, files or network. */
public final class ProjectionProbe extends Service {
    private static ProjectionProbe active;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader images;
    private int[] pixels;
    private long previous = -1;
    private boolean closed;
    private int delivered,discarded,empty,stale;
    static String diagnostics() {
        ProjectionProbe p=active;
        return p==null ? "inactive" : "delivered="+p.delivered+" discarded="+p.discarded+
                " empty="+p.empty+" stale="+p.stale;
    }
    private boolean dailyRun,drained,paused;
    private long requestedAt;
    private static final String CHANNEL = "read_only_probe";

    @Override public IBinder onBind(Intent intent) { return null; }

    @SuppressWarnings("deprecation")
    @Override public int onStartCommand(Intent request, int flags, int id) {
        if (active != null || closed) { release(); return START_NOT_STICKY; }
        active = this;
        try {
            dailyRun=request!=null && request.getBooleanExtra("dailyRun",false);
            String mode=request==null ? "" : request.getStringExtra("mode");
            if (dailyRun && !DailyFrames.supported(mode)) {release();return START_NOT_STICKY;}
            boolean paging="mission_pages".equals(mode), training="run".equals(mode) || UraSession.MODE.equals(mode);
            String channel=dailyRun ? "daily_visible_capture" : CHANNEL;
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(channel,
                    dailyRun ? "日常与训练取图" : "本机只读识别",NotificationManager.IMPORTANCE_LOW));
            Notification note = new Notification.Builder(this,channel)
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .setContentTitle(training ? "育成助手 · 接手训练" : dailyRun ? (paging ? "育成助手 · 活动翻页" : "育成助手 · 日常执行") : "育成助手 · 只读识别")
                    .setContentText(training ? "按本局计划执行训练，点浮窗停止。" : dailyRun ? (paging ? "只在任务页滑动，点浮窗停止。" : "只处理已勾选的日常，点浮窗停止。") :
                            "仅在游戏前台读取，最多 8 帧，无录音、无存图。").setOngoing(true).build();
            startForeground(604,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            Intent grant = request == null ? null : request.getParcelableExtra("grant");
            if (grant == null || !FarmService.waitingForProjection(mode,dailyRun)) { release(); return START_NOT_STICKY; }
            projection = getSystemService(MediaProjectionManager.class)
                    .getMediaProjection(Activity.RESULT_OK,grant);
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { release(); }
                @Override public void onCapturedContentResize(int w, int h) {
                    if (images != null && (w != images.getWidth() || h != images.getHeight()) &&
                            !FarmService.finaleResize(w,h)) release();
                }
            },main);
            main.postDelayed(this::release,UraSession.MODE.equals(mode) ? 65*60*1000 : dailyRun && !paging ? 600000 : 30000);
        } catch (RuntimeException e) { release(); }
        return START_NOT_STICKY;
    }

    // Called on main only, after the service verified full-screen game focus.
    static boolean open() {
        ProjectionProbe p = active;
        if (p == null || p.closed || p.projection == null || p.display!=null) return false;
        Rect area = p.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        int w=area.width(), h=area.height();
        if (w<=0 || h<=0 || (long)w*h>5000000) return false;
        p.images = ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,3);
        p.pixels = new int[w*h];
        p.display = p.projection.createVirtualDisplay("OfflineFrameProbe",w,h,
                p.getResources().getDisplayMetrics().densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                p.images.getSurface(),null,p.main);
        return p.display != null;
    }

    /** Copy only the newest available buffer, never reuse a prior bitmap. */
    static Bitmap latest() {
        ProjectionProbe p = active;
        if (p == null || p.closed || p.paused || p.images == null || !p.dailyRun && p.delivered>=FrameProbe.LIMIT)
            throw new IllegalStateException();
        // Discard queued buffers after OCR or a gesture. Only a newly produced
        // frame may count toward the next pair. Never reuse the previous page.
        long now=android.os.SystemClock.elapsedRealtime();
        if (p.dailyRun && (!p.drained || now-p.requestedAt>800)) {
            try (Image old=p.images.acquireLatestImage()) {
                if (old!=null) {p.discarded++;p.previous=Math.max(p.previous,old.getTimestamp());}
            }
            p.drained=true;
            p.requestedAt=now;
            return null;
        }
        try (Image image = p.images.acquireLatestImage()) {
            if (image==null) {p.empty++;return null;}
            if (image.getTimestamp()<=p.previous) {p.stale++;return null;}
            int w = image.getWidth(), h = image.getHeight();
            if (w!=p.images.getWidth() || h!=p.images.getHeight() || image.getPlanes().length!=1
                    || image.getFormat()!=PixelFormat.RGBA_8888
                    || !image.getCropRect().equals(new Rect(0,0,w,h))) throw new IllegalStateException();
            Image.Plane plane = image.getPlanes()[0];
            if (!RgbaFrame.read(plane.getBuffer(),w,h,plane.getPixelStride(),plane.getRowStride(),p.pixels))
                throw new IllegalStateException();
            p.drained=false;
            p.previous = image.getTimestamp();
            p.delivered++;
            return Bitmap.createBitmap(p.pixels,w,h,Bitmap.Config.ARGB_8888);
        }
    }

    // Only the verified post-final transition may swap these dimensions. The
    // virtual display, consent and frame timestamp watermark stay unchanged.
    static int alignFinale(boolean wide) {
        ProjectionProbe p=active;
        int w=wide?1280:720,h=wide?720:1280;
        if(p==null || p.closed || p.paused || p.display==null || p.images==null ||
                !FarmService.finaleResize(w,h))return -1;
        ImageReader old=p.images;
        if(old.getWidth()==w && old.getHeight()==h)return 0;
        if(old.getWidth()!=h || old.getHeight()!=w)return -1;
        ImageReader next=null;
        try {
            next=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,3);
            p.display.setSurface(null);
            p.display.resize(w,h,p.getResources().getDisplayMetrics().densityDpi);
            p.display.setSurface(next.getSurface());
            p.images=next;
            p.drained=false;
            return 1;
        } catch(RuntimeException unavailable){return -1;}
        finally {
            ImageReader unused=p.images==old?next:old;
            if(unused!=null)try{unused.close();}catch(RuntimeException ignored){}
        }
    }

    // Force latest() to discard any buffers produced by a login activity.
    static void discardBeforeResume() {
        ProjectionProbe p=active;
        if(p!=null && p.dailyRun) p.drained=false;
    }
    static long captureStart(long fallback) {
        return active!=null && active.dailyRun ? active.requestedAt : fallback;
    }
    static long stamp() { return active == null ? -1 : active.previous; }
    // Pause the output before login activities can accumulate frames. Keep the
    // same live consent and VirtualDisplay. Never reopen a stopped projection.
    static boolean pauseDaily() {
        ProjectionProbe p=active;
        if (p==null || !p.dailyRun || p.closed || p.paused || p.projection==null ||
                p.display==null || p.images==null) return false;
        try {
            p.display.setSurface(null);
            p.paused=true;
            p.drained=false;
            return true;
        } catch (RuntimeException unavailable) {return false;}
    }

    static boolean resumeDaily() {
        ProjectionProbe p=active;
        if (p==null || !p.dailyRun || p.closed || !p.paused || p.projection==null ||
                p.display==null || p.images==null) return false;
        ImageReader old=p.images, next=null;
        try {
            next=ImageReader.newInstance(old.getWidth(),old.getHeight(),PixelFormat.RGBA_8888,3);
            p.display.setSurface(next.getSurface());
            p.images=next;
            p.paused=false;
            p.drained=false;
            // Preserve the timestamp watermark. latest() also discards the first
            // queued buffer so login images cannot become new action candidates.
            return true;
        } catch (RuntimeException unavailable) {return false;}
        finally {
            ImageReader unused=p.images==old ? next : old;
            if (unused!=null) try {unused.close();} catch (RuntimeException ignored) {}
        }
    }
    static void closeProbe() { if (active != null) active.release(); }
    private void release() {
        if (closed) return;
        closed = true;
        main.removeCallbacksAndMessages(null);
        if (active == this) active = null;
        try { if (display != null) display.release(); } catch (RuntimeException ignored) {}
        try { if (images != null) images.close(); } catch (RuntimeException ignored) {}
        try { if (projection != null) projection.stop(); } catch (RuntimeException ignored) {}
        pixels = null;
        images = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        FarmService.projectionClosed();
    }
    @Override public void onDestroy() { release(); super.onDestroy(); }
}
