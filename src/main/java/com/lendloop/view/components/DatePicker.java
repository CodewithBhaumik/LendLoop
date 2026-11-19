package com.lendloop.view.components;

import com.lendloop.model.DateRange;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** A field that shows a date and opens a {@link CalendarPanel} in a popup when clicked. */
public class DatePicker extends JComponent {

    private LocalDate value;
    private final String placeholder;
    private final CalendarPanel calendar;
    private final JPopupMenu popup = new JPopupMenu();
    private Consumer<LocalDate> onChange;
    private final Anim.Hover hover;
    private boolean error;

    public DatePicker(String placeholder) {
        this.placeholder = placeholder;
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFocusable(true);
        calendar = new CalendarPanel(YearMonth.now());
        calendar.onPick(d -> {
            popup.setVisible(false);
            setValue(d);
            if (onChange != null) {
                onChange.accept(d);
            }
        });
        popup.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        popup.add(calendar);
        hover = Anim.Hover.install(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isEnabled()) {
                    open();
                }
            }
        });
    }

    private void open() {
        calendar.setMonth(YearMonth.from(value != null ? value : LocalDate.now()));
        popup.show(this, 0, getHeight() + 4);
    }

    public void onChange(Consumer<LocalDate> onChange) {
        this.onChange = onChange;
    }

    public LocalDate getValue() {
        return value;
    }

    public void setValue(LocalDate value) {
        this.value = value;
        setError(false);
        repaint();
    }

    public void setError(boolean error) {
        this.error = error;
        repaint();
    }

    public void setDisabledDates(Predicate<LocalDate> disabled) {
        calendar.setDisabled(disabled);
    }

    public void setBooked(List<DateRange> booked) {
        calendar.setBooked(booked);
    }

    public void setRange(LocalDate start, LocalDate end) {
        calendar.setRange(start, end);
    }

    public void setMonthBounds(YearMonth min, YearMonth max) {
        calendar.setBounds(min, max);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(150, Inputs.HEIGHT);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(100, Inputs.HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        int w = getWidth();
        int h = getHeight();
        int inset = 2;
        boolean open = popup.isVisible();
        if (open) {
            g2.setColor(Theme.PRIMARY_SOFT_HOVER);
            g2.fill(Gfx.round(0, 0, w, h, 12));
        }
        g2.setColor(Theme.SURFACE);
        g2.fill(Gfx.round(inset, inset, w - inset * 2, h - inset * 2, 10));
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(error ? Theme.DANGER : open ? Theme.PRIMARY_LIGHT
                : Theme.mix(new java.awt.Color(0xDFE3EA), Theme.BORDER_STRONG, hover.value()));
        g2.draw(Gfx.round(inset + 0.5, inset + 0.5, w - inset * 2 - 1, h - inset * 2 - 1, 10));

        Icons.get("calendar-days", 16, Theme.TEXT_MUTED).paintIcon(this, g2, 14, (h - 16) / 2);
        g2.setFont(Fonts.body());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(value == null ? new java.awt.Color(0x9AA3B2) : Theme.TEXT);
        String text = value == null ? placeholder : DateUtil.dayDate(value);
        g2.drawString(text, 40, (h - fm.getHeight()) / 2 + fm.getAscent());
        Icons.get("chevron-down", 15, Theme.TEXT_MUTED).paintIcon(this, g2, w - 30, (h - 15) / 2);
        g2.dispose();
    }
}
