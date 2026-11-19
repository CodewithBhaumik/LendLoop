package com.lendloop.view.components;

import com.lendloop.model.ItemCondition;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.LoanState;
import com.lendloop.model.ReportStatus;
import com.lendloop.model.RequestStatus;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Pill-shaped status label, optionally with a coloured dot. */
public class Badge extends JComponent {

    private String text;
    private Color fg;
    private Color bg;
    private Color dot;
    private final Font font = Fonts.semibold(11.5f);

    public Badge(String text, Color fg, Color bg) {
        this(text, fg, bg, null);
    }

    public Badge(String text, Color fg, Color bg, Color dot) {
        this.text = text;
        this.fg = fg;
        this.bg = bg;
        this.dot = dot;
        setOpaque(false);
    }

    public void set(String text, Color fg, Color bg, Color dot) {
        this.text = text;
        this.fg = fg;
        this.bg = bg;
        this.dot = dot;
        revalidate();
        repaint();
    }

    public String text() {
        return text;
    }

    public Color fg() {
        return fg;
    }

    public Color bg() {
        return bg;
    }

    public Color dot() {
        return dot;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(font);
        return new Dimension(width(fm, text, dot != null), 24);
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
        paintPill(g2, 0, (getHeight() - 24) / 2, 24, text, font, fg, bg, dot);
        g2.dispose();
    }

    static int width(FontMetrics fm, String text, boolean withDot) {
        return fm.stringWidth(text) + 20 + (withDot ? 12 : 0);
    }

    /** Paints a pill at (x, y) and returns its width; used by custom-painted cards too. */
    public static int paintPill(Graphics2D g2, int x, int y, int h, String text, Font font, Color fg, Color bg, Color dot) {
        FontMetrics fm = g2.getFontMetrics(font);
        int w = width(fm, text, dot != null);
        g2.setColor(bg);
        g2.fill(Gfx.round(x, y, w, h, h / 2.0));
        int tx = x + 10;
        if (dot != null) {
            g2.setColor(dot);
            g2.fillOval(tx, y + h / 2 - 3, 6, 6);
            tx += 12;
        }
        g2.setFont(font);
        g2.setColor(fg);
        g2.drawString(text, tx, y + (h - fm.getHeight()) / 2 + fm.getAscent());
        return w;
    }

    // ---- factories -----------------------------------------------------------------------

    public static Badge success(String text) {
        return new Badge(text, Theme.SUCCESS_TEXT, Theme.SUCCESS_SOFT, Theme.SUCCESS);
    }

    public static Badge warning(String text) {
        return new Badge(text, Theme.WARNING_TEXT, Theme.WARNING_SOFT, Theme.WARNING);
    }

    public static Badge danger(String text) {
        return new Badge(text, Theme.DANGER_TEXT, Theme.DANGER_SOFT, Theme.DANGER);
    }

    public static Badge info(String text) {
        return new Badge(text, Theme.PRIMARY_TEXT, Theme.PRIMARY_SOFT, Theme.PRIMARY);
    }

    public static Badge neutral(String text) {
        return new Badge(text, Theme.TEXT_SECONDARY, Theme.NEUTRAL_SOFT, null);
    }

    public static Badge category(String name, Color color) {
        return new Badge(name, Theme.shade(color, 0.25), Theme.tint(color, 0.88), null);
    }

    public static Badge of(LoanState state) {
        switch (state) {
            case AWAITING_PICKUP:
                return info(state.getLabel());
            case ACTIVE:
                return success(state.getLabel());
            case OVERDUE:
                return danger(state.getLabel());
            case COMPLETED:
                return neutral(state.getLabel());
            default:
                return new Badge(state.getLabel(), Theme.TEXT_MUTED, Theme.NEUTRAL_SOFT, null);
        }
    }

    public static Badge of(RequestStatus status) {
        switch (status) {
            case PENDING:
                return warning(status.getLabel());
            case APPROVED:
                return success(status.getLabel());
            case REJECTED:
                return danger(status.getLabel());
            default:
                return neutral(status.getLabel());
        }
    }

    public static Badge of(ItemStatus status) {
        switch (status) {
            case AVAILABLE:
                return success("Listed");
            case PAUSED:
                return warning("Paused");
            case REMOVED:
                return danger("Removed by admin");
            default:
                return neutral("Deleted");
        }
    }

    public static Badge of(ReportStatus status) {
        switch (status) {
            case OPEN:
                return danger(status.getLabel());
            case IN_REVIEW:
                return warning(status.getLabel());
            case RESOLVED:
                return success(status.getLabel());
            default:
                return neutral(status.getLabel());
        }
    }

    public static Badge of(ItemCondition condition) {
        return neutral(condition.getLabel());
    }
}
