package kr.local.giftloop;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.util.*;
import kr.local.giftloop.Flow.Mark;
import kr.local.giftloop.Flow.Action;
import static kr.local.giftloop.Flow.Mark.*;

/** Local, offline QA against optional captures. No ADB commands or device input. */
public final class DeviceReplay {
    final EnumMap<Mark,Patch> refs=new EnumMap<>(Mark.class);
    final File folder;
    final int width, height;
    final int[] frame;
    final Flow flow=new Flow(5,1,1,true);
    final StickerFlow sticker=new StickerFlow();

    DeviceReplay(File path, File dir) throws IOException {
        folder=dir;
        Properties props=new Properties();
        try(FileInputStream in=new FileInputStream(path)) {props.load(in);}
        width=Integer.parseInt(props.getProperty("width"));
        height=Integer.parseInt(props.getProperty("height"));
        frame=new int[width*height];
        for(Mark key:Mark.values()){
            String value=props.getProperty(key.name());
            if(value==null) continue;
            String[] pin=value.split(",",-1);
            if(pin.length==5 && !pin[4].isEmpty()) refs.put(key,Patch.decode(pin[4]));
        }
    }
    EnumSet<Mark> load(String file) throws IOException {
        BufferedImage b=ImageIO.read(new File(folder,file+".png"));
        if(b.getWidth()!=width || b.getHeight()!=height) throw new AssertionError("resolution");
        b.getRGB(0,0,width,height,frame,0,width);
        // Approximate the footprint of the in-game stop control.
        for(int y=790;y<1110;y++) Arrays.fill(frame,width*y+480,width*y+1079,0xff103f37);
        EnumSet<Mark> seen=EnumSet.noneOf(Mark.class);
        refs.forEach((key,p)->{ if(p.matches(frame,width,height)) seen.add(key); });
        if(seen.contains(PROFILE_ALT)) seen.add(PROFILE);
        if(seen.contains(ACTIVE_ALT)) seen.add(ACTIVE);
        if(seen.contains(HEADER) && flow.opening() && flow.visited()>0) seen.add(LIST);
        return seen;
    }
    void expect(String file,Action action) throws IOException {
        Set<Mark> seen=load(file);
        Action result=flow.step(seen,false);
        if(result!=action) throw new AssertionError(file+" "+seen+" "+result+" != "+action);
    }
    void extra(String file,StickerFlow.Move expected) throws IOException {
        Set<Mark> seen=load(file);
        int slot=seen.contains(POKEMON)?StickerStock.choose(frame,width,height):-2;
        if(seen.contains(POKEMON) && slot!=5) throw new AssertionError("stock");
        if(sticker.step(seen,slot)!=expected) throw new AssertionError("sticker "+file+" "+seen);
    }
    void run() throws IOException {
        expect("ready",Action.SORT);
        expect("menu",Action.BY_LEVEL);
        expect("list",Action.FIRST);
        for(String s:new String[]{"list","low2","low3","low4","low5","low6","back"}) {
            Set<Mark> keys=load(s);
            if(!keys.contains(HEADER) || !keys.contains(LOW)) throw new AssertionError("unverified list "+s);
            int y=Inbox.giftY(frame,width,height);
            if(s.equals("low6")?Math.abs(1906-y)>16:y!=0) throw new AssertionError("row "+s+" "+y);
        }
        expect("open",Action.OPEN);
        expect("opened",Action.CLOSE);
        expect("back",Action.SORT);
        expect("menuName",Action.BY_AVAILABLE);
        expect("afterSort",Action.FIRST);
        expect("firstAvailable",Action.ACTIVE);
        expect("cancel",Action.PICK);
        expect("stickerBefore",Action.SEND);
        extra("stickerBefore",StickerFlow.Move.ADD);
        extra("stickers",StickerFlow.Move.TAB);
        extra("pokemon",StickerFlow.Move.CHOOSE);
        extra("applied",StickerFlow.Move.READY);
        // A different recorded, plain post-send screen validates the return transition.
        expect("sent",Action.CLOSE);
        expect("ready",Action.DONE);
        if(flow.opened()!=1 || flow.sent()!=1 || !sticker.attached()) throw new AssertionError("counts");
        System.out.println("DeviceReplay OK: real UI samples, simulated actions only");
    }
    public static void main(String[] args) throws IOException {
        ImageIO.setUseCache(false);
        new DeviceReplay(new File(args[0]),new File(args[1])).run();
    }
}
