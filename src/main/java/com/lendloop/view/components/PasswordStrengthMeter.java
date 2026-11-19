package com.lendloop.view.components;

import com.lendloop.utils.ValidationUtil;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Four-segment password strength indicator shown while registering. */
public class PasswordStrengthMeter extends JComponent {

    private static final String[] LABELS = {"Too short", "Weak", "Fair", "Good", "Strong"};
    private static final Color[] COLORS = {Theme.BORDER_STRONG, Theme.DANGER, Theme.WARNING, Theme.PRIMARY, Theme.SUCCESS};
    private int score = -1;

    public void update(char[] password) {
        score = password == null || password.length == 0 ? -1 : ValidationUtil.passwordStrength(password);
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 18);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        g2.setFont(Fonts.semibold(11.5f));
        FontMetrics fm = g2.getFontMetrics();
        int labelW = 70;
        int barW = getWidth() - labelW;
        int gap = 4;
        int seg = (barW - gap * 3) / 4;
        int y = (getHeight() - 4) / 2;
        for (int i = 0; i < 4; i++) {
            g2.setColor(score > i ? COLORS[score] : Theme.NEUTRAL_SOFT);
            g2.fill(Gfx.round(i * (seg + gap), y, seg, 4, 2));
        }
        if (score >= 0) {
            g2.setColor(COLORS[score]);
            String label = LABELS[score];
            g2.drawString(label, getWidth() - fm.stringWidth(label), (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
    }
}
