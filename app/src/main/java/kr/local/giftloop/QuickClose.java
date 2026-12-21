package kr.local.giftloop;

/** Frame-local summary of the bright ribbon. No screenshot or postcard data retained. */
final class QuickClose {
    static final long LAST_CHECK=2100, MAX_AGE=2700;
    final int count,x,y,span,paper,gold;
    final boolean animation;
    QuickClose(int count,int x,int y,int span,boolean animation,int paper,int gold) {
        this.count=count;this.x=x;this.y=y;this.span=span;this.animation=animation;
        this.paper=paper;this.gold=gold;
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
        // Same regions as MotionProbe. The postcard slides below the box on
        // send. On open, wrapping leaves the center before the rewards fill it.
        int paper=0,gold=0;
        for(int j=0;j<48;j++) {
            int cardRow=(h/5+(2*j+1)*(h*3/5-h/5)/96)*w;
            int boxRow=(h/10+(2*j+1)*(h/2-h/10)/96)*w;
            for(int i=0;i<32;i++) {
                int c=a[cardRow+((240*64+(2*i+1)*600)*w/64)/1080];
                if((c>>16&255)>230 && (c>>8&255)>230 && (c&255)>230)paper++;
                c=a[boxRow+((315*64+(2*i+1)*450)*w/64)/1080];
                int r=c>>16&255,g=c>>8&255,b=c&255;
                if(r>186 && g>143 && b<133 && r+15>g)gold++;
            }
        }
        return new QuickClose(n,n==0?0:sx/n,n==0?0:sy/n,n==0?0:right-left,
                mint>=151 && lower>=147 && sky>=9,percent(paper),percent(gold));
    }
    private static int percent(int hits) {return (100*hits+768)/1536;}
    private static boolean mint(int c) {
        int r=c>>>16&255,g=c>>>8&255,b=c&255;
        return r>122 && g>211 && b>169 && g-r>9 && g-b>5;
    }
    private boolean visible(QuickClose now) {
        return now!=null && now.animation && count>=110 && span>=100 &&
                now.count>=Math.max(80,count/4) && now.span>=span/2 && Math.abs(now.x-540)<=92;
    }
    int openDelay(QuickClose now) {
        // A lift or a change in size alone is too early. The bow leaves the
        // upper part of the frame, the box remains, then the reward panel grows.
        if(!visible(now) || now.y-y<190 || now.count>count*.72 || now.gold<11 || now.paper>16)return -1;
        return 0;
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
            // A clear postcard is a stronger cue than vertical motion alone.
            // Wait for it to clear, then catch the first revealed box.
            if(start.paper>=14) {
                if(now.paper>6 || now.paper*2>=start.paper || now.gold<11)return -1;
                if(now.gold>=start.gold+2 && drop>=-15 && drop<=105 &&
                        (now.span>start.span*1.10 || now.count>start.count*1.10))return 0;
            }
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
