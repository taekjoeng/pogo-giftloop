package kr.local.giftloop;

/** A short-lived gradient mask for wraparound detection, kept only for this pass. */
final class Fingerprint {
    private static final int COLS=64, ROWS=16;
    static long[] of(int[] pixels, int width,int height,int cx,int cy,int w,int h) {
        int left=cx-w/2,top=cy-h/2;
        if(left<0 || top<0 || left+w>width || top+h>height || w<8 || h<8) return null;
        long[] result=new long[ROWS];
        int bits=0;
        for(int y=0;y<ROWS;y++) for(int x=0;x<COLS;x++) {
            int x1=left+w*x/COLS, y1=top+h*y/ROWS;
            int x2=Math.min(left+w-1,x1+Math.max(1,w/90));
            int y2=Math.min(top+h-1,y1+Math.max(1,h/22));
            int a=gray(pixels[y1*width+x1]),b=gray(pixels[y1*width+x2]),
                c=gray(pixels[y2*width+x1]),d=gray(pixels[y2*width+x2]);
            if(Math.max(Math.max(a,b),Math.max(c,d))-Math.min(Math.min(a,b),Math.min(c,d))>38) {
                result[y]|=1L<<x;bits++;
            }
        }
        return bits<9?null:result;
    }
    private static int gray(int p) {return ((p>>>16&255)*3+(p>>>8&255)*6+(p&255))/10;}
    static boolean similar(long[] a,long[] b) {
        int different=0,union=0;
        for(int i=0;i<ROWS;i++) {
            different+=Long.bitCount(a[i]^b[i]);
            union+=Long.bitCount(a[i]|b[i]);
        }
        return different*100<=union*12;
    }
}
