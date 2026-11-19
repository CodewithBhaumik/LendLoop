package com.lendloop.view.theme;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.fonts.inter.FlatInterFont;

import javax.swing.ToolTipManager;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;
import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

/**
 * LendLoop design tokens (colours, radii) and Look-and-Feel installation.
 * Every screen takes its colours from here, which keeps the whole app consistent.
 */
public final class Theme {

    // Surfaces
    public static final Color BG = new Color(0xF6F7FB);
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_MUTED = new Color(0xF8FAFC);
    public static final Color SURFACE_HOVER = new Color(0xF1F4F9);
    public static final Color BORDER = new Color(0xE6E8EF);
    public static final Color BORDER_STRONG = new Color(0xD5DAE3);

    // Text
    public static final Color TEXT = new Color(0x0F172A);
    public static final Color TEXT_SECONDARY = new Color(0x475569);
    public static final Color TEXT_MUTED = new Color(0x8A94A6);

    // Brand
    public static final Color PRIMARY = new Color(0x4F46E5);
    public static final Color PRIMARY_HOVER = new Color(0x4338CA);
    public static final Color PRIMARY_PRESSED = new Color(0x3730A3);
    public static final Color PRIMARY_LIGHT = new Color(0x818CF8);
    public static final Color PRIMARY_SOFT = new Color(0xEEF2FF);
    public static final Color PRIMARY_SOFT_HOVER = new Color(0xE0E7FF);
    public static final Color PRIMARY_TEXT = new Color(0x4338CA);
    public static final Color BRAND_DEEP = new Color(0x1E1B4B);

    // Semantic
    public static final Color SUCCESS = new Color(0x059669);
    public static final Color SUCCESS_SOFT = new Color(0xECFDF5);
    public static final Color SUCCESS_TEXT = new Color(0x047857);
    public static final Color WARNING = new Color(0xD97706);
    public static final Color WARNING_SOFT = new Color(0xFFFBEB);
    public static final Color WARNING_TEXT = new Color(0xB45309);
    public static final Color DANGER = new Color(0xDC2626);
    public static final Color DANGER_HOVER = new Color(0xB91C1C);
    public static final Color DANGER_SOFT = new Color(0xFEF2F2);
    public static final Color DANGER_TEXT = new Color(0xB91C1C);
    public static final Color INFO = new Color(0x0284C7);
    public static final Color INFO_SOFT = new Color(0xF0F9FF);
    public static final Color INFO_TEXT = new Color(0x0369A1);
    public static final Color NEUTRAL_SOFT = new Color(0xF1F5F9);
    public static final Color STAR = new Color(0xF59E0B);
    public static final Color SHADOW = new Color(0x0F172A);

    // Shape
    public static final int RADIUS_SM = 8;
    public static final int RADIUS = 12;
    public static final int RADIUS_LG = 16;

    /** Colours used for initials avatars, picked by a hash of the name. */
    public static final Color[] AVATAR_COLORS = {
            new Color(0x6366F1), new Color(0x0EA5E9), new Color(0x14B8A6), new Color(0xF59E0B),
            new Color(0xEC4899), new Color(0x8B5CF6), new Color(0x10B981), new Color(0xF97316)
    };

    private static volatile boolean keyboardFocus;

    private Theme() {
    }

    public static Color alpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, alpha)));
    }

    /** Linear blend between two colours (t = 0 gives a, t = 1 gives b). */
    public static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }

    public static Color tint(Color c, double towardsWhite) {
        return mix(c, Color.WHITE, towardsWhite);
    }

    public static Color shade(Color c, double towardsBlack) {
        return mix(c, Color.BLACK, towardsBlack);
    }

    /** True while the user navigates with the keyboard, so focus rings appear only then. */
    public static boolean isKeyboardFocus() {
        return keyboardFocus;
    }

    /** Installs FlatLaf with the Inter typeface and LendLoop's overrides. Call once at start-up. */
    public static void install() {
        FlatInterFont.install();
        FlatLaf.setPreferredFontFamily(FlatInterFont.FAMILY);
        FlatLaf.setPreferredLightFontFamily(FlatInterFont.FAMILY_LIGHT);
        FlatLaf.setPreferredSemiboldFontFamily(FlatInterFont.FAMILY_SEMIBOLD);
        // Loads com/lendloop/view/theme/FlatLightLaf.properties on top of FlatLaf's defaults
        FlatLaf.registerCustomDefaultsSource("com.lendloop.view.theme");
        FlatLightLaf.setup();
        UIManager.put("defaultFont", new FontUIResource(FlatInterFont.FAMILY, Font.PLAIN, 13));

        ToolTipManager.sharedInstance().setInitialDelay(400);
        ToolTipManager.sharedInstance().setDismissDelay(6000);

        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (event.getID() == KeyEvent.KEY_PRESSED && ((KeyEvent) event).getKeyCode() == KeyEvent.VK_TAB) {
                keyboardFocus = true;
            } else if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                keyboardFocus = false;
            }
        }, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
    }
}
