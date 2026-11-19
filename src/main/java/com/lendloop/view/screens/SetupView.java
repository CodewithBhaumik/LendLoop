package com.lendloop.view.screens;

import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.Logo;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Shown when the database is not ready: either it cannot be reached (with tips) or it
 * does not exist yet (with a one-click "create database with sample data" button).
 */
public class SetupView extends JPanel {

    private final LLButton primary;
    private final JLabel status = UI.label(" ", Fonts.regular(12.5f), Theme.TEXT_SECONDARY);

    public SetupView(boolean canInstall, String title, String message, String details, Runnable primaryAction, Runnable exit) {
        super(new MigLayout("novisualpadding, fill, insets 40", "[center]", "[center]"));
        setBackground(Theme.BG);
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[480!,fill]"));
        card.setShadow(18).setPadding(36, 36, 32, 36);
        card.add(new Logo(30, false, true), "growx 0, gapbottom 26");
        card.add(new EmptyState.IconBubble(canInstall ? "layers" : "triangle-alert", 56), "growx 0, gapbottom 18");
        card.add(UI.label(title, Fonts.semibold(19f), Theme.TEXT), "gapbottom 8");
        card.add(UI.paragraph(message, Fonts.regular(13.5f), Theme.TEXT_SECONDARY), "gapbottom 14");
        if (details != null) {
            RoundedPanel box = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1", "[grow,fill]"));
            box.setFill(Theme.SURFACE_MUTED).setRadius(10).setPadding(12, 14, 12, 14);
            box.add(UI.paragraph(details, Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
            card.add(box, "gapbottom 20");
        }
        primary = new LLButton(canInstall ? "Create database with sample data" : "Try again", LLButton.Variant.PRIMARY,
                LLButton.Size.LG, canInstall ? "sparkles" : "refresh-cw");
        primary.addActionListener(e -> primaryAction.run());
        LLButton quit = new LLButton("Exit", LLButton.Variant.SECONDARY, LLButton.Size.LG, null);
        quit.addActionListener(e -> exit.run());
        JPanel buttons = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10", "[grow,fill][]"));
        buttons.add(primary);
        buttons.add(quit);
        card.add(buttons);
        card.add(status, "gaptop 12");
        add(card);
    }

    public void setWorking(String text) {
        primary.setEnabled(false);
        status.setText(text);
    }

    public void setIdle(String text) {
        primary.setEnabled(true);
        status.setText(text == null ? " " : text);
    }
}
