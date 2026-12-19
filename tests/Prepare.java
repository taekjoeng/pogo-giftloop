package kr.local.giftloop;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/** Desktop-only calibration helper. Config rows: KEY file.png X Y W H or ? check.png. */
public final class Prepare {
    private static final List<String> POINTS = Arrays.asList(
            "FIRST", "CLOSE", "DISMISS", "PICK", "IDENTITY");
    private static final List<String> SAMPLES = Arrays.asList("LIST", "LOW", "AZ",
            "BY_LEVEL", "BY_NAME", "PROFILE", "OPEN", "ACTIVE", "BAG", "SEND", "GIFT", "LIMIT",
            "HEADER","BY_AVAILABLE","AVAILABLE","ACTIVE_ALT","PROFILE_ALT","STICKER","DRAWER","CATEGORY","POKEMON","APPLIED");
    private static final Pattern ROW = Pattern.compile(
            "([A-Z_]+)\\s+(.+?)\\s+(\\d+)\\s+(\\d+)\\s+(\\d+)\\s+(\\d+)");

    private int width, height;

    private int[] load(Path file) throws IOException {
        BufferedImage image = ImageIO.read(file.toFile());
        if (image == null) throw new IOException("Unreadable image: " + file);
        if (width == 0) {
            width = image.getWidth();
            height = image.getHeight();
        }
        if (width != image.getWidth() || height != image.getHeight())
            throw new IOException("Expected " + width + "x" + height + " pixels: " + file);
        return image.getRGB(0, 0, width, height, null, 0, width);
    }

    private void run(Path config, Path output) throws IOException {
        ImageIO.setUseCache(false);
        Map<String, String> records = new LinkedHashMap<>();
        Map<String, Patch> patches = new LinkedHashMap<>();
        Set<Path> files = new LinkedHashSet<>();
        Path current = null;
        int[] pixels = null;
        int number = 0;
        for (String line : Files.readAllLines(config, StandardCharsets.UTF_8)) {
            number++;
            line = line.replace("\uFEFF", "").trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                boolean diagnostic = line.matches("\\?\\s+.+");
                Matcher row = ROW.matcher(line);
                if (!diagnostic && !row.matches())
                    throw new IllegalArgumentException("Expected KEY image X Y W H or ? image");
                String name = diagnostic ? line.substring(1).trim() : row.group(2);
                Path file = config.resolveSibling(name).normalize();
                files.add(file);
                if (diagnostic) continue;
                String key = row.group(1);
                if (records.containsKey(key) || !(POINTS.contains(key) || SAMPLES.contains(key)))
                    throw new IllegalArgumentException("Unknown or duplicate key: " + key);
                if (!file.equals(current)) {
                    pixels = load(file);
                    current = file;
                }
                int x = Integer.parseInt(row.group(3)), y = Integer.parseInt(row.group(4));
                int w = Integer.parseInt(row.group(5)), h = Integer.parseInt(row.group(6));
                if (w < 8 || h < 8 || x < w / 2 || y < h / 2
                        || x - w / 2 > width - w || y - h / 2 > height - h)
                    throw new IllegalArgumentException("Invalid bounds for " + key);
                String value = x + "," + y + "," + w + "," + h + ",";
                if (SAMPLES.contains(key)) {
                    Patch patch = Patch.learn(pixels, width, height, x, y, w, h);
                    patches.put(key, patch);
                    value += patch.encode();
                }
                records.put(key, value);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Line " + number + ": " + e.getMessage(), e);
            }
        }
        if (records.isEmpty()) throw new IllegalArgumentException("No calibration marks");
        if (Files.exists(output) && Files.isSameFile(output, config))
            throw new IOException("Output cannot overwrite config");
        for (Path file : files) {
            if (Files.exists(output) && Files.isSameFile(output, file))
                throw new IOException("Output cannot overwrite an image");
            pixels = load(file);
            List<String> found = new ArrayList<>();
            for (Map.Entry<String, Patch> e : patches.entrySet())
                if (e.getValue().matches(pixels, width, height)) found.add(e.getKey());
            if (found.contains("HEADER")) found.add("giftY="+Inbox.giftY(pixels,width,height));
            System.out.println(file.getFileName() + " -> " + found);
        }
        List<String> lines = new ArrayList<>();
        lines.add("width=" + width);
        lines.add("height=" + height);
        for (Map.Entry<String, String> e : records.entrySet())
            lines.add(e.getKey() + "=" + e.getValue());
        Files.write(output, lines, StandardCharsets.US_ASCII);
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2)
            throw new IllegalArgumentException("Usage: Prepare config.txt output.txt");
        new Prepare().run(Paths.get(args[0]).toAbsolutePath(), Paths.get(args[1]).toAbsolutePath());
    }
}
