package kr.local.giftloop;

/** Frame-local summary of the bright ribbon. No screenshot or postcard data retained. */
final class QuickClose {
    static final long LAST_CHECK=2100, MAX_AGE=2700;
    final int count,x,y,span;
    final boolean animation;
    QuickClose(int count,int x,int y,int span,boolean animation) {
        this.count=count;this.x=x;this.y=y;this.span=span;this.animation=animation;
    }
    static QuickClose sample(int[] a,int w,int h,int closeX,int closeY) {
        if(a==null || w<320 || h<w || a.length<w*h || closeY<0 || closeY>=h ||
                closeX<0 || closeX>=w) return null;
        // Use the same display-relative grid on each pass. Exclude the lower postcard,
        // and the right side where an attached sticker or the stop control can appear.
        int n=0,sy=0,sx=0,left=9999,right=0;
        for(int v=140;v<1240;v+=7) {
            int row=(h*v/2400)*w;
            for(int u=216;u<770;u+=7) {
                int c=a[row+w*u/1080];
                int r=(c>>>16)&255,g=(c>>>8)&255,b=c&255;
                if(r>152 && b>92 && r-g>76 && b-g>60 && b<=r+28) {
                    n++;sx+=u;sy+=v;left=Math.min(left,u);right=Math.max(right,u);
                }
            }
        }
        // The former X and confirmation area must be unobstructed and the
        // sides must still have the blue-to-mint gift background.
        int mint=0,lower=0,sky=0;
        for(int i=-30;i<=30;i+=5) for(int j=-30;j<=30;j+=5) {
            int cx=closeX+i*w/1080,cy=closeY+j*w/1080;
            if(cx<0 || cx>=w || cy<0 || cy>=h) return null;
            int c=a[cy*w+cx];
            if(mint(c)) mint++;
            // The confirmation button is bottom anchored, independently of the ribbon.
            int buttonY=h-((342-j)*w+540)/1080;
            if(mint(a[buttonY*w+w*(540+i)/1080])) lower++;
        }
        for(int i=240;i<=1150;i+=130) for(int x:new int[]{30,1050}) {
            int c=a[(h*i/2400)*w+w*x/1080],r=c>>>16&255,g=c>>>8&255,b=c&255;
            if(g>155 && b>168 && g-r>44 && b-r>54) sky++;
        }
        return new QuickClose(n,n==0?0:sx/n,n==0?0:sy/n,n==0?0:right-left,
                mint>=151 && lower>=147 && sky>=9);
    }
    private static boolean mint(int c) {
        int r=c>>>16&255,g=c>>>8&255,b=c&255;
        return r>122 && g>211 && b>169 && g-r>9 && g-b>5;
    }
    private boolean visible(QuickClose now) {
        return now!=null && now.animation && count>=110 && span>=100 &&
                now.count>=Math.max(80,count/4) && now.span>=span/2 && Math.abs(now.x-540)<=92;
    }
    int openDelay(QuickClose now) {
        if(!visible(now))return -1;
        // On the Note20 the button fades, then the ribbon drops about
        // 100 ms later. A snapshot of the initial lift is still too early.
        if(now.y<y-35 && now.span>=span)return 95;
        if(now.count>count*1.25 && Math.abs(now.y-y)<50)return 60;
        if(now.y>y+28 || now.count<count*0.68)return 0;
        if(now.span>span+40 || (now.x<x-20 && now.span>=span))return 30;
        return -1;
    }
    /** Watch the vertical direction, independent of scale and horizontal sway.
     * y increases downwards. A turn can begin above the original resting point. */
    static final class Descent {
        private int highest,previous;
        private final QuickClose start;
        Descent(QuickClose start) {
            highest=previous=start.y;
            this.start=start;
        }
        // Delay from frame capture, in ms. Negative means keep observing. The first
        // expansion also moves down. Aim past the rebound, before the rightward exit.
        int delay(QuickClose now) {
            if(!start.visible(now) || now.x>585 || now.span<start.span*0.90)return -1;
            int dy=now.y-previous;
            highest=Math.min(highest,now.y);
            previous=now.y;
            int drop=now.y-start.y;
            if(now.span>=start.span*1.16 && now.span<=start.span*1.48 &&
                    now.count>=start.count*1.08 && now.count<=start.count*1.7) {
                // Two S22 traces. The ribbon is widest and most saturated
                // during the first bounce. Its centroid alone is ambiguous.
                if(drop< -12 || drop>112)return -1;
                if(drop<42)return 360;
                if(now.count>start.count*1.42)return 290;
                if(now.count>start.count*1.34 && drop<70)return 200;
                return Math.max(0,(88-drop)*5);
            }
            // For other layouts require an observed rise followed by descent.
            return highest<=start.y-10 && dy>=7 && now.y-highest>=10 ? 0 : -1;
        }
    }
    static boolean permitted(Flow.Mark mark,long elapsed,int x,int y,int width,int height) {
        return (mark==Flow.Mark.OPEN || mark==Flow.Mark.SEND)
            && elapsed>=230 && elapsed<=MAX_AGE && width>0 && height>width
            && Math.abs(x-0.5*width)<0.055*width && y>0.90*height && y<0.972*height;
    }
}
