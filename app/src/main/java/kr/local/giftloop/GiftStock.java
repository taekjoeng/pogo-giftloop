package kr.local.giftloop;

/** Inspect only a stable gift chooser with its title already verified. */
public final class GiftStock {
    private static final int TITLE = 269;
    private GiftStock() {}

    private static int x(int n, int w) { return (n * w + 540) / 1080; }
    private static int y(int n, int w, int h, int bagY) {
        return bagY == 0 ? (n * h + 1200) / 2400 : bagY + x(n - TITLE, w);
    }

    /** -1 for an ambiguous layout, 0 for empty, 1 for last gift, 2 for at least two. */
    public static int inspect(int[] a, int w, int h) {
        return read(a, w, h, 0);
    }

    /** The first row is offset from the detected title by a width-scaled distance. */
    public static int inspect(int[] a, int w, int h, int bagY) {
        if (bagY <= 0 || bagY > h / 3 || w < 360 || w > 32768 || h < w || h > 32768
                || y(764, w, h, bagY) >= h) return -1;
        return read(a, w, h, bagY);
    }

    private static int read(int[] a, int w, int h, int bagY) {
        if (a == null || w < 360 || h < 800 || w > 32768 || h > 32768
                || a.length < w * h) return -1;
        int first = slot(a, w, h, bagY, 280), second = slot(a, w, h, bagY, 800);
        if (first < 0 || second < 0 || first < second) return -1;
        return first + second;
    }

    private static int slot(int[] a, int w, int h, int bagY, int center) {
        int left = 0, right = 0, yellow = 0, paper = 0;
        for (int v = 480; v <= 748; v += 4) {
            int row = y(v, w, h, bagY) * w;
            if (v <= 616) {
                for (int u = -68; u <= 68; u += 4) {
                    int p = a[row + x(center + u, w)];
                    int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                    if (v < 560 && r > 170 && g < 70 && b > 115) {
                        if (u < 0) left++;
                        else right++;
                    }
                    if (v >= 560 && r > 170 && g > 140 && b < 130 && g > b + 52) yellow++;
                }
            } else if (v >= 650) {
                // The left side contains a variable photo. Check the white paper on the right.
                for (int u = 40; u <= 190; u += 4) {
                    int p = a[row + x(center + u, w)];
                    if ((p >> 16 & 255) > 242 && (p >> 8 & 255) > 242 && (p & 255) > 242) paper++;
                }
            }
        }
        if (left >= 24 && right >= 24 && left + right >= 100 && yellow >= 72 && paper >= 400)
            return 1;
        return empty(a, w, h, bagY, center) ? 0 : -1;
    }

    // Missing artwork alone is inconclusive. Require uninterrupted blue-green
    // background across both the bow and postcard areas, above the toolbar.
    private static boolean empty(int[] a, int w, int h, int bagY, int center) {
        int x0 = x(center - 222, w), x1 = x(center + 222, w);
        int y0 = y(460, w, h, bagY), y1 = y(764, w, h, bagY);
        for (int j = y0; j <= y1; j++) {
            int row = j * w, ref = a[row + x0];
            int r = ref >> 16 & 255, g = ref >> 8 & 255, b = ref & 255;
            int t = (j - y0) * 100 / (y1 - y0);
            if (Math.abs(r - (80 + 25 * t / 100)) > 15
                    || Math.abs(g - (214 + 9 * t / 100)) > 11
                    || Math.abs(b - (248 - 13 * t / 100)) > 12) return false;
            for (int i = x0 + 1; i <= x1; i++) {
                int p = a[row + i];
                if (Math.abs((p >> 16 & 255) - r) > 8 || Math.abs((p >> 8 & 255) - g) > 8
                        || Math.abs((p & 255) - b) > 8) return false;
            }
        }
        int top = a[y0 * w + x0], bottom = a[y1 * w + x0];
        return (bottom >> 16 & 255) - (top >> 16 & 255) >= 8 && (top & 255) > (bottom & 255);
    }
}
