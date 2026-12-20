package kr.local.giftloop;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/** Reconstruct only the small public button samples, without personal screenshots. */
public final class ScaledPatchTest {
    static final class Icon {
        final Patch patch;
        final BufferedImage image;
        final int w, h;
        Icon(String data) {
            patch = Patch.decode(data);
            ByteBuffer buf = ByteBuffer.wrap(Base64.getDecoder().decode(data));
            buf.position(20);
            w = buf.getInt();
            h = buf.getInt();
            int cols = Math.min(64, w), rows = Math.min(28, h);
            image = new BufferedImage(cols, rows, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < cols; x++) {
                    int rgb = ((buf.get() & 255) << 16) | ((buf.get() & 255) << 8) | (buf.get() & 255);
                    image.setRGB(x, y, rgb);
                }
            }
        }
        int scaled(int n, int width) { return (n * width + 540) / 1080; }
        void draw(int[] a, int width, int x, int y, Object filter, boolean gray) {
            draw(a, width, x, y, filter, gray, false);
        }
        void draw(int[] a, int width, int x, int y, Object filter, boolean gray, boolean truncate) {
            int tw = truncate ? w * width / 1080 : scaled(w, width);
            int th = truncate ? h * width / 1080 : scaled(h, width);
            BufferedImage scaled = new BufferedImage(tw, th, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, filter);
            g.drawImage(image, 0, 0, tw, th, null);
            g.dispose();
            for (int row = 0; row < th; row++) {
                for (int col = 0; col < tw; col++) {
                    int c = scaled.getRGB(col, row);
                    if (gray) c = ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) / 3 * 0x010101;
                    a[(y - th / 2 + row) * width + x - tw / 2 + col] = c;
                }
            }
        }
        int find(int[] frame, int width, int x, int y, int rx, int ry) {
            return patch.locate(frame, width, frame.length / width, x, y, scaled(w,width), scaled(h,width), rx, ry);
        }
    }

    private static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
    }

    public static void main(String[] args) throws Exception {
        Properties pins = new Properties();
        try (FileInputStream f = new FileInputStream(args[0])) { pins.load(f); }
        Map<String, Icon> icons = new TreeMap<>();
        for (String key : pins.stringPropertyNames()) {
            String[] parts = pins.getProperty(key).split(",");
            if (parts.length == 5) icons.put(key, new Icon(parts[4]));
        }
        check(icons.size() >= 20, "incomplete profile");
        for (int width : new int[]{720, 1024, 1080, 1440}) {
            int height = width * 2, x = width / 2, y = height / 2;
            int[] a = new int[width * height];
            for (Map.Entry<String, Icon> entry : icons.entrySet()) {
                String name = width + " " + entry.getKey();
                Icon icon = entry.getValue();
                for (Object filter : new Object[]{RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR}) {
                    Arrays.fill(a, 0xffeeeeee);
                    check(icon.find(a, width, x, y, 8, 32) < 0, name + " uniform");
                    icon.draw(a, width, x - 5, y + 21, filter, false);
                    int pos = icon.find(a, width, x, y, 8, 32);
                    check(pos >= 0 && Math.abs((pos & 65535) - (x - 5)) <= 2
                            && Math.abs((pos >>> 16) - (y + 21)) <= 2, name + " " + filter);
                    check(icon.find(a, width, x, y, 3, 3) == -1, name + " distant");
                    if (width < 1080) {
                        Arrays.fill(a, 0xffeeeeee);
                        icon.draw(a, width, x + 3, y - 16, filter, false, true);
                        int small = icon.find(a, width, x, y, 8, 32);
                        check(small >= 0 && Math.abs((small & 65535) - (x + 3)) <= 2
                                && Math.abs((small >>> 16) - (y - 16)) <= 2, name + " truncated bounds");
                    }
                }
            }
            for (String key : new String[]{"ACTIVE", "ACTIVE_ALT", "OPEN", "SEND", "STICKER"}) {
                Icon icon = icons.get(key);
                Arrays.fill(a, 0xffeeeeee);
                icon.draw(a,width,x,y,RenderingHints.VALUE_INTERPOLATION_BILINEAR,true);
                check(icon.find(a, width, x, y, 8, 32) < 0, key + " gray");
            }
            for (String[] pair : new String[][]{{"LOW","AZ"}, {"LOW","AVAILABLE"}, {"AZ","AVAILABLE"},
                    {"OPEN","SEND"}, {"STICKER","APPLIED"}}) {
                for (int i = 0; i < 2; i++) {
                    Arrays.fill(a, 0xffeeeeee);
                    icons.get(pair[i]).draw(a,width,x,y,RenderingHints.VALUE_INTERPOLATION_BILINEAR,false);
                    check(icons.get(pair[1-i]).find(a,width,x,y,8,32) < 0, "confused " + Arrays.toString(pair));
                }
            }
            for (String key : new String[]{"LOW", "AZ", "AVAILABLE"}) {
                Icon icon = icons.get(key);
                Arrays.fill(a, 0xffeeeeee);
                icon.draw(a, width, x, y, RenderingHints.VALUE_INTERPOLATION_BILINEAR, false);
                int tw = icon.scaled(icon.w, width), th = icon.scaled(icon.h, width);
                // Flip only the arrow to the right, leaving the main icon unchanged.
                for (int u = 41 * tw / 64; u < tw; u++) {
                    for (int v = 0; v < th / 2; v++) {
                        int p = (y - th / 2 + v) * width + x - tw / 2 + u;
                        int q = p + (th - 1 - 2*v) * width;
                        int c = a[p]; a[p] = a[q]; a[q] = c;
                    }
                }
                check(icon.find(a, width, x, y, 8, 32) < 0, key + " reversed order");
            }
            Icon tab = icons.get("HEADER");
            int tw = tab.scaled(tab.w, width), th = tab.scaled(tab.h, width);
            Arrays.fill(a, 0xffffffff);
            tab.draw(a, width, x, y, RenderingHints.VALUE_INTERPOLATION_BILINEAR, false);
            int left = x + tab.scaled(62, width);
            for (int v = y - th / 2; v < y + th / 4; ++v) {
                Arrays.fill(a, v * width + left, v * width + x + tw / 2, 0xffff7c14);
            }
            check(tab.find(a, width, x, y, 8, 32) == -1, "badge masks full template");
            int found = tab.patch.locateText(a, width, height, x-4, y-14, tw, th, 8, 32);
            check(found >= 0 && Math.abs((found & 65535) - x) <= 2 && Math.abs((found >>> 16) - y) <= 2,
                    "center text + badge " + width);
            for (int v = y - th; v <= y + th; ++v)
                Arrays.fill(a, v * width + x - tw / 2, v * width + left, 0xffffffff);
            check(tab.patch.locateText(a, width, height, x, y, tw, th, 8, 32) == -1, "badge alone");

            Icon send = icons.get("SEND");
            Arrays.fill(a, 0xffeeeeee);
            send.draw(a,width,x,y-48,RenderingHints.VALUE_INTERPOLATION_BILINEAR,false);
            send.draw(a,width,x,y+48,RenderingHints.VALUE_INTERPOLATION_BILINEAR,false);
            check(send.find(a,width,x,y,8,64) == -1, "ambiguous");
            check(send.find(a,width,0,0,8,32) == -1, "out of bounds");
            check(send.patch.locate(null,width,height,x,y,160,60,8,32) == -1, "null");
            check(send.patch.locate(new int[4],width,height,x,y,160,60,8,32) == -1, "short");
        }
        System.out.println("ScaledPatchTest OK");
    }
}
