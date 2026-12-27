package io.github.umafarm.local;
import java.util.Arrays;

final class GameTickTest {
    static void check(int[] pixels,GameTick.State state) {
        if(GameTick.read(pixels)!=state)throw new AssertionError("Expected "+state);
    }
    public static void main(String[] args) {
        int[] a=new int[46*45];
        check(null,GameTick.State.UNKNOWN);
        check(new int[45*45],GameTick.State.UNKNOWN);
        check(a,GameTick.State.UNKNOWN);
        Arrays.fill(a,0xffffffff);
        check(a,GameTick.State.UNKNOWN);
        Arrays.fill(a,0,372,0xffcccccf);
        check(a,GameTick.State.OFF);
        a[30]=0xff69d212;
        check(a,GameTick.State.UNKNOWN);
        Arrays.fill(a,0,372,0xff69d212);
        check(a,GameTick.State.ON);
        a[2010]=0x00ffffff;
        check(a,GameTick.State.UNKNOWN);
        Arrays.fill(a,0xffbbbbbb);
        check(a,GameTick.State.UNKNOWN);
    }
}
