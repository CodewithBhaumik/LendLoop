package com.lendloop.devtools;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.theme.Theme;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Development tool (not used at runtime): renders the illustrated product images for the
 * sample data into {@code src/main/resources/images/items}. Each image is a soft gradient
 * in the category colour with the item's icon on a floating tile.
 *
 * <p>Run with: {@code mvn -q compile exec:java -Dexec.mainClass=com.lendloop.devtools.SampleImageGenerator}</p>
 */
public final class SampleImageGenerator {

    private static final String ELECTRONICS = "#6366F1";
    private static final String BOOKS = "#0EA5E9";
    private static final String LAB = "#14B8A6";
    private static final String SPORTS = "#F59E0B";
    private static final String TOOLS = "#F97316";
    private static final String MISC = "#8B5CF6";

    /** file name, icon, category colour. */
    private static final String[][] ITEMS = {
            {"casio-calculator", "calculator", ELECTRONICS},
            {"arduino-kit", "circuit-board", ELECTRONICS},
            {"hdmi-cable", "cable", ELECTRONICS},
            {"raspberry-pi", "cpu", ELECTRONICS},
            {"mini-projector", "projector", ELECTRONICS},
            {"sony-headphones", "headphones", ELECTRONICS},
            {"canon-dslr", "camera", ELECTRONICS},
            {"power-bank", "battery-charging", ELECTRONICS},
            {"mech-keyboard", "keyboard", ELECTRONICS},
            {"jbl-speaker", "speaker", ELECTRONICS},
            {"clrs-book", "book-open", BOOKS},
            {"grewal-maths", "sigma", BOOKS},
            {"mano-digital-design", "binary", BOOKS},
            {"hc-verma", "atom", BOOKS},
            {"gate-papers", "graduation-cap", BOOKS},
            {"atomic-habits", "book-marked", BOOKS},
            {"clayden-chemistry", "book-text", BOOKS},
            {"lab-coat-m", "shirt", LAB},
            {"lab-coat-goggles", "rectangle-goggles", LAB},
            {"multimeter", "gauge", LAB},
            {"mini-drafter", "drafting-compass", LAB},
            {"drawing-board", "pen-tool", LAB},
            {"pocket-microscope", "microscope", LAB},
            {"breadboard-kit", "zap", LAB},
            {"badminton-set", "trophy", SPORTS},
            {"volleyball", "volleyball", SPORTS},
            {"bicycle", "bike", SPORTS},
            {"camping-tent", "tent", SPORTS},
            {"dumbbells", "dumbbell", SPORTS},
            {"chess-set", "chess-knight", SPORTS},
            {"swim-goggles", "waves", SPORTS},
            {"cordless-drill", "drill", TOOLS},
            {"screwdriver-set", "wrench", TOOLS},
            {"soldering-kit", "flame", TOOLS},
            {"measuring-tape", "ruler", TOOLS},
            {"toolbox", "toolbox", TOOLS},
            {"umbrella", "umbrella", MISC},
            {"acoustic-guitar", "guitar", MISC},
            {"navy-blazer", "briefcase", MISC},
            {"trekking-backpack", "backpack", MISC},
            {"desk-lamp", "lamp-desk", MISC},
    };

    private SampleImageGenerator() {
    }

    public static void main(String[] args) throws IOException {
        File dir = new File(args.length > 0 ? args[0] : "src/main/resources/images/items");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("Cannot create " + dir);
        }
        for (int i = 0; i < ITEMS.length; i++) {
            String[] spec = ITEMS[i];
            BufferedImage image = render(spec[1], Color.decode(spec[2]), i);
            ImageIO.write(image, "png", new File(dir, spec[0] + ".png"));
            System.out.println("wrote " + spec[0] + ".png");
        }
    }

    static BufferedImage render(String icon, Color accent, int seed) {
        int w = 800;
        int h = 560;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        // Background gradient with a gentle hue shift per item so cards don't look identical
        double shift = (seed % 3) * 0.03;
        g.setPaint(new GradientPaint(0, 0, Theme.tint(accent, 0.90 - shift), w, h, Theme.tint(accent, 0.74 - shift)));
        g.fillRect(0, 0, w, h);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w * 0.18f, h * 0.12f), w * 0.55f, new float[]{0f, 1f},
                new Color[]{new Color(255, 255, 255, 150), new Color(255, 255, 255, 0)}));
        g.fillRect(0, 0, w, h);

        // Decorative rings and dots
        g.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 3; i++) {
            int r = 150 + i * 70;
            g.setColor(new Color(255, 255, 255, 70 - i * 18));
            g.drawOval(w - 120 - r, h - 60 - r, r * 2, r * 2);
        }
        g.setColor(new Color(255, 255, 255, 110));
        for (int y = 40; y < 200; y += 22) {
            for (int x = 40; x < 200; x += 22) {
                g.fillOval(x, y, 4, 4);
            }
        }

        // Floating white tile with a soft coloured shadow
        int tile = 290;
        int tx = (w - tile) / 2;
        int ty = (h - tile) / 2 - 6;
        g.setColor(new Color(0, 0, 0, 0));
        Gfx.shadow(g, tx, ty, tile, tile, 70, 26, 18, 0.45f);
        g.setColor(Color.WHITE);
        g.fill(Gfx.round(tx, ty, tile, tile, 70));
        g.setPaint(new GradientPaint(tx, ty, new Color(255, 255, 255, 0), tx, ty + tile, Theme.alpha(Theme.tint(accent, 0.85), 120)));
        g.fill(Gfx.round(tx, ty, tile, tile, 70));

        // The item icon
        int size = 168;
        FlatSVGIcon svg = new FlatSVGIcon("icons/" + icon + ".svg", size, size);
        Color ink = Theme.shade(accent, 0.12);
        svg.setColorFilter(new FlatSVGIcon.ColorFilter(c -> new Color(ink.getRed(), ink.getGreen(), ink.getBlue(), c.getAlpha())));
        svg.paintIcon(null, g, (w - size) / 2, ty + (tile - size) / 2);
        g.dispose();
        return img;
    }
}
