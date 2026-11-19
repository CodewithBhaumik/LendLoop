package com.lendloop.view.components;

import com.lendloop.model.User;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/** Header above every screen: search, quick QR action, notification bell and account menu. */
public class TopBar extends JPanel {

    /** Callbacks the top bar needs from the application. */
    public interface Actions {
        void search(String query);

        void scanQr();

        void openNotifications();

        void openProfile();

        void changePassword();

        void signOut();
    }

    private final BellButton bell;
    private final Avatar avatar;
    private final JLabel name;
    private final JTextField search;

    public TopBar(boolean admin, Actions actions) {
        super(new MigLayout("novisualpadding, insets 13 32 13 28, fillx, gap 0", "[]push[]10[]14[]", "[center]"));
        setOpaque(false);

        if (!admin) {
            search = Inputs.search("Search calculators, books, lab coats…");
            search.addActionListener(e -> {
                actions.search(search.getText().trim());
                search.setText("");
            });
            add(search, "w 440!, h 42!");
        } else {
            search = null;
            JPanel title = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10", "[][]", "[center]"));
            title.add(UI.label("Admin console", Fonts.semibold(15f), Theme.TEXT));
            title.add(Badge.info("Administrator"));
            add(title);
        }

        if (!admin) {
            LLButton scan = new LLButton("Scan QR", LLButton.Variant.SOFT, LLButton.Size.MD, "scan-qr-code");
            scan.addActionListener(e -> actions.scanQr());
            add(scan);
        } else {
            add(UI.hgap(1));
        }

        bell = new BellButton();
        bell.addActionListener(e -> actions.openNotifications());
        add(bell, "w 40!, h 40!");

        JPopupMenu menu = new JPopupMenu();
        menu.add(menuItem("View profile", "user-round", Theme.TEXT, actions::openProfile));
        menu.add(menuItem("Change password", "key-round", Theme.TEXT, actions::changePassword));
        menu.addSeparator();
        menu.add(menuItem("Sign out", "log-out", Theme.DANGER_TEXT, actions::signOut));

        JPanel account = new JPanel(new MigLayout("novisualpadding, insets 4 4 4 8, gap 8", "[][][]", "[center]")) {
            @Override
            protected void paintComponent(Graphics g) {
                if (getMousePosition(true) != null || menu.isVisible()) {
                    Graphics2D g2 = Gfx.smooth(g);
                    g2.setColor(Theme.SURFACE_HOVER);
                    g2.fill(Gfx.round(0, 0, getWidth(), getHeight(), 10));
                    g2.dispose();
                }
            }
        };
        account.setOpaque(false);
        account.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        avatar = new Avatar("?", null, 32);
        name = UI.label(" ", Fonts.semibold(13f), Theme.TEXT);
        account.add(avatar);
        account.add(name);
        account.add(UI.icon("chevron-down", 15, Theme.TEXT_MUTED));
        MouseAdapter accountMouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                menu.show(account, 0, account.getHeight() + 6);
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                account.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                account.repaint();
            }
        };
        account.addMouseListener(accountMouse);
        for (java.awt.Component c : account.getComponents()) {
            c.addMouseListener(accountMouse);
        }
        add(account);
    }

    private static JMenuItem menuItem(String text, String icon, Color color, Runnable action) {
        JMenuItem item = new JMenuItem(text, Icons.get(icon, 16, color));
        item.setFont(Fonts.regular(13f));
        item.setForeground(color);
        item.addActionListener(e -> action.run());
        return item;
    }

    public void setUser(User user) {
        avatar.setUser(user.getFullName(), user.getAvatarPath());
        name.setText(user.getFirstName());
    }

    public void setUnread(int count) {
        bell.setCount(count);
    }

    public void focusSearch() {
        if (search != null) {
            search.requestFocusInWindow();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(Theme.SURFACE);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Theme.BORDER);
        g.fillRect(0, getHeight() - 1, getWidth(), 1);
    }

    /** Bell icon with a red unread counter. */
    private static final class BellButton extends LLButton {
        private int count;

        BellButton() {
            super(null, Variant.SECONDARY, Size.MD, "bell");
            setToolTipText("Notifications");
        }

        void setCount(int count) {
            this.count = count;
            setToolTipText(count == 0 ? "Notifications" : count + " unread notifications");
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (count > 0) {
                Graphics2D g2 = Gfx.smooth(g);
                String text = count > 9 ? "9+" : String.valueOf(count);
                g2.setFont(Fonts.bold(10f));
                FontMetrics fm = g2.getFontMetrics();
                int w = Math.max(17, fm.stringWidth(text) + 8);
                int x = getWidth() - w + 3;
                g2.setColor(Color.WHITE);
                g2.fill(Gfx.round(x - 2, -2 + 2, w + 4, 21, 10.5));
                g2.setColor(Theme.DANGER);
                g2.fill(Gfx.round(x, 2, w, 17, 8.5));
                g2.setColor(Color.WHITE);
                g2.drawString(text, x + (w - fm.stringWidth(text)) / 2, 2 + (17 - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }
}
