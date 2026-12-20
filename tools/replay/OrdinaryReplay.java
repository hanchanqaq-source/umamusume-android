package io.github.umafarm.local;

import android.graphics.Bitmap;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.util.Arrays;

import static io.github.umafarm.local.ScreenClassifier.Region.*;

/** Synthetic OCR responses through the desktop bitmap adapter. No model or device. */
public final class OrdinaryReplay {
    private static long clock;

    private static ScreenReader.Observation frame(String extra, boolean menu, int energy) throws Exception {
        BufferedImage image = new BufferedImage(720,1280,BufferedImage.TYPE_INT_RGB);
        int[] row = new int[720];
        Arrays.fill(row, 0xffffffff);
        for (int y=0; y<1280; y++) image.setRGB(0,y,720,1,row,0,720);
        StringBuilder inputs = new StringBuilder();
        if (extra != null) inputs.append(extra).append('\n');
        for (ScreenClassifier.Region region : values()) {
            if (menu || (extra != null && extra.startsWith("失敗率"))) {
                if (region == TURN) inputs.append("回合");
                if (region == ENERGY) inputs.append("體力");
                if (menu && region == REST) inputs.append("休息");
                if (menu && region == TRAIN) inputs.append("訓練");
                if (menu && region == SKILL) inputs.append("技能");
            }
            inputs.append('\n');
        }
        Ocr ocr = new Ocr(new BufferedReader(new StringReader(inputs.toString())));
        return new ScreenReader(ocr, "").read(new Bitmap(image), true,
                extra == null ? null : Ordinary.crop("100,100,300,150"), screen -> "|8|" + energy);
    }

    private static ScreenReview review(String extra, boolean menu, int energy) throws Exception {
        ScreenReview review = new ScreenReview(++clock, null);
        for (int i=0; i<2; i++) {
            ScreenReader.Observation f = frame(extra,menu,i == 0 ? 80 : energy);
            if (review.accept(++clock,clock,clock,true,f.page,f.signature,f.width,f.height,f.top,f.event)
                    != null && i == 0) throw new AssertionError("first frame");
        }
        return review;
    }

    public static void main(String[] args) throws Exception {
        PrintStream out = System.out;
        // Replay.Ocr normally sends the synthetic crop bytes to Python.
        try (PrintStream sink = new PrintStream(new OutputStream() {
            public void write(int b) {}
            public void write(byte[] b, int offset, int length) {}
        })) {
            System.setOut(sink);
            Ordinary run = new Ordinary();
            if (!run.receive(review("一般培育編組",false,80)).contains("TP") ||
                    !run.receive(review(null,true,81)).contains("暂停") ||
                    !run.receive(review(null,true,80)).contains("训练") ||
                    !run.receive(review("失敗率3%",false,80)).contains("确认训练") ||
                    frame("保存完成",true,80).page != ScreenClassifier.Page.UNKNOWN ||
                    frame("",true,80).page != ScreenClassifier.Page.UNKNOWN)
                throw new AssertionError("ordinary adapter");
        } finally { System.setOut(out); }
        out.println("OrdinaryReplay OK: synthetic OCR adapter");
    }
}
