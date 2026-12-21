package kr.local.giftloop;

public final class QuickCloseTest {
    public static void main(String[] a) {
        for(Flow.Mark m:Flow.Mark.values()){
            boolean target=m==Flow.Mark.OPEN || m==Flow.Mark.SEND;
            assert QuickClose.permitted(m,315,540,2259,1080,2400)==target;
            assert !QuickClose.permitted(m,70,540,2259,1080,2400);
            assert !QuickClose.permitted(m,2701,540,2259,1080,2400);
            assert !QuickClose.permitted(m,315,540,2054,1080,2400);
            assert !QuickClose.permitted(m,315,909,2259,1080,2400);
            assert !QuickClose.permitted(m,315,540,2259,2400,1080);
        }
        int[] screen=new int[1080*2400];
        for(int y=0;y<2400;y++) java.util.Arrays.fill(screen,1080*y,1080*(y+1),y<1350?0xff42cdf5:0xffd9ffdf);
        for(int y=400;y<620;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,0xffef1295);
        QuickClose original=QuickClose.sample(screen,1080,2400,540,2259);
        assert original.openDelay(original)<0;
        QuickClose.Descent motion=new QuickClose.Descent(original);
        assert motion.delay(original)<0;
        for(int y=330;y<620;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,y<550?0xffef1295:0xff42cdf5);
        assert motion.delay(QuickClose.sample(screen,1080,2400,540,2259))<0;
        for(int y=330;y<620;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,y<354||y>=574?0xff42cdf5:0xffef1295);
        assert motion.delay(QuickClose.sample(screen,1080,2400,540,2259))==0;
        assert motion.delay(QuickClose.sample(screen,1080,2400,540,2259))<0;
        for(int y=330;y<400;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,0xff42cdf5);
        for(int y=400;y<740;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,y<520?0xff42cdf5:0xffef1295);
        assert original.openDelay(QuickClose.sample(screen,1080,2400,540,2259))<0;
        for(int y=400;y<740;y++)java.util.Arrays.fill(screen,1080*y+340,1080*y+680,0xff42cdf5);
        for(int y=744;y<980;y++)java.util.Arrays.fill(screen,1080*y+320,1080*y+750,0xffffcb24);
        for(int y=990;y<1090;y++)java.util.Arrays.fill(screen,1080*y+340,1080*y+680,0xffef1295);
        assert original.openDelay(QuickClose.sample(screen,1080,2400,540,2259))==0;
        for(int y=2210;y<2310;y++) java.util.Arrays.fill(screen,1080*y+490,1080*y+590,0xffffffff);
        assert original.openDelay(QuickClose.sample(screen,1080,2400,540,2259))<0;
        assert original.openDelay(null)<0;
        assert original.openDelay(new QuickClose(0,0,0,0,true,0,0))<0;
        // SM-N981N. The postcard can contribute ribbon-colored pixels and
        // make the pre-open span almost as wide as the animation itself.
        QuickClose plain=new QuickClose(1283,575,669,378,false,47,8);
        QuickClose printed=new QuickClose(1303,575,673,476,false,29,8);
        for(QuickClose open:new QuickClose[]{plain,printed}) {
            assert open.openDelay(new QuickClose(1286,575,657,378,false,2,9))<0;
            assert open.openDelay(new QuickClose(1251,574,602,490,true,2,17))<0;
            assert open.openDelay(new QuickClose(1767,554,684,490,true,3,18))<0;
            assert open.openDelay(new QuickClose(1320,546,673,490,true,2,18))<0;
            assert open.openDelay(new QuickClose(558,523,1112,490,true,2,18))==0;
            assert open.openDelay(new QuickClose(644,526,1095,490,true,3,19))==0;
            assert open.openDelay(new QuickClose(565,526,1109,490,true,27,7))<0;
            assert open.openDelay(new QuickClose(2,513,850,511,true,0,17))<0;
            assert open.openDelay(new QuickClose(21,523,457,133,false,31,1))<0;
        }
        // Independent snapshots from a sticker send on SM-S901N. Time origin is
        // the first visible response to the Send touch. Test sparse sampling.
        QuickClose send=new QuickClose(1312,574,409,378,false,29,9);
        QuickClose.Descent reveal=new QuickClose.Descent(send);
        assert reveal.delay(new QuickClose(1409,565,406,490,false,2,13))<0;
        assert reveal.delay(new QuickClose(1497,554,411,476,true,24,15))<0;
        assert reveal.delay(new QuickClose(1497,554,411,476,true,1,15))==0;
        assert reveal.delay(new QuickClose(1656,543,440,490,true,0,15))==0;
        assert reveal.delay(new QuickClose(1656,543,440,490,true,0,2))<0;
        // Low-contrast cards retain the measured descent fallback.
        QuickClose lowContrast=new QuickClose(1312,574,409,378,false,8,9);
        int[][] samples={{801,1497,554,411,476},{834,1656,543,440,490},
                {866,1931,547,486,497},{903,1911,547,478,497},{965,1825,546,466,497},
                {1017,1791,545,464,497},{1032,1758,545,464,497},{1099,1717,546,471,497},
                {1168,1689,546,485,497},{1234,1662,547,498,497},{1268,1689,548,506,497}};
        for(int[] f:samples) {
            int delay=new QuickClose.Descent(lowContrast).delay(new QuickClose(f[1],f[2],f[3],f[4],true,1,15));
            assert delay>=0 && f[0]+delay>=1130 && f[0]+delay<=1290 : f[0]+" + "+delay;
        }
        QuickClose.Descent trial=new QuickClose.Descent(send);
        assert trial.delay(new QuickClose(1409,565,406,490,false,2,13))<0;
        assert trial.delay(new QuickClose(1507,591,506,420,true,0,13))<0;
        assert trial.delay(new QuickClose(1166,639,483,329,true,0,9))<0;
        assert trial.delay(new QuickClose(0,0,0,0,true,0,0))<0;
        // At 16:9 the old proportional Y was below the actual button.
        int w=720,h=1280;
        int[] shortPhone=new int[w*h];
        java.util.Arrays.fill(shortPhone,0,720*w,0xff42cdf5);
        java.util.Arrays.fill(shortPhone,720*w,w*h,0xffd9ffdf);
        assert QuickClose.sample(shortPhone,w,h,360,1186).animation;
        for(int y=1030;y<1076;y++)java.util.Arrays.fill(shortPhone,y*w+270,y*w+450,0xffffffff);
        assert !QuickClose.sample(shortPhone,w,h,360,1186).animation;
        System.out.println("QuickCloseTest OK");
    }
}
