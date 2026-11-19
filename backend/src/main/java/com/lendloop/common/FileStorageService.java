package com.lendloop.common;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Stores uploaded images. Every upload is decoded and re-encoded as JPEG: that rejects files
 * that are not really images, limits the size and strips metadata such as GPS location.
 * Public images (listing photos, avatars) and private ones (complaint evidence) live in
 * different folders; only the public folder is served without a login check.
 */
@Service
public class FileStorageService {

    public enum Folder { PUBLIC, EVIDENCE }

    private static final Pattern SAFE_NAME = Pattern.compile("^[a-f0-9-]{36}\\.jpg$");
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final int MAX_EDGE = 1600;
    private static final int MIN_EDGE = 64;

    private final Path root;

    public FileStorageService(AppProperties props) {
        this.root = Paths.get(props.uploadsDir()).toAbsolutePath().normalize();
    }

    /** Saves the image and returns the stored path, e.g. {@code upload:3f6c...jpg}. */
    public String store(MultipartFile file, Folder folder) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Choose an image to upload.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("Images can be at most 10 MB.");
        }
        BufferedImage image;
        try (InputStream in = file.getInputStream()) {
            image = ImageIO.read(in);
        } catch (IOException e) {
            image = null;
        }
        if (image == null) {
            throw ApiException.badRequest("That file is not a supported image (use JPG or PNG).");
        }
        if (image.getWidth() < MIN_EDGE || image.getHeight() < MIN_EDGE) {
            throw ApiException.badRequest("The image is too small (minimum 64 x 64 pixels).");
        }
        String name = UUID.randomUUID() + ".jpg";
        try {
            Path dir = root.resolve(folder.name().toLowerCase());
            Files.createDirectories(dir);
            writeJpeg(scaleDown(image), dir.resolve(name));
        } catch (IOException e) {
            throw new IllegalStateException("Could not save the image", e);
        }
        return (folder == Folder.EVIDENCE ? "evidence:" : "upload:") + name;
    }

    /** A stored file, or empty when the name is unknown or not a safe file name. */
    public Optional<Resource> load(String storedName, Folder folder) {
        if (storedName == null || !SAFE_NAME.matcher(storedName).matches()) {
            return Optional.empty();
        }
        Path file = root.resolve(folder.name().toLowerCase()).resolve(storedName).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            return Optional.empty();
        }
        return Optional.of(new FileSystemResource(file));
    }

    private static BufferedImage scaleDown(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        double scale = Math.min(1.0, (double) MAX_EDGE / Math.max(w, h));
        int nw = (int) Math.round(w * scale);
        int nh = (int) Math.round(h * scale);
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, nw, nh);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    private static void writeJpeg(BufferedImage image, Path target) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(0.85f);
        try (ImageOutputStream out = ImageIO.createImageOutputStream(target.toFile())) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}
