package com.lendloop.view.components;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** The LendLoop logo: the loop mark plus the "LendLoop" wordmark. */
public class Logo extends JComponent {

    private final int markSize;
    private final boolean onDark;
    private final boolean showWordmark;
    private final Font font;

    public Logo(int markSize, boolean onDark, boolean showWordmark) {
        this.markSize = markSize;
        this.onDark = onDark;
        this.showWordmark = showWordmark;
        this.font = Fonts.bold(markSize * 0.62f);
        setOpaque(false);
    }

    public static FlatSVGIcon mark(int size, boolean light) {
        return new FlatSVGIcon(light ? "images/logo-light.svg" : "images/logo.svg", size, size);
    }

    @Override
    public Dimension getPreferredSize() {
        int w = markSize;
        if (showWordmark) {
            FontMetrics fm = getFontMetrics(font);
            w += markSize / 3 + fm.stringWidth("LendLoop") + 2;
        }
        return new Dimension(w, markSize);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        int y = (getHeight() - markSize) / 2;
        mark(markSize, onDark).paintIcon(this, g2, 0, y);
        if (showWordmark) {
            g2.setFont(font);
            FontMetrics fm = g2.getFontMetrics();
            int x = markSize + markSize / 3;
            int baseline = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(onDark ? Color.WHITE : Theme.TEXT);
            g2.drawString("Lend", x, baseline);
            g2.setColor(onDark ? new Color(0xC7D2FE) : Theme.PRIMARY);
            g2.drawString("Loop", x + fm.stringWidth("Lend"), baseline);
        }
        g2.dispose();
    }
}
