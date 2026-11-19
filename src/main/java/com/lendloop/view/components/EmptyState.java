package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Friendly placeholder shown when a list has nothing in it yet. */
public class EmptyState extends JPanel {

    public EmptyState(String icon, String title, String message) {
        this(icon, title, message, null);
    }

    public EmptyState(String icon, String title, String message, LLButton action) {
        super(new MigLayout("novisualpadding, insets 36 20 36 20, wrap 1, gap 0, fillx", "[center]"));
        setOpaque(false);
        add(new IconBubble(icon, 64), "gapbottom 16");
        add(UI.label(title, Fonts.semibold(15.5f), Theme.TEXT), "gapbottom 6");
        add(new CenteredText(message, Fonts.regular(13f), Theme.TEXT_SECONDARY, 380), "wmin 0");
        if (action != null) {
            add(action, "gaptop 18");
        }
    }

    /** Icon inside a soft indigo circle with a faint outer ring. */
    public static class IconBubble extends JComponent {
        private final String icon;
        private final int size;

        public IconBubble(String icon, int size) {
            this.icon = icon;
            this.size = size;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(size, size);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            g2.setColor(Theme.alpha(Theme.PRIMARY_SOFT, 170));
            g2.fillOval(0, 0, size, size);
            int inner = (int) (size * 0.72);
            int off = (size - inner) / 2;
            g2.setColor(Theme.PRIMARY_SOFT_HOVER);
            g2.fillOval(off, off, inner, inner);
            int iconSize = (int) (size * 0.36);
            Icons.get(icon, iconSize, Theme.PRIMARY).paintIcon(this, g2, (size - iconSize) / 2, (size - iconSize) / 2);
            g2.dispose();
        }
    }
}
