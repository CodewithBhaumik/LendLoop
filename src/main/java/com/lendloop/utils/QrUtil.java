package com.lendloop.utils;

import com.formdev.flatlaf.extras.FlatSVGUtils;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * QR code generation and decoding with ZXing.
 *
 * <p>Codes are generated with the highest error-correction level (H, about 30% recovery),
 * which leaves room for the rounded "dot" styling and the LendLoop logo in the centre
 * while staying readable by any scanner.</p>
 */
public final class QrUtil {

    private static final Color DOT = new Color(0x0F172A);
    private static final Color FINDER = new Color(0x4338CA);
    private static final int QUIET_MODULES = 3;

    private QrUtil() {
    }

    /** Renders a branded QR image of the given pixel size. */
    public static BufferedImage render(String payload, int size) {
        BitMatrix matrix;
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H);
            hints.put(EncodeHintType.MARGIN, 0);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints);
        } catch (WriterException e) {
            throw new IllegalArgumentException("Could not encode QR payload", e);
        }

        int modules = matrix.getWidth();
        double cell = size / (double) (modules + QUIET_MODULES * 2);
        double offset = QUIET_MODULES * cell;

        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, size, size);

        // Data modules as soft rounded squares
        g.setColor(DOT);
        for (int y = 0; y < modules; y++) {
            for (int x = 0; x < modules; x++) {
                if (matrix.get(x, y) && !inFinder(x, y, modules)) {
                    double px = offset + x * cell;
                    double py = offset + y * cell;
                    g.fill(new RoundRectangle2D.Double(px + cell * 0.04, py + cell * 0.04, cell * 0.92, cell * 0.92,
                            cell * 0.55, cell * 0.55));
                }
            }
        }

        // Three finder patterns drawn as rounded squares in the brand colour
        drawFinder(g, offset, offset, cell);
        drawFinder(g, offset + (modules - 7) * cell, offset, cell);
        drawFinder(g, offset, offset + (modules - 7) * cell, cell);

        // Logo badge in the centre (covers < 6% of modules; level H recovers up to 30%)
        double badge = Math.round(modules * 0.2) * cell;
        double bx = (size - badge) / 2.0;
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Double(bx - cell * 0.5, bx - cell * 0.5, badge + cell, badge + cell, cell * 2.4, cell * 2.4));
        try {
            BufferedImage logo = FlatSVGUtils.svg2image(QrUtil.class.getResource("/images/logo.svg"),
                    (int) Math.round(badge), (int) Math.round(badge));
            g.drawImage(logo, (int) Math.round(bx), (int) Math.round(bx), null);
        } catch (RuntimeException ignored) {
            // the code is still valid without the logo
        }
        g.dispose();
        return image;
    }

    private static boolean inFinder(int x, int y, int modules) {
        return (x < 7 && y < 7) || (x >= modules - 7 && y < 7) || (x < 7 && y >= modules - 7);
    }

    private static void drawFinder(Graphics2D g, double x, double y, double cell) {
        g.setColor(FINDER);
        g.fill(new RoundRectangle2D.Double(x, y, 7 * cell, 7 * cell, cell * 2.6, cell * 2.6));
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Double(x + cell, y + cell, 5 * cell, 5 * cell, cell * 1.8, cell * 1.8));
        g.setColor(FINDER);
        g.fill(new RoundRectangle2D.Double(x + 2 * cell, y + 2 * cell, 3 * cell, 3 * cell, cell * 1.2, cell * 1.2));
    }

    /** Decodes the first QR code found in an image (photo, screenshot or webcam frame). */
    public static Optional<String> decode(BufferedImage image) {
        if (image == null) {
            return Optional.empty();
        }
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE));
        LuminanceSource source = new BufferedImageLuminanceSource(image);
        MultiFormatReader reader = new MultiFormatReader();
        try {
            return Optional.of(reader.decode(new BinaryBitmap(new HybridBinarizer(source)), hints).getText());
        } catch (NotFoundException e) {
            // A second binarizer copes better with evenly lit screenshots and printouts
            try {
                return Optional.of(reader.decode(new BinaryBitmap(new GlobalHistogramBinarizer(source)), hints).getText());
            } catch (NotFoundException ignored) {
                return Optional.empty();
            }
        }
    }
}
