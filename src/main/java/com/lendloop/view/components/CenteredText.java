package com.lendloop.view.components;

import javax.swing.BorderFactory;
import javax.swing.JTextPane;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.View;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/** Centred, word-wrapped, read-only text whose height follows its width (used by empty states). */
public class CenteredText extends JTextPane {

    private final int maxWidth;
    private int lastWidth = -1;

    public CenteredText(String text, Font font, Color color, int maxWidth) {
        this.maxWidth = maxWidth;
        setEditable(false);
        setFocusable(false);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder());
        setHighlighter(null);
        setCursor(Cursor.getDefaultCursor());
        setFont(font);
        setForeground(color);
        setText(text == null ? "" : text);
        StyledDocument doc = getStyledDocument();
        SimpleAttributeSet center = new SimpleAttributeSet();
        StyleConstants.setAlignment(center, StyleConstants.ALIGN_CENTER);
        doc.setParagraphAttributes(0, doc.getLength(), center, false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (getWidth() != lastWidth) {
                    lastWidth = getWidth();
                    revalidate();
                }
            }
        });
    }

    @Override
    public Dimension getPreferredSize() {
        if (getUI() == null) {
            return super.getPreferredSize();
        }
        int width = getWidth() > 0 ? Math.min(getWidth(), maxWidth)
                : Math.min(maxWidth, getFontMetrics(getFont()).stringWidth(getText()) + 4);
        return new Dimension(width, heightFor(width));
    }

    private int heightFor(int width) {
        Insets in = getInsets();
        View root = getUI().getRootView(this);
        root.setSize(Math.max(1, width - in.left - in.right), Integer.MAX_VALUE);
        return (int) Math.ceil(root.getPreferredSpan(View.Y_AXIS)) + in.top + in.bottom;
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(60, getPreferredSize().height);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(maxWidth, Integer.MAX_VALUE);
    }
}
