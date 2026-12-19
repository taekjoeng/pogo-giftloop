package kr.local.giftloop;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int INK=0xff162f2b, SUB=0xff536966, PAPER=0xfff3f6f4, WHITE=0xffffffff,
            GREEN=0xff006953, PINE=0xff084c41, MINT=0xffdff5e9, GOLD=0xffffe791, RED=0xffa5362a;
    final Context c;
    Ui(Context c){this.c=c;}
    int dp(int n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
    GradientDrawable shape(int color,int radius) {
        GradientDrawable g=new GradientDrawable();
        g.setCornerRadius(dp(radius));
        g.setColor(color);
        return g;
    }
    LinearLayout column(int pad,int color,int radius) {
        LinearLayout l=new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        if (color!=0) l.setBackground(shape(color,radius));
        pad(l,pad,pad); return l;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    LinearLayout row() {
        LinearLayout l=new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    TextView text(String value,int size,int color,boolean bold) {
        TextView t=new TextView(c);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(2),1.03f);
        return t;
    }
    TextView button(String value,int color,int fg,View.OnClickListener click) {
        TextView b=text(value,15,fg,true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(48));
        pad(b,12,8);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000),shape(color,15),null));
        b.setOnClickListener(click); b.setFocusable(true);
        return b;
    }
    void line(LinearLayout parent,View child,int above) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(above); parent.addView(child,p);
    }
    void item(LinearLayout parent,View child,int left,float weight) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(weight>0?0:-2,-2,weight);
        p.leftMargin=dp(left); parent.addView(child,p);
    }
}
