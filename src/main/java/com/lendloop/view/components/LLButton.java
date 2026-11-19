package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * LendLoop's button: fully custom painted, with variants (primary, secondary, ghost ...),
 * three sizes, an optional Lucide icon and a smooth colour transition on hover.
 */
public class LLButton extends JButton {

    public enum Variant { PRIMARY, SECONDARY, GHOST, SOFT, DANGER, DANGER_SOFT, SUCCESS, WHITE }

    public enum Size {
        SM(32, 12, 12.5f, 15),
        MD(38, 16, 13f, 16),
        LG(46, 22, 14f, 18);

        final int height;
        final int padX;
        final float fontSize;
        final int iconSize;

        Size(int height, int padX, float fontSize, int iconSize) {
            this.height = height;
            this.padX = padX;
            this.fontSize = fontSize;
            this.iconSize = iconSize;
        }
    }

    private Variant variant;
    private final Size size;
    private String iconName;
    private boolean iconTrailing;
    private double hover;
    private double hoverGoal;
    private final Timer hoverTimer;
    private int radius = 10;

    public LLButton(String text, Variant variant) {
        this(text, variant, Size.MD, null);
    }

    public LLButton(String text, Variant variant, String iconName) {
        this(text, variant, Size.MD, iconName);
    }

    public LLButton(String text, Variant variant, Size size, String iconName) {
        super(text);
        this.variant = variant;
        this.size = size;
        this.iconName = iconName;
        setFont(Fonts.semibold(size.fontSize));
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setHorizontalAlignment(SwingConstants.CENTER);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        hoverTimer = new Timer(15, e -> {
            hover += (hoverGoal - hover) * 0.3;
            if (Math.abs(hoverGoal - hover) < 0.02) {
                hover = hoverGoal;
                ((Timer) e.getSource()).stop();
            }
            repaint();
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                animateHover(1);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                animateHover(0);
            }
        });
    }

    /** Square icon-only button, e.g. for toolbars. */
    public static LLButton icon(String iconName, String tooltip, Variant variant) {
        LLButton b = new LLButton(null, variant, Size.MD, iconName);
        b.setToolTipText(tooltip);
        return b;
    }

    public static LLButton icon(String iconName, String tooltip) {
        return icon(iconName, tooltip, Variant.GHOST);
    }

    private void animateHover(double goal) {
        if (!isEnabled()) {
            goal = 0;
        }
        hoverGoal = goal;
        hoverTimer.start();
    }

    public LLButton setVariant(Variant variant) {
        this.variant = variant;
        repaint();
        return this;
    }

    public LLButton setIconName(String iconName) {
        this.iconName = iconName;
        revalidate();
        repaint();
        return this;
    }

    public LLButton iconTrailing() {
        this.iconTrailing = true;
        return this;
    }

    public LLButton setRadius(int radius) {
        this.radius = radius;
        return this;
    }

    private boolean iconOnly() {
        return getText() == null || getText().isEmpty();
    }

    private Color foreground() {
        switch (variant) {
            case PRIMARY:
            case DANGER:
            case SUCCESS:
                return Color.WHITE;
            case SOFT:
                return Theme.PRIMARY_TEXT;
            case DANGER_SOFT:
                return Theme.DANGER_TEXT;
            case GHOST:
                return iconOnly() ? Theme.TEXT_SECONDARY : Theme.TEXT;
            default:
                return Theme.TEXT;
        }
    }

    private Color background() {
        boolean pressed = getModel().isArmed() && getModel().isPressed();
        double h = pressed ? 1.6 : hover;
        switch (variant) {
            case PRIMARY:
                return pressed ? Theme.PRIMARY_PRESSED : Theme.mix(Theme.PRIMARY, Theme.PRIMARY_HOVER, h);
            case DANGER:
                return Theme.mix(Theme.DANGER, Theme.DANGER_HOVER, Math.min(1, h));
            case SUCCESS:
                return Theme.mix(Theme.SUCCESS, Theme.SUCCESS_TEXT, Math.min(1, h));
            case SOFT:
                return Theme.mix(Theme.PRIMARY_SOFT, Theme.PRIMARY_SOFT_HOVER, Math.min(1, h));
            case DANGER_SOFT:
                return Theme.mix(Theme.DANGER_SOFT, new Color(0xFEE2E2), Math.min(1, h));
            case SECONDARY:
            case WHITE:
                return Theme.mix(Color.WHITE, Theme.SURFACE_HOVER, Math.min(1, h));
            default:
                return Theme.alpha(Theme.mix(Theme.SURFACE_HOVER, Theme.BORDER, pressed ? 0.5 : 0), (int) (255 * Math.min(1, h)));
        }
    }

    private Icon currentIcon(Color fg) {
        return iconName == null ? null : Icons.get(iconName, size.iconSize, fg);
    }

    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) {
            return super.getPreferredSize();
        }
        if (iconOnly()) {
            return new Dimension(size.height, size.height);
        }
        FontMetrics fm = getFontMetrics(getFont());
        int width = size.padX * 2 + fm.stringWidth(getText());
        if (iconName != null) {
            width += size.iconSize + 8;
        }
        return new Dimension(width, size.height);
    }

    @Override
    public Dimension getMinimumSize() {
        return isMinimumSizeSet() ? super.getMinimumSize() : getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        if (!isEnabled()) {
            g2.setComposite(AlphaComposite.SrcOver.derive(0.5f));
        }
        int w = getWidth();
        int h = getHeight();

        if (variant == Variant.PRIMARY && isEnabled()) {
            g2.setColor(Theme.alpha(Theme.PRIMARY, 50));
            g2.fill(Gfx.round(0, 1, w, h - 1, radius));
        }
        g2.setColor(background());
        g2.fill(Gfx.round(0, 0, w, variant == Variant.PRIMARY ? h - 1 : h, radius));
        if (variant == Variant.SECONDARY) {
            g2.setColor(Theme.mix(Theme.BORDER_STRONG, Theme.TEXT_MUTED, hover * 0.35));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(Gfx.round(0.5, 0.5, w - 1, h - 1, radius));
        }
        if (isFocusOwner() && Theme.isKeyboardFocus()) {
            g2.setColor(Theme.PRIMARY_LIGHT);
            g2.setStroke(new BasicStroke(2f));
            g2.draw(Gfx.round(1, 1, w - 2, h - 2, radius));
        }

        Color fg = foreground();
        Icon icon = currentIcon(fg);
        String text = getText();
        FontMetrics fm = g2.getFontMetrics(getFont());
        int textW = (text == null || text.isEmpty()) ? 0 : fm.stringWidth(text);
        int iconW = icon == null ? 0 : icon.getIconWidth();
        int gap = (icon != null && textW > 0) ? 8 : 0;
        int total = textW + iconW + gap;
        int x = getHorizontalAlignment() == SwingConstants.LEFT || getHorizontalAlignment() == SwingConstants.LEADING
                ? size.padX : (w - total) / 2;
        int iconX = iconTrailing ? x + textW + gap : x;
        int textX = iconTrailing ? x : x + iconW + gap;
        if (icon != null) {
            icon.paintIcon(this, g2, iconX, (h - icon.getIconHeight()) / 2);
        }
        if (textW > 0) {
            g2.setFont(getFont());
            g2.setColor(fg);
            int baseline = (h - fm.getHeight()) / 2 + fm.getAscent() - (variant == Variant.PRIMARY ? 1 : 0);
            g2.drawString(text, textX, baseline);
        }
        g2.dispose();
    }
}
