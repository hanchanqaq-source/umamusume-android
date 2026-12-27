package io.github.umafarm.local;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Log;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

/** Local PP-OCRv4 numeric/general reader and lazy PP-OCRv6 small caption reader for a single horizontal line in a software bitmap. */
public final class Ocr implements AutoCloseable {
    private static final int HEIGHT = 48;
    private static final int MAX_WIDTH = 1280;
    private static final int STRIDE = 8; // horizontal downsampling in this recognition model
    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession session;
    private final String inputName;
    private final String outputName;
    private final String[] labels;
    private final Bitmap line = Bitmap.createBitmap(MAX_WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
    private final Canvas canvas = new Canvas(line);
    private final Paint filter = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final int[] pixels = new int[MAX_WIDTH * HEIGHT];
    private final float[] channels = new float[MAX_WIDTH * HEIGHT * 3];
    private final FloatBuffer input = floats(channels.length);
    private final FloatBuffer output;
    private final float[] scores;
    private final OcrLineCache cache = new OcrLineCache();
    private boolean closed;

    private final Context application;
    private Ocr captions;
    private TextDetector detector;

    public Ocr(Context context) throws Exception {this(context,false);}

    private Ocr(Context context, boolean caption) throws Exception {
        application = context.getApplicationContext();
        AssetManager assets = application.getAssets();
        ArrayList<String> keys = new ArrayList<>();
        keys.add(""); // CTC blank
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                assets.open(caption ? "ocr/caption.txt" : "ocr/keys.txt"), StandardCharsets.UTF_8))) {
            String key;
            while ((key = reader.readLine()) != null) keys.add(key);
        }
        keys.add(" ");
        labels = keys.toArray(new String[0]);
        if (labels.length != (caption ? 18710 : 6625)) throw new IllegalStateException("OCR 字典不完整");
        scores = new float[labels.length];
        output = floats(MAX_WIDTH / STRIDE * labels.length);

        session=load(assets,caption ? "ocr/caption.onnx" : "ocr/rec.onnx");
        inputName = session.getInputNames().iterator().next();
        outputName = session.getOutputNames().iterator().next();
    }

    synchronized DailyRecovery inspect(Bitmap frame,boolean stopLeft) throws Exception {
        if (closed) throw new IllegalStateException("OCR 已关闭");
        if (detector==null) detector=new TextDetector(application);
        return detector.inspect(frame,this,stopLeft);
    }

    static OrtSession load(AssetManager assets,String name) throws Exception {
        try (InputStream stream = assets.open(name);
             ByteArrayOutputStream model = new ByteArrayOutputStream(stream.available());
             OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            byte[] block = new byte[64 * 1024];
            int n;
            while ((n = stream.read(block)) != -1) model.write(block, 0, n);
            options.setIntraOpNumThreads(2);
            options.addConfigEntry("session.intra_op.allow_spinning", "0");
            return OrtEnvironment.getEnvironment().createSession(model.toByteArray(), options);
        }
    }

    static FloatBuffer floats(int count) {
        return ByteBuffer.allocateDirect(count * Float.BYTES)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    /** Coordinates are relative to a 720 by 1280 portrait frame. Right/bottom are exclusive. */
    public String read(Bitmap screen, int left, int top, int right, int bottom) throws Exception {
        return recognize(screen, left, top, right, bottom, 0.80f);
    }

    // Keep the task-specific weights and the exact-pixel caches separate. No API or network call.
    synchronized String readCaption(Bitmap screen,int left,int top,int right,int bottom) throws Exception {
        if (closed) throw new IllegalStateException("OCR 已关闭");
        if (captions==null) captions=new Ocr(application,true);
        return captions.recognize(screen,left,top,right,bottom,0.92f);
    }
    // A separate absolute-pixel entry point for the full-screen epilogue only.
    synchronized String readWideCaption(Bitmap screen,int l,int t,int r,int b) throws Exception {
        if(closed)throw new IllegalStateException("OCR 已关闭");
        if(screen.getWidth()!=1280 || screen.getHeight()!=720)return "";
        if(captions==null)captions=new Ocr(application,true);
        return captions.recognize(screen,l,t,r,b,0.92f,1280,720);
    }

    /** Event replay needs the whole line to match a configured option or title. */
    String readEvent(Bitmap screen, int left, int top, int right, int bottom) throws Exception {
        return recognize(screen, left, top, right, bottom, 0.92f);
    }

    /** Preserve signs and percent symbols. Never guess a number from partial text. */
    public String readNumber(Bitmap screen, int left, int top, int right, int bottom) throws Exception {
        String text = recognize(screen, left, top, right, bottom, 0.88f);
        return text.matches("(?:[+]?[0-9]+|[0-9]+%)") ? text : "";
    }

    private String recognize(Bitmap screen,int left,int top,int right,int bottom,float threshold) throws OrtException {
        return recognize(screen,left,top,right,bottom,threshold,720,1280);
    }
    private synchronized String recognize(Bitmap screen, int left, int top, int right, int bottom,
                                          float threshold,int designWidth,int designHeight) throws OrtException {
        if (closed) throw new IllegalStateException("OCR 已关闭");
        if (left < 0 || top < 0 || right > designWidth || bottom > designHeight || left >= right || top >= bottom) {
            return "";
        }
        float sx = screen.getWidth() / (float)designWidth;
        float sy = screen.getHeight() / (float)designHeight;
        Rect src = new Rect(Math.round(left * sx), Math.round(top * sy),
                Math.round(right * sx), Math.round(bottom * sy));
        if (src.isEmpty()) return "";
        int width = Math.min(MAX_WIDTH, (int) Math.ceil(HEIGHT * (double) src.width() / src.height()));
        // Transparent pixels must not blend with the previous line in the shared bitmap.
        if (screen.hasAlpha()) line.eraseColor(0);
        canvas.drawBitmap(screen, src, new Rect(0, 0, width, HEIGHT), filter);
        line.getPixels(pixels, 0, width, 0, 0, width, HEIGHT);
        return cache.read(left, top, right, bottom, screen.getWidth(), screen.getHeight(),
                threshold, pixels, width * HEIGHT, () -> infer(width, threshold));
    }

    private String infer(int width, float threshold) throws OrtException {
        int padded = Math.max(320, (width + STRIDE - 1) / STRIDE * STRIDE);
        // PP-OCRv4 takes BGR planes in [-1, 1] with zero padding on the right.
        int plane = HEIGHT * padded;
        Arrays.fill(channels, 0, plane * 3, 0f);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < width; x++) {
                int color = pixels[y * width + x];
                int i = y * padded + x;
                channels[i] = (color & 255) / 127.5f - 1;
                channels[plane + i] = ((color >>> 8) & 255) / 127.5f - 1;
                channels[plane * 2 + i] = ((color >>> 16) & 255) / 127.5f - 1;
            }
        }
        input.clear();
        input.put(channels, 0, plane * 3);
        input.flip();
        int steps = padded / STRIDE;
        output.clear();
        output.limit(steps * labels.length);
        // Pin the output so repeated reads don't allocate a fresh probability matrix.
        try (OnnxTensor image = OnnxTensor.createTensor(env, input, new long[]{1, 3, HEIGHT, padded});
             OnnxTensor probs = OnnxTensor.createTensor(env, output, new long[]{1, steps, labels.length});
             OrtSession.Result ignored = session.run(Collections.singletonMap(inputName, image),
                     Collections.singletonMap(outputName, probs))) {
            return decode(output, scores, labels, threshold);
        }
    }

    static String decode(FloatBuffer probabilities, float[] row, String[] labels, float threshold) {
        StringBuilder text = new StringBuilder();
        int last = 0, count = 0;
        float total = 0;
        while (probabilities.hasRemaining()) {
            probabilities.get(row);
            int best = 0;
            for (int i = 1; i < row.length; i++) if (row[i] > row[best]) best = i;
            if (best != 0 && best != last) {
                text.append(labels[best]);
                total += row[best];
                count++;
            }
            last = best; // blank separates identical characters, including repeated digits
        }
        if (count == 0 || total / count < threshold) return "";
        return Normalizer.normalize(text, Normalizer.Form.NFKC).replaceAll("\\s+", "");
    }

    synchronized void clearCache() {
        cache.clear();
        if (captions!=null) captions.clearCache();
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        clearCache();
        if (captions!=null) {captions.close();captions=null;}
        line.recycle();
        try {
            session.close();
            if(detector!=null) detector.close();
        } catch (OrtException e) {
            Log.w("Ocr", "关闭 OCR 会话失败", e);
        }
    }
}
