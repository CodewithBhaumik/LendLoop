package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.LayoutManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.util.Map;

/** Small factory helpers that keep screen code short and consistent. */
public final class UI {

    private UI() {
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    public static JLabel title(String text) {
        return label(text, Fonts.h1(), Theme.TEXT);
    }

    public static JLabel h2(String text) {
        return label(text, Fonts.h2(), Theme.TEXT);
    }

    public static JLabel h3(String text) {
        return label(text, Fonts.h3(), Theme.TEXT);
    }

    public static JLabel body(String text) {
        return label(text, Fonts.body(), Theme.TEXT);
    }

    public static JLabel secondary(String text) {
        return label(text, Fonts.body(), Theme.TEXT_SECONDARY);
    }

    public static JLabel muted(String text) {
        return label(text, Fonts.small(), Theme.TEXT_MUTED);
    }

    /** Small uppercase section label, e.g. "MENU". */
    public static JLabel caption(String text) {
        return label(text.toUpperCase(), Fonts.caption(), Theme.TEXT_MUTED);
    }

    public static JLabel icon(String name, int size, Color color) {
        return new JLabel(Icons.get(name, size, color));
    }

    public static JLabel iconText(String icon, String text, Font font, Color color) {
        JLabel l = label(text, font, color);
        l.setIcon(Icons.get(icon, Math.round(font.getSize2D() + 2), color));
        l.setIconTextGap(6);
        return l;
    }

    /** Read-only wrapping paragraph. */
    public static JTextArea paragraph(String text, Font font, Color color) {
        JTextArea area = new WrapText(text == null ? "" : text);
        area.setFont(font);
        area.setForeground(color);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setHighlighter(null);
        area.setCursor(Cursor.getDefaultCursor());
        return area;
    }

    public static JPanel transparent(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    public static Component hgap(int width) {
        return Box.createRigidArea(new Dimension(width, 0));
    }

    public static Component vgap(int height) {
        return Box.createRigidArea(new Dimension(0, height));
    }

    /** Makes any component behave like a link/button. */
    public static void onClick(JComponent c, Runnable action) {
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1 && c.isEnabled()) {
                    action.run();
                }
            }
        });
    }

    /** Indigo text link with an underline on hover. */
    @SuppressWarnings("unchecked")
    public static JLabel link(String text, Runnable action) {
        JLabel label = label(text, Fonts.semibold(Fonts.SMALL), Theme.PRIMARY_TEXT);
        Font normal = label.getFont();
        Map<TextAttribute, Object> attrs = (Map<TextAttribute, Object>) normal.getAttributes();
        attrs.put(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON);
        Font underlined = normal.deriveFont(attrs);
        label.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                label.setFont(underlined);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                label.setFont(normal);
            }
        });
        onClick(label, action);
        return label;
    }

    /** Vertical scroll pane without borders, matching the app background. */
    public static JScrollPane scroll(JComponent content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(null);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(22);
        scroll.getViewport().setBackground(Theme.BG);
        scroll.setBackground(Theme.BG);
        scroll.setOpaque(false);
        return scroll;
    }

    /** Thin horizontal line. */
    public static JComponent divider() {
        JComponent line = new JComponent() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                g.setColor(Theme.BORDER);
                g.fillRect(0, getHeight() / 2, getWidth(), 1);
            }
        };
        line.setPreferredSize(new Dimension(10, 1));
        line.setMinimumSize(new Dimension(1, 1));
        return line;
    }

    /** Shortens a string to the given length with an ellipsis. */
    public static String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, Math.max(0, max - 1)).trim() + "…";
    }
}
