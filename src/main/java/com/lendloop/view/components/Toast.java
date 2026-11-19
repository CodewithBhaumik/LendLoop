package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Non-blocking notification that slides in at the bottom-right of the window and fades
 * out after a few seconds. Used for success, error and info feedback everywhere.
 */
public final class Toast extends JComponent {

    public enum Type { SUCCESS, ERROR, WARNING, INFO }

    private static final int WIDTH = 380;
    private static final int MARGIN = 24;
    private static final int SHADOW = 14;
    private static JLayeredPane layer;
    private static final List<Toast> ACTIVE = new ArrayList<>();

    private final Type type;
    private final String title;
    private final List<String> lines;
    private float opacity;
    private int slide = 14;
    private final int height;
    private final Font titleFont = Fonts.semibold(13.5f);
    private final Font messageFont = Fonts.regular(12.5f);

    private Toast(Type type, String title, String message) {
        this.type = type;
        this.title = title;
        setOpaque(false);
        FontMetrics fm = getFontMetrics(messageFont);
        this.lines = TextWrap.lines(message == null ? "" : message, fm, WIDTH - SHADOW * 2 - 76, 3);
        this.height = SHADOW * 2 + 26 + 20 + Math.max(0, lines.size()) * 18 + (lines.isEmpty() ? 0 : 2);
        setSize(WIDTH, height);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                dismiss();
            }
        });
    }

    /** Toasts are drawn on this layered pane (the main window's). */
    public static void attach(JLayeredPane layeredPane) {
        layer = layeredPane;
    }

    public static void success(String message) {
        show(Type.SUCCESS, "Done", message);
    }

    public static void error(String message) {
        show(Type.ERROR, "Something went wrong", message);
    }

    public static void warning(String message) {
        show(Type.WARNING, "Heads up", message);
    }

    public static void info(String title, String message) {
        show(Type.INFO, title, message);
    }

    public static void show(Type type, String title, String message) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> show(type, title, message));
            return;
        }
        if (layer == null) {
            return;
        }
        Toast toast = new Toast(type, title, message);
        ACTIVE.add(0, toast);
        layer.add(toast, JLayeredPane.POPUP_LAYER);
        relayout();
        Anim.run(240, t -> {
            toast.opacity = (float) t;
            toast.slide = (int) Math.round(14 * (1 - t));
            toast.repaint();
        }, null);
        Timer life = new Timer(type == Type.ERROR ? 6000 : 4000, e -> toast.dismiss());
        life.setRepeats(false);
        life.start();
        while (ACTIVE.size() > 4) {
            ACTIVE.get(ACTIVE.size() - 1).dismiss();
        }
    }

    private static void relayout() {
        if (layer == null) {
            return;
        }
        // Visible card edges sit MARGIN px from the window corner; the shadow spills outside them
        int bottom = layer.getHeight() - MARGIN;
        for (Toast t : ACTIVE) {
            int y = bottom - (t.height - SHADOW);
            t.setLocation(layer.getWidth() - MARGIN - (WIDTH - SHADOW), y);
            bottom = y + SHADOW - 10;
        }
        layer.repaint();
    }

    private void dismiss() {
        if (!ACTIVE.contains(this)) {
            return;
        }
        ACTIVE.remove(this);
        Anim.run(200, t -> {
            opacity = (float) (1 - t);
            repaint();
        }, () -> {
            if (getParent() != null) {
                getParent().remove(this);
            }
            relayout();
        });
    }

    private Color accent() {
        switch (type) {
            case SUCCESS:
                return Theme.SUCCESS;
            case ERROR:
                return Theme.DANGER;
            case WARNING:
                return Theme.WARNING;
            default:
                return Theme.PRIMARY;
        }
    }

    private String iconName() {
        switch (type) {
            case SUCCESS:
                return "circle-check";
            case ERROR:
                return "circle-x";
            case WARNING:
                return "triangle-alert";
            default:
                return "bell-ring";
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, opacity))));
        g2.translate(0, slide);
        int w = getWidth() - SHADOW * 2;
        int h = height - SHADOW * 2;
        Gfx.shadow(g2, SHADOW, SHADOW, w, h, 14, 10, 4, 0.22f);
        g2.setColor(Color.WHITE);
        g2.fill(Gfx.round(SHADOW, SHADOW, w, h, 14));
        g2.setColor(Theme.BORDER);
        g2.draw(Gfx.round(SHADOW + 0.5, SHADOW + 0.5, w - 1, h - 1, 14));

        Color accent = accent();
        int ix = SHADOW + 16;
        int iy = SHADOW + 16;
        g2.setColor(Theme.tint(accent, 0.86));
        g2.fillOval(ix, iy, 32, 32);
        Icons.get(iconName(), 17, accent).paintIcon(this, g2, ix + 7, iy + 7);

        int tx = ix + 46;
        g2.setFont(titleFont);
        FontMetrics tfm = g2.getFontMetrics();
        g2.setColor(Theme.TEXT);
        g2.drawString(title, tx, iy + 2 + tfm.getAscent());
        g2.setFont(messageFont);
        FontMetrics mfm = g2.getFontMetrics();
        g2.setColor(Theme.TEXT_SECONDARY);
        for (int i = 0; i < lines.size(); i++) {
            g2.drawString(lines.get(i), tx, iy + 24 + mfm.getAscent() + i * 18);
        }
        Icons.get("x", 14, Theme.TEXT_MUTED).paintIcon(this, g2, SHADOW + w - 26, SHADOW + 14);
        g2.dispose();
    }
}
