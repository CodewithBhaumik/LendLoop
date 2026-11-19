package com.lendloop.utils;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Loading, scaling, caching and storing of images.
 *
 * <p>Image paths stored in the database use a prefix:
 * {@code res:items/x.png} for pictures bundled with the app (sample data) and
 * {@code upload:<uuid>.jpg} for files users uploaded, which live in the uploads folder.</p>
 */
public final class ImageUtil {

    public static final String RESOURCE_PREFIX = "res:";
    public static final String UPLOAD_PREFIX = "upload:";
    private static final long MAX_UPLOAD_BYTES = 10L * 1024 * 1024;
    private static final int MAX_STORED_EDGE = 1400;

    private static final Map<String, BufferedImage> ORIGINALS = lruCache(48);
    private static final Map<String, BufferedImage> SCALED = lruCache(220);

    private ImageUtil() {
    }

    private static Map<String, BufferedImage> lruCache(int max) {
        return Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
                return size() > max;
            }
        });
    }

    /** Loads an image by its stored path; returns null when it cannot be found or read. */
    public static BufferedImage load(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        BufferedImage cached = ORIGINALS.get(path);
        if (cached != null) {
            return cached;
        }
        BufferedImage image = null;
        try {
            if (path.startsWith(RESOURCE_PREFIX)) {
                try (InputStream in = ImageUtil.class.getResourceAsStream("/images/" + path.substring(RESOURCE_PREFIX.length()))) {
                    image = in == null ? null : ImageIO.read(in);
                }
            } else if (path.startsWith(UPLOAD_PREFIX)) {
                Path file = AppConfig.uploadsDirectory().resolve(path.substring(UPLOAD_PREFIX.length())).normalize();
                if (file.startsWith(AppConfig.uploadsDirectory()) && Files.isRegularFile(file)) {
                    image = ImageIO.read(file.toFile());
                }
            }
        } catch (IOException e) {
            image = null;
        }
        if (image != null) {
            ORIGINALS.put(path, image);
        }
        return image;
    }

    /** Image scaled and centre-cropped to exactly fill w x h (like CSS object-fit: cover). Cached. */
    public static BufferedImage cover(String path, int w, int h) {
        String key = path + "#" + w + "x" + h;
        BufferedImage cached = SCALED.get(key);
        if (cached != null) {
            return cached;
        }
        BufferedImage source = load(path);
        if (source == null) {
            return null;
        }
        BufferedImage result = cover(source, w, h);
        SCALED.put(key, result);
        return result;
    }

    public static BufferedImage cover(BufferedImage src, int w, int h) {
        w = Math.max(1, w);
        h = Math.max(1, h);
        double scale = Math.max(w / (double) src.getWidth(), h / (double) src.getHeight());
        int sw = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int sh = Math.max(1, (int) Math.round(src.getHeight() * scale));
        BufferedImage scaled = scale(src, sw, sh);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(scaled, (w - sw) / 2, (h - sh) / 2, null);
        g.dispose();
        return out;
    }

    /** High-quality downscale in halving steps (much smoother than a single bilinear step). */
    public static BufferedImage scale(BufferedImage src, int w, int h) {
        BufferedImage current = src;
        int cw = src.getWidth();
        int ch = src.getHeight();
        do {
            cw = cw / 2 >= w ? cw / 2 : w;
            ch = ch / 2 >= h ? ch / 2 : h;
            BufferedImage next = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(current, 0, 0, cw, ch, null);
            g.dispose();
            current = next;
        } while (cw != w || ch != h);
        return current;
    }

    /** Checks that a file is a readable image of a sensible size, with a friendly message otherwise. */
    public static BufferedImage readUserImage(File file) throws IOException {
        if (file == null || !file.isFile()) {
            throw new IOException("The selected file does not exist.");
        }
        if (file.length() > MAX_UPLOAD_BYTES) {
            throw new IOException("Images must be smaller than 10 MB.");
        }
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (!(name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".gif") || name.endsWith(".bmp"))) {
            throw new IOException("Please choose a PNG, JPG, GIF or BMP image.");
        }
        BufferedImage image = ImageIO.read(file);
        if (image == null) {
            throw new IOException("That file could not be read as an image.");
        }
        if (image.getWidth() < 64 || image.getHeight() < 64) {
            throw new IOException("The image is too small (minimum 64 x 64 pixels).");
        }
        return image;
    }

    /**
     * Copies an uploaded picture into the uploads folder. The image is re-encoded (which
     * strips metadata such as GPS location), limited to 1400 px and given a random name.
     *
     * @return the path to store in the database, e.g. {@code upload:3f2a...jpg}
     */
    public static String storeUpload(File file) throws IOException {
        BufferedImage image = readUserImage(file);
        int longest = Math.max(image.getWidth(), image.getHeight());
        if (longest > MAX_STORED_EDGE) {
            double f = MAX_STORED_EDGE / (double) longest;
            image = scale(image, (int) Math.round(image.getWidth() * f), (int) Math.round(image.getHeight() * f));
        }
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
        g.drawImage(image, 0, 0, null);
        g.dispose();

        String fileName = UUID.randomUUID().toString().replace("-", "") + ".jpg";
        Path target = AppConfig.uploadsDirectory().resolve(fileName);
        writeJpeg(rgb, target.toFile(), 0.9f);
        return UPLOAD_PREFIX + fileName;
    }

    private static void writeJpeg(BufferedImage image, File target, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(quality);
        try (ImageOutputStream out = ImageIO.createImageOutputStream(target)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
    }

    public static void savePng(BufferedImage image, File target) throws IOException {
        if (!ImageIO.write(image, "png", target)) {
            throw new IOException("PNG writer not available");
        }
    }
}
