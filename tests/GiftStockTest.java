package kr.local.giftloop;

import java.util.Arrays;

/** Synthetic chooser frames. No files, Android APIs or network required. */
public final class GiftStockTest {
    private static final int W = 1080, H = 2400;

    private static void gradient(int[] a) {
        for (int y = 450; y < 770; y++) {
            int r = 80 + (y - 450) / 12;
            int g = 214 + (y - 450) / 36;
            int b = 248 - (y - 450) / 24;
            Arrays.fill(a, y * W, (y + 1) * W, 0xff000000 | (r << 16) | (g << 8) | b);
        }
    }

    private static void box(int[] a, int x, int y, int w, int h, int color) {
        for (int row = y; row < y + h; row++)
            Arrays.fill(a, row * W + x, row * W + x + w, color);
    }

    private static void bowAndBox(int[] a, int x) {
        box(a, x - 44, 505, 88, 50, 0xffee1698);
        box(a, x - 45, 561, 90, 54, 0xffffd038);
    }

    private static void postcard(int[] a, int x) {
        box(a, x - 212, 635, 424, 126, 0xffffffff);
    }

    private static void expect(int[] frame, int expected, String reason) {
        int got = GiftStock.inspect(frame, W, H);
        if (got != expected) throw new AssertionError(reason + ": expected " + expected + ", got " + got);
    }

    public static void main(String[] args) {
        int[] a = new int[W * H];
        expect(null, -1, "missing frame");
        expect(new int[32], -1, "truncated frame");
        expect(a, -1, "black screen");
        Arrays.fill(a, 0xff5cdaef);
        expect(a, -1, "flat blue screen");
        gradient(a);
        box(a, 45, 770, 990, 80, 0xff222222);
        expect(a, 0, "empty with toolbar");
        a[705 * W + 717] = 0xff000000;
        expect(a, -1, "unexpected pixel");
        gradient(a);
        bowAndBox(a, 800);
        postcard(a, 800);
        expect(a, -1, "second slot without first");
        gradient(a);
        bowAndBox(a, 280);
        expect(a, -1, "first bow without postcard");
        postcard(a, 280);
        expect(a, 1, "last gift");
        postcard(a, 800);
        expect(a, -1, "postcard without second bow");
        bowAndBox(a, 800);
        expect(a, 2, "both gifts visible");
        System.out.println("GiftStockTest OK");
    }
}
