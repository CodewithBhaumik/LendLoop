package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Tab-like segmented control with counts and a sliding selection indicator. */
public class SegmentedControl extends JComponent {

    private static final int PAD = 3;
    private static final int HEIGHT = 38;
    private final List<String> labels = new ArrayList<>();
    private final List<Integer> counts = new ArrayList<>();
    private final List<Color> countColors = new ArrayList<>();
    private int selected;
    private int hovered = -1;
    private double indicatorX = -1;
    private double indicatorW;
    private Timer slide;
    private IntConsumer listener;
    private final Font font = Fonts.semibold(13f);
    private final Font countFont = Fonts.semibold(11f);

    public SegmentedControl(String... segmentLabels) {
        for (String l : segmentLabels) {
            labels.add(l);
            counts.add(-1);
            countColors.add(null);
        }
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int index = indexAt(e.getX());
                if (index >= 0) {
                    setSelected(index, true);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                int index = indexAt(e.getX());
                if (index != hovered) {
                    hovered = index;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = -1;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    public void onChange(IntConsumer listener) {
        this.listener = listener;
    }

    /** Shows a small count next to a segment (negative hides it); a colour highlights it. */
    public void setCount(int index, int count, Color highlight) {
        counts.set(index, count);
        countColors.set(index, highlight);
        revalidate();
        repaint();
    }

    public int getSelected() {
        return selected;
    }

    public void setSelected(int index, boolean notify) {
        if (index == selected && indicatorX >= 0) {
            return;
        }
        selected = index;
        animateIndicator();
        if (notify && listener != null) {
            listener.accept(index);
        }
    }

    private int segmentWidth(FontMetrics fm, FontMetrics cfm, int i) {
        int w = fm.stringWidth(labels.get(i)) + 32;
        if (counts.get(i) >= 0) {
            w += cfm.stringWidth(String.valueOf(counts.get(i))) + 14 + 6;
        }
        return w;
    }

    private int segmentX(int index) {
        FontMetrics fm = getFontMetrics(font);
        FontMetrics cfm = getFontMetrics(countFont);
        int x = PAD;
        for (int i = 0; i < index; i++) {
            x += segmentWidth(fm, cfm, i);
        }
        return x;
    }

    private int indexAt(int px) {
        FontMetrics fm = getFontMetrics(font);
        FontMetrics cfm = getFontMetrics(countFont);
        int x = PAD;
        for (int i = 0; i < labels.size(); i++) {
            int w = segmentWidth(fm, cfm, i);
            if (px >= x && px < x + w) {
                return i;
            }
            x += w;
        }
        return -1;
    }

    private void animateIndicator() {
        FontMetrics fm = getFontMetrics(font);
        FontMetrics cfm = getFontMetrics(countFont);
        double targetX = segmentX(selected);
        double targetW = segmentWidth(fm, cfm, selected);
        if (indicatorX < 0 || !isShowing()) {
            indicatorX = targetX;
            indicatorW = targetW;
            repaint();
            return;
        }
        double startX = indicatorX;
        double startW = indicatorW;
        if (slide != null) {
            slide.stop();
        }
        slide = Anim.run(220, t -> {
            indicatorX = startX + (targetX - startX) * t;
            indicatorW = startW + (targetW - startW) * t;
            repaint();
        }, null);
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(font);
        FontMetrics cfm = getFontMetrics(countFont);
        int w = PAD * 2;
        for (int i = 0; i < labels.size(); i++) {
            w += segmentWidth(fm, cfm, i);
        }
        return new Dimension(w, HEIGHT);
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
        // Same metrics as the layout code, so positions always line up
        FontMetrics fm = getFontMetrics(font);
        FontMetrics cfm = getFontMetrics(countFont);
        if (slide == null || !slide.isRunning()) {
            // Segment widths change when counts arrive; keep the indicator glued to its segment
            indicatorX = segmentX(selected);
            indicatorW = segmentWidth(fm, cfm, selected);
        }
        int h = getHeight();
        g2.setColor(new Color(0xEEF1F6));
        g2.fill(Gfx.round(0, 0, getWidth(), h, 10));

        Gfx.shadow(g2, (int) indicatorX, PAD, (int) indicatorW, h - PAD * 2, 8, 3, 1, 0.12f);
        g2.setColor(Color.WHITE);
        g2.fill(Gfx.round(indicatorX, PAD, indicatorW, h - PAD * 2, 8));

        int x = PAD;
        for (int i = 0; i < labels.size(); i++) {
            int w = segmentWidth(fm, cfm, i);
            boolean active = i == selected;
            g2.setFont(font);
            g2.setColor(active ? Theme.TEXT : (i == hovered ? Theme.TEXT : Theme.TEXT_SECONDARY));
            int tx = x + 16;
            int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(labels.get(i), tx, baseline);
            if (counts.get(i) >= 0) {
                String c = String.valueOf(counts.get(i));
                int cw = cfm.stringWidth(c) + 14;
                int cx = tx + fm.stringWidth(labels.get(i)) + 7;
                int cy = (h - 18) / 2;
                Color highlight = countColors.get(i);
                Color bg = highlight != null && counts.get(i) > 0 ? Theme.tint(highlight, 0.85)
                        : active ? Theme.PRIMARY_SOFT : new Color(0xE2E6EE);
                Color fg = highlight != null && counts.get(i) > 0 ? Theme.shade(highlight, 0.2)
                        : active ? Theme.PRIMARY_TEXT : Theme.TEXT_SECONDARY;
                g2.setColor(bg);
                g2.fill(Gfx.round(cx, cy, cw, 18, 9));
                g2.setFont(countFont);
                g2.setColor(fg);
                g2.drawString(c, cx + 7, cy + (18 - cfm.getHeight()) / 2 + cfm.getAscent());
            }
            x += w;
        }
        g2.dispose();
    }
}
