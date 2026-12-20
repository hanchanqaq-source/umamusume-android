package io.github.umafarm.local;

public class FrameProbeTest {
    public static void main(String[] args) {
        FrameProbe p = new FrameProbe();
        for (int i=0; i<8; i++) {
            String text = p.add(i, 10+i*2, 200-i*2, i!=2, i==5 ? "UNKNOWN" : "HOME", "黑屏");
            if (i!=7 && text!=null) throw new AssertionError("early finish");
            if (i==7 && !(text.contains("边界通过 7") && text.contains("识别 6")
                    && text.contains("相邻同页 3") && text.contains("黑屏")
                    && text.contains("17 ms") && text.contains("193 ms")))
                throw new AssertionError(text);
        }
        if (!p.add(8,0,0,true,"HOME","").contains("停止")) throw new AssertionError();
        p = new FrameProbe();
        p.add(10,1,2,true,"HOME","");
        if (!p.add(10,1,2,true,"HOME","").contains("停止")) throw new AssertionError();
        System.out.println("FrameProbe OK");
    }
}
