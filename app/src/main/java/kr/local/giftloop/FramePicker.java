package kr.local.giftloop;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import kr.local.giftloop.Flow.Mark;
import static kr.local.giftloop.Ui.*;

/** A frozen preview. Touching it cannot dispatch a gesture to the game. */
final class FramePicker extends LinearLayout {
    private final Bitmap bitmap;
    private final Mark key;
    private final Setup setup;
    private final Preview preview;
    private final Ui u;
    private final Runnable close;
    private final TextView info;

    FramePicker(Context context, Bitmap bitmap, Mark key, Setup setup, Runnable close) {
        super(context);this.bitmap=bitmap;this.key=key;this.setup=setup;this.close=close;
        u=new Ui(context);
        setOrientation(VERTICAL);setBackgroundColor(0xff102523);setClickable(true);
        setPadding(u.dp(14),u.dp(14),u.dp(14),u.dp(14));
        u.line(this,u.text(Setup.label(key)+" 등록",19,WHITE,true),0);
        info=u.text(Setup.tip(key),14,0xffc8e6d9,false);
        u.line(this,info,6);
        preview=new Preview(context);
        LinearLayout.LayoutParams fill=new LinearLayout.LayoutParams(-1,0,1);
        fill.topMargin=fill.bottomMargin=u.dp(9);addView(preview,fill);
        boolean rect=Setup.sample(key) || key==Mark.IDENTITY;
        u.line(this,u.text(rect?"터치 또는 드래그로 범위 지정  ·  중앙이 터치 위치예요":"원하는 위치를 한 번 찍어 주세요.",13,GOLD,true),0);
        LinearLayout bar=u.row();
        u.item(bar,u.button("취소",0xff385653,WHITE,v->close.run()),0,1);
        u.item(bar,u.button("위치 저장",MINT,GREEN,v->save()),8,2);
        u.line(this,bar,10);
    }
    private void save() {
        Rect r=preview.box;
        if(r==null || r.width()<8 || r.height()<8) {
            info.setText("사진에서 버튼을 다시 지정해 주세요.");return;
        }
        int width=bitmap.getWidth(),height=bitmap.getHeight();
        Patch sample=null;
        if(Setup.sample(key)) {
            if(r.width()>width*0.65 || r.height()>height*0.19) {
                info.setText("선택 영역이 너무 넓어요. 버튼 글자나 아이콘만 감싸세요.");return;
            }
            int[] pixels=new int[width*height];
            bitmap.getPixels(pixels,0,width,0,0,width,height);
            try {
                sample=Patch.learn(pixels,width,height,r.centerX(),r.centerY(),r.width(),r.height());
            } catch(IllegalArgumentException e) {
                info.setText("무늬가 부족해요. 글자 또는 아이콘과 배경을 함께 선택하세요.");return;
            }
            for(java.util.Map.Entry<Mark,Setup.Pin> entry:setup.pins.entrySet()) {
                Mark m=entry.getKey();
                if((key==Mark.AZ && m==Mark.LOW || key==Mark.LOW && m==Mark.AZ ||
                        key==Mark.OPEN && m==Mark.SEND || key==Mark.SEND && m==Mark.OPEN)
                        && entry.getValue().patch.matches(pixels,width,height)) {
                    info.setText(Setup.label(m)+" 표시와 구분할 수 없어요. 다른 화면을 사용하세요.");return;
                }
            }
        }
        setup.save(key,new Setup.Pin(r.centerX(),r.centerY(),r.width(),r.height(),sample),width,height);
        Toast.makeText(getContext(),Setup.label(key)+" 저장됨  ·  "+setup.progress(),Toast.LENGTH_SHORT).show();
        close.run();
    }
    private final class Preview extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final RectF dst=new RectF();
        float scale;
        int x0,y0;
        Rect box;
        Preview(Context c){super(c);setContentDescription("등록할 위치가 보이는 게임 화면");}
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
            scale=Math.min(w/(float)bitmap.getWidth(),h/(float)bitmap.getHeight());
            float dx=(w-bitmap.getWidth()*scale)/2f,dy=(h-bitmap.getHeight()*scale)/2f;
            dst.set(dx,dy,w-dx,h-dy);
        }
        @Override protected void onDraw(Canvas c){
            if(bitmap.isRecycled()) return;
            paint.setStyle(Paint.Style.FILL);
            c.drawBitmap(bitmap,null,dst,paint);
            if(box!=null) {
                float x=dst.left+box.centerX()*scale,y=dst.top+box.centerY()*scale;
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(u.dp(2));paint.setColor(0xffeb4021);
                c.drawRect(dst.left+box.left*scale,dst.top+box.top*scale,dst.left+box.right*scale,dst.top+box.bottom*scale,paint);
                c.drawCircle(x,y,u.dp(3),paint);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent ev) {
            if(scale<=0) return false;
            int w=bitmap.getWidth(),h=bitmap.getHeight();
            int x=Math.min(w-1,Math.max(0,Math.round((ev.getX()-dst.left)/scale)));
            int y=Math.min(h-1,Math.max(0,Math.round((ev.getY()-dst.top)/scale)));
            if(ev.getActionMasked()==MotionEvent.ACTION_DOWN) {
                if(!dst.contains(ev.getX(),ev.getY())) return false;
                x0=x;y0=y;
            }
            boolean id=key==Mark.IDENTITY;
            boolean rect=id||Setup.sample(key);
            if(rect && Math.abs(x-x0)>=12 && Math.abs(y-y0)>=10) {
                box=new Rect(Math.min(x0,x),Math.min(y0,y),Math.max(x0,x),Math.max(y0,y));
            } else {
                int rw=rect?(id?w/3:w/7):w/26;
                int rh=rect?w/20:w/26;
                if(key==Mark.LOW || key==Mark.AZ || key==Mark.ACTIVE || key==Mark.GIFT) rh=rw=w/9;
                int left=Math.min(w-rw,Math.max(0,x-rw/2));
                int top=Math.min(h-rh,Math.max(0,y-rh/2));
                box=new Rect(left,top,left+rw,top+rh);
            }
            invalidate();return true;
        }
    }
}
