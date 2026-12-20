package kr.local.giftloop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/** Synthetic shapes only. No images are read from or written to disk. */
public final class SpeedNoticeTest {
    private static int checks;
    private static void check(boolean value,String label) {
        checks++;
        if(!value)throw new AssertionError(label);
    }
    private enum Form { NORMAL, NO_TICKS, NO_GAUGE, NO_BUTTON, NO_PANEL, NO_MARGIN, SOLID }
    private static void verify(int w,int h,int dx,int dy,int angle,Form form) {
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(form==Form.NO_MARGIN?Color.WHITE:new Color(0x34988e));
        g.fillRect(0,0,w,h);
        g.translate(w/2.0,h/2.0);
        g.scale(w/360.0,w/360.0);
        g.translate(dx,dy);
        if(form!=Form.NO_PANEL) {
            g.setColor(Color.WHITE);
            g.fillRoundRect(-164,-188,328,376,6,6);
        }
        if(form!=Form.NO_BUTTON) {
            g.setPaint(new GradientPaint(-132,120,new Color(0xa3da96),132,120,new Color(0x1cc6b2)));
            g.fillRoundRect(-132,113,264,49,49,49);
            g.setColor(Color.WHITE);
            g.fillRect(-80,133,160,9);
        }
        if(form!=Form.NO_GAUGE) {
            g.translate(0,-16);
            g.setPaint(new GradientPaint(-54,0,new Color(0xffdf37),54,0,new Color(0xfe4a7a)));
            g.setStroke(new BasicStroke(3));
            if(form==Form.SOLID)g.fillOval(-56,-56,112,112);
            g.drawArc(-53,-53,106,106,-22,224);
            g.setStroke(new BasicStroke(2));
            if(form!=Form.NO_TICKS)for(int i=0;i<=10;i++) {
                double a=Math.toRadians(202-i*22.4);
                double x=Math.cos(a),y=-Math.sin(a);
                g.draw(new Line2D.Double(37*x,37*y,44*x,44*y));
            }
            g.rotate(Math.toRadians(angle));
            g.fillOval(-7,-7,14,14);
            g.fillPolygon(new int[]{-5,5,0},new int[]{0,0,-38},3);
        }
        g.dispose();
        int[] pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        check(SpeedNotice.visible(pixels,w,h)==(form==Form.NORMAL),
                w+"x"+h+" shift "+dx+","+dy+" "+form);
        image.flush();
    }
    public static void main(String[] args) {
        check(!SpeedNotice.visible(null,1080,2400),"null");
        check(!SpeedNotice.visible(new int[64],1080,2400),"short");
        check(!SpeedNotice.visible(new int[1080*720],1080,720),"landscape");
        for(int[] size:new int[][]{{360,800},{720,1280},{1080,2340},{1080,2400},{1440,3360}}) {
            for(Form form:Form.values())verify(size[0],size[1],0,0,51,form);
            verify(size[0],size[1],3,15,-95,Form.NORMAL);
            verify(size[0],size[1],-4,-11,0,Form.NORMAL);
        }
        System.out.println("SpeedNoticeTest OK ("+checks+" checks)");
    }
}
