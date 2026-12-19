package kr.local.giftloop;

import java.util.Collections;
import java.util.EnumSet;
import kr.local.giftloop.Flow.Mark;
import kr.local.giftloop.StickerFlow.Move;
import static kr.local.giftloop.Flow.Mark.*;
import static kr.local.giftloop.StickerFlow.Move.*;

/** Run as an ordinary Java main. No device or account required. */
public final class StickerFlowTest {
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static void expect(StickerFlow f, Move expected, int slot, Mark... marks) {
        EnumSet<Mark> seen = EnumSet.noneOf(Mark.class);
        Collections.addAll(seen, marks);
        Move actual = f.step(seen, slot);
        check(expected == actual, seen + ", slot " + slot + ": expected " + expected + ", got " + actual);
    }

    private static StickerFlow start() {
        StickerFlow f = new StickerFlow();
        expect(f, ADD, -2, SEND, STICKER);
        check(!f.attached(), "no initial sticker");
        return f;
    }

    private static void selection() {
        for (int slot = 0; slot < 8; slot++) {
            StickerFlow f = start();
            expect(f, WAIT, slot, SEND, STICKER);
            expect(f, WAIT, slot, DRAWER);
            expect(f, WAIT, slot, CATEGORY, POKEMON);
            expect(f, WAIT, slot, DRAWER, POKEMON);
            if (slot % 2 == 0) {
                expect(f, TAB, slot, DRAWER, CATEGORY);
                expect(f, WAIT, slot, DRAWER, CATEGORY);
            }
            expect(f, CHOOSE, slot, DRAWER, CATEGORY, POKEMON);
            expect(f, WAIT, slot, DRAWER, CATEGORY, POKEMON);
            expect(f, WAIT, -1, DRAWER, CATEGORY, POKEMON);
            expect(f, WAIT, slot, SEND, STICKER);
            expect(f, WAIT, slot, SEND);
            expect(f, WAIT, slot, APPLIED);
            check(!f.attached(), "missing confirmation");
            for (Mark blocker : new Mark[]{DRAWER, CATEGORY, POKEMON, OPEN, BAG, GIFT, LIST,
                    BY_NAME, BY_LEVEL, BY_AVAILABLE}) {
                expect(f, WAIT, slot, SEND, APPLIED, blocker);
            }
            expect(f, READY, slot, SEND, APPLIED);
            check(f.attached(), "confirmed");
            expect(f, STOP, slot, SEND, APPLIED);
            check(f.attached(), "result still available");
        }
    }

    private static void emptyStock() {
        StickerFlow f = start();
        expect(f, WAIT, -1, DRAWER);
        expect(f, TAB, -1, DRAWER, CATEGORY);
        expect(f, WAIT, -1, DRAWER, CATEGORY);
        expect(f, Move.CLOSE, -1, DRAWER, CATEGORY, POKEMON);
        expect(f, WAIT, -1, DRAWER, CATEGORY, POKEMON);
        expect(f, WAIT, -1, SEND, STICKER, DRAWER);
        expect(f, WAIT, -1, SEND);
        expect(f, WAIT, -1, STICKER);
        expect(f, WAIT, -1, SEND, APPLIED);
        expect(f, READY, -1, SEND, STICKER);
        check(!f.attached(), "empty inventory");
        expect(f, STOP, -1, SEND, STICKER);
    }

    private static void blocked() {
        StickerFlow f = new StickerFlow();
        expect(f, WAIT, 3);
        expect(f, WAIT, 3, STICKER);
        expect(f, WAIT, 3, SEND);
        expect(f, WAIT, 3, SEND, APPLIED);
        expect(f, WAIT, 3, SEND, STICKER, DRAWER);
        expect(f, WAIT, 3, DRAWER, CATEGORY, POKEMON);
        expect(f, ADD, 3, SEND, STICKER);
        expect(f, WAIT, 3, SEND, APPLIED);
        for (int slot : new int[]{-2, Integer.MIN_VALUE, 8, Integer.MAX_VALUE}) {
            expect(f, WAIT, slot, DRAWER, CATEGORY, POKEMON);
        }
        expect(f, WAIT, 4, DRAWER, CATEGORY);
        expect(f, CHOOSE, 4, DRAWER, CATEGORY, POKEMON);
        expect(f, STOP, 4, SEND, APPLIED, STICKER);
        expect(f, STOP, 4, SEND, APPLIED);
        check(!f.attached(), "conflicting confirmation");
        f = start();
        expect(f, STOP, 5, DRAWER, CATEGORY, POKEMON, LIMIT);
        expect(f, STOP, 5, DRAWER, CATEGORY, POKEMON);
    }

    public static void main(String[] args) {
        selection();
        emptyStock();
        blocked();
        System.out.println("StickerFlowTest OK (" + checks + " checks)");
    }
}
