package kr.local.giftloop;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Optional argument: a local verified Pokémon-tab reference with ×25 at index 5. */
public final class StickerStockTest {
    private static final int W = 1080, H = 2400;
    private static final int TEAL = 0xff44696c, PALE = 0xff93b1ae, PINK = 0xfff878b8;

    private static void badge(int[] a, int x, int y, int color, boolean two) {
        for (int d = -9; d <= 9; d++) {
            int center = W * (y + 5 + d) + x - 13;
            for (int s = -2; s <= 2; s++) {
                a[center + d + s] = color;
                a[center - d + s] = color;
            }
        }
        for (int d = -13; d <= 15; d++) {
            int row = W * (y + d) + x;
            Arrays.fill(a, row + 10, row + 15, color);
            if (two) Arrays.fill(a, row + 34, row + 39, color);
        }
    }

    private static void expect(int wanted, int got) {
        if (wanted != got) throw new AssertionError("Expected " + wanted + ", got " + got);
    }

    public static void main(String[] args) throws Exception {
        int[] a = new int[W * H];
        Arrays.fill(a, 0xffffffff);
        expect(-1, StickerStock.choose(null, W, H));
        expect(-1, StickerStock.choose(new int[10], W, H));
        expect(-1, StickerStock.choose(a, W, H));
        badge(a, 101, 1710, PALE, false);
        badge(a, 101, 2222, PINK, true); // below the grid
        expect(-1, StickerStock.choose(a, W, H));
        badge(a, 356, 1710, TEAL, false);
        expect(1, StickerStock.choose(a, W, H));
        badge(a, 610, 1710, TEAL, true);
        expect(2, StickerStock.choose(a, W, H));
        badge(a, 356, 1966, PINK, true);
        expect(5, StickerStock.choose(a, W, H));
        expect(414, StickerStock.x(5, W));
        expect(1891, StickerStock.y(5, H));
        expect(461, StickerStock.x(7, W / 2));
        expect(818, StickerStock.y(0, H / 2));
        if (args.length == 1) {
            BufferedImage ref = ImageIO.read(new File(args[0]));
            expect(W, ref.getWidth());
            expect(H, ref.getHeight());
            ref.getRGB(0, 0, W, H, a, 0, W);
            expect(5, StickerStock.choose(a, W, H));
        }
        System.out.println("StickerStockTest OK");
    }
}
