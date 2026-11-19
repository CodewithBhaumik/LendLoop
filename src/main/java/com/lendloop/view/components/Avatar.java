package com.lendloop.view.components;

import com.lendloop.model.User;
import com.lendloop.utils.ImageUtil;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/** Circular profile picture, or coloured initials when the user has no photo. */
public class Avatar extends JComponent {

    private String name;
    private String imagePath;
    private final int size;
    private boolean ring;

    public Avatar(String name, String imagePath, int size) {
        this.name = name;
        this.imagePath = imagePath;
        this.size = size;
        setOpaque(false);
    }

    public Avatar(User user, int size) {
        this(user == null ? "?" : user.getFullName(), user == null ? null : user.getAvatarPath(), size);
    }

    public void setUser(String name, String imagePath) {
        this.name = name;
        this.imagePath = imagePath;
        repaint();
    }

    /** Draws a white ring around the avatar (useful on coloured backgrounds). */
    public Avatar withRing() {
        this.ring = true;
        return this;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(size, size);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        int s = Math.min(getWidth(), getHeight());
        paint(g2, (getWidth() - s) / 2, (getHeight() - s) / 2, s, name, imagePath);
        if (ring) {
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new Ellipse2D.Double(1, 1, s - 2, s - 2));
        }
        g2.dispose();
    }

    public static Color colorFor(String name) {
        int h = name == null ? 0 : Math.abs(name.hashCode());
        return Theme.AVATAR_COLORS[h % Theme.AVATAR_COLORS.length];
    }

    /** Paints an avatar at (x, y); used by custom-painted cards and table renderers too. */
    public static void paint(Graphics2D g2, int x, int y, int s, String name, String imagePath) {
        double scale = g2.getTransform().getScaleX();
        BufferedImage img = imagePath == null ? null
                : ImageUtil.cover(imagePath, (int) Math.ceil(s * scale), (int) Math.ceil(s * scale));
        Ellipse2D circle = new Ellipse2D.Double(x, y, s, s);
        if (img != null) {
            Graphics2D clip = (Graphics2D) g2.create();
            clip.clip(circle);
            clip.drawImage(img, x, y, s, s, null);
            clip.dispose();
            return;
        }
        Color base = colorFor(name);
        g2.setColor(Theme.tint(base, 0.82));
        g2.fill(circle);
        String initials = User.initialsOf(name);
        float fontSize = Math.max(9f, s * 0.38f);
        g2.setFont(Fonts.semibold(fontSize));
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(Theme.shade(base, 0.3));
        g2.drawString(initials, x + (s - fm.stringWidth(initials)) / 2f, y + (s - fm.getHeight()) / 2f + fm.getAscent());
    }
}
