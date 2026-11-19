package com.lendloop.view.components;

import com.lendloop.utils.ImageUtil;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Item photo drawn "cover" style with rounded corners. Items without a photo get a
 * tasteful placeholder in their category colour.
 */
public class ItemImage extends JComponent {

    private String imagePath;
    private BufferedImage directImage;
    private Color accent;
    private String iconKey;
    private int radius = Theme.RADIUS;
    private final Dimension preferred;

    public ItemImage(String imagePath, Color accent, String iconKey, int width, int height) {
        this.imagePath = imagePath;
        this.accent = accent == null ? Theme.PRIMARY : accent;
        this.iconKey = iconKey == null ? "package" : iconKey;
        this.preferred = new Dimension(width, height);
        setOpaque(false);
    }

    public ItemImage setRadius(int radius) {
        this.radius = radius;
        return this;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
        this.directImage = null;
        repaint();
    }

    /** Shows an in-memory image (e.g. a photo picked but not yet saved). */
    public void setImage(BufferedImage image) {
        this.directImage = image;
        repaint();
    }

    public void setPlaceholder(Color accent, String iconKey) {
        this.accent = accent;
        this.iconKey = iconKey;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return isPreferredSizeSet() ? super.getPreferredSize() : preferred;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        paintImage(g2, 0, 0, getWidth(), getHeight(), radius, false, 1.0, imagePath, directImage, accent, iconKey, this);
        g2.dispose();
    }

    /** Rounded rectangle with only the top corners rounded. */
    public static Shape topRounded(double x, double y, double w, double h, double r) {
        Area area = new Area(new RoundRectangle2D.Double(x, y, w, h + r * 2, r * 2, r * 2));
        area.intersect(new Area(new Rectangle2D.Double(x, y, w, h)));
        return area;
    }

    /** Shared painter used by this component and by the custom-painted item cards. */
    public static void paintImage(Graphics2D g2, int x, int y, int w, int h, int radius, boolean topOnly, double zoom,
                                  String path, BufferedImage direct, Color accent, String iconKey, JComponent observer) {
        Shape clipShape = topOnly ? topRounded(x, y, w, h, radius) : Gfx.round(x, y, w, h, radius);
        Graphics2D g = (Graphics2D) g2.create();
        g.clip(clipShape);
        double scale = g2.getTransform().getScaleX();
        int zw = (int) Math.round(w * zoom);
        int zh = (int) Math.round(h * zoom);
        BufferedImage img = direct != null
                ? ImageUtil.cover(direct, (int) Math.ceil(zw * scale), (int) Math.ceil(zh * scale))
                : path == null ? null : ImageUtil.cover(path, (int) Math.ceil(zw * scale), (int) Math.ceil(zh * scale));
        if (img != null) {
            g.drawImage(img, x - (zw - w) / 2, y - (zh - h) / 2, zw, zh, null);
        } else {
            paintPlaceholder(g, x, y, w, h, accent, iconKey, observer);
        }
        g.dispose();
    }

    public static void paintPlaceholder(Graphics2D g, int x, int y, int w, int h, Color accent, String iconKey, JComponent observer) {
        g.setPaint(new GradientPaint(x, y, Theme.tint(accent, 0.9), x + w, y + h, Theme.tint(accent, 0.74)));
        g.fillRect(x, y, w, h);
        g.setColor(new Color(255, 255, 255, 70));
        int big = (int) (Math.max(w, h) * 0.55);
        g.fillOval(x + w - big / 2 - 10, y - big / 3, big, big);
        int iconSize = (int) Math.max(24, Math.min(w, h) * 0.34);
        Icons.get(iconKey, iconSize, Theme.shade(accent, 0.15))
                .paintIcon(observer, g, x + (w - iconSize) / 2, y + (h - iconSize) / 2);
    }
}
