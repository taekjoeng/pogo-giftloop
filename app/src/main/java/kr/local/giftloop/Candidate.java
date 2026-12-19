package kr.local.giftloop;

import java.util.List;

/** A transient list row; tapping is always centered on the round avatar. */
final class Candidate {
    final int y;
    final long[] mark;
    Candidate(int center,long[] name){ y=center;mark=name; }
    static Candidate choose(int[] frame,int w,int h,boolean opening,List<long[]> attempted) {
        int[] gifts=opening?Inbox.giftCenters(frame,w,h):null;
        if(opening && gifts.length==0) return null;
        for(int y:FriendRows.avatars(frame,w,h)) {
            // Incoming gifts may remain on a row already sent to.
            if(opening) {
                boolean incoming=false;
                for(int gift:gifts) if(Math.abs(gift-y-64)<=88) {incoming=true;break;}
                if(!incoming) continue;
            }
            if(!opening && FriendRows.alreadySent(frame,w,h,y)) continue;
            long[] name=Fingerprint.of(frame,w,h,434,y-90,238,45);
            if(name==null) continue;
            boolean repeat=false;
            for(long[] old:attempted) if(Fingerprint.similar(old,name)) { repeat=true;break; }
            if(!repeat) return new Candidate(y,name);
        }
        return null;
    }
}
