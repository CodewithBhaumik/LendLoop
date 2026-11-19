package com.lendloop.view.components;

import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.function.IntConsumer;

/** Five stars showing a rating (supports halves), or an interactive picker for reviews. */
public class RatingStars extends JComponent {

    private double rating;
    private final int starSize;
    private final int gap;
    private boolean interactive;
    private int hoverValue;
    private IntConsumer onChange;

    public RatingStars(double rating, int starSize) {
        this.rating = rating;
        this.starSize = starSize;
        this.gap = Math.max(2, starSize / 5);
        setOpaque(false);
    }

    /** Clickable stars for choosing a rating. */
    public static RatingStars picker(int starSize, IntConsumer onChange) {
        RatingStars stars = new RatingStars(0, starSize);
        stars.interactive = true;
        stars.onChange = onChange;
        stars.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                stars.hoverValue = stars.valueAt(e.getX());
                stars.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                stars.hoverValue = 0;
                stars.repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                stars.setRating(stars.valueAt(e.getX()));
                if (stars.onChange != null) {
                    stars.onChange.accept((int) stars.rating);
                }
            }
        };
        stars.addMouseListener(mouse);
        stars.addMouseMotionListener(mouse);
        return stars;
    }

    private int valueAt(int x) {
        return Math.max(1, Math.min(5, x / (starSize + gap) + 1));
    }

    public void setRating(double rating) {
        this.rating = rating;
        repaint();
    }

    public int getRatingValue() {
        return (int) Math.round(rating);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(starSize * 5 + gap * 4, starSize);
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
        double shown = interactive && hoverValue > 0 ? hoverValue : rating;
        paintStars(g2, 0, (getHeight() - starSize) / 2, starSize, gap, shown);
        g2.dispose();
    }

    public static void paintStars(Graphics2D g2, int x, int y, int size, int gap, double rating) {
        for (int i = 0; i < 5; i++) {
            int sx = x + i * (size + gap);
            Shape star = star(sx, y, size);
            g2.setColor(Theme.BORDER_STRONG);
            g2.fill(star);
            double fill = Math.max(0, Math.min(1, rating - i));
            if (fill > 0) {
                Graphics2D clip = (Graphics2D) g2.create();
                clip.clip(new Rectangle2D.Double(sx, y, size * (fill >= 0.75 ? 1 : fill >= 0.25 ? 0.5 : 0), size));
                clip.setColor(Theme.STAR);
                clip.fill(star);
                clip.dispose();
            }
        }
    }

    /** Five-pointed star inside a size x size box. */
    public static Shape star(double x, double y, double size) {
        Path2D.Double path = new Path2D.Double();
        double cx = x + size / 2;
        double cy = y + size / 2 + size * 0.04;
        double outer = size / 2;
        double inner = outer * 0.45;
        for (int i = 0; i < 10; i++) {
            double r = i % 2 == 0 ? outer : inner;
            double angle = Math.PI / 5 * i - Math.PI / 2;
            double px = cx + Math.cos(angle) * r;
            double py = cy + Math.sin(angle) * r;
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        path.closePath();
        return path;
    }
}
