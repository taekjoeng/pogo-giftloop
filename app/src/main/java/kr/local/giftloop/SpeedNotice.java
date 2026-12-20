package kr.local.giftloop;

/** Pause signal only. Never returns a target for a touch. */
final class SpeedNotice {
    private SpeedNotice() {}

    // Coordinates in a 360-wide viewport, relative to the center of the dialog.
    // Each pair is a ray through one gauge tick, in hundredths of the radius.
    private static final int[] DX={-100,-92,-71,-38,0,38,71,92,100};
    private static final int[] DY={0,-38,-71,-92,-100,-92,-71,-38,0};

    static boolean visible(int[] pixels,int w,int h) {
        if(pixels==null || w<320 || w>4320 || h*2L<w*3L || h*1L>w*3L ||
                pixels.length<w*(long)h)return false;
        int white=0,dim=0;
        for(int y=-120;y<=120;y+=30) {
            int row=(h/2+scale(y,w))*w;
            for(int side=-1;side<=1;side+=2) {
                if(paper(pixels[row+w/2+scale(side*148,w)]))white++;
                int c=pixels[row+w/2+scale(side*175,w)];
                int r=c>>16&255,g=c>>8&255,b=c&255;
                if(g>r+18 && b>r+12 && g<217 && b<217)dim++;
            }
        }
        if(white<12 || dim<10)return false;
        // Small offsets cover differences in insets. Test the blank ends of
        // the green button so its label does not affect the result.
        for(int shift=-24;shift<=24;shift+=3) {
            int cy=h/2+scale(shift,w),green=0;
            for(int y=128;y<=146;y+=9)for(int side=-1;side<=1;side+=2) {
                int c=pixels[(cy+scale(y,w))*w+w/2+scale(side*104,w)];
                int r=c>>16&255,g=c>>8&255,b=c&255;
                if(g>=155 && g<245 && g>r+34 && g>b+8)green++;
            }
            if(green<4)continue;
            for(int dx=-4;dx<=4;dx+=4) {
                if(gauge(pixels,w,w/2+scale(dx,w),cy-scale(16,w)))return true;
            }
        }
        return false;
    }
    private static int scale(int n,int w) {return Math.round(n*w/360f);}
    private static boolean paper(int c) {
        return (c>>16&255)>222 && (c>>8&255)>222 && (c&255)>222;
    }

    private static boolean gauge(int[] p,int w,int x,int y) {
        int rim=0,ticks=0,inside=0;
        for(int i=0;i<DX.length;i++) {
            int dx=DX[i],dy=DY[i];
            if(warm(p,w,x,y,dx,dy,49,57,0))rim++;
            if(rim<i-1)return false;
            if(warm(p,w,x,y,dx,dy,36,45,3))ticks++;
            // A needle can cross the white interior at any angle.
            if(paper(p[(y+scale(dy/4,w))*w+x+scale(dx/4,w)]))inside++;
        }
        return rim>=7 && ticks>=6 && inside>=6;
    }
    private static boolean warm(int[] p,int w,int x,int y,int dx,int dy,int lo,int hi,int spread) {
        for(int r=lo;r<=hi;r++)for(int offset=-spread;offset<=spread;offset++) {
            int u=x+Math.round((dx*r-dy*offset)*w/36000f);
            int v=y+Math.round((dy*r+dx*offset)*w/36000f);
            int c=p[v*w+u],red=c>>16&255,g=c>>8&255,b=c&255;
            if(red>205 && red>g+12 && red>b+55 && g>38 &&
                    (dx>=-38 || g>124) && (dx<=38 || g<177))return true;
        }
        return false;
    }
}
