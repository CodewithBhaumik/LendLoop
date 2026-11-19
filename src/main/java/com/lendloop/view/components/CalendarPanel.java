package com.lendloop.view.components;

import com.lendloop.model.DateRange;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Month calendar. Booked dates are shaded red and cannot be picked; the selected range is
 * highlighted in indigo. Used inside the date pickers and on the item details page.
 */
public class CalendarPanel extends JComponent {

    private static final int CELL_W = 38;
    private static final int CELL_H = 36;
    private static final int HEADER = 44;
    private static final int WEEKDAYS = 26;
    private static final int PAD = 10;

    private YearMonth month;
    private LocalDate rangeStart;
    private LocalDate rangeEnd;
    private LocalDate hover;
    private List<DateRange> booked = new ArrayList<>();
    private Predicate<LocalDate> disabled = d -> false;
    private Consumer<LocalDate> onPick;
    private YearMonth minMonth;
    private YearMonth maxMonth;
    private Rectangle prevButton = new Rectangle();
    private Rectangle nextButton = new Rectangle();

    public CalendarPanel(YearMonth month) {
        this.month = month;
        setOpaque(false);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (prevButton.contains(e.getPoint()) && canGoBack()) {
                    setMonth(CalendarPanel.this.month.minusMonths(1));
                    return;
                }
                if (nextButton.contains(e.getPoint()) && canGoForward()) {
                    setMonth(CalendarPanel.this.month.plusMonths(1));
                    return;
                }
                LocalDate d = dateAt(e.getX(), e.getY());
                if (d != null && isSelectable(d) && onPick != null) {
                    onPick.accept(d);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                LocalDate d = dateAt(e.getX(), e.getY());
                boolean clickable = (d != null && isSelectable(d) && onPick != null)
                        || (prevButton.contains(e.getPoint()) && canGoBack())
                        || (nextButton.contains(e.getPoint()) && canGoForward());
                setCursor(Cursor.getPredefinedCursor(clickable ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                if (d == null ? hover != null : !d.equals(hover)) {
                    hover = d;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = null;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    public void setMonth(YearMonth month) {
        this.month = month;
        repaint();
    }

    public void setBounds(YearMonth min, YearMonth max) {
        this.minMonth = min;
        this.maxMonth = max;
    }

    public void setBooked(List<DateRange> booked) {
        this.booked = booked == null ? new ArrayList<>() : booked;
        repaint();
    }

    public void setDisabled(Predicate<LocalDate> disabled) {
        this.disabled = disabled;
        repaint();
    }

    public void setRange(LocalDate start, LocalDate end) {
        this.rangeStart = start;
        this.rangeEnd = end;
        repaint();
    }

    public void onPick(Consumer<LocalDate> onPick) {
        this.onPick = onPick;
    }

    private boolean canGoBack() {
        return minMonth == null || month.isAfter(minMonth);
    }

    private boolean canGoForward() {
        return maxMonth == null || month.isBefore(maxMonth);
    }

    public boolean isBooked(LocalDate d) {
        for (DateRange r : booked) {
            if (r.contains(d)) {
                return true;
            }
        }
        return false;
    }

    private boolean isSelectable(LocalDate d) {
        return !disabled.test(d) && !isBooked(d);
    }

    private LocalDate dateAt(int x, int y) {
        int gx = x - PAD;
        int gy = y - HEADER - WEEKDAYS;
        if (gx < 0 || gy < 0) {
            return null;
        }
        int col = gx / CELL_W;
        int row = gy / CELL_H;
        if (col > 6 || row > 5) {
            return null;
        }
        int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
        int day = row * 7 + col - offset + 1;
        if (day < 1 || day > month.lengthOfMonth()) {
            return null;
        }
        return month.atDay(day);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(PAD * 2 + CELL_W * 7, HEADER + WEEKDAYS + CELL_H * 6 + PAD);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        int width = PAD * 2 + CELL_W * 7;

        // Header: month name and arrows
        g2.setFont(Fonts.semibold(14f));
        FontMetrics hfm = g2.getFontMetrics();
        g2.setColor(Theme.TEXT);
        g2.drawString(DateUtil.month(month.atDay(1)), PAD + 4, 14 + hfm.getAscent());
        prevButton = new Rectangle(width - PAD - 64, 8, 28, 28);
        nextButton = new Rectangle(width - PAD - 32, 8, 28, 28);
        paintArrow(g2, prevButton, "chevron-left", canGoBack());
        paintArrow(g2, nextButton, "chevron-right", canGoForward());

        // Weekday labels
        g2.setFont(Fonts.semibold(11f));
        FontMetrics wfm = g2.getFontMetrics();
        String[] names = {"Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"};
        g2.setColor(Theme.TEXT_MUTED);
        for (int i = 0; i < 7; i++) {
            int cx = PAD + i * CELL_W + (CELL_W - wfm.stringWidth(names[i])) / 2;
            g2.drawString(names[i], cx, HEADER + wfm.getAscent());
        }

        // Day cells
        g2.setFont(Fonts.regular(13f));
        FontMetrics dfm = g2.getFontMetrics();
        int offset = month.atDay(1).getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
        LocalDate today = LocalDate.now();
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate d = month.atDay(day);
            int index = offset + day - 1;
            int x = PAD + (index % 7) * CELL_W;
            int y = HEADER + WEEKDAYS + (index / 7) * CELL_H;
            boolean inRange = rangeStart != null && rangeEnd != null && !d.isBefore(rangeStart) && !d.isAfter(rangeEnd);
            boolean endpoint = d.equals(rangeStart) || d.equals(rangeEnd);
            boolean isBooked = isBooked(d);
            boolean isDisabled = disabled.test(d);

            Color text = Theme.TEXT;
            if (isBooked) {
                g2.setColor(Theme.DANGER_SOFT);
                g2.fill(Gfx.round(x + 2, y + 2, CELL_W - 4, CELL_H - 4, 8));
                text = Theme.DANGER_TEXT;
            } else if (inRange && !endpoint) {
                g2.setColor(Theme.PRIMARY_SOFT);
                g2.fill(Gfx.round(x + 1, y + 3, CELL_W - 2, CELL_H - 6, 6));
                text = Theme.PRIMARY_TEXT;
            }
            if (endpoint && !isBooked) {
                g2.setColor(Theme.PRIMARY);
                g2.fill(Gfx.round(x + 3, y + 3, CELL_W - 6, CELL_H - 6, 9));
                text = Color.WHITE;
            } else if (d.equals(hover) && !isDisabled && !isBooked && onPick != null) {
                g2.setColor(Theme.SURFACE_HOVER);
                g2.fill(Gfx.round(x + 3, y + 3, CELL_W - 6, CELL_H - 6, 9));
            }
            if (isDisabled && !isBooked && !endpoint) {
                text = Theme.alpha(Theme.TEXT_MUTED, 150);
            }
            if (d.equals(today) && !endpoint) {
                g2.setColor(Theme.PRIMARY);
                g2.setStroke(new BasicStroke(1.4f));
                g2.draw(Gfx.round(x + 3.5, y + 3.5, CELL_W - 7, CELL_H - 7, 9));
            }
            String label = String.valueOf(day);
            g2.setColor(text);
            g2.setFont(endpoint || d.equals(today) ? Fonts.semibold(13f) : Fonts.regular(13f));
            g2.drawString(label, x + (CELL_W - dfm.stringWidth(label)) / 2, y + (CELL_H - dfm.getHeight()) / 2 + dfm.getAscent());
            if (isBooked) {
                g2.setColor(Theme.alpha(Theme.DANGER, 140));
                g2.drawLine(x + 11, y + CELL_H / 2, x + CELL_W - 11, y + CELL_H / 2);
            }
        }
        g2.dispose();
    }

    private void paintArrow(Graphics2D g2, Rectangle r, String icon, boolean enabled) {
        g2.setColor(Theme.NEUTRAL_SOFT);
        g2.fill(Gfx.round(r.x, r.y, r.width, r.height, 8));
        Icons.get(icon, 16, enabled ? Theme.TEXT : Theme.BORDER_STRONG).paintIcon(this, g2, r.x + 6, r.y + 6);
    }
}
