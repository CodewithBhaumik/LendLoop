package com.lendloop.view;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.extras.FlatSVGUtils;
import com.lendloop.view.components.Anim;
import com.lendloop.view.components.Toast;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;

/** The single application window. Screens are swapped inside it with a short fade. */
public class MainFrame extends JFrame {

    private final FadePanel root = new FadePanel();

    public MainFrame() {
        super("LendLoop — Borrow. Return. Repeat.");
        setIconImages(FlatSVGUtils.createWindowIconImages("/images/logo.svg"));
        getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_BACKGROUND, Theme.SURFACE);
        getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_FOREGROUND, Theme.TEXT);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 700));
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1480, (int) (screen.width * 0.92)), Math.min(940, (int) (screen.height * 0.92)));
        setLocationRelativeTo(null);
        root.setBackground(Theme.BG);
        setContentPane(root);
        Toast.attach(getLayeredPane());
    }

    /** Replaces the whole window content (login screen, app shell, setup screen). */
    public void setScreen(JComponent screen) {
        root.swap(screen);
    }

    /** Panel whose content fades and slides in when replaced. */
    public static class FadePanel extends JPanel {
        private float alpha = 1f;
        private int offset;

        public FadePanel() {
            super(new BorderLayout());
            setOpaque(true);
        }

        public void swap(JComponent next) {
            removeAll();
            add(next, BorderLayout.CENTER);
            revalidate();
            alpha = 0f;
            offset = 10;
            Anim.run(220, t -> {
                alpha = (float) t;
                offset = (int) Math.round(10 * (1 - t));
                repaint();
            }, null);
        }

        @Override
        protected void paintChildren(Graphics g) {
            if (alpha >= 1f && offset == 0) {
                super.paintChildren(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, alpha))));
            g2.translate(0, offset);
            super.paintChildren(g2);
            g2.dispose();
        }
    }
}
