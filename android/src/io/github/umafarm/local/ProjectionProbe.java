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

/** Short, consent-based, read-only comparison. No audio, files or network. */
public final class ProjectionProbe extends Service {
    private static ProjectionProbe active;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader images;
    private int[] pixels;
    private long previous = -1;
    private boolean closed;
    private int delivered;
    private static final String CHANNEL = "read_only_probe";

    @Override public IBinder onBind(Intent intent) { return null; }

    @SuppressWarnings("deprecation")
    @Override public int onStartCommand(Intent request, int flags, int id) {
        if (active != null || closed) { release(); return START_NOT_STICKY; }
        active = this;
        try {
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                    "本机只读识别",NotificationManager.IMPORTANCE_LOW));
            Notification note = new Notification.Builder(this,CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .setContentTitle("育成助手 · 只读识别")
                    .setContentText("仅在游戏前台读取，最多 8 帧，无录音、无存图。").setOngoing(true).build();
            startForeground(604,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            Intent grant = request == null ? null : request.getParcelableExtra("grant");
            if (grant == null || !FarmService.waitingForProjection()) { release(); return START_NOT_STICKY; }
            projection = getSystemService(MediaProjectionManager.class)
                    .getMediaProjection(Activity.RESULT_OK,grant);
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { release(); }
                @Override public void onCapturedContentResize(int w, int h) {
                    if (images != null && (w != images.getWidth() || h != images.getHeight())) release();
                }
            },main);
            main.postDelayed(this::release,30000);
        } catch (RuntimeException e) { release(); }
        return START_NOT_STICKY;
    }

    // Called on main only, after the service verified full-screen game focus.
    static boolean open() {
        ProjectionProbe p = active;
        if (p == null || p.closed || p.projection == null) return false;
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
        if (p == null || p.closed || p.images == null || p.delivered>=FrameProbe.LIMIT)
            throw new IllegalStateException();
        try (Image image = p.images.acquireLatestImage()) {
            if (image == null || image.getTimestamp() <= p.previous) return null;
            int w = image.getWidth(), h = image.getHeight();
            if (w!=p.images.getWidth() || h!=p.images.getHeight() || image.getPlanes().length!=1
                    || image.getFormat()!=PixelFormat.RGBA_8888
                    || !image.getCropRect().equals(new Rect(0,0,w,h))) throw new IllegalStateException();
            Image.Plane plane = image.getPlanes()[0];
            if (!RgbaFrame.read(plane.getBuffer(),w,h,plane.getPixelStride(),plane.getRowStride(),p.pixels))
                throw new IllegalStateException();
            p.previous = image.getTimestamp();
            p.delivered++;
            return Bitmap.createBitmap(p.pixels,w,h,Bitmap.Config.ARGB_8888);
        }
    }

    static long stamp() { return active == null ? -1 : active.previous; }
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
