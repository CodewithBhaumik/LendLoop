package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;
import java.util.function.Function;

/** Consistent table styling and reusable cell renderers for the admin console. */
public final class Tables {

    private static final String HOVER_ROW = "lendloop.hoverRow";

    private Tables() {
    }

    public static void style(JTable table) {
        table.setRowHeight(56);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(0xEEF0F4));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setFont(Fonts.body());
        table.setBackground(Color.WHITE);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Object.class, new TextRenderer());
        table.setDefaultRenderer(Integer.class, new TextRenderer());
        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setBackground(Color.WHITE);
        header.setDefaultRenderer(new HeaderRenderer());
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 42));

        MouseAdapter hover = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                Object old = table.getClientProperty(HOVER_ROW);
                if (old == null || (int) old != row) {
                    table.putClientProperty(HOVER_ROW, row);
                    table.repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                table.putClientProperty(HOVER_ROW, -1);
                table.repaint();
            }
        };
        table.addMouseListener(hover);
        table.addMouseMotionListener(hover);
    }

    /** Wraps the table in a white rounded card. */
    public static JComponent card(JTable table) {
        RoundedPanel card = new RoundedPanel(new BorderLayout());
        card.setPadding(6, 6, 6, 6);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    static Color rowBackground(JTable table, boolean selected, int row) {
        Object hover = table.getClientProperty(HOVER_ROW);
        if (selected) {
            return new Color(0xF5F7FF);
        }
        if (hover instanceof Integer && (Integer) hover == row) {
            return new Color(0xFAFBFD);
        }
        return Color.WHITE;
    }

    /** Column headers: small, muted, uppercase. */
    private static final class HeaderRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, false, false, row, column);
            l.setText(value == null ? "" : value.toString().toUpperCase(Locale.ROOT));
            l.setFont(Fonts.semibold(11f));
            l.setForeground(Theme.TEXT_MUTED);
            l.setBackground(Color.WHITE);
            l.setHorizontalAlignment(SwingConstants.LEFT);
            l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                    BorderFactory.createEmptyBorder(0, 16, 0, 16)));
            return l;
        }
    }

    /** Plain text cell with padding and hover highlight. */
    public static class TextRenderer extends DefaultTableCellRenderer {
        private final boolean muted;

        public TextRenderer() {
            this(false);
        }

        public TextRenderer(boolean muted) {
            this.muted = muted;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            l.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
            l.setFont(muted ? Fonts.regular(12.5f) : Fonts.regular(13f));
            l.setForeground(muted ? Theme.TEXT_SECONDARY : Theme.TEXT);
            l.setBackground(rowBackground(table, isSelected, row));
            return l;
        }
    }

    /** Bold first line with a muted second line. */
    public static class TwoLineRenderer implements TableCellRenderer {
        private final JPanel panel = new JPanel(new MigLayout("novisualpadding, insets 0 16 0 16, gap 0, wrap 1, filly", "[grow,fill]", "push[]2[]push"));
        private final JLabel first = UI.label("", Fonts.semibold(13f), Theme.TEXT);
        private final JLabel second = UI.label("", Fonts.regular(12f), Theme.TEXT_MUTED);
        private final Function<Object, String[]> mapper;

        public TwoLineRenderer(Function<Object, String[]> mapper) {
            this.mapper = mapper;
            panel.add(first);
            panel.add(second);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            String[] lines = value == null ? new String[]{"", ""} : mapper.apply(value);
            first.setText(lines[0]);
            second.setText(lines.length > 1 ? lines[1] : "");
            panel.setBackground(rowBackground(table, isSelected, row));
            return panel;
        }
    }

    /** Avatar with name and e-mail, e.g. for the user directory. */
    public static class PersonRenderer implements TableCellRenderer {
        private final JPanel panel = new JPanel(new MigLayout("novisualpadding, insets 0 16 0 16, gap 0, filly", "[]12[grow,fill]", "push[]push"));
        private final Avatar avatar = new Avatar("?", null, 32);
        private final JLabel name = UI.label("", Fonts.semibold(13f), Theme.TEXT);
        private final JLabel sub = UI.label("", Fonts.regular(12f), Theme.TEXT_MUTED);
        private final Function<Object, String[]> mapper;

        /** mapper returns {name, subtitle, avatarPath}. */
        public PersonRenderer(Function<Object, String[]> mapper) {
            this.mapper = mapper;
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1"));
            text.add(name);
            text.add(sub, "gaptop 2");
            panel.add(avatar);
            panel.add(text);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            String[] v = value == null ? new String[]{"", "", null} : mapper.apply(value);
            avatar.setUser(v[0], v.length > 2 ? v[2] : null);
            name.setText(v[0]);
            sub.setText(v.length > 1 ? v[1] : "");
            panel.setBackground(rowBackground(table, isSelected, row));
            return panel;
        }
    }

    /** Status pill cell. */
    public static class BadgeRenderer implements TableCellRenderer {
        private final JPanel panel = new JPanel(new MigLayout("novisualpadding, insets 0 16 0 16, filly", "[]", "push[]push"));
        private final Badge badge = new Badge("", Theme.TEXT, Theme.NEUTRAL_SOFT);
        private final Function<Object, Badge> mapper;

        public BadgeRenderer(Function<Object, Badge> mapper) {
            this.mapper = mapper;
            panel.add(badge);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            if (value != null) {
                Badge source = mapper.apply(value);
                badge.set(source.text(), source.fg(), source.bg(), source.dot());
            }
            panel.setBackground(rowBackground(table, isSelected, row));
            return panel;
        }
    }

    /** Star + average rating. */
    public static class RatingRenderer extends DefaultTableCellRenderer {
        private double rating;
        private int count;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, "", isSelected, false, row, column);
            double[] v = value instanceof double[] ? (double[]) value : new double[]{0, 0};
            rating = v[0];
            count = (int) v[1];
            setBackground(rowBackground(table, isSelected, row));
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            int y = getHeight() / 2;
            if (count == 0) {
                g2.setFont(Fonts.regular(12.5f));
                g2.setColor(Theme.TEXT_MUTED);
                g2.drawString("No reviews", 16, y + 5);
            } else {
                g2.setColor(Theme.STAR);
                g2.fill(RatingStars.star(16, y - 7, 14));
                g2.setFont(Fonts.semibold(13f));
                g2.setColor(Theme.TEXT);
                String text = String.format(Locale.ROOT, "%.1f", rating);
                g2.drawString(text, 36, y + 5);
                g2.setFont(Fonts.regular(12f));
                g2.setColor(Theme.TEXT_MUTED);
                g2.drawString("(" + count + ")", 36 + g2.getFontMetrics(Fonts.semibold(13f)).stringWidth(text) + 5, y + 5);
            }
            g2.dispose();
        }
    }
}
