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
import java.util.Collections;
import java.util.EnumSet;
import kr.local.giftloop.Flow.Action;
import kr.local.giftloop.Flow.Mark;
import static kr.local.giftloop.Flow.Mark.*;

/** Synthetic local typography only. No game screenshots or Android runtime. */
public final class NoticeTest {
    private static final int W = 1080, H = 2400, BUTTON = 1420, CANCEL = 1580;
    private static final Color INK = new Color(0x254646), GREEN = new Color(0x27b78c);
    private static int checks, failures;

    private static void check(boolean valid, String reason) {
        checks++;
        if (!valid) {
            failures++;
            System.err.println("NoticeTest: " + reason);
        }
    }

    private static void classify(Mark kind, String... text) {
        for (String line : text) {
            Mark actual = Notice.classify(line);
            check(actual == kind, line + " expected " + kind + ", got " + actual);
        }
    }

    private static void keywords() {
        classify(DAILY, "오늘 열 수 있는 선물의 최대 수량에 도달했습니다.",
                "하루 선물 열기 한도 초과", "오늘 선물을 모두 열었습니다.",
                "일일 선물 열기 한도에 도달했습니다.", "금일 선물을 더 이상 열 수 없습니다.");
        classify(FULL, "도구 가방이 가득 찼습니다.", "도구 백에 공간이 부족합니다.",
                "가방이 꽉 찼습니다.", "도구 가방의 공간이 없습니다.");
        classify(EMPTY, "보낼 선물이 없습니다.", "가지고 있는 선물이 없습니다.", "보유 중인 선물이 없습니다.");
        classify(null, "", "선물 열기", "오늘 선물을 받았습니다!", "선물을 보낼까요?",
                "프렌드 신청이 한도에 도달했습니다.", "포켓몬 박스가 가득 찼습니다.",
                "도구 가방을 업그레이드하세요.", "가방", "별의모래가 부족합니다.",
                "오늘은 선물을 더 이상 보낼 수 없습니다.", "취소", "확인", "계속 열기");
    }

    private static Font findFont() {
        for (String file : new String[]{"NotoSansKR-VF.ttf", "malgun.ttf"}) {
            File path = new File("C:/Windows/Fonts", file);
            if (!path.isFile()) continue;
            try {
                Font f = Font.createFont(Font.TRUETYPE_FONT, path);
                if (f.canDisplayUpTo(Notice.LETTERS) < 0) {
                    // The Windows variable font defaults to very thin strokes in AWT.
                    return file.startsWith("Noto") ? f.deriveFont(Font.BOLD) : f;
                }
            } catch (java.io.IOException | java.awt.FontFormatException ignored) { }
        }
        for (Font f : GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts()) {
            if (f.canDisplayUpTo(Notice.LETTERS) < 0) return f;
        }
        return null;
    }

