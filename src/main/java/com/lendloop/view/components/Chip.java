package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.Icon;
import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Toggleable filter pill, e.g. a category filter on the Explore screen. */
public class Chip extends JComponent {

    private final String text;
    private final String iconName;
    private final Color accent;
    private boolean selected;
    private final Anim.Hover hover;
    private Runnable onClick;
    private final Font font = Fonts.semibold(12.5f);
    private String count;

    public Chip(String text, String iconName, Color accent) {
        this.text = text;
        this.iconName = iconName;
        this.accent = accent;
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        hover = Anim.Hover.install(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (onClick != null) {
                    onClick.run();
                }
            }
        });
    }

    public void onClick(Runnable r) {
        this.onClick = r;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        repaint();
    }

    public boolean isSelected() {
        return selected;
    }

    public void setCount(int n) {
        this.count = n < 0 ? null : String.valueOf(n);
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(font);
        int w = 28 + fm.stringWidth(text) + (iconName != null ? 22 : 0);
        if (count != null) {
            w += fm.stringWidth(count) + 8;
        }
        return new Dimension(w, 36);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        int w = getWidth();
        int h = getHeight();
        double hv = hover.value();
        Color bg = selected ? Theme.TEXT : Theme.mix(Color.WHITE, Theme.SURFACE_HOVER, hv);
        Color fg = selected ? Color.WHITE : Theme.TEXT;
        g2.setColor(bg);
        g2.fill(Gfx.round(0, 0, w, h, h / 2.0));
        if (!selected) {
            g2.setColor(Theme.mix(Theme.BORDER, Theme.BORDER_STRONG, hv));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(Gfx.round(0.5, 0.5, w - 1, h - 1, (h - 1) / 2.0));
        }
        int x = 14;
        if (iconName != null) {
            Color iconColor = selected ? Color.WHITE : (accent != null ? accent : Theme.TEXT_SECONDARY);
            Icon icon = Icons.get(iconName, 15, iconColor);
            icon.paintIcon(this, g2, x, (h - 15) / 2);
            x += 22;
        }
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(fg);
        int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(text, x, baseline);
        if (count != null) {
            g2.setColor(selected ? new Color(255, 255, 255, 170) : Theme.TEXT_MUTED);
            g2.drawString(count, x + fm.stringWidth(text) + 7, baseline);
        }
        g2.dispose();
    }
}
