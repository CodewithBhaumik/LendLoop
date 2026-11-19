package com.lendloop.view.components;

import javax.swing.JTextArea;
import javax.swing.text.View;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * Read-only paragraph that word-wraps to whatever width the layout gives it and reports
 * the exact height needed for that width (a plain JTextArea keeps a stale height).
 */
public class WrapText extends JTextArea {

    private int lastWidth = -1;

    public WrapText(String text) {
        super(text);
        setLineWrap(true);
        setWrapStyleWord(true);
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
        int width = getWidth();
        if (width <= 0 || getUI() == null) {
            return super.getPreferredSize();
        }
        Insets in = getInsets();
        View root = getUI().getRootView(this);
        root.setSize(Math.max(1, width - in.left - in.right), Integer.MAX_VALUE);
        int height = (int) Math.ceil(root.getPreferredSpan(View.Y_AXIS)) + in.top + in.bottom;
        return new Dimension(width, height);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(40, getPreferredSize().height);
    }
}
