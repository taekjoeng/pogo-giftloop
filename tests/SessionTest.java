package kr.local.giftloop;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import kr.local.giftloop.Flow.Mark;
import kr.local.giftloop.Flow.Action;
import static kr.local.giftloop.Flow.Mark.*;

/** Exercises image recognition and the two-pass controller with synthetic display frames. */
public final class SessionTest {
    private static final int W=540,H=1200;
    private static final EnumMap<Mark,Patch> samples=new EnumMap<>(Mark.class);
    private static final int LIGHT=0xffd8f5ed,DARK=0xff003344;
    private static int row(Mark m) {
        return m==AZ?LOW.ordinal():m.ordinal();
    }
    private static void glyph(int[] pixels,int left,int top,int seed) {
        for(int y=0;y<32;y++) for(int x=0;x<88;x++){
            int block=(x/6)+(y/6)*5;
            int hash=((seed+block*5)*127+seed*521*block)%73;
            pixels[(top+y)*W+left+x]=hash>36?DARK:LIGHT;
        }
    }
    private static int[] screen(Mark... keys) {
        int[] a=new int[W*H];
        Arrays.fill(a,0xfff4fff8);
        for(Mark k:keys) glyph(a,200,160+row(k)*64,k.ordinal()+9);
        return a;
    }
    private static void expect(Flow f,Action result,Mark... keys) {
        int[] frame=screen(keys);
        EnumSet<Mark> seen=EnumSet.noneOf(Mark.class);
        for(Mark k:samples.keySet()) if(samples.get(k).matches(frame,W,H)) seen.add(k);
        if(!seen.equals(keys.length==0?EnumSet.noneOf(Mark.class):EnumSet.copyOf(Arrays.asList(keys))))
            throw new AssertionError("Unexpected screen markers: "+seen);
        Action a=f.step(seen,false);
        if(a!=result) throw new AssertionError("Expected "+result+", saw "+a);
    }
    public static void main(String[] args) {
        for(Mark m:new Mark[]{LIST,LOW,AZ,BY_LEVEL,BY_NAME,OPEN,PROFILE,ACTIVE,BAG,SEND}) {
            Patch p=Patch.learn(screen(m),W,H,244,176+row(m)*64,96,36);
            samples.put(m,Patch.decode(p.encode()));
        }
        Flow f=new Flow(2,1,1);
        expect(f,Action.WAIT);
        expect(f,Action.SORT,LIST,AZ);
        expect(f,Action.BY_LEVEL,BY_LEVEL,BY_NAME);
        expect(f,Action.FIRST,LIST,LOW);
        expect(f,Action.NEXT,PROFILE,ACTIVE);
        expect(f,Action.OPEN,OPEN);
        expect(f,Action.WAIT,OPEN);
        expect(f,Action.CLOSE,PROFILE);
        expect(f,Action.SORT,LIST,LOW);
        expect(f,Action.BY_NAME,BY_LEVEL,BY_NAME);
        expect(f,Action.FIRST,LIST,AZ);
        expect(f,Action.DISMISS,OPEN);
        expect(f,Action.ACTIVE,PROFILE,ACTIVE);
        expect(f,Action.PICK,BAG);
        expect(f,Action.SEND,SEND);
        expect(f,Action.WAIT,SEND);
        expect(f,Action.CLOSE,PROFILE);
        expect(f,Action.DONE,LIST,AZ);
        if(f.opened()!=1 || f.sent()!=1) throw new AssertionError("counts");
        int[] a=screen();
        if(Fingerprint.of(a,W,H,244,200,96,36)!=null) throw new AssertionError("blank");
        glyph(a,200,184,202);
        long[] one=Fingerprint.of(a,W,H,244,200,96,36);
        glyph(a,200,184,321);
        long[] two=Fingerprint.of(a,W,H,244,200,96,36);
        if(one==null || two==null || !Fingerprint.similar(one,one) || Fingerprint.similar(one,two))
            throw new AssertionError("duplicate profile");
        System.out.println("SessionTest OK (simulated screen sequence + repeated profile)");
    }
}
