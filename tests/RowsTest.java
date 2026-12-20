package kr.local.giftloop;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Synthetic friend list at the reference display size. No screenshots required. */
public final class RowsTest {
    private static final int W = 1080, H = 2400, WHITE = 0xffffffff;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void box(int[] a, int x, int y, int w, int h, int color) {
        for (int row = y; row < y + h; row++)
            Arrays.fill(a, row * W + x, row * W + x + w, color);
    }

    private static void divider(int[] a, int y) {
        box(a, 80, y, 921, 2, 0xffc7d6d5);
    }

    private static void name(int[] a, int center, int variant) {
        for (int i = 0; i < 5; i++)
            box(a, 325 + variant * 65 + i * 11, center - 104, 5, 28, 0xff225555);
    }

    private static void badge(int[] a, int center, boolean arrow) {
        int y = center + 49;
        for (int dy = -24; dy <= 24; dy++)
            for (int dx = -24; dx <= 24; dx++)
                if (dx * dx + dy * dy <= 24 * 24)
                    a[(y + dy) * W + 224 + dx] = 0xffacacac;
        if (arrow) {
            box(a, 211, y - 2, 26, 5, WHITE);
            for (int dy = -8; dy <= 8; dy++)
                box(a, 230, y + dy, 9 - Math.abs(dy), 1, WHITE);
        }
    }

    private static void gift(int[] a, int center) {
        int cy = center + 64;
        box(a, 356, cy - 60, 68, 60, 0xffea2396);
        box(a, 349, cy, 82, 60, 0xffffdf35);
        box(a, 382, cy, 16, 60, 0xffea2396);
    }

    private static Candidate expect(int[] a, boolean opening, List<long[]> seen, int expected) {
        Candidate choice = Candidate.choose(a, W, H, opening, seen);
        int actual = choice == null ? 0 : choice.y;
        check(actual == expected, (opening ? "open" : "send") + ": expected avatar "
                + expected + ", got " + actual);
        return choice;
    }

    private static void scaledRows(int[] ref,int w,int h) {
        int[] frame=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)
            frame[y*w+x]=ref[(y*W/w)*W+x*W/w];
        List<long[]> seen=new ArrayList<>();
        Candidate first=Candidate.choose(frame,w,h,true,seen);
        check(first!=null && Math.abs(first.y-743*w/W)<=3,w+" scaled gift");
        check(FriendRows.alreadySent(frame,w,h,first.y),w+" scaled sent arrow");
        Candidate second=Candidate.choose(frame,w,h,false,seen);
        check(second!=null && Math.abs(second.y-1088*w/W)<=3,w+" scaled unsent");
        seen.add(first.mark);
        Candidate next=Candidate.choose(frame,w,h,true,seen);
        check(next!=null && next.y==second.y,w+" scaled duplicate");
    }

    public static void main(String[] args) {
        int[] a = new int[W * H];
        List<long[]> seen = new ArrayList<>();
        Arrays.fill(a, WHITE);
        check(FriendRows.avatars(a, W, H).length == 0, "blank frame");
        expect(a, false, seen, 0);
        expect(a, true, seen, 0);
        divider(a, 656);
        check(Arrays.equals(FriendRows.avatars(a, W, H), new int[] {460, 805}),
                "a scrolled list may show just the lower divider of its first row");
        Arrays.fill(a, WHITE);
        for (int y = 594; y < H; y += 345) divider(a, y);
        check(Arrays.equals(FriendRows.avatars(a, W, H),
                new int[] {743, 1088, 1433, 1778, 2123}), "skip search controls and clipped rows");
        expect(a, false, seen, 0); // separators without names
        name(a, 743, 0);
        name(a, 1088, 1);
        name(a, 1433, 1); // same label again
        name(a, 1778, 2);
        badge(a, 743, false);
        check(!FriendRows.alreadySent(a, W, H, 743), "plain gray disc is not a sent marker");
        expect(a, false, seen, 743);
        badge(a, 743, true);
        check(FriendRows.alreadySent(a, W, H, 743), "sent arrow");
        check(!FriendRows.alreadySent(a, W, H, 1088), "adjacent row has no arrow");
        expect(a, true, seen, 0);
        gift(a, 743);
        Candidate incoming = expect(a, true, seen, 743);
        int topGift = Inbox.giftY(a, W, H);
        seen.add(incoming.mark);
        expect(a, true, seen, 0);
        gift(a, 1088);
        gift(a, 1433);
        gift(a, 1778);
        check(Inbox.giftY(a, W, H) == topGift, "first gift remains stable");
        check(Inbox.giftCenters(a, W, H).length == 4, "one center per gift");
        scaledRows(a,720,1280);
        scaledRows(a,1080,2340);
        scaledRows(a,1440,3120);
        seen.add(expect(a, true, seen, 1088).mark);
        // A duplicate on the third row must not obscure the fourth.
        seen.add(expect(a, true, seen, 1778).mark);
        expect(a, true, seen, 0);
        seen.clear();
        expect(a, true, seen, 743);
        Candidate first = expect(a, false, seen, 1088);
        seen.add(first.mark);
        Candidate next = expect(a, false, seen, 1778);
        seen.add(next.mark);
        expect(a, false, seen, 0);
        seen.clear();

        Arrays.fill(a, WHITE);
        divider(a, 516);
        gift(a, 320); // gift visible but its avatar is clipped at the top
        name(a, 665, 1);
        expect(a, true, seen, 0);
        gift(a, 665);
        check(Inbox.giftY(a, W, H) < 450, "upper icon is still visible");
        expect(a, true, seen, 665);

        Arrays.fill(a, WHITE);
        divider(a, 594);
        divider(a, 939);
        divider(a, 1284);
        gift(a, 470); // no matching row
        name(a, 743, 0); // visible row without a gift
        gift(a, 1088); // no readable name
        expect(a, true, seen, 0);
        gift(a, 1433);
        name(a, 1433, 2);
        expect(a, true, seen, 1433);
        Arrays.fill(a,WHITE);
        for(int y=594;y<H;y+=345)divider(a,y);
        // The single-line name is 45 reference pixels below a two-line name.
        name(a,743+45,0);
        name(a,1088+45,1);
        gift(a,743);
        gift(a,1088);
        badge(a,743,true);
        scaledRows(a,720,1560);
        scaledRows(a,1080,2340);
        scaledRows(a,1440,3120);
        System.out.println("RowsTest OK");
    }
}
