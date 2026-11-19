package com.lendloop.view.components;

import com.lendloop.view.theme.Theme;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Painting helpers shared by the custom components: anti-aliasing and soft drop shadows. */
public final class Gfx {

    private static final Map<String, BufferedImage> SHADOWS = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
            return size() > 80;
        }
    });

    private Gfx() {
    }

    /** A copy of the graphics context with high-quality rendering enabled. Dispose it after use. */
    public static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        Object desktopHints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (desktopHints instanceof Map<?, ?>) {
            g2.addRenderingHints((Map<?, ?>) desktopHints);
        } else {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        }
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g2;
    }

    public static RoundRectangle2D round(double x, double y, double w, double h, double radius) {
        return new RoundRectangle2D.Double(x, y, w, h, radius * 2, radius * 2);
    }

    /**
     * Paints a blurred shadow behind a rounded rectangle at (x, y, w, h).
     *
     * @param blur    blur radius in pixels
     * @param offsetY how far the shadow is pushed down
     * @param opacity 0..1 strength of the shadow
     */
    public static void shadow(Graphics2D g, int x, int y, int w, int h, int radius, int blur, int offsetY, float opacity) {
        if (w <= 0 || h <= 0 || opacity <= 0f) {
            return;
        }
        BufferedImage img = shadowImage(w, h, radius, blur);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver.derive(Math.min(1f, opacity)));
        g2.drawImage(img, x - blur * 2, y - blur * 2 + offsetY, null);
        g2.dispose();
    }

    private static BufferedImage shadowImage(int w, int h, int radius, int blur) {
        String key = w + "x" + h + "r" + radius + "b" + blur;
        BufferedImage cached = SHADOWS.get(key);
        if (cached != null) {
            return cached;
        }
        int pad = blur * 2;
        int iw = w + pad * 2;
        int ih = h + pad * 2;
        int[] alpha = new int[iw * ih];
        // Rasterise the rounded shape into an alpha mask
        BufferedImage mask = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_ARGB);
        Graphics2D mg = mask.createGraphics();
        mg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        mg.setColor(Color.BLACK);
        mg.fill(round(pad, pad, w, h, radius));
        mg.dispose();
        int[] px = mask.getRGB(0, 0, iw, ih, null, 0, iw);
        for (int i = 0; i < px.length; i++) {
            alpha[i] = px[i] >>> 24;
        }
        // Three box-blur passes approximate a Gaussian blur
        int r = Math.max(1, blur / 2);
        int[] tmp = new int[alpha.length];
        for (int pass = 0; pass < 3; pass++) {
            boxBlurHorizontal(alpha, tmp, iw, ih, r);
            boxBlurVertical(tmp, alpha, iw, ih, r);
        }
        int rgb = Theme.SHADOW.getRGB() & 0x00FFFFFF;
        for (int i = 0; i < px.length; i++) {
            px[i] = (alpha[i] << 24) | rgb;
        }
        BufferedImage out = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, iw, ih, px, 0, iw);
        SHADOWS.put(key, out);
        return out;
    }

    private static void boxBlurHorizontal(int[] src, int[] dst, int w, int h, int r) {
        int div = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int sum = 0;
            for (int i = -r; i <= r; i++) {
                sum += (i >= 0 && i < w) ? src[row + i] : 0;
            }
            for (int x = 0; x < w; x++) {
                dst[row + x] = sum / div;
                int out = x - r;
                int in = x + r + 1;
                sum -= (out >= 0) ? src[row + out] : 0;
                sum += (in < w) ? src[row + in] : 0;
            }
        }
    }

    private static void boxBlurVertical(int[] src, int[] dst, int w, int h, int r) {
        int div = r * 2 + 1;
        for (int x = 0; x < w; x++) {
            int sum = 0;
            for (int i = -r; i <= r; i++) {
                sum += (i >= 0 && i < h) ? src[i * w + x] : 0;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = sum / div;
                int out = y - r;
                int in = y + r + 1;
                sum -= (out >= 0) ? src[out * w + x] : 0;
                sum += (in < h) ? src[in * w + x] : 0;
            }
        }
    }
}
