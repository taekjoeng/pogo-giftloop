package kr.local.giftloop;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.zip.CRC32;

/** A fixed-position button sample. Never retain the input screenshot. */
public final class Patch {
    private static final int MAGIC = 0x50415431; // PAT1
    private static final int MAX_COLS = 64, MAX_ROWS = 28;
    private static final int HEADER = 7 * Integer.BYTES, CRC = Integer.BYTES;
    private static final int RADIUS = 2;
    public static final float THRESHOLD = 0.75f;

    private final int width, height, left, top, w, h, columns, rows;
    private final int[] rgb;
    private final long referenceEdges;

    private Patch(int width, int height, int left, int top, int w, int h, int[] rgb) {
        this.width = width;
        this.height = height;
        this.left = left;
        this.top = top;
        this.w = w;
        this.h = h;
        columns = Math.min(w, MAX_COLS);
        rows = Math.min(h, MAX_ROWS);
        this.rgb = rgb;
        referenceEdges = edges(rgb, true);
    }

    public static Patch learn(int[] pixels, int width, int height,
                              int x, int y, int rectWidth, int rectHeight) {
        int left = x - rectWidth / 2, top = y - rectHeight / 2;
        validate(width, height, left, top, rectWidth, rectHeight);
        if (pixels == null || pixels.length < width * height)
            throw new IllegalArgumentException("Incomplete frame");
        int cols = Math.min(rectWidth, MAX_COLS), rows = Math.min(rectHeight, MAX_ROWS);
        int[] rgb = new int[cols * rows * 3];
        sample(pixels, width, left, top, rectWidth, rectHeight, cols, rows, rgb);
        return new Patch(width, height, left, top, rectWidth, rectHeight, rgb);
    }

    private static void validate(int width, int height, int left, int top, int w, int h) {
        if (width < 8 || height < 8 || width > 32768 || height > 32768
                || w < 8 || h < 8 || left < 0 || top < 0
                || left > width - w || top > height - h)
            throw new IllegalArgumentException("Invalid button bounds");
    }

    // Average each cell so that scaling a crop down preserves thin strokes.
    private static void sample(int[] pixels, int stride, int left, int top,
                               int w, int h, int cols, int rows, int[] dest) {
        int pos = 0;
        for (int j = 0; j < rows; j++) {
            int y0 = top + h * j / rows, y1 = top + h * (j + 1) / rows;
            for (int i = 0; i < cols; i++) {
                int x0 = left + w * i / cols, x1 = left + w * (i + 1) / cols;
                int r = 0, g = 0, b = 0;
                for (int y = y0; y < y1; y++) {
                    for (int x = x0 + y * stride, end = x1 + y * stride; x < end; x++) {
                        int pixel = pixels[x];
                        r += (pixel >>> 16) & 255;
                        g += (pixel >>> 8) & 255;
                        b += pixel & 255;
                    }
                }
                int count = (x1 - x0) * (y1 - y0);
                dest[pos++] = r / count;
                dest[pos++] = g / count;
                dest[pos++] = b / count;
            }
        }
    }

    // Weight the middle of a button more heavily than its common outline.
    private long edges(int[] values, boolean checkDetail) {
        int stride = columns * 3;
        long energy = 0;
        int sharp = 0;
        for (int y = 0, p = 0; y < rows; y++) {
            for (int x = 0; x < columns; x++) {
                int weight = (x >= columns / 4 && x < columns * 3 / 4
                        && y >= rows / 4 && y < rows * 3 / 4) ? 4 : 1;
                for (int c = 0; c < 3; c++, p++) {
                    int dx = x == 0 ? 0 : values[p] - values[p - 3];
                    int dy = y == 0 ? 0 : values[p] - values[p - stride];
                    energy += weight * (dx * dx + dy * dy);
                    if (checkDetail && (Math.abs(dx) >= 18 || Math.abs(dy) >= 18)) sharp++;
                }
            }
        }
        if (checkDetail && (sharp < Math.max(6, values.length / 100)
                || energy < 32L * values.length))
            throw new IllegalArgumentException("Select a distinct icon or label");
        return energy;
    }

    private float similarity(int[] current) {
        long sum = 0, squares = 0;
        for (int i = 0; i < current.length; i++) {
            int d = current[i] -= rgb[i];
            sum += d;
            squares += d * d;
        }
        // Compensate only a small *shared* brightness change. A separate bias
        // per channel could turn a gray, disabled button into an active match.
        double bias = Math.max(-12, Math.min(12, (double) sum / current.length));
        double mse = (squares - 2 * bias * sum) / current.length + bias * bias;
        // A pass requires both RGB RMS <= 12 and changed edge energy <= 10%.
        double cost = mse / 144;
        if (cost >= 16) return 0;
        cost = Math.max(cost, 10.0 * edges(current, false) / referenceEdges);
        return (float) Math.max(0, 1 - 0.25 * Math.sqrt(cost));
    }

    /** Similarity in [0,1]. A different resolution or incomplete input always fails. */
    public float score(int[] pixels, int width, int height) {
        if (width != this.width || height != this.height
                || pixels == null || pixels.length < width * height) return 0;
        int[] current = new int[rgb.length];
        float best = 0;
        for (int radius = 0; radius <= RADIUS; radius++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != radius) continue;
                    int x = left + dx, y = top + dy;
                    if (x < 0 || y < 0 || x > width - w || y > height - h) continue;
                    sample(pixels, width, x, y, w, h, columns, rows, current);
                    best = Math.max(best, similarity(current));
                    if (best == 1) return best;
                }
            }
        }
        return best;
    }

    public boolean matches(int[] pixels, int width, int height) {
        return score(pixels, width, height) >= THRESHOLD;
    }

    public String encode() {
        ByteBuffer buf = ByteBuffer.allocate(HEADER + rgb.length + CRC);
        buf.putInt(MAGIC).putInt(width).putInt(height).putInt(left).putInt(top).putInt(w).putInt(h);
        for (int channel : rgb) buf.put((byte) channel);
        CRC32 crc = new CRC32();
        crc.update(buf.array(), 0, buf.position());
        buf.putInt((int) crc.getValue());
        return Base64.getEncoder().encodeToString(buf.array());
    }

    public static Patch decode(String data) {
        if (data == null || data.length() > 8192)
            throw new IllegalArgumentException("Invalid patch");
        byte[] bytes = Base64.getDecoder().decode(data);
        ByteBuffer buf = ByteBuffer.wrap(bytes);
        if (bytes.length < HEADER + CRC || buf.getInt() != MAGIC)
            throw new IllegalArgumentException("Invalid patch version");
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length - CRC);
        if (buf.getInt(bytes.length - CRC) != (int) crc.getValue())
            throw new IllegalArgumentException("Damaged patch");
        int width = buf.getInt(), height = buf.getInt(), left = buf.getInt(), top = buf.getInt();
        int w = buf.getInt(), h = buf.getInt();
        validate(width, height, left, top, w, h);
        int length = Math.min(w, MAX_COLS) * Math.min(h, MAX_ROWS) * 3;
        if (buf.remaining() != length + CRC) throw new IllegalArgumentException("Bad patch size");
        int[] rgb = new int[length];
        for (int i = 0; i < length; i++) rgb[i] = buf.get() & 255;
        return new Patch(width, height, left, top, w, h, rgb);
    }
}
