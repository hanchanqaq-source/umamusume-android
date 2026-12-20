package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;

/** Temporary read grants only. Decode one full roster screenshot at a time off the UI thread. */
final class RosterImport {
    static final int REQUEST = 605;
    private static final int LIMIT = 20;
    private final MainActivity host;
    private volatile boolean cancelled;

    RosterImport(MainActivity host) { this.host = host; }

    void pick() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*").putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        host.startActivityForResult(intent,REQUEST);
    }

    private int[] pixels(Uri uri) throws IOException {
        if (uri == null || !"content".equals(uri.getScheme())) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = host.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(stream,null,options);
        }
        if (options.outWidth < 720 || options.outWidth > 2160 || options.outHeight*9 != options.outWidth*16)
            return null;
        options.inJustDecodeBounds = false;
        options.inSampleSize = options.outWidth / 720;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded;
        try (InputStream stream = host.getContentResolver().openInputStream(uri)) {
            decoded = BitmapFactory.decodeStream(stream,null,options);
        }
        if (decoded == null) return null;
        try {
            Bitmap frame = Bitmap.createScaledBitmap(decoded,720,1280,true);
            int[] data = new int[720*1280];
            frame.getPixels(data,0,720,0,0,720,1280);
            if (frame != decoded) frame.recycle();
            return data;
        } finally { decoded.recycle(); }
    }

    static RosterScan liveTemplates(android.content.Context context) throws IOException {
        RunnerCatalog catalog=new RunnerCatalog();
        try (java.io.Reader data=new java.io.InputStreamReader(context.getAssets().open("portraits/roster.tsv"),"UTF-8")) {
            catalog.load(data);
        }
        return templates(context,catalog,()->false);
    }

    RosterScan templates(RunnerCatalog catalog) {
        return templates(host,catalog,()->cancelled || host.isDestroyed());
    }

    private static RosterScan templates(android.content.Context context,RunnerCatalog catalog,java.util.function.BooleanSupplier stop) {
        RosterScan scanner = new RosterScan();
        for (RunnerCatalog.Entry entry : catalog.entries) {
            if (stop.getAsBoolean()) break;
            try (InputStream in = context.getAssets().open("portraits/" + entry.id + ".png")) {
                Bitmap bmp = BitmapFactory.decodeStream(in);
                if (bmp == null) continue;
                try {
                    int w = bmp.getWidth(), h = bmp.getHeight();
                    if (w > 1024 || h > 1024) continue;
                    int[] image = new int[w*h];
                    bmp.getPixels(image,0,w,0,0,w,h);
                    scanner.add(entry.id,image,w,h);
                } finally { bmp.recycle(); }
            } catch (IOException | RuntimeException missing) {
                // Missing or unreadable templates cannot establish ownership.
            }
        }
        return scanner;
    }

    void read(Intent result, RunnerCatalog catalog, Consumer<RosterScan.Batch> done) {
        Set<Uri> uris = new LinkedHashSet<>();
        ClipData clip = result.getClipData();
        if (result.getData() != null) uris.add(result.getData());
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount() && uris.size() <= LIMIT; i++)
                uris.add(clip.getItemAt(i).getUri());
        }
        if (uris.isEmpty() || uris.size() > LIMIT) {
            new AlertDialog.Builder(host).setMessage("请一次选择 1 至 " + LIMIT + " 张本机列表截图。")
                    .setPositiveButton("知道了", null).show();
            return;
        }
        AlertDialog progress = new AlertDialog.Builder(host).setTitle("识别已拥有")
                .setMessage("正在载入本机图鉴…").setNegativeButton("取消", (d,i) -> cancelled = true)
                .setOnCancelListener(d -> cancelled = true).show();
        new Thread(() -> {
            RosterScan scanner = templates(catalog);
            RosterScan.Batch batch = new RosterScan.Batch();
            for (Uri uri : uris) {
                if (cancelled || host.isDestroyed()) return;
                int index = ++batch.images;
                host.runOnUiThread(() -> progress.setMessage("核对头像和星数　" + index + " / " + uris.size()));
                try {
                    if (!scanner.read(pixels(uri),batch)) batch.unreadable++;
                } catch (IOException | RuntimeException badImage) { batch.unreadable++; }
            }
            host.runOnUiThread(() -> {
                if (cancelled || host.isFinishing() || host.isDestroyed()) return;
                progress.dismiss();
                done.accept(batch);
            });
        }, "local-roster").start();
    }
}
