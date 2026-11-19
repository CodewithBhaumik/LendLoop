package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;

/**
 * Base class for LendLoop's modal dialogs: a borderless rounded card with a soft shadow,
 * shown over a dimmed window. Subclasses add their controls to {@link #body} and buttons
 * through {@link #addButton}.
 */
public class ModalDialog extends JDialog {

    private static final int SHADOW = 24;

    protected final JPanel body;
    protected final JPanel footer;
    private final JLabel errorBanner;
    private boolean confirmed;

    public ModalDialog(Component parent, String title, String subtitle, int width) {
        super(ownerOf(parent), ModalityType.APPLICATION_MODAL);
        setUndecorated(true);
        boolean translucent = supportsTranslucency();
        if (translucent) {
            setBackground(new Color(0, 0, 0, 0));
        }

        RoundedPanel card = new RoundedPanel(new BorderLayout());
        card.setRadius(18);
        card.setShadow(translucent ? SHADOW : 0);
        card.setShadowOpacity(0.16f);
        card.setPadding(24, 26, 22, 26);

        JPanel header = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[grow,fill][]", "[]4[]"));
        header.add(UI.label(title, Fonts.semibold(18f), Theme.TEXT), "cell 0 0");
        LLButton close = LLButton.icon("x", "Close");
        close.addActionListener(e -> close(false));
        header.add(close, "cell 1 0 1 2, aligny top, w 32!, h 32!");
        if (subtitle != null) {
            header.add(UI.label(subtitle, Fonts.regular(13f), Theme.TEXT_SECONDARY), "cell 0 1");
        }

        JPanel center = UI.transparent(new MigLayout("novisualpadding, insets 18 0 0 0, gap 0, wrap 1, fillx", "[grow,fill]"));
        errorBanner = UI.label("", Fonts.regular(12.5f), Theme.DANGER_TEXT);
        errorBanner.setIcon(Icons.get("circle-alert", 15, Theme.DANGER));
        errorBanner.setIconTextGap(8);
        errorBanner.setOpaque(true);
        errorBanner.setBackground(Theme.DANGER_SOFT);
        errorBanner.setBorder(javax.swing.BorderFactory.createEmptyBorder(9, 12, 9, 12));
        errorBanner.setVisible(false);
        center.add(errorBanner, "gapbottom 14, hidemode 3");
        body = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1, fillx", "[grow,fill]"));
        center.add(body);

        footer = UI.transparent(new MigLayout("novisualpadding, insets 22 0 0 0, gap 10", "push[][]"));

        card.add(header, BorderLayout.NORTH);
        card.add(center, BorderLayout.CENTER);
        card.add(footer, BorderLayout.SOUTH);
        // Fixed width, height follows the content (so pack() works after showing an error)
        int total = width + (translucent ? SHADOW * 2 : 0);
        JPanel root = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0", "[" + total + "!]", "[grow,fill]"));
        root.add(card, "grow");
        setContentPane(root);
        getRootPane().setOpaque(false);
        if (!translucent) {
            getRootPane().setBorder(javax.swing.BorderFactory.createLineBorder(Theme.BORDER));
        }

        getRootPane().registerKeyboardAction(e -> close(false),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** The window that owns the dialog: the component itself when it is a window, else its ancestor. */
    private static Window ownerOf(Component parent) {
        if (parent == null) {
            return null;
        }
        return parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
    }

    private static boolean supportsTranslucency() {
        try {
            GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            return gd.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        } catch (Exception e) {
            return false;
        }
    }

    protected LLButton addButton(String text, LLButton.Variant variant, Runnable action) {
        LLButton button = new LLButton(text, variant);
        button.addActionListener(e -> action.run());
        footer.add(button);
        return button;
    }

    protected void setDefault(LLButton button) {
        JRootPane rootPane = getRootPane();
        rootPane.setDefaultButton(button);
    }

    /** Shows (or hides with null) an error message at the top of the dialog. */
    public void showError(String message) {
        errorBanner.setText(message == null ? "" : message);
        errorBanner.setVisible(message != null);
        pack();
    }

    protected void close(boolean ok) {
        confirmed = ok;
        dispose();
    }

    /** Shows the dialog (blocking) and returns true when it was confirmed. */
    public boolean open() {
        pack();
        setLocationRelativeTo(getOwner());
        Scrim scrim = Scrim.install(getOwner());
        setVisible(true);
        if (scrim != null) {
            scrim.remove();
        }
        return confirmed;
    }

    /** Dims the window behind a dialog, fading in. */
    static final class Scrim extends JComponent {
        private float alpha;
        private RootPaneContainer container;
        private Component previousGlass;

        static Scrim install(Window owner) {
            if (!(owner instanceof RootPaneContainer)) {
                return null;
            }
            Scrim scrim = new Scrim();
            scrim.container = (RootPaneContainer) owner;
            scrim.previousGlass = scrim.container.getGlassPane();
            scrim.addMouseListener(new MouseAdapter() {
            });
            scrim.container.setGlassPane(scrim);
            scrim.setVisible(true);
            Anim.run(160, t -> {
                scrim.alpha = (float) t;
                scrim.repaint();
            }, null);
            return scrim;
        }

        void remove() {
            setVisible(false);
            container.setGlassPane(previousGlass);
            previousGlass.setVisible(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(alpha * 0.38f));
            g2.setColor(new Color(0x0B1020));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
        }
    }
}
