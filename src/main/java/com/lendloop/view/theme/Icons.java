package com.lendloop.view.theme;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vector icons from the open-source Lucide set (ISC licence), stored as SVG files in
 * {@code /icons} and rendered crisply at any size and display scale by FlatLaf.
 */
public final class Icons {

    private static final Map<String, FlatSVGIcon> CACHE = new ConcurrentHashMap<>();

    private Icons() {
    }

    public static FlatSVGIcon get(String name, int size) {
        return get(name, size, Theme.TEXT_SECONDARY);
    }

    /** Icon recoloured to the given colour (Lucide icons are single-colour line icons). */
    public static FlatSVGIcon get(String name, int size, Color color) {
        String key = name + "|" + size + "|" + color.getRGB();
        return CACHE.computeIfAbsent(key, k -> {
            FlatSVGIcon icon = new FlatSVGIcon("icons/" + name + ".svg", size, size);
            icon.setColorFilter(new FlatSVGIcon.ColorFilter(c ->
                    new Color(color.getRed(), color.getGreen(), color.getBlue(), c.getAlpha() * color.getAlpha() / 255)));
            return icon;
        });
    }
}
