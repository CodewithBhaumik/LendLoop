package com.lendloop.view;

import com.lendloop.view.components.Sidebar;
import com.lendloop.view.components.TopBar;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BorderLayout;

/** Signed-in layout: sidebar on the left, top bar and the current screen on the right. */
public class ShellView extends JPanel {

    private final MainFrame.FadePanel content = new MainFrame.FadePanel();

    public ShellView(Sidebar sidebar, TopBar topBar) {
        super(new BorderLayout());
        setBackground(Theme.BG);
        add(sidebar, BorderLayout.WEST);
        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(Theme.BG);
        right.add(topBar, BorderLayout.NORTH);
        content.setBackground(Theme.BG);
        right.add(content, BorderLayout.CENTER);
        add(right, BorderLayout.CENTER);
    }

    public void setContent(JComponent screen) {
        content.swap(screen);
    }
}
