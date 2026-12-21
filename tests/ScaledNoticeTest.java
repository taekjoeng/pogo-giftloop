package kr.local.giftloop;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import kr.local.giftloop.Flow.Mark;

/** Synthetic phone frames, drawn directly at each screen's native resolution. */
public final class ScaledNoticeTest {
    private static final Color INK = new Color(0x254646), GREEN = new Color(0x27b78c);
    private static int checks;
    private static Font face;
    private static final Notice detector = new Notice();

    private static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError(msg);
    }

    private static Font koreanFont() throws Exception {
        File font = new File("C:/Windows/Fonts/NotoSansKR-VF.ttf");
        if (font.isFile()) return Font.createFont(Font.TRUETYPE_FONT, font).deriveFont(Font.BOLD);
        for (Font f : GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts()) {
            if (f.canDisplayUpTo(Notice.LETTERS) < 0) return f;
        }
        return null;
    }

    private static void write(Graphics2D g, int x, int y, int size, Color ink, String text) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(ink);
        g.setFont(face.deriveFont((float) size));
        FontMetrics m = g.getFontMetrics();
        g.drawString(text, x - m.stringWidth(text) / 2, y + (m.getAscent() - m.getDescent()) / 2);
    }

    private static int[] data(BufferedImage image) {
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    private static void train() {
        BufferedImage tile = new BufferedImage(90, 90, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = tile.createGraphics();
        for (int size : new int[]{38, 56}) {
            for (char c : Notice.LETTERS.toCharArray()) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, 90, 90);
                write(g, 45, 45, size, INK, String.valueOf(c));
                detector.learn(c, data(tile), 90, 90);
            }
        }
        g.dispose();
    }

    private static void circle(int[] frame, int w, int centerY, float unit, boolean cross) {
        int radius = Math.round(60 * unit);
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                double r = Math.hypot(dx, dy) / unit;
                if (r > 59) continue;
                boolean stroke = cross && r < 21 && Math.abs(Math.abs(dx) - Math.abs(dy)) < 3 * unit;
                frame[(centerY + dy) * w + w / 2 + dx] = stroke || Math.abs(r - 48) < 2 ? 0xff63e0c3 : 0xff1c8594;
            }
        }
    }

    private static void verify(int w, int h) {
        float unit = w / 1080f;
        String resolution = w + "x" + h;
        int cx = w / 2, cy = h / 2, size = Math.round(40 * unit);
        int action = cy + Math.round(220 * unit), cancel = cy + Math.round(380 * unit);
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        int[] frame = data(image);
        g.setColor(INK);
        g.fillRect(0, 0, w, h);
        g.setColor(Color.WHITE);
        g.fillRect(w / 20, cy - Math.round(440 * unit), w * 9 / 10, Math.round(950 * unit));
        write(g, cx, cy - Math.round(210 * unit), size, INK, "도구 가방이 가득 찼습니다.");
        g.setColor(GREEN);
        g.fillRect(w / 5, action - Math.round(60 * unit), w * 3 / 5, Math.round(120 * unit));
        write(g, cx, action, size, Color.WHITE, "열기");
        write(g, cx, cancel, size, INK, "취소");
        Notice full = detector.read(frame, w, h);
        check(!Notice.banner(frame, w, h), resolution + " false red banner");
        check(full.kind == Mark.FULL, resolution + " expected full bag, got " + full.kind);
        check(Math.abs(full.ackY - cancel) <= size / 3, resolution + " wrong cancel Y " + full.ackY);
        check(Math.abs(full.continueY - action) <= size / 3, resolution + " wrong open Y " + full.continueY);
        g.setColor(GREEN);
        g.fillRect(w / 5, action - Math.round(60 * unit), w * 3 / 5, Math.round(120 * unit));
        write(g, cx, action, size, Color.WHITE, "확인");
        g.setColor(Color.WHITE);
        g.fillRect(w / 5, cancel - size, w * 3 / 5, 2 * size);
        Notice generic = detector.read(frame, w, h);
        check(generic.kind == Mark.FULL && generic.continueY == 0 && generic.ackY == 0,
                resolution + " generic confirmation treated as a target");

        g.setColor(Color.WHITE);
        g.fillRect(w / 20, cy - Math.round(440 * unit), w * 9 / 10, Math.round(950 * unit));
        write(g, cx, cy - Math.round(210 * unit), size, INK, "오늘 열 수 있는 선물의");
        write(g, cx, cy - Math.round(144 * unit), size, INK, "최대 수량에 도달했습니다.");
        int close = h - Math.round(180 * unit);
        circle(frame, w, close, unit, false);
        Notice daily = detector.read(frame, w, h);
        check(daily.kind == Mark.DAILY, resolution + " expected daily, got " + daily.kind);
        check(daily.ackY == 0 && daily.continueY == 0, resolution + " plain circle clickable");
        circle(frame, w, close, unit, true);
        daily = detector.read(frame, w, h);
        check(Math.abs(daily.ackY - close) <= Math.round(4 * unit) && daily.continueY == 0,
                resolution + " wrong cross Y " + daily.ackY);

        // Reuse the detector but move the dialog and its close button independently.
        int movedAction = action - Math.round(140 * unit), movedClose = cy + Math.round(490 * unit);
        g.setColor(INK);
        g.fillRect(0, 0, w, h);
        g.setColor(Color.WHITE);
        g.fillRect(w / 20, cy - Math.round(580 * unit), w * 9 / 10, Math.round(950 * unit));
        write(g, cx, cy - Math.round(350 * unit), size, INK, "도구 가방이 가득 찼습니다.");
        g.setColor(GREEN);
        g.fillRect(w / 5, movedAction - Math.round(60 * unit), w * 3 / 5, Math.round(120 * unit));
        write(g, cx, movedAction, size, Color.WHITE, "열기");
        circle(frame, w, movedClose, unit, true);
        Notice moved = detector.read(frame, w, h);
        check(moved.kind == Mark.FULL && Math.abs(moved.continueY - movedAction) <= size / 3,
                resolution + " stale open position");
        check(Math.abs(moved.ackY - movedClose) <= Math.round(4 * unit), resolution + " stale close position");

        // A matching button or cross alone cannot make unrelated text actionable.
        for (String text : new String[]{"보낼 선물이 없습니다.", "오늘 선물을 받았습니다."}) {
            g.setColor(Color.WHITE);
            g.fillRect(w / 20, cy - Math.round(580 * unit), w * 9 / 10, Math.round(580 * unit));
            write(g, cx, cy - Math.round(120 * unit), size, INK, text);
            Notice result = detector.read(frame, w, h);
            check(result.kind == (text.startsWith("보낼") ? Mark.EMPTY : null),
                    resolution + " " + text + " got " + result.kind);
            check(result.ackY == 0 && result.continueY == 0, resolution + " stale target on " + text);
        }

        g.setColor(INK);
        g.fillRect(0, 0, w, h);
        for (String text : new String[]{"오늘 선물을 모두 열었습니다.", "오늘 선물을 받았습니다."}) {
            g.setColor(new Color(0xe24550));
            g.fillRect(0, Math.round(90 * unit), w, Math.round(148 * unit));
            write(g, cx, Math.round(164 * unit), size, Color.WHITE, text);
            check(Notice.banner(frame, w, h), resolution + " missing red banner");
            Notice banner = detector.read(frame, w, h);
            check(banner.kind == (text.contains("모두") ? Mark.DAILY : null),
                    resolution + " " + text + " got " + banner.kind);
            check(banner.ackY == 0 && banner.continueY == 0, resolution + " button on a banner");
        }
        g.dispose();
    }

    public static void main(String[] args) throws Exception {
        for (int[] dim : new int[][]{{720, 1280}, {2400, 1080}, {1080, 1080}, {1, 1}, {1080, Integer.MAX_VALUE}}) {
            int[] bad = new int[512];
            check(detector.read(bad, dim[0], dim[1]) == Notice.NONE, "invalid dimensions");
            check(!Notice.banner(bad, dim[0], dim[1]), "invalid banner");
        }
        face = koreanFont();
        if (face == null) {
            System.out.println("ScaledNoticeTest: synthetic rendering skipped (no Korean font)");
            return;
        }
        train();
        for (int[] dim : new int[][]{{1080, 2400}, {720, 1280}, {720, 1600}, {1080, 2340}, {1080, 2520},
                {1152, 2400}, {1200, 2640}, {1290, 2796}, {1440, 3120}, {1800, 4000}}) verify(dim[0], dim[1]);
        verify(1080, 2400); // Return to a previously tested resolution without retraining.
        System.out.println("ScaledNoticeTest OK (" + checks + " checks)");
    }
}
