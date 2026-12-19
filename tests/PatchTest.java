package kr.local.giftloop;

import java.util.Arrays;

/** Run with java kr.local.giftloop.PatchTest. No Android framework required. */
public final class PatchTest {
    private static final int W = 256, H = 144;
    private static final int ACTIVE = 0xff229476, GRAY = 0xff717171;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static void rejects(Runnable call, String label) {
        try {
            call.run();
            throw new AssertionError(label);
        } catch (IllegalArgumentException expected) {
            // Expected on a bad capture or corrupt stored template.
        }
    }

    private static void fill(int[] frame, int x, int y, int w, int h, int color) {
        for (int j = y; j < y + h; j++)
            Arrays.fill(frame, j * W + x, j * W + x + w, color);
    }

    // Two synthetic buttons have the same outline but different glyphs.
    private static int[] frame(int dx, int dy, int button, int bias, boolean alternate) {
        int[] a = new int[W * H];
        int shift = bias * 0x010101;
        Arrays.fill(a, 0xff203948 + shift);
        fill(a, dx + 45, dy + 43, 166, 58, button + shift);
        int ink = 0xffeeeeee + shift;
        for (int i = 0; i < 3; i++) {
            int x = dx + 82 + i * 34, y = dy + 60;
            fill(a, x, y, 19, 4, ink);
            fill(a, x, y + 20, 19, 4, ink);
            fill(a, x, y, 4, 24, ink);
            if (i == 1 && alternate) fill(a, x, y + 10, 19, 4, ink);
            else fill(a, x + 15, y, 4, 24, ink);
        }
        return a;
    }

    public static void main(String[] args) {
        int[] a = frame(0, 0, ACTIVE, 0, false);
        Patch p = Patch.learn(a, W, H, 128, 72, 178, 66);
        check(p.score(a, W, H) == 1, "identical frame");
        check(p.matches(frame(2, -2, ACTIVE, 9, false), W, H), "shift and brightness");
        check(p.matches(frame(-1, 1, ACTIVE, -10, false), W, H), "darkening");
        check(!p.matches(frame(7, 0, ACTIVE, 0, false), W, H), "position moved");
        check(!p.matches(frame(0, 0, ACTIVE, 0, true), W, H), "different glyph");
        check(!p.matches(frame(0, 0, GRAY, 0, false), W, H), "disabled color");
        check(!p.matches(frame(0, 0, ACTIVE, -30, false), W, H), "dark dialog layer");
        check(!p.matches(a, H, W), "rotation");
        check(!p.matches(null, W, H), "null frame");
        check(!p.matches(new int[10], W, H), "truncated frame");
        check(!p.matches(new int[W * H], W, H), "blank frame");
        check(Patch.learn(a, W, H, W / 2, H / 2, W, H).matches(a, W, H), "edge bounds");
        rejects(() -> Patch.learn(a, W, H, 3, 3, 12, 12), "out of bounds");
        rejects(() -> Patch.learn(a, W, H, 128, 72, 4, 4), "too small");
        rejects(() -> Patch.learn(new int[W * H], W, H, 128, 72, 80, 60), "flat");
        rejects(() -> Patch.learn(new int[4], W, H, 128, 72, 80, 60), "truncated capture");

        String saved = p.encode();
        check(saved.length() <= 7212, "bounded template");
        Arrays.fill(a, 0xff112233);
        Patch restored = Patch.decode(saved);
        check(restored.encode().equals(saved), "stable encoding");
        check(restored.score(frame(0, 0, ACTIVE, 0, false), W, H) == 1, "round trip");
        check(!restored.matches(a, W, H), "no retained input frame");
        String broken = saved.substring(0, 90) + (saved.charAt(90) == 'A' ? 'B' : 'A')
                + saved.substring(91);
        rejects(() -> Patch.decode(broken), "bad checksum");
        rejects(() -> Patch.decode("bad data"), "invalid Base64");
        rejects(() -> Patch.decode(null), "null record");
        rejects(() -> Patch.decode(""), "empty record");
        System.out.println("PatchTest OK");
    }
}
