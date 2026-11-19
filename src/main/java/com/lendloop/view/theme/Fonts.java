package com.lendloop.view.theme;

import com.formdev.flatlaf.fonts.inter.FlatInterFont;

import java.awt.Font;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Typography scale based on the bundled Inter typeface. */
public final class Fonts {

    public static final float DISPLAY = 30f;
    public static final float H1 = 23f;
    public static final float H2 = 17f;
    public static final float H3 = 14.5f;
    public static final float BODY = 13.5f;
    public static final float SMALL = 12.5f;
    public static final float CAPTION = 11.5f;

    private static final Map<String, Font> CACHE = new ConcurrentHashMap<>();

    private Fonts() {
    }

    public static Font regular(float size) {
        return font(FlatInterFont.FAMILY, Font.PLAIN, size);
    }

    public static Font semibold(float size) {
        return font(FlatInterFont.FAMILY_SEMIBOLD, Font.PLAIN, size);
    }

    public static Font bold(float size) {
        return font(FlatInterFont.FAMILY, Font.BOLD, size);
    }

    public static Font display() {
        return bold(DISPLAY);
    }

    public static Font h1() {
        return semibold(H1);
    }

    public static Font h2() {
        return semibold(H2);
    }

    public static Font h3() {
        return semibold(H3);
    }

    public static Font body() {
        return regular(BODY);
    }

    public static Font small() {
        return regular(SMALL);
    }

    public static Font caption() {
        return semibold(CAPTION);
    }

    private static Font font(String family, int style, float size) {
        return CACHE.computeIfAbsent(family + style + size, k -> new Font(family, style, 1).deriveFont(size));
    }
}
