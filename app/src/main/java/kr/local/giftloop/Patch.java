package kr.local.giftloop;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.zip.CRC32;

/** A button sample. Never retain the input screenshot. */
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

    /**
     * Search a bounded area of a new display. The return value is the observed
     * center (y << 16 | x), or -1 if no unique button can be confirmed.
     */
    int locate(int[] pixels, int width, int height, int centerX, int centerY,
               int targetWidth, int targetHeight, int radiusX, int radiusY) {
        return locate(pixels, width, height, centerX, centerY, targetWidth, targetHeight,
                radiusX, radiusY, false);
    }

    /** The friend tab's label can have changing social badges to either side. */
    int locateText(int[] pixels, int width, int height, int centerX, int centerY,
                   int targetWidth, int targetHeight, int radiusX, int radiusY) {
        return locate(pixels, width, height, centerX, centerY, targetWidth, targetHeight,
                radiusX, radiusY, true);
    }

    private int locate(int[] pixels, int width, int height, int centerX, int centerY,
                       int targetWidth, int targetHeight, int radiusX, int radiusY, boolean textOnly) {
        if (width < 8 || height < 8 || width > 32768 || height > 32768
                || pixels == null || pixels.length < width * height
                || targetWidth < 8 || targetHeight < 8 || targetWidth > width || targetHeight > height
                || centerX < 0 || centerY < 0 || centerX >= width || centerY >= height
                || radiusX < 0 || radiusY < 0 || radiusX > width || radiusY > height) return -1;
        Grid g = grid;
        if (g == null || g.stride != width || g.tw != targetWidth || g.th != targetHeight
                || g.textOnly != textOnly) {
            int fw = w * width / this.width, fh = h * width / this.width;
            int dw = targetWidth - fw, dh = targetHeight - fh;
            boolean roundDown = width < this.width && fw >= 8 && fh >= 8
                    && dw >= 0 && dw <= 1 && dh >= 0 && dh <= 1 && dw + dh > 0;
            grid = g = new Grid(width, targetWidth, targetHeight, textOnly,
                    roundDown ? new Grid(width, fw, fh, textOnly, null) : null);
        }
        int hit = search(pixels, width, height, centerX, centerY, radiusX, radiusY, g);
        // A small phone can truncate the projected size instead of rounding.
        // Never use this fallback if the initial search found competing matches.
        if (hit == -1 && g.truncated != null)
            hit = search(pixels, width, height, centerX, centerY, radiusX, radiusY, g.truncated);
        return hit < 0 ? -1 : hit;
    }

    private int search(int[] pixels, int width, int height, int centerX, int centerY,
                       int radiusX, int radiusY, Grid g) {
        int targetWidth = g.tw, targetHeight = g.th;
        int x0 = Math.max(0, centerX - targetWidth / 2 - radiusX);
        int y0 = Math.max(0, centerY - targetHeight / 2 - radiusY);
        int x1 = Math.min(width - targetWidth, centerX - targetWidth / 2 + radiusX);
        int y1 = Math.min(height - targetHeight, centerY - targetHeight / 2 + radiusY);
        int bestX = -1, bestY = -1, best = Integer.MAX_VALUE;
        for (int y = y0; y <= y1; ++y) {
            for (int x = x0; x <= x1; ++x) {
                int cost = g.compare(pixels, y * width + x);
                if (cost < 0) continue;
                // Adjacent hits around one peak are normal after resampling.
                if (bestX >= 0 && (Math.abs(x - bestX) > Math.max(3, targetWidth / 6)
                        || Math.abs(y - bestY) > Math.max(3, targetHeight / 6))) return -2;
                if (cost < best) { best = cost; bestX = x; bestY = y; }
            }
        }
        if (bestX < 0) return -1;
        return ((bestY + targetHeight / 2) << 16) | (bestX + targetWidth / 2);
    }

    private volatile Grid grid;

    // Compare area averages instead of single pixels or a stretched full frame.
    // Only the reference colors and native offsets are cached.
    private final class Grid {
        final int stride, tw, th, n, limit;
        final boolean textOnly;
        final Grid truncated;
        final int[] offset, cw, ch, ref, probes = new int[12];

        Grid(int stride, int tw, int th, boolean textOnly, Grid truncated) {
            this.stride = stride;
            this.tw = tw;
            this.th = th;
            this.textOnly = textOnly;
            this.truncated = truncated;
            int full = Math.min(tw, columns / 2), lines = Math.min(th, rows / 2);
            int side = textOnly ? full / 4 : 0;
            int cols = full - 2 * side;
            n = cols * lines;
            offset = new int[n]; cw = new int[n]; ch = new int[n]; ref = new int[n];
            int rs = 0, gs = 0, bs = 0;
            for (int j = 0, k = 0; j < lines; j++) {
                for (int i = side; i < full - side; i++, k++) {
                    int x = (i * tw + full / 2) / full, y = (j * th + lines / 2) / lines;
                    offset[k] = y * stride + x;
                    cw[k] = ((i + 1) * tw + full / 2) / full - x;
                    ch[k] = ((j + 1) * th + lines / 2) / lines - y;
                    int r = 0, g = 0, b = 0, count = 0;
                    // Small labels (e.g. a thin selection indicator) can have
                    // fewer native pixels than stored samples on a 720p phone.
                    int x0 = tw < columns ? x : i * columns / full;
                    int y0 = th < rows ? y : j * rows / lines;
                    int x1 = tw < columns ? x + cw[k] : (i + 1) * columns / full;
                    int y1 = th < rows ? y + ch[k] : (j + 1) * rows / lines;
                    for (int v = y0; v < y1; v++) {
                        int sy = th < rows ? (2 * v + 1) * rows / (2 * th) : v;
                        for (int u = x0; u < x1; u++) {
                            int sx = tw < columns ? (2 * u + 1) * columns / (2 * tw) : u;
                            int p = (sy * columns + sx) * 3;
                            r += rgb[p]; g += rgb[p + 1]; b += rgb[p + 2]; count++;
                        }
                    }
                    r /= count; g /= count; b /= count;
                    ref[k] = (r << 16) | (g << 8) | b;
                    rs += r; gs += g; bs += b;
                }
            }
            // Probe one high-contrast cell per sector first. Most wrong windows
            // can be rejected before scanning even one complete row.
            int[] strongest = new int[probes.length];
            int variance = 0;
            for (int k = 0; k < n; k++) {
                int r = (ref[k] >> 16) - rs / n, g = (ref[k] >> 8 & 255) - gs / n;
                int b = (ref[k] & 255) - bs / n;
                int d = r * r + g * g + b * b;
                variance += d;
                int sector = (k / cols * 3 / lines) * 4 + (k % cols * 4 / cols);
                if (d >= strongest[sector]) { strongest[sector] = d; probes[sector] = k; }
            }
            for (int i = 0; i < probes.length; i++) {
                for (int j = i + 1; j < probes.length; j++) {
                    if (strongest[i] < strongest[j]) {
                        int s = strongest[i]; strongest[i] = strongest[j]; strongest[j] = s;
                        int k = probes[i]; probes[i] = probes[j]; probes[j] = k;
                    }
                }
            }
            limit = Math.min(18 * 18 * n * 3, variance / 4);
        }

        private int color(int[] frame, int start, int k) {
            int r = 0, g = 0, b = 0, w = cw[k], h = ch[k];
            int pos = start + offset[k];
            for (int j = 0; j < h; j++, pos += stride) {
                for (int p = pos; p < pos + w; p++) {
                    int c = frame[p];
                    r += c >>> 16 & 255; g += c >>> 8 & 255; b += c & 255;
                }
            }
            int count = w * h;
            return ((r / count) << 16) | ((g / count) << 8) | (b / count);
        }

        int compare(int[] frame, int start) {
            if (limit == 0) return -1;
            int sum = 0, error = 0, large = 0;
            // Allow for at most 12 levels of shared brightness bias, never
            // per-channel gains that could mask a disabled (gray) icon.
            for (int i = -probes.length; i < n; i++) {
                if (i == 0) { sum = 0; error = 0; }
                int k = i < 0 ? probes[i + probes.length] : i;
                int c = color(frame, start, k), t = ref[k];
                int r = (c >> 16) - (t >> 16), g = (c >> 8 & 255) - (t >> 8 & 255);
                int b = (c & 255) - (t & 255);
                sum += r + g + b;
                int delta = r * r + g * g + b * b;
                error += delta;
                if (i < 0) {
                    int budget = i + probes.length < 3 ? 3 * 3 * 42 * 42 : probes.length * 3 * 30 * 30;
                    if (error > budget) return -1;
                    continue;
                }
                // A small but semantically significant change, e.g. a reversed
                // arrow on a sort button, must not vanish in the average.
                if (delta > 3 * 50 * 50 && ++large > 2) return -1;
                if (error > (18 + 12) * (18 + 12) * n * 3) return -1;
            }
            int bias = Math.max(-12, Math.min(12, sum / (n * 3)));
            int cost = error - 2 * bias * sum + 3 * n * bias * bias;
            return cost <= limit ? cost : -1;
        }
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
