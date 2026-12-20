package kr.local.giftloop;

import java.util.Arrays;
import static kr.local.giftloop.Flow.Mark.*;

public final class TimingLogTest {
    private static void check(boolean pass,String label) {
        if(!pass)throw new AssertionError(label);
    }

    public static void main(String[] args) {
        TimingLog log=new TimingLog();
        long base=4000000000L;
        log.tap(base);
        log.profile(base);
        log.confirm();
        log.begin(BAG,base);
        log.confirm();
        check(log.report().isEmpty(),"no action");

        int w=720,h=1600;
        int[] frame=new int[w*h];
        Arrays.fill(frame,0,w*850,0xff42cdf5);
        Arrays.fill(frame,w*850,w*h,0xffd9ffdf);
        QuickClose clear=QuickClose.sample(frame,w,h,360,1506);
        for(int y=250;y<430;y++) Arrays.fill(frame,w*y+220,w*y+460,0xffef1295);
        QuickClose visible=QuickClose.sample(frame,w,h,360,1506);
        Arrays.fill(frame,0);
        QuickClose dark=QuickClose.sample(frame,w,h,360,1506);
        check(visible.animation && visible.count>0 && !dark.animation,"test frames");

        log.begin(OPEN,base);
        log.sample(base-4,dark);
        log.sample(base+90,null);
        log.sample(base+150,dark);
        log.sample(base+389,visible);
        log.sample(base+770,clear);
        log.tap(base-1);
        log.tap(base+420);
        log.tap(base+490);
        log.profile(base-1);
        log.profile(base+1666);
        log.profile(base+2316);
        check(log.report().isEmpty(),"no unconfirmed results");
        log.confirm();
        String first=log.report();
        check(first.contains("1회차 열기 · × 420 ms · 복귀 1666 ms"),"first tap and profile");
        check(first.contains("관찰 3회  150/–/0  389/"+visible.y+"/"+visible.count+"*  770/–/0*"),"samples");
        check(!first.contains("성공") && !first.contains(Long.toString(base)),"no success or absolute times");
        log.confirm();
        log.begin(OPEN,base);
        log.tap(base+990);
        log.discard();
        log.confirm();
        check(first.equals(log.report()),"discarded action or duplicate confirmation");

        log.begin(OPEN,base);
        log.tap(base+898);
        log.begin(SEND,base);
        log.profile(base+6877);
        log.confirm();
        String second=log.report();
        check(second.contains("2회차 보내기 · × 미시도 · 복귀 6877 ms\n관찰 0회"),"no-tap baseline");
        check(!second.contains("898 ms"),"no stale attempts");
        for(int i=3;i<=22;i++) {
            log.begin(i%2==0?OPEN:SEND,base);
            for(int j=0;j<12;j++)log.sample(base+300+j,visible);
            log.confirm();
        }
        String last=log.report();
        check(last.split("회차",-1).length==21 && last.contains("3회차 보내기")
                && !last.contains("6877 ms") && !last.contains("1666 ms"),"ten per type");
        check(last.indexOf("22회차 열기")<last.indexOf("21회차 보내기"),"latest first");
        for(int i=0;i<14;i++){log.begin(SEND,base);log.confirm();}
        check(log.report().contains("\n\n4회차 열기") && !log.report().contains("\n\n21회차 보내기"),"keep open samples");
        check(last.contains("관찰 7회") && last.contains("306/") && !last.contains("307/"),"seven samples");
        check(last.contains("복귀 미확인"),"unmeasured profile");
        System.out.println("TimingLogTest OK");
    }
}
