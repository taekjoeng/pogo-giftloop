package kr.local.giftloop;

import java.util.ArrayList;
import java.util.Arrays;
import kr.local.giftloop.Flow.Mark;

/** Local keyword detector for Korean notices on portrait phone displays.
 * Only the alert vocabulary has templates. Never transcribe or retain a game frame. */
final class Notice {
    static final String LETTERS="선물오늘일하루금최대수량한도초과도달모두열었습니더이상없보낼내유가지고있받개봉제"
        +"가방도구백득찼차꽉공간부족별의래확인취소닫기연다계속그래도OK";
    final Mark kind;
    final int ackY,continueY;
    Notice(Mark kind,int ackY,int continueY){
        this.kind=kind;this.ackY=ackY;this.continueY=continueY;
    }
    static final Notice NONE=new Notice(null,0,0);

    static Mark classify(String line){
        String s=line.replace(" ","");
        boolean gift=s.contains("선물");
        boolean bag=s.contains("가방") || s.contains("도구") || s.contains("도구백");
        boolean full=s.contains("가득") || s.contains("꽉") || s.contains("찼")
            || s.contains("부족") || s.contains("공간이없");
        if(bag && full && !s.contains("선물가방")) return Mark.FULL;
        boolean day=s.contains("오늘") || s.contains("하루") || s.contains("일일") || s.contains("금일");
        boolean limit=s.contains("최대") || s.contains("한도") || s.contains("초과") || s.contains("도달")
            || s.contains("제한") || s.contains("상한")
            || s.contains("모두열") || s.contains("더이상") || s.contains("열수없") || s.contains("다열");
        if(!s.contains("보낼") && !s.contains("보내") &&
           ((day && (gift || s.contains("열")) && limit) ||
           (gift && limit && (s.contains("열") || s.contains("개봉"))))) return Mark.DAILY;
        if(gift && s.contains("없") && (s.contains("보낼선물") || s.contains("가지고있") || s.contains("보유"))) return Mark.EMPTY;
        return null;
    }

