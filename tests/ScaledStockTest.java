package kr.local.giftloop;

import java.util.Arrays;

/** Synthetic native-resolution gift and sticker grids with independently shifted headers. */
public final class ScaledStockTest {
    private static final int WHITE = 0xffffffff, TEAL = 0xff44696c, PINK = 0xfff878b8;
    private final int w, h, tab, title;
    private final int[] frame;

    private ScaledStockTest(int width, int height, int shift) {
        w = width;
        h = height;
        frame = new int[w * h];
        title = px(269) + shift;
        tab = h - px(984) - shift;
    }

    private int px(int n) { return Math.round(n * w / 1080f); }
    private int unit(int n) { return Math.round(n * 1080f / w); }

    private void check(int expected, int got) {
        if (expected != got)
            throw new AssertionError(w + "x" + h + " expected " + expected + ", got " + got);
    }

    private void badge(int cx, int offsetY, int ink, boolean twoDigits) {
        for (int y = tab + px(offsetY - 15); y <= tab + px(offsetY + 16); y++) {
            int dy = unit(y - tab) - offsetY;
            for (int x = px(cx - 26); x <= px(cx + 40); x++) {
                int dx = unit(x) - cx;
                boolean cross = Math.abs(dy - 5) <= 9
                        && Math.abs(Math.abs(dx + 13) - Math.abs(dy - 5)) <= 2;
                boolean digit = dy >= -13 && dy <= 15 && (Math.abs(dx - 12) <= 2
                        || (twoDigits && Math.abs(dx - 36) <= 2));
                if (cross || digit) frame[y * w + x] = ink;
            }
        }
    }

    private void stickers() {
        Arrays.fill(frame, WHITE);
        badge(101, 294, 0xff93b1ae, false); // faded unavailable item
        badge(356, 806, PINK, true);        // third row
        check(-1, StickerStock.choose(frame, w, h, tab));
        badge(610, 294, TEAL, false);
        check(2, StickerStock.choose(frame, w, h, tab));
        badge(866, 550, TEAL, true);
        check(7, StickerStock.choose(frame, w, h, tab));
        badge(356, 550, PINK, true);
        check(5, StickerStock.choose(frame, w, h, tab));
        check(-1, StickerStock.choose(frame, w, h, tab + px(40)));
        check(-1, StickerStock.choose(frame, w, h, 0));
        check(-1, StickerStock.choose(frame, w, h, Integer.MAX_VALUE));
        check(-1, StickerStock.choose(new int[8], w, h, tab));
        check(tab + px(219), StickerStock.y(2, w, h, tab));
        check(tab + px(475), StickerStock.y(5, w, h, tab));
        check(px(414), StickerStock.x(5, w));
    }

    private void gift(int cx, boolean paper) {
        for (int y = title + px(210); y < title + px(495); y++) {
            int v = unit(y - title) + 269;
            if (v >= 505 && v < 555)
                Arrays.fill(frame, y * w + px(cx - 44), y * w + px(cx + 44), 0xffee1698);
            if (v >= 561 && v < 615)
                Arrays.fill(frame, y * w + px(cx - 45), y * w + px(cx + 45), 0xffffd038);
            if (paper && v >= 635 && v < 761)
                Arrays.fill(frame, y * w + px(cx - 212), y * w + px(cx + 212), WHITE);
        }
    }

    private void gifts() {
        Arrays.fill(frame, 0xff5cdaef);
        check(-1, GiftStock.inspect(frame, w, h, title));
        for (int y = title + px(181); y < title + px(501); y++) {
            int d = unit(y - title) - 181;
            int p = 0xff000000 | ((80 + d / 12) << 16) | ((214 + d / 36) << 8) | (248 - d / 24);
            Arrays.fill(frame, y * w, (y + 1) * w, p);
        }
        check(0, GiftStock.inspect(frame, w, h, title));
        gift(280, false);
        check(-1, GiftStock.inspect(frame, w, h, title));
        gift(280, true);
        check(1, GiftStock.inspect(frame, w, h, title));
        gift(800, true);
        check(2, GiftStock.inspect(frame, w, h, title));
        check(-1, GiftStock.inspect(frame, w, h, title + px(130)));
        check(-1, GiftStock.inspect(frame, w, h, 0));
        check(-1, GiftStock.inspect(frame, w, h, Integer.MAX_VALUE));
        check(-1, GiftStock.inspect(null, w, h, title));
    }

    public static void main(String[] args) {
        int[][] screens = {{720,1280,7}, {720,1600,0}, {900,1950,-8}, {1080,2340,19},
                {1080,2400,0}, {1170,2532,22}, {1440,3200,-19}, {1800,4200,13}};
        for (int[] size : screens) {
            ScaledStockTest test = new ScaledStockTest(size[0], size[1], size[2]);
            test.stickers();
            test.gifts();
        }
        System.out.println("ScaledStockTest OK");
    }
}
