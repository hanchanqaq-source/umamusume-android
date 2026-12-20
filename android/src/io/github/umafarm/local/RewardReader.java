package io.github.umafarm.local;

import android.graphics.Bitmap;

/** Look for bounded, solid green controls, then check their text at two crop widths. */
final class RewardReader {
    private static boolean green(int c) {
        int r=c>>16&255,g=c>>8&255,b=c&255;
        return (c>>>24)==255 && g>=178 && g-r>25 && g-b>50;
    }

    private static String read(Ocr ocr,Bitmap b,int x,int y,int w,int h) throws Exception {
        String s=ocr.readEvent(b,x-w,y-h,x+w,y+h);
        return !s.isEmpty() && s.equals(ocr.readEvent(b,x-w-3,y-h-2,x+w+3,y+h+2)) ? s : "";
    }

    // Returns null if more than one plausible activated control exists in the region.
    private static int[] find(Bitmap b,int start,int end,int minWidth) {
        int[] pixels=new int[(end-start)*720];
        b.getPixels(pixels,0,720,0,start,720,end-start);
        int[] result=null;
        for (int y=2;y<end-start-36;y+=2) {
            int row=y*720;
            for (int x=12;x<708;x++) {
                if (!green(pixels[row+x])) continue;
                int l=x;
                while (x<708 && green(pixels[row+x])) x++;
                if (x-l<minWidth || x-l>392) continue;
                int a=l+10,z=x-11;
                int h=0;
                while (y+h<end-start && h<=98 && green(pixels[row+h*720+a]) && green(pixels[row+h*720+z])) h++;
                if (h<38 || h>98) continue;
                int cx=(l+x)/2,cy=start+y+h/2;
                if (result!=null && (Math.abs(result[0]-cx)>12 || Math.abs(result[1]-cy)>19)) return null;
                if (result==null) result=new int[]{cx,cy,Math.min((x-l)/2-8,130)};
            }
        }
        return result;
    }

    static RewardPolicy.Frame read(Bitmap image,Ocr ocr,String mode) throws Exception {
        if (image.getWidth()!=720 || image.getHeight()!=1280) return null;
        String title=read(ocr,image,360,64,113,23);
        if (title.isEmpty()) return null;
        String tab="";
        if (RewardPolicy.index(mode)!=2) {
            int[] selected=find(image,94,252,100);
            if (selected==null) return null;
            tab=read(ocr,image,selected[0],selected[1],selected[2],18);
        }
        int[] button=find(image,920,1260,165);
        if (button==null) return null;
        String text=read(ocr,image,button[0],button[1],button[2],21);
        return RewardPolicy.verify(mode,title,tab,text,button[0],button[1]);
    }
}