    private static final int N=16;
    private static final class Sample {
        final char c;
        final float[] shape;
        Sample(char c,float[] shape){this.c=c;this.shape=shape;}
    }
    private final ArrayList<Sample> samples=new ArrayList<>();
    Notice(){this(null,0,0);}
    void learn(char c,int[] pixels,int w,int h){
        float[] s=shape(pixels,w,0,0,w,h,1);
        if(s!=null) samples.add(new Sample(c,s));
    }
    private static boolean ink(int p,int mode,int w){
        int r=p>>16&255,g=p>>8&255,b=p&255;
        if(mode==2) return r>202 && g>152 && b>150;
        // Small anti-aliased white strokes blend into the green background.
        if(mode==3) return r>Math.min(179,Math.max(133,px(179,w))) && g>203 && b>175;
        return r<171 && g<188 && b<190 || (r<90 && g>128 && g-r>76 && b>105);
    }
    // Normalize the tight ink bounding box and compare downsampled, centered masks.
    private static float[] shape(int[] a,int w,int x0,int y0,int x1,int y1,int mode){
        int l=x1,t=y1,r=x0,b=y0;
        for(int y=y0;y<y1;y++) for(int x=x0;x<x1;x++) if(ink(a[y*w+x],mode,w)){
            l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);
        }
        int width=r-l+1,height=b-t+1;
        if(height<14 || width<9 || width>height*1.65 || height>width*2) return null;
        float[] result=new float[N*N];
        float mean=0,energy=0;
        for(int y=t;y<=b;y++) for(int x=l;x<=r;x++) if(ink(a[y*w+x],mode,w)){
            float u=(x-l+.5f)*N/width-.5f,v=(y-t+.5f)*N/height-.5f;
            int i=(int)Math.floor(u),j=(int)Math.floor(v);
            for(int dy=0;dy<=1;dy++) for(int dx=0;dx<=1;dx++){
                int row=j+dy,col=i+dx;
                if(col<0||col>=N||row<0||row>=N) continue;
                float amount=(1-Math.abs(col-u))*(1-Math.abs(row-v));
                result[row*N+col]+=amount;mean+=amount;
            }
        }
        mean/=result.length;
        for(int i=0;i<result.length;i++){result[i]-=mean;energy+=result[i]*result[i];}
        if(energy<.1f) return null;
        float scale=(float)(1/Math.sqrt(energy));
        for(int i=0;i<result.length;i++) result[i]*=scale;
        return result;
    }
    private char letter(float[] v) {
        if(v==null) return '?';
        float best=.59f;char c='?';
        for(Sample s:samples){
            float score=0;
            for(int i=0;i<v.length;i++)score+=v[i]*s.shape[i];
            if(score>best){best=score;c=s.c;}
        }
        return c;
    }
    // The UI scales with width. Scan the actual frame, preserving small glyphs
    // and reporting native Y coordinates even when the aspect ratio changes.
    private static int px(int n,int w){return (n*w+540)/1080;}

    // Cache geometry only. No pixels, recognized text or tap position survives a frame.
    private static volatile Layout lastLayout;
    static Layout layout(int w,int h){
        if(w<720 || w>1800 || h*9L<w*16L || h*9L>w*21L)return null;
        Layout cached=lastLayout;
        if(cached==null || cached.w!=w || cached.h!=h)lastLayout=cached=new Layout(w,h);
        return cached;
    }
    static final class Layout {
        final int w,h,startY,endY,gap,buttonTop,buttonBottom,crossTop,crossBottom;
        final int rimMin,rimMax,fieldOffset;
        final int[] columns=new int[96], diagonal=new int[5],insets;
        private Layout(int w,int h) {
            this.w=w;this.h=h;
            startY=px(50,w);endY=h-px(120,w);gap=px(3,w);
            buttonTop=h/2-px(500,w);buttonBottom=h-px(280,w);
            crossTop=h/2-px(50,w);crossBottom=h-px(130,w);
            rimMin=px(45,w);rimMax=px(50,w);fieldOffset=px(24,w);
            insets=new int[]{0,px(125,w),px(40,w),px(320,w)};
            for(int i=0;i<columns.length;i++)columns[i]=px(156+i*8,w);
            for(int i=0;i<diagonal.length;i++)diagonal[i]=px(5+2*i,w);
        }
    }
    // Distinguish white alert panels, red banners and green action buttons.
    private static int band(int[] a,Layout layout,int y){
        int light=0,red=0,green=0;
        int row=y*layout.w;
        for(int i=0;i<layout.columns.length;i++) {
            int p=a[row+layout.columns[i]],r=p>>16&255,g=p>>8&255,b=p&255;
            if(r>210 && g>215 && b>210)light++;
            if(r>170 && r-g>48 && r-b>20)red++;
            if(i>=21 && i<=75 && r<181 && g>162 && g-r>38 && g-b>10)green++;
        }
        return light>=53?1:red>=50?2:green>=30?3:0;
    }
    static boolean banner(int[] a,int w,int h){
        Layout grid=layout(w,h);
        if(grid==null || a==null || a.length<w*h)return false;
        for(int y=50;y<480;y+=15)if(band(a,grid,px(y,w))==2 && band(a,grid,px(y+30,w))==2)return true;
        return false;
    }
    // Accept only the game's centered circular close control: both diagonals,
    // four plain quadrants and the contrasting narrow rim must be present.
    private static boolean cross(int[] a,Layout grid,int y,boolean dark){
        int w=grid.w;
        int diagonal=0,field=0,rim=0;
        int center=y*w+w/2;
        for(int side=-1;side<=1;side+=2)for(int dir=-1;dir<=1;dir+=2){
            for(int offset:grid.diagonal){
                int diag=a[center+side*offset*w+dir*offset];
                int bg=a[center+side*offset*w+dir*grid.fieldOffset];
                if(stroke(diag,dark))diagonal++;
                if(base(bg,dark))field++;
            }
            for(int i=grid.rimMin;i<=grid.rimMax;i++){
                int p=a[center+side*i*(dir==1?1:w)];
                if(stroke(p,dark)){rim++;break;}
            }
        }
        return diagonal>=16 && field>=19 && rim==4;
    }
    private static boolean base(int p,boolean dark){
        int r=p>>16&255,g=p>>8&255,b=p&255;
        return dark?r<65 && g>106 && g<161 && b>120 && b<176:r>196 && g>225 && b>203;
    }
    private static boolean stroke(int p,boolean dark){
        int r=p>>16&255,g=p>>8&255,b=p&255;
        return dark?g>178 && b>158 && r<165:r<139 && g<201 && g>103 && b>115 && b-r>40;
    }
    Notice read(int[] a,int w,int h){
        Layout grid=layout(w,h);
        if(grid==null || a==null || a.length<w*h)return NONE;
        int startY=grid.startY,endY=grid.endY,gap=grid.gap;
        int[] modes=new int[h];
        for(int y=startY;y<endY;y++) {
            int mode=band(a,grid,y);
            if(mode==0)continue;
            int left=grid.insets[mode];
            int n=0;
            for(int x=left;x<w-left;x+=2) if(ink(a[y*w+x],mode,w))n++;
            if(n>=2 && n<(w-2*left)*.32)modes[y]=mode;
        }
        int ack=0,ok=0,allow=0,prevEnd=0,lastMessage=0;
        boolean modal=false;
        String text="";
        Mark kind=null;
        boolean[] cols=new boolean[w];
        for(int top=startY;top<endY;top++) {
            int mode=modes[top];
            if(mode==0)continue;
            int bottom=top;
            while(bottom+gap<endY){
                int next=1;
                while(next<=gap && modes[bottom+next]!=mode)next++;
                if(next>gap)break;
                bottom++;
            }
            int y0=top;
            top=bottom;
            int size=bottom-y0+1;
            if(size<px(20,w) || size>px(79,w))continue;
            int left=grid.insets[mode];
            Arrays.fill(cols,false);
            for(int y=y0;y<=bottom;y++)for(int x=left;x<w-left;x++)
                if(ink(a[y*w+x],mode,w))cols[x]=true;
            StringBuilder line=new StringBuilder();
            int first=w,last=0;
            for(int x=left;x<w-left;x++) {
                if(!cols[x])continue;
                int start=x;
                while(x<w-left && cols[x])x++;
                // A Hangul syllable may have a detached vertical vowel.
                // Reunite components only within the same square character cell.
                while(x-start<size*.81){
                    int next=x;
                    while(next<w-left && !cols[next])next++;
                    if(next==w-left || next-x>size*.30)break;
                    int end=next;
                    while(end<w-left && cols[end])end++;
                    // On larger buttons, "기" can have an extra pixel or two
                    // of separation before the narrow, detached vertical stroke.
                    if(next-x>size*.23 && (w<=1080 || mode!=3 || end-next>size*.20))break;
                    if(end-start>size*1.02 || (end-next>size*.4 && x-start>size*.52))break;
                    x=end;
                }
                if(x-start<px(3,w))continue;
                first=Math.min(first,start);last=x;
                line.append(letter(shape(a,w,start,y0,x,bottom+1,mode)));
            }
            String s=line.toString();
            int y=(y0+bottom)/2;
            if(s.length()<2)continue;
            if(mode!=2 && Math.abs(first+last-w)<px(48,w) && y>grid.buttonTop && y<grid.buttonBottom
                    && kind!=null && y>lastMessage+px(28,w)){
                if(s.equals("취소") || s.equals("닫기"))ack=y;
                if(mode==3 && (s.equals("확인") || s.equals("OK")))ok=y;
                if(mode==3 && (s.equals("연다") || s.equals("열기") || s.equals("선물열기") ||
                    s.equals("계속열기") || s.equals("그래도열기")))allow=y;
            }
            if(mode==3)continue;
            text=(y0-prevEnd<px(92,w)?text:"")+s;
            prevEnd=bottom;
            Mark found=classify(text);
            if(found!=null && kind==null){kind=found;lastMessage=y;modal=mode==1;}
        }
        if(kind==null)return NONE;
        if(!modal || kind==Mark.EMPTY)return new Notice(kind,0,0);
        if(ack==0 && kind==Mark.DAILY)ack=ok;
        if(ack==0)for(int y=Math.max(grid.crossTop,lastMessage+px(100,w));y<=grid.crossBottom;y++){
            if(cross(a,grid,y,true) || cross(a,grid,y,false)){ack=y;break;}
        }
        return new Notice(kind,ack,kind==Mark.FULL?allow:0);
    }
}
