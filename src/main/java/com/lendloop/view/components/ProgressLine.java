package com.lendloop.view.components;

import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Thin rounded progress bar, e.g. how much of a loan period has passed. */
public class ProgressLine extends JComponent {

    private double value;
    private Color color;
    private final int thickness;

    public ProgressLine(double value, Color color, int thickness) {
        this.value = value;
        this.color = color;
        this.thickness = thickness;
        setOpaque(false);
    }

    public void setValue(double value, Color color) {
        this.value = value;
        this.color = color;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(120, thickness);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(10, thickness);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        int y = (getHeight() - thickness) / 2;
        g2.setColor(Theme.NEUTRAL_SOFT);
        g2.fill(Gfx.round(0, y, getWidth(), thickness, thickness / 2.0));
        double v = Math.max(0, Math.min(1, value));
        if (v > 0) {
            g2.setColor(color);
            g2.fill(Gfx.round(0, y, Math.max(thickness, getWidth() * v), thickness, thickness / 2.0));
        }
        g2.dispose();
    }
}
