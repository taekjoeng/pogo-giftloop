package kr.local.giftloop;

/** Only for a verified, stationary Pokémon tab at the top of its sticker grid. */
public final class StickerStock {
    private static final int[] CENTERS = {158, 414, 668, 922};
    private static final int[] BADGES = {101, 356, 610, 866};
    private static final int UNDERLINE = 1416;

    private StickerStock() {}

    private static int scale(int n, int size, int base) {
        return (n * size + base / 2) / base;
    }

    public static int x(int index, int w) {
        if (index < 0 || index >= 8) throw new IllegalArgumentException("Invalid sticker");
        return scale(CENTERS[index % 4], w, 1080);
    }

    public static int y(int index, int h) {
        if (index < 0 || index >= 8) throw new IllegalArgumentException("Invalid sticker");
        return scale(index < 4 ? 1635 : 1891, h, 2400);
    }

    // The drawer moves with the bottom edge, but the four-column grid scales
    // with screen width. Anchor both badge detection and taps to the same tab.
    private static int rowY(int y, int w, int h, int pokemonY) {
        return pokemonY == 0 ? scale(y, h, 2400) : pokemonY + scale(y - UNDERLINE, w, 1080);
    }

    private static boolean validGrid(int w, int h, int pokemonY) {
        return w >= 360 && w <= 32768 && h >= w && h <= 32768
                && pokemonY >= h / 3 && pokemonY < h
                && rowY(1966 + 15, w, h, pokemonY) < h;
    }

    public static int y(int index, int w, int h, int pokemonY) {
        if (index < 0 || index >= 8 || !validGrid(w, h, pokemonY))
            throw new IllegalArgumentException("Invalid sticker or tab position");
        return rowY(index < 4 ? 1635 : 1891, w, h, pokemonY);
    }

    /** -1 means omit the sticker. Never look below the first two rows. */
    public static int choose(int[] a, int w, int h) {
        return read(a, w, h, 0);
    }

    /** pokemonY is the matched center of the selected tab's underline. */
    public static int choose(int[] a, int w, int h, int pokemonY) {
        return validGrid(w, h, pokemonY) ? read(a, w, h, pokemonY) : -1;
    }

    private static int read(int[] a, int w, int h, int pokemonY) {
        if (a == null || w < 360 || h < 800 || w > 32768 || h > 32768
                || a.length < w * h) return -1;
        int best = -1, rank = 0;
        for (int i = 0; i < 8; i++) {
            int cx = BADGES[i % 4], cy = i < 4 ? 1710 : 1966;
            if (badge(a, w, h, pokemonY, cx, cy, true) == 2) return i; // pink ×25
            int value = badge(a, w, h, pokemonY, cx, cy, false);
            if (value > rank) {
                best = i;
                rank = value;
            }
        }
        return best;
    }

    // Require an actual multiplication sign: the center, diagonal arms and
    // clear space on either side. Artwork and the faded zero label are ignored.
    private static int badge(int[] a, int w, int h, int pokemonY, int cx, int cy, boolean pink) {
        int arms = 0, middle = 0, sides = 0;
        int firstTop = 0, firstBottom = 0, lastTop = 0, lastBottom = 0;
        for (int dy = -13; dy <= 15; dy++) {
            int row = rowY(cy + dy, w, h, pokemonY) * w;
            for (int dx = -22; dx <= 43; dx++) {
                int p = a[row + scale(cx + dx, w, 1080)];
                int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                boolean ink = pink
                        ? r > 230 && g < 164 && b > 153 && b > g + 36
                        : r < 110 && g < 145 && b < 147 && g > r + 15 && Math.abs(g - b) < 20;
                if (!ink) continue;
                if (dx <= -4) {
                    int d = Math.abs(dx + 13);
                    if (Math.abs(dy - 5) <= 2) {
                        if (d <= 2) middle++;
                        if (d >= 6) sides++;
                    }
                    if (d >= 5 && Math.abs(Math.abs(dy - 5) - 7) <= 2)
                        arms |= 1 << ((dy > 5 ? 2 : 0) + (dx > -13 ? 1 : 0));
                } else if (dx >= 1 && dx <= 20) {
                    if (dy < 0) firstTop++;
                    else firstBottom++;
                } else if (dx >= 25) {
                    if (dy < 0) lastTop++;
                    else lastBottom++;
                }
            }
        }
        if (Integer.bitCount(arms) < 3 || middle < 12 || sides > 5
                || firstTop < 34 || firstBottom < 34) return 0;
        if (lastTop >= 34 && lastBottom >= 34) return 2;
        return 1;
    }
}
