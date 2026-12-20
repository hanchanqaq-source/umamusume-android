package io.github.umafarm.local;

import android.graphics.Bitmap;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.imageio.ImageIO;

/** Only the rule and input frames cross stdin. The expected answers stay in Python. */
public final class Replay {
    public static void main(String[] args) throws Exception {
        ImageIO.setUseCache(false);
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        ScreenReader reader = new ScreenReader(new Ocr(input), EventReader.EXAMPLE_REGIONS);
        String rule;
        long session = 0;
        while ((rule = input.readLine()) != null) {
            ScreenReview review = new ScreenReview(++session, EventRule.parse(rule.replace('|', '\n')));
            String result = null;
            for (int i = 1; i <= 2; i++) {
                String line = input.readLine();
                if (line == null) throw new EOFException();
                boolean foreground = line.charAt(0) == '1';
                byte[] png = Base64.getDecoder().decode(line.substring(1));
                Bitmap bitmap = new Bitmap(ImageIO.read(new ByteArrayInputStream(png)));
                // Consume both images even when the first observation ends the review.
                if (result == null) {
                    ScreenReader.Observation obs = reader.read(bitmap, foreground);
                    result = review.accept(1000L * i, 1000L * i + 10, i, foreground,
                            obs.page, obs.signature, obs.width, obs.height, obs.top, obs.event);
                    if (i == 1 && result != null && !result.endsWith("暂停"))
                        throw new IllegalStateException("Unexpected first-frame result: " + result);
                }
                bitmap.recycle();
                System.out.println("FRAME");
            }
            if (result == null) throw new IllegalStateException("No decision for pair");
            System.out.println("RESULT " + result);
        }
    }
}

/** The real readers request every crop, including both margins around each event line. */
final class Ocr {
    private final BufferedReader input;
    Ocr(BufferedReader input) { this.input = input; }

    String readEvent(Bitmap image, int left, int top, int right, int bottom) throws Exception {
        int w = right - left, h = bottom - top;
        int[] argb = new int[w * h];
        image.getPixels(argb, 0, w, left, top, w, h);
        ByteBuffer bytes = ByteBuffer.allocate(argb.length * 4);
        bytes.asIntBuffer().put(argb);
        System.out.println("OCR " + w + " " + h + " " + Base64.getEncoder().encodeToString(bytes.array()));
        String text = input.readLine();
        if (text == null) throw new EOFException();
        return text;
    }
}
