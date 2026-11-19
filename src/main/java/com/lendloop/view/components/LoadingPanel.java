package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.HierarchyEvent;
import java.awt.geom.Arc2D;

/** Centered animated spinner with a caption, shown while a screen loads its data. */
public class LoadingPanel extends JPanel {

    public LoadingPanel(String text) {
        super(new MigLayout("novisualpadding, fill, insets 60", "[center]", "[center]"));
        setOpaque(false);
        JPanel stack = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 12", "[center]"));
        stack.add(new Spinner(28));
        stack.add(UI.label(text, Fonts.small(), Theme.TEXT_MUTED));
        add(stack);
    }

    /** Rotating arc; the timer only runs while the spinner is on screen. */
    public static class Spinner extends JComponent {

        private final int size;
        private double angle;
        private final Timer timer;

        public Spinner(int size) {
            this.size = size;
            setOpaque(false);
            timer = new Timer(16, e -> {
                angle = (angle + 7) % 360;
                repaint();
            });
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                    if (isShowing()) {
                        timer.start();
                    } else {
                        timer.stop();
                    }
                }
            });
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
            float stroke = Math.max(2.5f, size / 9f);
            double inset = stroke / 2 + 1;
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Theme.PRIMARY_SOFT_HOVER);
            g2.draw(new Arc2D.Double(inset, inset, size - inset * 2, size - inset * 2, 0, 360, Arc2D.OPEN));
            g2.setColor(Theme.PRIMARY);
            g2.draw(new Arc2D.Double(inset, inset, size - inset * 2, size - inset * 2, -angle, 100, Arc2D.OPEN));
            g2.dispose();
        }
    }
}
