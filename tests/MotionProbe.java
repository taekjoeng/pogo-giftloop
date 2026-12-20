package kr.local.giftloop;

import java.io.IOException;
import java.io.InputStream;
import java.io.BufferedInputStream;
import java.util.Arrays;

/**
 * Offline diagnostic: motion and color counts only. Supply a stream of packed
 * RGB24 frames (no row padding) on stdin and width and height as arguments.
 * Time is receipt of the last byte relative to the first complete frame, not
 * a hardware presentation timestamp. All area measurements are percentages.
 */
public final class MotionProbe {
    private final int w, h, scale;
    private final int[] rgb;
    private final byte[] raw;
    private final InputStream source;
    private long start;
    private int frame;

    private MotionProbe(int width,int height,boolean windowsText) {
        source=windowsText?new WindowsStream(System.in):System.in;
        if(width<160 || width>2160 || height<width || height>5400)
            throw new IllegalArgumentException("Expected a portrait frame");
        scale=width<320?2:1;
        w=width*scale;
        h=height*scale;
        rgb=new int[w*h];
        raw=new byte[width*height*3];
    }
    private int px(int n){return (n*w+540)/1080;}
    private boolean read() throws IOException {
        int offset=0;
        while(offset<raw.length) {
            int n=source.read(raw,offset,raw.length-offset);
            if(n<0){
                if(offset!=0)System.err.println("Ignored partial final frame");
                return false;
            }
            offset+=n;
        }
        return true;
    }
    /** Only for Windows adb shell clients which expand every LF to CR LF. */
    private static final class WindowsStream extends BufferedInputStream {
        WindowsStream(InputStream input) {super(input,65536);}
        private boolean pending;
        private final byte[] chunk=new byte[65536];
        @Override public int read(byte[] dst,int off,int len) throws IOException {
            int n=super.read(chunk,0,Math.min(chunk.length,len-(pending?1:0)));
            if(n<0)return -1;
            if(n==0 && pending){
                int c=super.read();
                if(c!=10 && c!=-1){pos--;}
                dst[off]=(byte)(c==10?10:13);
                pending=false;
                return 1;
            }
            int end=off;
            for(int i=0;i<n;i++){
                byte c=chunk[i];
                if(pending && c!=10)dst[end++]=13;
                pending=c==13;
                if(!pending)dst[end++]=c;
            }
            return end-off;
        }
    }
    private void convert() {
        int p=0;
        for(int y=0;y<h;y+=scale) {
            int i=y*w;
            for(int x=0;x<w;x+=scale) {
                int c=((raw[p++]&255)<<16)|((raw[p++]&255)<<8)|(raw[p++]&255);
                rgb[i+x]=c;
                if(scale==2)rgb[i+x+1]=c;
            }
            if(scale==2)System.arraycopy(rgb,i,rgb,i+w,w);
        }
    }
    private enum Tint { BUTTON, WHITE, TEAL, SKY, MINT, GOLD, OUTLINE }
    private int percent(Tint tint,int left,int top,int right,int bottom) {
        int n=0;
        for(int y=top;y<bottom;y++)for(int x=left;x<right;x++) {
            int c=rgb[y*w+x],r=c>>16,g=(c>>8)&255,b=c&255;
            boolean hit;
            switch(tint) {
                case BUTTON: hit=r<181 && g>158 && g<239 && g-r>40 && g-b>10;break;
                case WHITE: hit=r>230 && g>230 && b>230;break;
                case TEAL: hit=r<65 && g>105 && g<170 && b>110 && b<185;break;
                case SKY: hit=g>155 && b>168 && g-r>44 && b-r>54;break;
                case MINT: hit=r>122 && g>211 && b>169 && g-r>9 && g-b>5;break;
                case GOLD: hit=r>186 && g>143 && b<133 && g-b>55 && r+15>g;break;
                case OUTLINE: hit=r<110 && g>145 && b>90 && g-r>75 && g-b>8;break;
                default: throw new AssertionError();
            }
            if(hit)n++;
        }
        int total=(right-left)*(bottom-top);
        return (100*n+total/2)/total;
    }
    private int bottom(Tint tint,int x,int dist,int rx,int ry) {
        return percent(tint,px(x-rx),h-px(dist+ry),px(x+rx),h-px(dist-ry));
    }
    private void analyze(long now) {
        if(frame==0)start=now;
        QuickClose q=QuickClose.sample(rgb,w,h,w/2,h-px(141));
        int sky=(percent(Tint.SKY,px(20),h/10,px(75),h/2)
                +percent(Tint.SKY,px(1005),h/10,px(1060),h/2))/2;
        int gold=percent(Tint.GOLD,px(315),h/10,px(765),h/2);
        int card=percent(Tint.WHITE,px(240),h/5,px(840),h*3/5);
        int panel=percent(Tint.WHITE,px(35),h*3/5,px(1045),h*4/5);
        System.out.println(frame+","+(now-start)/1000000L+","+q.count+","+q.x+","+q.y+","+q.span
                +","+(q.animation?1:0)+","+bottom(Tint.BUTTON,540,326,215,53)
                +","+bottom(Tint.BUTTON,540,346,215,53)+","+bottom(Tint.OUTLINE,576,556,225,74)
                +","+bottom(Tint.WHITE,540,141,36,36)+","+bottom(Tint.TEAL,540,141,36,36)
                +","+bottom(Tint.MINT,540,141,30,30)+","+sky+","+gold+","+card+","+panel);
        frame++;
    }
    public static void main(String[] args) throws IOException {
        if(args.length!=2 && args.length!=3)throw new IllegalArgumentException("MotionProbe width height [--crlf]");
        MotionProbe p=new MotionProbe(Integer.parseInt(args[0]),Integer.parseInt(args[1]),
                args.length==3 && "--crlf".equals(args[2]));
        System.out.println("frame,ms,count,cx,cy,span,gate,openGreen,sendGreen,stickerInk,xWhite,xTeal,xMint,sky,gold,cardWhite,panelWhite");
        try {
            while(p.read()){
                long received=System.nanoTime();
                p.convert();
                p.analyze(received);
                if(System.out.checkError())break;
            }
        } finally {
            Arrays.fill(p.raw,(byte)0);
            Arrays.fill(p.rgb,0);
        }
    }
}
