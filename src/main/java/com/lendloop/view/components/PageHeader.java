package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Page title, subtitle and right-aligned actions at the top of every screen. */
public class PageHeader extends JPanel {

    private final JLabel title;
    private final JLabel subtitle;
    private final JPanel actions;

    public PageHeader(String titleText, String subtitleText, JComponent... actionComponents) {
        super(new MigLayout("novisualpadding, insets 0, fillx, gap 0", "[grow,fill][]", "[]4[]"));
        setOpaque(false);
        title = UI.label(titleText, Fonts.h1(), Theme.TEXT);
        subtitle = UI.label(subtitleText == null ? "" : subtitleText, Fonts.regular(13.5f), Theme.TEXT_SECONDARY);
        actions = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8"));
        for (JComponent action : actionComponents) {
            actions.add(action);
        }
        add(title, "cell 0 0");
        add(actions, "cell 1 0 1 2, aligny center");
        add(subtitle, "cell 0 1");
    }

    public void setTitle(String text) {
        title.setText(text);
    }

    public void setSubtitle(String text) {
        subtitle.setText(text);
    }

    public JPanel getActions() {
        return actions;
    }
}
