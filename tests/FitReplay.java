package kr.local.giftloop;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.util.*;
import kr.local.giftloop.Flow.Mark;
import kr.local.giftloop.ScreenFit.Pin;

/** Optional replay of local, full-size screen captures. No saved overrides or device input. */
public final class FitReplay {
    public static void main(String[] args) throws IOException {
        ImageIO.setUseCache(false);
        Properties defaults=new Properties();
        try(InputStream in=new FileInputStream(args[0])) {defaults.load(in);}
        for(int i=1;i<args.length;i++) {
            String[] spec=args[i].split("=");
            File file=new File(spec[0]);
            BufferedImage b=ImageIO.read(file);
            int newWidth=Integer.getInteger("replayWidth",b.getWidth());
            if(newWidth!=b.getWidth()) {
                int newHeight=Math.round((float)newWidth*b.getHeight()/b.getWidth());
                BufferedImage scaled=new BufferedImage(newWidth,newHeight,BufferedImage.TYPE_INT_RGB);
                java.awt.Graphics2D g=scaled.createGraphics();
                g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                        java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(b,0,0,newWidth,newHeight,null);
                g.dispose(); b=scaled;
            }
            int w=b.getWidth(),h=b.getHeight();
            int[] frame=b.getRGB(0,0,w,h,null,0,w);
            ScreenFit fit=new ScreenFit(w,h);
            fit.load(defaults,Collections.emptyMap(),Mark.values());
            // Optional approximation of the draggable stop control, in display-width units.
            int barY=Integer.getInteger("stopControlY",0);
            if(barY>0)for(int y=fit.px(barY);y<Math.min(h,fit.px(barY+245));y++)
                Arrays.fill(frame,y*w+fit.px(530),y*w+w,0xff103f37);
            ScreenFit.Hits hits=fit.recognize(frame);
            if(!fit.recognize(frame).samePositions(hits))throw new AssertionError("unstable "+file.getName());
            StringBuilder out=new StringBuilder(file.getName()+" "+w+"x"+h+" defaults="+fit.pins.size());
            for(Map.Entry<Mark,Pin> entry:hits.actual.entrySet()) {
                Pin p=entry.getValue();
                out.append(" ").append(entry.getKey()).append("@").append(p.x).append(",").append(p.y);
            }
            if(hits.seen.contains(Mark.BAG))out.append(" stock=").append(
                    GiftStock.inspect(frame,w,h,hits.actual.get(Mark.BAG).y));
            if(hits.seen.contains(Mark.POKEMON))out.append(" sticker=").append(
                    StickerStock.choose(frame,w,h,hits.actual.get(Mark.POKEMON).y));
            if(Flow.plainProfile(hits.seen)) {
                Pin name=fit.pins.get(Mark.IDENTITY);
                if(Fingerprint.of(frame,w,h,name.x,name.y,name.w,name.h)==null)
                    throw new AssertionError("missing identity region "+file.getName());
            }
            if(hits.seen.contains(Mark.HEADER)) {
                out.append(" rows=").append(Arrays.toString(FriendRows.avatars(frame,w,h)));
                Candidate received=Candidate.choose(frame,w,h,true,Collections.emptyList());
                out.append(" gifts=").append(Arrays.toString(Inbox.giftCenters(frame,w,h)));
                Candidate send=Candidate.choose(frame,w,h,false,Collections.emptyList());
                out.append(" sendY=").append(send==null?0:send.y);
                out.append(" firstGiftY=").append(received==null?0:received.y);
            }
            System.out.println(out);
            if(spec.length==2)for(String name:spec[1].split(",")) {
                boolean absent=name.startsWith("!");
                if(hits.seen.contains(Mark.valueOf(absent?name.substring(1):name))==absent)
                    throw new AssertionError(file.getName()+" expected "+name);
            }
        }
    }
}
