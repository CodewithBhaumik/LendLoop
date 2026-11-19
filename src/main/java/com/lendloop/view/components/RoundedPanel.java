package com.lendloop.view.components;

import com.lendloop.view.theme.Theme;

import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;

/**
 * The basic "card" surface: a rounded panel with a hairline border and an optional soft
 * drop shadow. Content is laid out inside the given padding; the shadow is painted in an
 * extra transparent margin so it is never clipped.
 */
public class RoundedPanel extends JPanel {

    private int radius = Theme.RADIUS_LG;
    private Color fill = Theme.SURFACE;
    private Color borderColor = Theme.BORDER;
    private int shadowSize;
    private float shadowOpacity = 0.07f;
    private Insets padding = new Insets(20, 20, 20, 20);

    public RoundedPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
        updateBorder();
    }

    public RoundedPanel(LayoutManager layout, int padding) {
        this(layout);
        setPadding(padding, padding, padding, padding);
    }

    public RoundedPanel setPadding(int top, int left, int bottom, int right) {
        this.padding = new Insets(top, left, bottom, right);
        updateBorder();
        return this;
    }

    public RoundedPanel setRadius(int radius) {
        this.radius = radius;
        repaint();
        return this;
    }

    public RoundedPanel setFill(Color fill) {
        this.fill = fill;
        repaint();
        return this;
    }

    public Color getFill() {
        return fill;
    }

    public RoundedPanel setBorderColor(Color borderColor) {
        this.borderColor = borderColor;
        repaint();
        return this;
    }

    /** Adds a soft shadow with the given blur size (0 for none). */
    public RoundedPanel setShadow(int size) {
        this.shadowSize = size;
        updateBorder();
        return this;
    }

    public RoundedPanel setShadowOpacity(float opacity) {
        this.shadowOpacity = opacity;
        repaint();
        return this;
    }

    private void updateBorder() {
        int m = shadowMargin();
        setBorder(new EmptyBorder(padding.top + m, padding.left + m, padding.bottom + m + shadowOffset(), padding.right + m));
        revalidate();
        repaint();
    }

    private int shadowMargin() {
        return shadowSize == 0 ? 0 : shadowSize;
    }

    private int shadowOffset() {
        return shadowSize == 0 ? 0 : Math.max(1, shadowSize / 3);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        int m = shadowMargin();
        int w = getWidth() - m * 2;
        int h = getHeight() - m * 2 - shadowOffset();
        if (shadowSize > 0) {
            Gfx.shadow(g2, m, m, w, h, radius, shadowSize / 2, shadowOffset(), shadowOpacity * 2.2f);
        }
        if (fill != null) {
            g2.setColor(fill);
            g2.fill(Gfx.round(m, m, w, h, radius));
        }
        if (borderColor != null) {
            g2.setColor(borderColor);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(Gfx.round(m + 0.5, m + 0.5, w - 1, h - 1, radius));
        }
        g2.dispose();
    }
}
