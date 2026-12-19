package kr.local.giftloop;

import java.util.Collections;
import java.util.EnumSet;
import kr.local.giftloop.Flow.Action;
import kr.local.giftloop.Flow.Mark;
import static kr.local.giftloop.Flow.Mark.*;

/** Standalone tests. No Android runtime or assertion flags required. */
public final class FlowTest {
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static EnumSet<Mark> screen(Mark... marks) {
        EnumSet<Mark> seen = EnumSet.noneOf(Mark.class);
        Collections.addAll(seen, marks);
        return seen;
    }

    private static void expect(Flow flow, Action expected, Mark... marks) {
        expect(flow, false, expected, marks);
    }

    private static void expect(Flow flow, boolean repeated, Action expected, Mark... marks) {
        EnumSet<Mark> seen = screen(marks);
        Action actual = flow.step(seen, repeated);
        check(expected == actual, seen + ": wanted " + expected + ", got "
                + actual + " (" + flow.status() + ")");
        check(!flow.status().isEmpty(), "missing status");
    }

    private static void bothPasses() {
        Flow f = new Flow(10, 1, 1);
        check(f.opening() && !f.needsIdentity(), "start");
        expect(f, Action.WAIT);
        expect(f, Action.WAIT, LOW);
        expect(f, Action.SORT, LIST, AZ);
        expect(f, Action.WAIT, LIST, AZ);
        expect(f, Action.WAIT, LIST, BY_NAME);
        expect(f, Action.BY_LEVEL, LIST, BY_LEVEL, BY_NAME);
        expect(f, Action.WAIT, LIST, BY_LEVEL, BY_NAME, LOW);
        expect(f, Action.SORT, LIST); // first selection was high to low
        expect(f, Action.BY_LEVEL, BY_LEVEL);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.WAIT, LIST, LOW);
        check(f.needsIdentity(), "first");
        expect(f, Action.NEXT, PROFILE, ACTIVE); // no sending during opening
        expect(f, Action.GIFT, PROFILE, ACTIVE, GIFT);
        check(!f.needsIdentity() && f.visited() == 1, "gift popup hides profile");
        expect(f, Action.WAIT, GIFT);
        expect(f, Action.WAIT, PROFILE);
        expect(f, Action.OPEN, PROFILE, ACTIVE, GIFT, OPEN);
        expect(f, Action.WAIT, OPEN, ACTIVE, PROFILE);
        expect(f, Action.WAIT);
        check(f.opened() == 0 && f.needsIdentity(), "wait for opening result");
        expect(f, Action.CLOSE, PROFILE, ACTIVE);
        check(f.opened() == 1 && f.visited() == 2 && f.opening(), "open confirmed");
        expect(f, Action.WAIT, PROFILE, ACTIVE);
        expect(f, Action.SORT, LIST, LOW);
        check(f.visited() == 0 && !f.opening(), "pass reset");
        expect(f, Action.BY_NAME, BY_LEVEL, BY_NAME);
        expect(f, Action.SORT, LIST);
        expect(f, Action.BY_NAME, BY_NAME);
        expect(f, Action.FIRST, LIST, AZ);
        expect(f, Action.NEXT, PROFILE); // disabled
        expect(f, Action.DISMISS, OPEN, ACTIVE, PROFILE);
        expect(f, Action.WAIT, OPEN, PROFILE);
        check(f.needsIdentity(), "dismissal");
        expect(f, Action.ACTIVE, PROFILE, ACTIVE);
        check(!f.needsIdentity() && f.visited() == 2, "do not check identity twice");
        expect(f, Action.WAIT, PROFILE, ACTIVE);
        expect(f, Action.WAIT, SEND); // no unverified jumps to confirmation
        expect(f, Action.PICK, BAG);
        expect(f, Action.WAIT, BAG);
        expect(f, Action.WAIT, PROFILE);
        expect(f, Action.SEND, SEND);
        expect(f, Action.WAIT, SEND, PROFILE);
        expect(f, Action.WAIT, ACTIVE);
        check(f.sent() == 0 && !f.needsIdentity(), "wait for send result");
        expect(f, Action.CLOSE, PROFILE);
        expect(f, Action.DONE, LIST, AZ);
        expect(f, Action.DONE, PROFILE, ACTIVE);
        check(f.sent() == 1 && f.opened() == 1 && f.visited() == 2, "final totals");
    }

    private static void endings() {
        Flow f = new Flow(2, 3, 5);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.OPEN, OPEN);
        expect(f, Action.NEXT, PROFILE);
        expect(f, Action.CLOSE, PROFILE); // visit cap
        expect(f, Action.FIRST, LIST, AZ); // already in desired order
        expect(f, Action.GIFT, PROFILE, GIFT);
        expect(f, Action.DISMISS, OPEN);
        expect(f, Action.NEXT, PROFILE);
        expect(f, true, Action.CLOSE, PROFILE, ACTIVE); // same identity again
        expect(f, Action.DONE, LIST);
        check(f.visited() == 1 && f.opened() == 1 && f.sent() == 0, "repeat");

        f = new Flow(5, 3, 0);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.NEXT, PROFILE);
        expect(f, true, Action.CLOSE, PROFILE);
        expect(f, Action.DONE, LIST);
        check(f.visited() == 1 && f.sent() == 0, "open only");

        f = new Flow(5, 0, 3);
        check(!f.opening(), "send only");
        expect(f, Action.FIRST, LIST, AZ);
        expect(f, Action.ACTIVE, PROFILE, ACTIVE);
        expect(f, Action.PICK, BAG);
        expect(f, Action.SEND, SEND);
        expect(f, Action.NEXT, PROFILE);
        expect(f, true, Action.CLOSE, PROFILE);
        expect(f, Action.DONE, LIST);
        check(f.sent() == 1 && f.visited() == 1, "single send");

        expect(new Flow(5, 0, 0), Action.DONE, LIST, LOW);
        expect(new Flow(0, 1, 1), Action.DONE);
        try {
            new Flow(-1, 1, 1);
            throw new AssertionError("negative count accepted");
        } catch (IllegalArgumentException expected) {
            check(true, "negative count rejected");
        }
    }

    private static void failClosed() {
        Flow f = new Flow(5, 1, 5);
        expect(f, Action.SORT, LIST);
        expect(f, Action.BY_LEVEL, BY_LEVEL);
        expect(f, Action.SORT, LIST, AZ);
        expect(f, Action.BY_LEVEL, BY_LEVEL);
        expect(f, Action.STOP, LIST);
        expect(f, Action.STOP, LIST, LOW);

        f = new Flow(5, 0, 5);
        expect(f, Action.STOP, LIST, AZ, LOW);
        check(f.status().length() > 0, "ambiguous order");

        f = new Flow(5, 1, 5);
        expect(f, Action.WAIT, PROFILE, OPEN);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.WAIT, ACTIVE);
        expect(f, Action.WAIT, BAG);
        expect(f, Action.WAIT, SEND);
        expect(f, Action.OPEN, OPEN);
        expect(f, Action.WAIT, PROFILE, LIMIT);
        expect(f, Action.CLOSE, PROFILE);
        expect(f, Action.SORT, LIST);
        check(f.opened() == 0, "limit is not a successful opening");

        f = new Flow(5, 0, 5);
        expect(f, Action.FIRST, LIST, AZ);
        expect(f, Action.ACTIVE, ACTIVE, PROFILE);
        expect(f, Action.STOP, BAG, SEND);
        check(f.sent() == 0, "ambiguous gift");

        for (Mark incoming : new Mark[]{OPEN, GIFT}) {
            for (Mark outgoing : new Mark[]{SEND, BAG}) {
                f = new Flow(2, 2, 2);
                expect(f, Action.FIRST, LIST, LOW);
                expect(f, Action.STOP, incoming, outgoing);
            }
        }

        check(Flow.plainProfile(screen(PROFILE, ACTIVE)), "active profile");
        for (Mark m : new Mark[]{LIST, BY_LEVEL, BY_NAME, BY_AVAILABLE, GIFT, OPEN, BAG, SEND, LIMIT,
                DAILY, FULL, CONTINUE_FULL, ACK, EMPTY}) {
            check(!Flow.plainProfile(screen(PROFILE, m)), "overlay " + m);
        }
    }

    private static void availableFirst() {
        Flow f = new Flow(10, 1, 5, true);
        expect(f, Action.SORT, LIST, AVAILABLE);
        expect(f, Action.BY_LEVEL, BY_AVAILABLE, BY_LEVEL, BY_NAME);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.NEXT, PROFILE);
        expect(f, Action.NEXT, PROFILE);
        expect(f, Action.OPEN, OPEN);
        expect(f, Action.CLOSE, PROFILE);
        expect(f, Action.SORT, LIST, AZ);
        expect(f, Action.WAIT, BY_NAME);
        expect(f, Action.BY_AVAILABLE, BY_NAME, BY_AVAILABLE);
        check(f.status().contains("보낼 수 있는 순"), "available sort status");
        expect(f, Action.SORT, LIST); // reverse the direction
        expect(f, Action.BY_AVAILABLE, BY_AVAILABLE);
        expect(f, Action.WAIT, AVAILABLE);
        expect(f, Action.FIRST, LIST, AVAILABLE);
        expect(f, Action.NEXT, PROFILE); // one inactive
        expect(f, Action.ACTIVE, PROFILE, ACTIVE);
        expect(f, Action.PICK, BAG);
        expect(f, Action.SEND, SEND);
        expect(f, Action.NEXT, PROFILE);
        expect(f, Action.NEXT, PROFILE); // activity reset the streak
        expect(f, Action.DISMISS, OPEN);
        expect(f, Action.CLOSE, PROFILE);
        expect(f, Action.DONE, LIST);
        check(f.visited() == 4 && f.sent() == 1 && f.opened() == 1, "inactive tail");

        f = new Flow(10, 0, 5, true);
        expect(f, Action.SORT, LIST, AZ);
        expect(f, Action.BY_AVAILABLE, BY_AVAILABLE);
        expect(f, Action.SORT, LIST, AZ);
        expect(f, Action.BY_AVAILABLE, BY_AVAILABLE);
        expect(f, Action.STOP, LIST, AZ);
        expect(new Flow(10, 0, 5, true), Action.STOP, LIST, AZ, AVAILABLE);
        expect(new Flow(10, 0, 5, true), Action.STOP, LIST, LOW, AVAILABLE);

        f = new Flow(10, 0, 5);
        expect(f, Action.SORT, LIST, AVAILABLE);
        expect(f, Action.BY_NAME, BY_NAME, BY_AVAILABLE);
        expect(f, Action.FIRST, LIST, AZ);
        expect(f, Action.NEXT, PROFILE);
        expect(f, Action.NEXT, PROFILE);
    }

    private static void expectScanRejected(Flow f) {
        try {
            f.finishScanning();
            throw new AssertionError("scan completion accepted outside opening ARRIVE");
        } catch (IllegalStateException expected) {
            check(true, "invalid scan completion rejected");
        }
    }

    private static void finishScanning() {
        Flow f = new Flow(10, 5, 1, true);
        expectScanRejected(f);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.OPEN, OPEN);
        expectScanRejected(f);
        expect(f, Action.NEXT, PROFILE);
        f.finishScanning();
        expectScanRejected(f);
        expect(f, Action.SORT, LIST, LOW);
        check(!f.opening() && f.visited() == 0 && f.opened() == 1, "scan pass reset");
        expect(f, Action.BY_AVAILABLE, BY_AVAILABLE);
        expect(f, Action.FIRST, LIST, AVAILABLE);
        expectScanRejected(f);
        expect(f, Action.ACTIVE, PROFILE, ACTIVE);
        expect(f, Action.PICK, BAG);
        expect(f, Action.SEND, SEND);
        expect(f, Action.CLOSE, PROFILE);
        expect(f, Action.DONE, LIST);
        expectScanRejected(f);

        f = new Flow(10, 5, 0);
        expect(f, Action.FIRST, LIST, LOW);
        f.finishScanning();
        expect(f, Action.DONE, LIST);
        check(f.visited() == 0 && f.opened() == 0, "empty scan");
    }

    private static void unlimitedPasses() {
        for (int limit : new int[]{0, 1}) {
            Flow f = new Flow(limit, limit, limit, true, true, true, false);
            check(f.notice().isEmpty() && !f.maySeeNotice(), "initial list");
            expect(f, Action.FIRST, LIST, LOW);
            check(f.maySeeNotice(), "arrive");
            for (int i = 1; i <= 3; i++) {
                expect(f, Action.OPEN, OPEN);
                check(f.maySeeNotice(), "opening");
                expect(f, Action.NEXT, PROFILE);
                check(f.opened() == i, "daily bypasses numeric limit");
            }
            f.finishScanning();
            expect(f, Action.FIRST, LIST, AVAILABLE);
            for (int i = 0; i < 4; i++) expect(f, Action.NEXT, PROFILE);
            for (int i = 1; i <= 3; i++) {
                expect(f, Action.ACTIVE, PROFILE, ACTIVE);
                check(f.maySeeNotice(), "bag");
                expect(f, Action.PICK, BAG);
                check(f.maySeeNotice(), "confirmation");
                expect(f, Action.SEND, SEND);
                check(f.maySeeNotice(), "sending");
                expect(f, Action.NEXT, PROFILE);
                check(f.sent() == i, "stock bypasses numeric limit");
            }
            expect(f, true, Action.CLOSE, PROFILE);
            expect(f, Action.DONE, LIST);
            check(!f.maySeeNotice(), "finished");
        }
        Flow f = new Flow(0, 1, 0, false, false, true, false);
        expect(f, Action.FIRST, LIST, AZ);
        expect(f, Action.NEXT, PROFILE);
        f = new Flow(0, 0, 1, false, true, false, false);
        expect(f, Action.FIRST, LIST, LOW);
        f.finishScanning();
        expect(f, Action.DONE, LIST);
        f = new Flow(1, 0, 1, false, true, false, false);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.NEXT, PROFILE);
        f.finishScanning();
        expect(f, Action.FIRST, LIST, AZ);
        expect(f, Action.CLOSE, PROFILE);
        expect(f, Action.DONE, LIST);
    }

    private static void noticeExit() {
        for (Mark notice : new Mark[]{DAILY, LIMIT, FULL}) {
            for (boolean before : new boolean[]{true, false}) {
                Flow f = new Flow(0, 0, 0, false, true, true, false);
                expect(f, Action.FIRST, LIST, LOW);
                if (!before) expect(f, Action.OPEN, OPEN);
                expect(f, Action.WAIT, notice, OPEN, PROFILE);
                check(f.maySeeNotice() && !f.needsIdentity(), "waiting on dialog");
                expect(f, Action.ACK, notice, ACK, OPEN, PROFILE);
                expect(f, Action.WAIT, notice, ACK, OPEN, PROFILE);
                expect(f, Action.WAIT, ACK, OPEN);
                expect(f, Action.DISMISS, OPEN, PROFILE);
                expect(f, Action.WAIT, OPEN, PROFILE);
                expect(f, Action.WAIT, notice, ACK);
                expect(f, Action.CLOSE, PROFILE);
                expect(f, Action.FIRST, LIST, AZ);
                check(!f.opening() && f.opened() == 0 && !f.notice().isEmpty(), "uncredited attempt");
                expect(f, Action.ACTIVE, PROFILE, ACTIVE);
                expect(f, Action.DONE, BAG, EMPTY);
                check(f.notice().contains("소진") && f.notice().contains(notice == FULL ? "가방" : "한도"),
                        "retain opening reason and empty stock");
            }
        }
        Flow f = new Flow(1, 1, 0, false, false, false, true);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.GIFT, GIFT);
        check(f.maySeeNotice(), "gift screen");
        expect(f, Action.ACK, DAILY, FULL, CONTINUE_FULL, ACK);
        expect(f, Action.DONE, LIST);
        check(f.opened() == 0, "daily limit overrides full bag");

        f = new Flow(5, 1, 0, false, false, false, false);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.WAIT, FULL, CONTINUE_FULL);
        expect(f, Action.DISMISS, OPEN);
        expect(f, Action.CLOSE, PROFILE);
        expect(f, Action.DONE, LIST);
        check(f.opened() == 0, "no explicit acknowledgment required");
    }

    private static void fullBag() {
        for (boolean before : new boolean[]{true, false}) {
            Flow f = new Flow(5, 2, 0, false, false, false, true);
            expect(f, Action.FIRST, LIST, LOW);
            if (!before) expect(f, Action.OPEN, OPEN);
            expect(f, Action.WAIT, CONTINUE_FULL, OPEN);
            expect(f, Action.WAIT, FULL, ACK, OPEN);
            expect(f, Action.WAIT, PROFILE);
            check(f.maySeeNotice() && f.opened() == 0, "must see both markers");
            expect(f, Action.CONTINUE_FULL, FULL, CONTINUE_FULL, OPEN);
            expect(f, Action.WAIT, FULL, CONTINUE_FULL);
            expect(f, Action.WAIT, OPEN);
            expect(f, Action.WAIT, ACK, PROFILE);
            check(f.opened() == 0 && f.needsIdentity(), "still waiting for outcome");
            expect(f, Action.NEXT, PROFILE);
            check(f.opened() == 1 && f.notice().contains("가방"), "single opening");
            expect(f, Action.OPEN, OPEN);
            expect(f, Action.CONTINUE_FULL, FULL, CONTINUE_FULL);
            expect(f, Action.CLOSE, PROFILE);
            expect(f, Action.DONE, LIST);
            check(f.opened() == 2, "finite cap still applies");
        }
        Flow f = new Flow(0, 0, 0, false, true, false, true);
        expect(f, Action.FIRST, LIST, LOW);
        expect(f, Action.CONTINUE_FULL, FULL, CONTINUE_FULL);
        expect(f, Action.ACK, DAILY, ACK);
        expect(f, Action.CLOSE, PROFILE);
        expect(f, Action.DONE, LIST);
        check(f.opened() == 0 && f.notice().contains("한도"), "daily after continue");
    }

    private static void noInventory() {
        for (int steps = 0; steps < 4; steps++) {
            Flow f = new Flow(5, 0, 1);
            expect(f, Action.FIRST, LIST, AZ);
            expect(f, Action.WAIT, FULL, CONTINUE_FULL);
            expect(f, Action.WAIT, DAILY, ACK);
            if (steps > 0) expect(f, Action.ACTIVE, PROFILE, ACTIVE);
            if (steps > 1) expect(f, Action.PICK, BAG);
            if (steps > 2) expect(f, Action.SEND, SEND);
            expect(f, Action.DONE, EMPTY, PROFILE, ACK);
            expect(f, Action.DONE, PROFILE, ACTIVE);
            check(f.sent() == 0 && f.notice().contains("소진"), "no credit on empty stock");
        }
        Flow f = new Flow(5, 0, 1);
        expect(f, Action.FIRST, LIST, AZ);
        expect(f, Action.STOP, LIMIT, ACK);
        check(f.notice().isEmpty(), "generic limit must not imply a daily opening limit when sending");
    }

    private static void rejectLastGift(Flow f) {
        try {
            f.lastGift();
            throw new AssertionError("lastGift accepted without a fresh PICK");
        } catch (IllegalStateException expected) {
            check(true, "stale lastGift rejected");
        }
    }

    private static void lastGift() {
        for (boolean all : new boolean[]{true, false}) {
            Flow f = new Flow(9, 0, 8, false, false, all, false);
            rejectLastGift(f);
            expect(f, Action.FIRST, LIST, AZ);
            expect(f, Action.ACTIVE, PROFILE, ACTIVE);
            rejectLastGift(f);
            expect(f, Action.PICK, BAG);
            expect(f, Action.WAIT, BAG);
            rejectLastGift(f);
            expect(f, Action.SEND, SEND);
            expect(f, Action.NEXT, PROFILE);
            expect(f, Action.ACTIVE, PROFILE, ACTIVE);
            expect(f, Action.PICK, BAG);
            f.lastGift();
            rejectLastGift(f);
            expect(f, Action.WAIT, BAG);
            expect(f, Action.SEND, SEND);
            expect(f, Action.WAIT, SEND);
            check(f.sent() == 1 && f.notice().isEmpty(), "last gift not yet confirmed");
            expect(f, Action.CLOSE, PROFILE);
            expect(f, Action.DONE, LIST);
            check(f.sent() == 2 && f.notice().contains("마지막"), "last gift confirmed");
        }
        Flow f = new Flow(0, 0, 0, false, false, true, false);
        expect(f, Action.FIRST, LIST, AZ);
        expect(f, Action.ACTIVE, PROFILE, ACTIVE);
        expect(f, Action.PICK, BAG);
        f.lastGift();
        expect(f, Action.DONE, EMPTY);
        check(f.sent() == 0 && !f.notice().contains("마지막"), "last gift not sent");
    }

    public static void main(String[] args) {
        bothPasses();
        endings();
        failClosed();
        availableFirst();
        finishScanning();
        unlimitedPasses();
        noticeExit();
        fullBag();
        noInventory();
        lastGift();
        System.out.println("FlowTest OK (" + checks + " checks)");
    }
}
