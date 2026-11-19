package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Dashboard metric: coloured icon tile, label, big number and a short caption. */
public class StatCard extends RoundedPanel {

    private final JLabel value;
    private final JLabel caption;

    public StatCard(String icon, Color accent, String label, String valueText, String captionText) {
        super(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[grow,fill][]", "[]10[]4[]"));
        setPadding(18, 18, 18, 18);
        add(UI.label(label, Fonts.semibold(12.5f), Theme.TEXT_SECONDARY), "cell 0 0, aligny center");
        add(new IconTile(icon, accent, 36), "cell 1 0");
        value = UI.label(valueText, Fonts.bold(26f), Theme.TEXT);
        add(value, "cell 0 1 2 1");
        caption = UI.label(captionText == null ? " " : captionText, Fonts.regular(12f), Theme.TEXT_MUTED);
        add(caption, "cell 0 2 2 1");
    }

    public void setValue(String text) {
        value.setText(text);
    }

    public void setCaption(String text, Color color) {
        caption.setText(text);
        caption.setForeground(color);
    }

    /** Rounded square with a tinted background and an icon in the accent colour. */
    public static class IconTile extends JComponent {
        private final String icon;
        private final Color accent;
        private final int size;

        public IconTile(String icon, Color accent, int size) {
            this.icon = icon;
            this.accent = accent;
            this.size = size;
            setOpaque(false);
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
            g2.setColor(Theme.tint(accent, 0.88));
            g2.fill(Gfx.round(0, 0, size, size, size * 0.3));
            int iconSize = Math.round(size * 0.5f);
            Icons.get(icon, iconSize, Theme.shade(accent, 0.05)).paintIcon(this, g2, (size - iconSize) / 2, (size - iconSize) / 2);
            g2.dispose();
        }
    }
}
