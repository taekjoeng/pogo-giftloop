package kr.local.giftloop;

import java.awt.RenderingHints;
import java.io.FileInputStream;
import java.util.*;
import kr.local.giftloop.ScreenFit.Hits;
import kr.local.giftloop.ScreenFit.Pin;
import kr.local.giftloop.Flow.Mark;
import static kr.local.giftloop.Flow.Mark.*;

public final class ScreenFitTest {
    private static final Properties defaults=new Properties();
    private static void check(boolean ok,String message) {
        if(!ok)throw new AssertionError(message);
    }
    private static ScreenFit setup(int w,int h,Map<String,String> manual) {
        ScreenFit fit=new ScreenFit(w,h);
        fit.load(defaults,manual,Mark.values());
        return fit;
    }
    private static void draw(ScreenFit fit,int[] frame,Mark key,int dx,int dy) {
        Pin p=fit.pins.get(key);
        new ScaledPatchTest.Icon(p.patch.encode()).draw(frame,fit.width,p.x+dx,p.y+dy,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR,false);
    }
    private static void phone(int w,int h) {
        ScreenFit fit=setup(w,h,Collections.emptyMap());
        String size=w+"x"+h;
        check(fit.noticeCount()==5,size+" automatic notices");
        for(Mark m:Mark.values()) {
            boolean live=EnumSet.of(LIMIT,FULL,ACK,CONTINUE_FULL,EMPTY).contains(m);
            check(fit.autoNotice(m)==live,size+" wrong registration status "+m);
            if(live)check(!fit.pins.containsKey(m) && fit.target(new Hits(),m)==null,
                    size+" calculated area must not create a tap "+m);
        }
        check(fit.pins.size()==25 && fit.automatic(),size+" no manual setup");
        check(fit.pins.get(LIST).y==fit.px(402),size+" search");
        check(fit.pins.get(CLOSE).y==h-fit.px(141),size+" close");
        check(fit.pins.get(OPEN).y==h-fit.px(326),size+" open");
        check(fit.pins.get(AVAILABLE).y==h-fit.px(141),size+" sort");
        check(fit.pins.get(IDENTITY).y==fit.px(169),size+" identity");
        check(fit.pins.get(ACTIVE_ALT).y==fit.px(1586),size+" profile");
        int[] a=new int[w*h];
        draw(fit,a,LIST,0,0);draw(fit,a,HEADER,0,0);draw(fit,a,LOW,0,0);
        Hits list=fit.recognize(a);
        check(list.seen.equals(EnumSet.of(LIST,HEADER,LOW)),size+" list "+list.seen);
        check(fit.target(list,SEND)==null,size+" no unrelated target");
        check(fit.target(list,AVAILABLE)==list.actual.get(LOW),size+" use observed sort");
        check(fit.target(list,PICK)==null,size+" no unverified selection");
        Arrays.fill(a,0);
        draw(fit,a,BAG,0,13);
        Hits bag=fit.recognize(a);
        check(Math.abs(fit.target(bag,PICK).y-(fit.px(715)+13))<=2,size+" adjusted gift row");
        Arrays.fill(a,0);
        draw(fit,a,SEND,-3,10);
        Hits send=fit.recognize(a);
        check(send.seen.equals(EnumSet.of(SEND)),size+" send only");
        check(send.samePositions(fit.recognize(a)),size+" stable");
        Pin actual=fit.target(send,SEND);
        check(Math.abs(actual.y-(h-fit.px(346)+10))<=2,size+" use matched y");
        Arrays.fill(a,0);
        draw(fit,a,SEND,-3,-8);
        check(!send.samePositions(fit.recognize(a)),size+" moving control");
        Arrays.fill(a,0);
        check(fit.recognize(a).seen.isEmpty(),size+" no stale hits");
    }
    public static void main(String[] args) throws Exception {
        try(FileInputStream in=new FileInputStream(args[0])) {defaults.load(in);}
        ScreenFit nativeFit=setup(1080,2400,Collections.emptyMap());
        check(!nativeFit.automatic() && nativeFit.pins.size()==25,"reference profile");
        for(Mark m:nativeFit.pins.keySet())
            check(nativeFit.pins.get(m).pack().equals(defaults.getProperty(m.name())),m+" changed");
        for(int[] wh:new int[][]{{720,1280},{720,1560},{720,1600},{1080,2340},
                {1080,2520},{1200,2640},{1440,3120},{1800,4000}})phone(wh[0],wh[1]);
        for(int[] wh:new int[][]{{1080,1440},{2340,1080},{720,1950},{480,800}}) {
            ScreenFit unsupported=setup(wh[0],wh[1],Collections.emptyMap());
            check(unsupported.pins.isEmpty() && unsupported.noticeCount()==0 &&
                    unsupported.missingDefaults(defaults,Mark.values()).isEmpty(),"unsupported layout");
        }
        Notice.Layout reference=Notice.layout(1080,2400);
        check(reference!=null && Notice.layout(1080,2400)==reference,"reusable alert geometry");
        Notice.Layout shorter=Notice.layout(1080,2340);
        check(shorter!=reference && shorter.buttonTop==reference.buttonTop-30 &&
                shorter.crossBottom==reference.crossBottom-60 && shorter.rimMax==reference.rimMax,"anchors");
        Notice.Layout scaled=Notice.layout(720,1600);
        check(scaled.rimMin==30 && scaled.buttonTop==467 && scaled.crossBottom==1513,"scaled geometry");
        Map<String,String> manual=new HashMap<>();
        manual.put("CLOSE","555,2166,25,25,");
        manual.put("LOW","");
        ScreenFit fit=setup(1080,2340,manual);
        check(!fit.pins.containsKey(LOW),"explicit removal");
        check(fit.pins.get(CLOSE).y==2166 && !fit.pins.get(CLOSE).fitted,"preserve native override");
        check(fit.pins.get(DISMISS).y==2199,"other defaults still fit");
        manual.put("STICKER","bad");
        manual.put("CATEGORY","");
        fit=setup(1080,2340,manual);
        EnumSet<Mark> repair=fit.missingDefaults(defaults,Mark.values());
        check(repair.equals(EnumSet.of(LOW,STICKER,CATEGORY)),"restore only missing defaults");
        for(Mark m:repair)manual.remove(m.name());
        ScreenFit repaired=setup(1080,2340,manual);
        check(repaired.pins.get(CLOSE).y==2166 && !repaired.pins.get(CLOSE).fitted,
                "one-tap calibration preserves manual controls");
        check(repaired.pins.get(STICKER).fitted && repaired.pins.get(CATEGORY).fitted &&
                repaired.missingDefaults(defaults,Mark.values()).isEmpty(),"idempotent repair");
        ScreenFit legacy=new ScreenFit(1080,2400);
        legacy.load(new Properties(),manual,Mark.values());
        check(legacy.missingDefaults(defaults,Mark.values()).size()==24,"restore a cleared profile");
        System.out.println("ScreenFitTest OK");
    }
}
