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
        assert !original.moved(original);
        QuickClose.Descent motion=new QuickClose.Descent(original);
        assert !motion.observe(original);
        for(int y=330;y<620;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,y<550?0xffef1295:0xff42cdf5);
        assert !motion.observe(QuickClose.sample(screen,1080,2400,540,2259));
        for(int y=330;y<620;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,y<354||y>=574?0xff42cdf5:0xffef1295);
        assert motion.observe(QuickClose.sample(screen,1080,2400,540,2259));
        assert !motion.observe(QuickClose.sample(screen,1080,2400,540,2259));
        for(int y=330;y<400;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,0xff42cdf5);
        for(int y=400;y<740;y++) java.util.Arrays.fill(screen,1080*y+340,1080*y+680,y<520?0xff42cdf5:0xffef1295);
        assert original.moved(QuickClose.sample(screen,1080,2400,540,2259));
        for(int y=2210;y<2310;y++) java.util.Arrays.fill(screen,1080*y+490,1080*y+590,0xffffffff);
        assert !original.moved(QuickClose.sample(screen,1080,2400,540,2259));
        assert !original.moved(null);
        System.out.println("QuickCloseTest OK");
    }
}
