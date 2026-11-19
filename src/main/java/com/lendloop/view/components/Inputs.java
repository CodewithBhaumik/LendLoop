package com.lendloop.view.components;

import com.formdev.flatlaf.FlatClientProperties;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;
import java.awt.Dimension;

/**
 * Factory for styled input controls. FlatLaf draws them; the client properties below add
 * placeholders, leading icons, a password reveal button and rounded outlines.
 */
public final class Inputs {

    public static final int HEIGHT = 42;

    private Inputs() {
    }

    public static JTextField text(String placeholder) {
        JTextField field = new JTextField();
        field.setFont(Fonts.body());
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        field.putClientProperty(FlatClientProperties.STYLE, "focusedBackground: #FFFFFF");
        sizeOf(field);
        return field;
    }

    public static JTextField text(String placeholder, String iconName) {
        JTextField field = text(placeholder);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, Icons.get(iconName, 16, Theme.TEXT_MUTED));
        return field;
    }

    /** Search box with an icon and a clear (x) button. */
    public static JTextField search(String placeholder) {
        JTextField field = text(placeholder, "search");
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        return field;
    }

    public static JPasswordField password(String placeholder) {
        JPasswordField field = new JPasswordField();
        field.setFont(Fonts.body());
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, Icons.get("lock", 16, Theme.TEXT_MUTED));
        field.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true; focusedBackground: #FFFFFF");
        sizeOf(field);
        return field;
    }

    public static JTextArea area(String placeholder, int rows) {
        JTextArea area = new JTextArea(Math.min(rows, 2), 20);
        area.setFont(Fonts.body());
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        area.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        return area;
    }

    /** A text area inside a rounded, bordered scroll pane. */
    public static JScrollPane areaScroll(JTextArea area) {
        JScrollPane scroll = new JScrollPane(area);
        scroll.putClientProperty(FlatClientProperties.STYLE, "arc: 10; borderWidth: 1");
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    @SafeVarargs
    public static <T> JComboBox<T> combo(T... items) {
        JComboBox<T> combo = new JComboBox<>(items);
        combo.setFont(Fonts.body());
        combo.setMaximumRowCount(10);
        sizeOf(combo);
        return combo;
    }

    public static JSpinner number(int value, int min, int max) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, min, max, 1));
        spinner.setFont(Fonts.body());
        sizeOf(spinner);
        return spinner;
    }

    private static void sizeOf(javax.swing.JComponent c) {
        Dimension d = c.getPreferredSize();
        c.setPreferredSize(new Dimension(Math.max(d.width, 120), HEIGHT));
        c.setMinimumSize(new Dimension(60, HEIGHT));
    }

    /** Limits how many characters a text component accepts. */
    public static void limit(JTextComponent component, int maxLength) {
        if (component.getDocument() instanceof AbstractDocument) {
            ((AbstractDocument) component.getDocument()).setDocumentFilter(new DocumentFilter() {
                @Override
                public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr) throws BadLocationException {
                    replace(fb, offset, 0, text, attr);
                }

                @Override
                public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
                    if (text == null) {
                        super.replace(fb, offset, length, null, attrs);
                        return;
                    }
                    int room = maxLength - (fb.getDocument().getLength() - length);
                    if (room <= 0) {
                        return;
                    }
                    super.replace(fb, offset, length, text.length() > room ? text.substring(0, room) : text, attrs);
                }
            });
        }
    }

    /** Calls the action whenever the text changes. */
    public static void onChange(JTextComponent component, Runnable action) {
        component.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                action.run();
            }
        });
    }

    /** Shows or clears FlatLaf's red error outline. */
    public static void setError(javax.swing.JComponent component, boolean error) {
        component.putClientProperty(FlatClientProperties.OUTLINE, error ? FlatClientProperties.OUTLINE_ERROR : null);
    }

    /** Grey hint text shown in a combo box while nothing is selected. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void placeholder(JComboBox<?> combo, String text) {
        javax.swing.ListCellRenderer base = combo.getRenderer();
        ((JComboBox) combo).setRenderer((list, value, index, selected, focused) -> {
            boolean showHint = value == null && index < 0;
            java.awt.Component c = base.getListCellRendererComponent((javax.swing.JList) list, showHint ? text : value,
                    index, selected, focused);
            if (showHint) {
                c.setForeground(new java.awt.Color(0x9AA3B2));
            }
            return c;
        });
    }
}
