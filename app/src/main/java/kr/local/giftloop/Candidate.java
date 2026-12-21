package kr.local.giftloop;

import java.util.List;
import java.util.Set;
import kr.local.giftloop.Flow.Mark;

/** A transient list row; tapping is always centered on the round avatar. */
final class Candidate {
    final int y;
    final long[] mark;
    Candidate(int center,long[] name){ y=center;mark=name; }
    private static int px(int n,int width) {return (n*width+540)/1080;}

    /** A missing candidate alone is inconclusive. Only actual sent badges count. */
    static final class Scan {
        static final Scan NONE=new Scan(null,0,false);
        final Candidate choice;
        private final int allSent;
        private final boolean firstRow;
        private Scan(Candidate choice,int allSent,boolean firstRow) {
            this.choice=choice;this.allSent=allSent;this.firstRow=firstRow;
        }
        int sentOnlyRows(Set<Mark> seen,boolean availableFirst,boolean startedAtTop) {
            if(!availableFirst || allSent<2 || !seen.contains(Mark.AVAILABLE))return 0;
            // Reject overlapping menus, another sort direction and page transitions.
            for(Mark m:seen)if(m!=Mark.AVAILABLE && m!=Mark.LIST && m!=Mark.HEADER)return 0;
            if(seen.contains(Mark.LIST))return firstRow?allSent:0;
            return startedAtTop && seen.contains(Mark.HEADER)?allSent:0;
        }
    }
    static Candidate choose(int[] frame,int w,int h,boolean opening,List<long[]> attempted) {
        return scan(frame,w,h,opening,attempted).choice;
    }
    static Scan scan(int[] frame,int w,int h,boolean opening,List<long[]> attempted) {
        int[] gifts=opening?Inbox.giftCenters(frame,w,h):null;
        if(opening && gifts.length==0)return Scan.NONE;
        int[] avatars=FriendRows.avatars(frame,w,h);
        boolean allSent=!opening && avatars.length>=2;
        int previous=0;
        for(int y:avatars) {
            if(previous!=0 && Math.abs(y-previous-px(345,w))>px(8,w))allSent=false;
            previous=y;
            // Incoming gifts may remain on a row already sent to.
            if(opening) {
                boolean incoming=false;
                for(int gift:gifts) if(Math.abs(gift-y-px(64,w))<=px(88,w)) {incoming=true;break;}
                if(!incoming) continue;
            }
            if(!opening && FriendRows.alreadySent(frame,w,h,y)) continue;
            // An unreadable or previously attempted row is not proof of a successful send.
            allSent=false;
            // Rows with a nickname have two lines above the activity. For a
            // single line the trainer name sits closer to the avatar center.
            long[] name=Fingerprint.of(frame,w,h,px(434,w),y-px(90,w),px(238,w),px(45,w));
            if(name==null)name=Fingerprint.of(frame,w,h,px(434,w),y-px(45,w),px(238,w),px(45,w));
            if(name==null) continue;
            boolean repeat=false;
            for(long[] old:attempted) if(Fingerprint.similar(old,name)) { repeat=true;break; }
            if(!repeat)return new Scan(new Candidate(y,name),0,false);
        }
        return allSent?new Scan(null,avatars.length,Math.abs(avatars[0]-px(743,w))<=px(16,w)):Scan.NONE;
    }
}
