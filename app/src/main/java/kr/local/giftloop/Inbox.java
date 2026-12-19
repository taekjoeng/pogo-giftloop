package kr.local.giftloop;

import java.util.Arrays;

/** Geometry in units of a 1080-pixel-wide display. Use only on a verified list. */
public final class Inbox {
    private Inbox() {}

    private static boolean valid(int[] a, int w, int h) {
        return a != null && w >= 240 && w <= 32768 && h >= w && h <= 32768 && a.length >= w * h;
    }

    private static int px(int unit, int w) {
        return (int) (((long) unit * w + 540) / 1080);
    }

    /** Center of the first visible received-gift icon, or zero. */
    public static int giftY(int[] a, int w, int h) {
        int[] centers = giftCenters(a, w, h);
        return centers.length == 0 ? 0 : centers[0];
    }

    /** All distinct visible gift icons, ordered from top to bottom. */
    static int[] giftCenters(int[] a, int w, int h) {
        if (!valid(a, w, h)) return new int[0];
        final int first = 340, last = h * 1080 / w - 210;
        final int radius = 18; // +/-72 at four pixels per row
        final int rows = (last - first) / 4 + 1 + 2 * radius;
        int[] pink = new int[rows], yellow = new int[rows], stripe = new int[rows];
        for (int i = 0; i < rows; i++) {
            int offset = px(first + (i - radius) * 4, w) * w;
            for (int x = 354; x <= 430; x += 6) {
                int p = a[offset + px(x, w)];
                int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                if (r > 170 && b > 115 && g < 70) {
                    pink[i]++;
                    if (x >= 372 && x <= 408) stripe[i]++;
                } else if (r > 178 && g > 127 && b < 150 && g - b > 48 && r + 12 >= g) {
                    yellow[i]++;
                }
            }
        }
        final int refine = 26;
        int[] centers = new int[(rows + refine - 1) / refine];
        int count = 0, best = 0, refineEnd = 0;
        for (int i = radius; i < rows - radius; i++) {
            int bow = 0, total = 0, box = 0, band = 0, bandRows = 0;
            int top = radius, bottom = -radius;
            for (int j = -radius; j <= radius; j++) {
                int k = i + j;
                total += pink[k];
                if (j < 0) bow += pink[k];
                if (j >= 0) {
                    box += yellow[k];
                    if (j >= 3 && stripe[k] > 0 && pink[k] <= 7) {
                        band += stripe[k];
                        bandRows++;
                    }
                }
                if (pink[k] >= 2 || (j >= 0 && yellow[k] >= 3)) {
                    top = Math.min(top, j);
                    bottom = j;
                }
            }
            // Reject isolated magenta decorations and broad solid-color areas.
            if (total < 65 || bow < 35 || top > -8 || bottom < 8 || bottom - top < 21) continue;
            if (box < 22 && !(box >= 6 && band >= 17 && bandRows >= 7)) continue;
            int center = first + (i - radius) * 4 + 2 * (top + bottom);
            if (center < first || center > last) continue;
            int score = total + bow + box * 2 + band - 4 * Math.abs(top + bottom);
            if (i >= refineEnd) {
                // Keep the original refinement window per icon. A trailing
                // partial match of the same bow is not another gift.
                if (count > 0 && center - centers[count - 1] < 148) continue;
                refineEnd = i + refine;
                centers[count++] = center;
                best = score;
            } else if (score > best) {
                best = score;
                centers[count - 1] = center;
            }
        }
        for (int i = 0; i < count; i++) centers[i] = px(centers[i], w);
        return Arrays.copyOf(centers, count);
    }

    /** Transient page comparison key. Ignore the avatar, gift and right-hand time columns. */
    public static long page(int[] a, int w, int h) {
        if (!valid(a, w, h)) return 0;
        long key = 0xcbf29ce484222325L;
        int last = h * 1080 / w - 300;
        for (int y = 330; y < last; y += 4) {
            int row = px(y, w) * w;
            int above = px(y - 4, w) * w, below = px(y + 4, w) * w;
            int separator = 0;
            long ink = 0;
            for (int x = 480; x <= 650; x += 4) {
                int col = px(x, w);
                int p = a[row + col];
                int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                ink = (ink << 1) | (r < 145 && g < 165 && g >= r && b >= r ? 1 : 0);
                if ((a[above + col] >> 8 & 255) > g + 9
                        && (a[below + col] >> 8 & 255) > g + 9) separator++;
            }
            if (separator >= 36) ink |= 1L << 48;
            key = (key ^ ink) * 0x100000001b3L;
        }
        return key;
    }
}
