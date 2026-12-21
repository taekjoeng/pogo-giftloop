package kr.local.giftloop;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Properties;
import kr.local.giftloop.Flow.Mark;
import static kr.local.giftloop.Flow.Mark.*;

/** The game scales controls by display width. Top and bottom panels move independently. */
final class ScreenFit {
    private static final EnumSet<Mark> NOTICES=EnumSet.of(LIMIT,FULL,ACK,CONTINUE_FULL,EMPTY);
    final int width,height;
    final EnumMap<Mark,Pin> pins=new EnumMap<>(Mark.class);
    final boolean phone;

    ScreenFit(int w,int h) {
        width=w;height=h;
        phone=Notice.layout(w,h)!=null;
    }
    boolean autoNotice(Mark m) {return phone && NOTICES.contains(m);}
    int noticeCount() {return phone?NOTICES.size():0;}

    // Recompute only missing defaults on explicit request. Never flatten a projected
    // image into a manual pin: it still needs the source scale for image matching.
    EnumSet<Mark> missingDefaults(Properties defaults,Mark[] keys) {
        ScreenFit base=new ScreenFit(width,height);
        base.load(defaults,java.util.Collections.emptyMap(),keys);
        EnumSet<Mark> restore=EnumSet.noneOf(Mark.class);
        restore.addAll(base.pins.keySet());
        restore.removeAll(pins.keySet());
        return restore;
    }
    int px(int n) {return (n*width+540)/1080;}
    int fromBottom(int distance) {return height-px(distance);}
    boolean reference() {return width==1080 && height==2400;}
    static final class Pin {
        final int x,y,w,h;
        final Patch patch;
        final boolean fitted;
        Pin(int x,int y,int w,int h,Patch patch) {this(x,y,w,h,patch,false);}
        Pin(int x,int y,int w,int h,Patch patch,boolean fitted) {
            this.x=x;this.y=y;this.w=w;this.h=h;this.patch=patch;this.fitted=fitted;
        }
        Pin at(int x,int y) {return new Pin(x,y,w,h,patch,fitted);}
        String pack() {return x+","+y+","+w+","+h+","+(patch==null?"":patch.encode());}
        static Pin unpack(String s) {
            String[] a=s.split(",",-1);
            if(a.length!=5)throw new IllegalArgumentException("Invalid pin");
            return new Pin(Integer.parseInt(a[0]),Integer.parseInt(a[1]),
                    Integer.parseInt(a[2]),Integer.parseInt(a[3]),
                    a[4].isEmpty()?null:Patch.decode(a[4]));
        }
        boolean inside(int width,int height) {
            return w>=8 && h>=8 && w<=width && h<=height && x>=w/2 && y>=h/2
                    && x<=width-(w-w/2) && y<=height-(h-h/2);
        }
    }
    private static boolean top(Mark m) {
        return m==HEADER || m==LIST || m==FIRST || m==IDENTITY || m==BAG || m==PICK
                || m==PROFILE || m==PROFILE_ALT || m==ACTIVE || m==ACTIVE_ALT;
    }
    /** Never save a projected patch over a native registration. */
    void load(Properties defaults,Map<String,?> local,Mark[] keys) {
        boolean exact=Integer.toString(width).equals(defaults.getProperty("width"))
                && Integer.toString(height).equals(defaults.getProperty("height"));
        boolean project=!exact && phone && "1080".equals(defaults.getProperty("width"))
                && "2400".equals(defaults.getProperty("height"));
        for(Mark m:keys) {
            String key=m.name();
            boolean manual=local.containsKey(key);
            Object raw=manual?local.get(key):(exact || project?defaults.getProperty(key):null);
            if(!(raw instanceof String) || ((String)raw).isEmpty())continue;
            try {
                Pin p=Pin.unpack((String)raw);
                if((p.patch!=null)!=sample(m))continue;
                if(!manual && project) {
                    if(!p.inside(1080,2400))continue;
                    int y=top(m)?px(p.y):fromBottom(2400-p.y);
                    if(m==DRAWER || m==CATEGORY || m==POKEMON)
                        y=Math.round(height*.6f+(p.y-1440)*width/1080f);
                    p=new Pin(px(p.x),y,Math.max(8,px(p.w)),Math.max(8,px(p.h)),p.patch,true);
                }
                if(p.inside(width,height))pins.put(m,p);
            } catch(IllegalArgumentException invalid) { /* leave unregistered */ }
        }
    }
    static boolean sample(Mark m) {
        return m!=FIRST && m!=CLOSE && m!=DISMISS && m!=PICK && m!=IDENTITY;
    }
    boolean automatic() {
        for(Pin p:pins.values())if(p.fitted)return true;
        return false;
    }
    Pin match(Mark m,int[] pixels) {
        Pin p=pins.get(m);
        if(p==null || p.patch==null)return null;
        if(m==HEADER && (p.fitted || reference() && p.w==234 && p.h==58)) {
            // A notification badge beside the tab title varies by account.
            int text=p.patch.locateText(pixels,width,height,p.x,p.y,p.w,p.h,px(8),px(36));
            if(text!=-1)return p.at(text&65535,text>>>16);
        }
        if(!p.fitted)return p.patch.matches(pixels,width,height)?p:null;
        int radius=px(36);
        int pos=p.patch.locate(pixels,width,height,p.x,p.y,p.w,p.h,px(8),radius);
        // Profile actions can move with the card instead of the bottom edge.
        if(pos==-1 && (m==PROFILE || m==PROFILE_ALT || m==ACTIVE || m==ACTIVE_ALT)) {
            int bottomY=p.y+height-px(2400);
            if(Math.abs(bottomY-p.y)>radius)
                pos=p.patch.locate(pixels,width,height,p.x,bottomY,p.w,p.h,px(8),radius);
        }
        return pos==-1?null:p.at(pos&65535,pos>>>16);
    }
    /** Only hits in the current frame can move a tap. No offsets carry across screens. */
    static final class Hits {
        final EnumMap<Mark,Pin> actual=new EnumMap<>(Mark.class);
        final EnumSet<Mark> seen=EnumSet.noneOf(Mark.class);
        boolean samePositions(Hits last) {
            if(last==null || !last.actual.keySet().equals(actual.keySet()))return false;
            for(Map.Entry<Mark,Pin> e:actual.entrySet()) {
                Pin a=e.getValue(),b=last.actual.get(e.getKey());
                if(Math.abs(a.x-b.x)>3 || Math.abs(a.y-b.y)>3)return false;
            }
            return true;
        }
    }
    Hits recognize(int[] pixels) {
        Hits hits=new Hits();
        for(Mark m:pins.keySet()) {
            Pin p=match(m,pixels);
            if(p!=null) {hits.actual.put(m,p);hits.seen.add(m);}
        }
        if(hits.seen.contains(PROFILE_ALT))hits.seen.add(PROFILE);
        if(hits.seen.contains(ACTIVE_ALT))hits.seen.add(ACTIVE);
        return hits;
    }
    Pin target(Hits hits,Mark m) {
        Pin p=pins.get(m);
        if(p==null)return null;
        Pin found=hits.actual.get(m);
        if(found!=null)return found;
        // All sort directions use the same control, even when the current sort is unknown.
        if(m==LOW || m==AZ || m==AVAILABLE) {
            for(Mark order:new Mark[]{LOW,AZ,AVAILABLE})
                if(hits.actual.containsKey(order))return hits.actual.get(order);
            return p;
        }
        if(p.patch!=null)return null;
        if(m==PICK && p.fitted) {
            Pin title=hits.actual.get(BAG);
            if(title==null)return null;
            if(title.fitted)return p.at(p.x,title.y+px(715-269));
        }
        return p;
    }
}