    private static void line(Graphics2D g, Font face, int size, String text, Color color, int x, int y) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(face.deriveFont((float)size));
        FontMetrics metrics = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, x - metrics.stringWidth(text) / 2,
                y + (metrics.getAscent() - metrics.getDescent()) / 2);
    }

    private static int[] pixels(BufferedImage image) {
        return ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
    }

    private static Notice train(Font font) {
        Notice detector = new Notice();
        BufferedImage tile = new BufferedImage(90, 90, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = tile.createGraphics();
        for (int size : new int[]{38, 56}) {
            for (char c : Notice.LETTERS.toCharArray()) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, 90, 90);
                line(g, font, size, String.valueOf(c), INK, 45, 45);
                detector.learn(c, pixels(tile), 90, 90);
            }
        }
        g.dispose();
        return detector;
    }

    private static int[] dialog(Font face, int size, String label, boolean cancel, String... lines) {
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(INK);
        g.fillRect(0, 0, W, H);
        g.setColor(Color.WHITE);
        g.fillRect(56, 760, W - 112, 950);
        for (int i = 0; i < lines.length; i++) {
            line(g, face, size, lines[i], INK, W / 2, 990 + 66 * i);
        }
        if (label != null) {
            g.setColor(GREEN);
            g.fillRect(230, BUTTON - 60, W - 460, 120);
            line(g, face, size, label, Color.WHITE, W / 2, BUTTON);
        }
        if (cancel) line(g, face, size, "취소", INK, W / 2, CANCEL);
        g.dispose();
        return pixels(image);
    }

    private static int[] banner(Font face, String text) {
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(INK);
        g.fillRect(0, 0, W, H);
        g.setColor(new Color(0xe24550));
        g.fillRect(0, 90, W, 148);
        line(g, face, 39, text, Color.WHITE, W / 2, 164);
        g.dispose();
        return pixels(image);
    }

    private static Notice read(Notice detector, int[] frame, String test, Mark kind, int ack, int allow) {
        Notice n = detector.read(frame, W, H);
        String detail = test + " got " + n.kind + " ack=" + n.ackY + " continue=" + n.continueY;
        check(n.kind == kind, detail + ", expected " + kind);
        check(ack == 0 ? n.ackY == 0 : Math.abs(n.ackY - ack) <= 12, detail + ", expected ack " + ack);
        check(allow == 0 ? n.continueY == 0 : Math.abs(n.continueY - allow) <= 12,
                detail + ", expected continue " + allow);
        return n;
    }

    private static void step(Flow f, Action expected, Notice n, Mark... other) {
        EnumSet<Mark> seen = EnumSet.noneOf(Mark.class);
        Collections.addAll(seen, other);
        if (n.kind != null) seen.add(n.kind);
        if (n.ackY != 0) seen.add(ACK);
        if (n.continueY != 0) seen.add(CONTINUE_FULL);
        Action actual = f.step(seen, false);
        check(actual == expected, seen + " expected " + expected + ", got " + actual);
    }

    private static void dismiss(Notice warning) {
        Flow f = new Flow(0, 0, 0, false, true, true, false);
        step(f, Action.FIRST, Notice.NONE, LIST, LOW);
        step(f, Action.OPEN, Notice.NONE, OPEN);
        step(f, Action.ACK, warning, OPEN);
        step(f, Action.WAIT, warning, OPEN);
        step(f, Action.DISMISS, Notice.NONE, OPEN);
        step(f, Action.CLOSE, Notice.NONE, PROFILE);
        step(f, Action.FIRST, Notice.NONE, LIST, AZ);
        check(!f.opening() && f.opened() == 0, "rejected opening was credited");
    }

    private static void visual(Font face) {
        Notice detector = train(face);
        int[] panel = dialog(face, 40, "계속 열기", true, "도구 가방이 가득 찼습니다.");
        check(!Notice.banner(panel, W, H), "white panel classified as red banner");
        Notice full = read(detector, panel, "full panel", FULL, CANCEL, BUTTON);
        Notice daily = read(detector, dialog(face, 38, "확인", false,
                "오늘 열 수 있는 선물의", "최대 수량에 도달했습니다."), "daily panel", DAILY, BUTTON, 0);
        dismiss(full);
        dismiss(daily);
        Flow optIn = new Flow(1, 1, 0, false, false, false, true);
        step(optIn, Action.FIRST, Notice.NONE, LIST, LOW);
        step(optIn, Action.CONTINUE_FULL, full);
        step(optIn, Action.WAIT, full);
        step(optIn, Action.CLOSE, Notice.NONE, PROFILE);
        check(optIn.opened() == 1, "explicit opt-in did not yield one confirmed opening");

        int[] red = banner(face, "오늘 선물을 모두 열었습니다.");
        check(Notice.banner(red, W, H), "missed red banner");
        Notice transientDaily = read(detector, red, "daily banner", DAILY, 0, 0);
        Flow limit = new Flow(1, 1, 0);
        step(limit, Action.FIRST, Notice.NONE, LIST, LOW);
        step(limit, Action.WAIT, transientDaily, OPEN);
        step(limit, Action.DISMISS, Notice.NONE, OPEN);
        step(limit, Action.CLOSE, Notice.NONE, PROFILE);
        check(limit.opened() == 0, "banner was credited");

        Notice empty = read(detector, banner(face, "보낼 선물이 없습니다."), "empty banner", EMPTY, 0, 0);
        Flow stock = new Flow(1, 0, 1);
        step(stock, Action.FIRST, Notice.NONE, LIST, AZ);
        step(stock, Action.ACTIVE, Notice.NONE, PROFILE, ACTIVE);
        step(stock, Action.DONE, empty, BAG);
        check(stock.sent() == 0, "empty stock credited");
        read(detector, banner(face, "선물을 받았습니다."), "unrelated banner", null, 0, 0);
        read(detector, dialog(face, 44, "확인", false, "도구 가방이 가득 찼습니다."),
                "generic confirmation cannot authorize opening", FULL, 0, 0);
        int[] close=dialog(face, 40, "열기", false, "도구 가방이 가득 찼습니다.");
        for(int dy=-60;dy<=60;dy++)for(int dx=-60;dx<=60;dx++){
            double r=Math.hypot(dx,dy);
            if(r>59)continue;
            boolean stroke=Math.abs(r-48)<2 || (r<21 && Math.abs(Math.abs(dx)-Math.abs(dy))<3);
            close[(1810+dy)*W+540+dx]=stroke?0xff63e0c3:0xff1c8594;
        }
        read(detector,close,"circular cancel",FULL,1810,BUTTON);
        for(int dy=-20;dy<=20;dy++)for(int dx=-20;dx<=20;dx++)
            close[(1810+dy)*W+540+dx]=0xff1c8594;
        read(detector,close,"plain circle is not cancel",FULL,0,BUTTON);
        read(detector, dialog(face, 40, "열기", true, "선물을 열까요?"),
                "ordinary gift", null, 0, 0);
        read(detector, dialog(face, 40, "열기", false, "오늘 선물을 모두 열었습니다."),
                "daily must not authorize opening", DAILY, 0, 0);
    }

    public static void main(String[] args) {
        keywords();
        Notice d = new Notice();
        check(d.read(null, W, H) == Notice.NONE, "null input");
        check(d.read(new int[20], W, H) == Notice.NONE, "truncated frame");
        check(d.read(new int[20], 4, 5) == Notice.NONE, "wrong dimensions");
        Font face = findFont();
        if (face != null) {
            System.out.println("NoticeTest font: " + face.getFontName());
            visual(face);
        } else {
            System.out.println("NoticeTest: synthetic rendering skipped (no Korean font)");
        }
        if (failures > 0) throw new AssertionError(failures + " of " + checks + " checks failed");
        System.out.println("NoticeTest OK (" + checks + " checks)");
    }
}
