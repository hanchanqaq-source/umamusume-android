package io.github.umafarm.local;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import static io.github.umafarm.local.MainActivity.WHITE;

/** Shared colours and one illustration sheet for the four tabs. No plan state. */
final class RaceTheme {
    static final int DAILY=0, TRAIN=1, BREED=2, TOOLS=3;
    static final int[] INK={0xff0758ad,0xff006d5d,0xffaf2753,0xff6035b1};
    static final int[] LIGHT={0xffe7f3ff,0xffdef8ef,0xffffeaf1,0xfff0eaff};
    private static final int[] TOP={0xff1685df,0xff039980,0xffe54978,0xff9060e4};
    private static final int[] BASE={0xff0560c6,0xff007761,0xffbf275a,0xff6637c3};
    private static final int[] SHADE={0xff063275,0xff004e49,0xff822452,0xff322366};
    private final MainActivity h;
    private Bitmap scenes;

    RaceTheme(MainActivity h) {this.h=h;}

    GradientDrawable tile(int page,boolean vivid,int radius) {
        GradientDrawable g=h.shape(LIGHT[page],radius);
        g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        if (vivid) {
            g.setColors(new int[]{TOP[page],BASE[page]});
            g.setStroke(h.dp(1),BASE[page]);
        } else {
            g.setColors(new int[]{0xfffcfdff,LIGHT[page]});
            g.setStroke(h.dp(1),(INK[page]&0xffffff)|0x35000000);
        }
        return g;
    }

    void action(Button b,int page,boolean vivid) {
        b.setTextColor(vivid?WHITE:INK[page]);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22082a54),tile(page,vivid,13),null));
        b.setShadowLayer(vivid?h.dp(1):0,0,h.dp(1),0x60062456);
        b.setElevation(vivid?h.dp(2):0);
    }

    // Keep the copy as live, scalable Android text, never part of the artwork.
    TextView heading(LinearLayout card,int page,String caption,String title) {
        if (scenes==null) scenes=BitmapFactory.decodeResource(h.getResources(),R.drawable.race_days);
        card.setPadding(0,0,0,0);
        card.setClipToOutline(true);
        Banner banner=new Banner(h,scenes,page);
        card.addView(banner,h.full(0));
        TextView small=h.label(banner,caption,12,WHITE,true,0);
        small.setShadowLayer(h.dp(2),0,h.dp(1),0x8800194d);
        TextView heading=h.label(banner,title,21,WHITE,true,5);
        heading.setShadowLayer(h.dp(2),0,h.dp(1),0x9900194d);
        heading.setAccessibilityHeading(true);
        return heading;
    }

    LinearLayout body(LinearLayout card) {
        LinearLayout body=h.row(card,0);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(h.dp(14),h.dp(10),h.dp(14),h.dp(13));
        return body;
    }

    /** Width controls the illustration height. Extra lines expand down onto a solid colour. */
    static final class Banner extends LinearLayout {
        private final Bitmap sheet;
        private final int page;
        private final Paint image=new Paint(Paint.FILTER_BITMAP_FLAG),fade=new Paint();
        private final Rect source=new Rect(),target=new Rect();

        Banner(MainActivity h,Bitmap sheet,int page) {
            super(h);
            this.sheet=sheet;
            this.page=page;
            int step=sheet.getHeight()/4;
            source.set(0,page*step+1,sheet.getWidth(),(page+1)*step-1);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setWillNotDraw(false);
        }

        @Override protected void onMeasure(int w,int h) {
            int width=MeasureSpec.getSize(w);
            float dp=getResources().getDisplayMetrics().density;
            int left=Math.round(16*dp),vertical=Math.round(12*dp);
            int right=Math.round(width*.41f);
            if (getPaddingRight()!=right) setPadding(left,vertical,right,vertical);
            super.onMeasure(w,h);
            setMeasuredDimension(getMeasuredWidth(),Math.max(width/3,getMeasuredHeight()));
        }

        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            super.onSizeChanged(w,h,oldW,oldH);
            target.set(0,0,w,w/3);
            int c=SHADE[page];
            fade.setShader(new LinearGradient(0,0,w,0,
                    new int[]{c,(c&0xffffff)|0xdc000000,(c&0xffffff)|0x9c000000,c&0xffffff},
                    new float[]{0,.34f,.51f,.68f},Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.drawColor(SHADE[page]);
            canvas.drawBitmap(sheet,source,target,image);
            canvas.drawRect(target,fade);
        }
    }
}
