package kr.local.giftloop;

import android.graphics.*;
import java.util.Locale;

/** Render a small local vocabulary in Android's own Korean font. */
final class NoticeFont {
    static Notice create(){
        Notice detector=new Notice();
        Bitmap bitmap=Bitmap.createBitmap(88,88,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextLocale(Locale.KOREAN);
        paint.setTextAlign(Paint.Align.CENTER);
        int[] a=new int[88*88];
        for(Typeface face:new Typeface[]{Typeface.DEFAULT,Typeface.DEFAULT_BOLD})for(int size:new int[]{38,56}){
            paint.setTypeface(face);
            paint.setTextSize(size);
            for(int i=0;i<Notice.LETTERS.length();i++){
                char c=Notice.LETTERS.charAt(i);
                if(Notice.LETTERS.indexOf(c)<i) continue;
                canvas.drawColor(Color.WHITE);
                canvas.drawText(String.valueOf(c),44,64,paint);
                bitmap.getPixels(a,0,88,0,0,88,88);
                detector.learn(c,a,88,88);
            }
        }
        bitmap.recycle();
        return detector;
    }
}
