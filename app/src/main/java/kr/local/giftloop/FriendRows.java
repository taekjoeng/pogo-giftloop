package kr.local.giftloop;

import java.util.Arrays;

/** Row geometry for the verified friend list, in 1080-wide display units. */
public final class FriendRows {
    private FriendRows() {}

    private static int px(int n, int w) {
        return (n * w + 540) / 1080;
    }

    private static boolean valid(int[] pixels, int w, int h) {
        return pixels != null && w >= 360 && w <= 32768 && h >= w && h <= 32768
                && pixels.length >= w * h;
    }

    private static boolean divider(int[] a, int w, int y) {
        int hits = 0;
        for (int x = 80; x <= 1000; x += 10) {
            int p = a[y * w + px(x, w)];
            int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
            if (r >= 185 && r <= 224 && g >= 201 && g <= 233
                    && g - r >= 6 && g - r <= 23 && Math.abs(g - b) <= 4) hits++;
        }
        return hits >= 62;
    }

    public static int[] avatars(int[] pixels, int w, int h) {
        if (!valid(pixels, w, h)) return new int[0];
        int min = px(360, w), max = h - px(140, w);
        int[] result = new int[h / px(250, w) + 2];
        int count = 0;
        for (int y = px(200, w); y < h; y++) {
            if (!divider(pixels, w, y)) continue;
            int start = y;
            while (y + 1 < h && divider(pixels, w, y + 1)) y++;
            if (y - start > px(6, w)) continue; // broad colored panels
            int line = (start + y) / 2;
            int above = line - px(196, w), below = line + px(149, w);
            // At the top the separator at 594 belongs to the search controls.
            boolean search = Math.abs(line - px(594, w)) <= px(4, w);
            if (!search && above > min && above <= max
                    && (count == 0 || above - result[count - 1] >= px(250, w)))
                result[count++] = above;
            if (below >= min && below <= max
                    && (count == 0 || below - result[count - 1] >= px(250, w)))
                result[count++] = below;
        }
        return Arrays.copyOf(result, count);
    }

    /** Require both the circular gray field and the narrow white arrow shaft. */
    public static boolean alreadySent(int[] pixels, int w, int h, int avatarCenterY) {
        if (!valid(pixels, w, h) || avatarCenterY < px(360, w)
                || avatarCenterY > h - px(140, w)) return false;
        int cy = avatarCenterY + px(49, w);
        int gray = 0, outside = 0, field = 0, rim = 0;
        for (int dy = -28; dy <= 28; dy += 2) {
            int row = (cy + px(dy + 28, w) - px(28, w)) * w;
            for (int dx = -28; dx <= 28; dx += 2) {
                int r2 = dx * dx + dy * dy;
                int p = pixels[row + px(224 + dx, w)];
                int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                boolean neutral = Math.abs(r - 172) <= 9 && Math.abs(g - r) <= 4
                        && Math.abs(b - r) <= 4;
                if (r2 <= 400 && Math.abs(dy) >= 8) {
                    field++;
                    if (neutral) gray++;
                } else if (r2 >= 676 && r2 <= 784) {
                    rim++;
                    if (neutral) outside++;
                }
            }
        }
        if (gray * 100 < field * 80 || outside * 100 > rim * 35) return false;
        for (int y = cy - px(3, w); y <= cy + px(3, w); y++) {
            int white = 0;
            for (int dx = -11; dx <= 9; dx++) {
                int p = pixels[y * w + px(224 + dx, w)];
                if ((p >> 16 & 255) >= 239 && (p >> 8 & 255) >= 239 && (p & 255) >= 239) white++;
            }
            if (white >= 18) return true;
        }
        return false;
    }
}
