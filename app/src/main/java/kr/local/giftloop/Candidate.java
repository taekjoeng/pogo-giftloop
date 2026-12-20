package kr.local.giftloop;

import java.util.List;

/** A transient list row; tapping is always centered on the round avatar. */
final class Candidate {
    final int y;
    final long[] mark;
    Candidate(int center,long[] name){ y=center;mark=name; }
    private static int px(int n,int width) {return (n*width+540)/1080;}
    static Candidate choose(int[] frame,int w,int h,boolean opening,List<long[]> attempted) {
        int[] gifts=opening?Inbox.giftCenters(frame,w,h):null;
        if(opening && gifts.length==0) return null;
        for(int y:FriendRows.avatars(frame,w,h)) {
            // Incoming gifts may remain on a row already sent to.
            if(opening) {
                boolean incoming=false;
                for(int gift:gifts) if(Math.abs(gift-y-px(64,w))<=px(88,w)) {incoming=true;break;}
                if(!incoming) continue;
            }
            if(!opening && FriendRows.alreadySent(frame,w,h,y)) continue;
            // Rows with a nickname have two lines above the activity. For a
            // single line the trainer name sits closer to the avatar center.
            long[] name=Fingerprint.of(frame,w,h,px(434,w),y-px(90,w),px(238,w),px(45,w));
            if(name==null)name=Fingerprint.of(frame,w,h,px(434,w),y-px(45,w),px(238,w),px(45,w));
            if(name==null) continue;
            boolean repeat=false;
            for(long[] old:attempted) if(Fingerprint.similar(old,name)) { repeat=true;break; }
            if(!repeat) return new Candidate(y,name);
        }
        return null;
    }
}
