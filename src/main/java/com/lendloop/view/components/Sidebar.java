package com.lendloop.view.components;

import com.lendloop.controller.Route;
import com.lendloop.model.User;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/** Left navigation: logo, primary action, grouped links with counters and the user card. */
public class Sidebar extends JPanel {

    public static final int WIDTH = 252;

    private final Map<Route, NavItem> items = new EnumMap<>(Route.class);
    private final Consumer<Route> onNavigate;
    private final Avatar avatar;
    private final JLabel name;
    private final JLabel email;

    public Sidebar(boolean admin, Consumer<Route> onNavigate, Runnable onSignOut) {
        super(new MigLayout("novisualpadding, insets 22 14 16 14, wrap 1, gap 0, fill", "[grow,fill]"));
        this.onNavigate = onNavigate;
        setOpaque(false);

        add(new Logo(30, false, true), "gapleft 8, gapbottom 24");
        if (!admin) {
            LLButton list = new LLButton("List an item", LLButton.Variant.PRIMARY, LLButton.Size.MD, "plus");
            list.addActionListener(e -> onNavigate.accept(Route.ADD_ITEM));
            add(list, "gapbottom 20, h 40!");
            section("Discover");
            nav(Route.DASHBOARD);
            nav(Route.EXPLORE);
            section("Activity");
            nav(Route.BORROWINGS);
            nav(Route.LISTINGS);
            nav(Route.QR);
        } else {
            section("Admin console");
            nav(Route.ADMIN_OVERVIEW);
            nav(Route.ADMIN_USERS);
            nav(Route.ADMIN_LISTINGS);
            nav(Route.ADMIN_TRANSACTIONS);
            nav(Route.ADMIN_REPORTS);
        }
        section("Account");
        nav(Route.NOTIFICATIONS);
        nav(Route.PROFILE);
        add(UI.vgap(1), "pushy, growy");

        RoundedPanel userCard = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[]10[grow,fill][]", "[]"));
        userCard.setRadius(12).setFill(Theme.SURFACE_MUTED).setBorderColor(Theme.BORDER);
        userCard.setPadding(10, 10, 10, 8);
        avatar = new Avatar("?", null, 36);
        name = UI.label(" ", Fonts.semibold(13f), Theme.TEXT);
        email = UI.label(" ", Fonts.regular(11.5f), Theme.TEXT_MUTED);
        JPanel who = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1", "[grow,fill]"));
        who.add(name, "wmin 0");
        who.add(email, "wmin 0, gaptop 1");
        LLButton logout = LLButton.icon("log-out", "Sign out");
        logout.addActionListener(e -> onSignOut.run());
        userCard.add(avatar);
        userCard.add(who, "wmin 0");
        userCard.add(logout, "w 32!, h 32!");
        UI.onClick(avatar, () -> onNavigate.accept(Route.PROFILE));
        add(userCard, "gaptop 12");
    }

    private void section(String title) {
        add(UI.caption(title), "gapleft 10, gaptop 6, gapbottom 8");
    }

    private void nav(Route route) {
        NavItem item = new NavItem(route);
        items.put(route, item);
        add(item, "h 38!, gapbottom 2");
    }

    public void setActive(Route route) {
        Route target = route.navigationParent();
        items.forEach((r, item) -> item.setActive(r == target));
    }

    /** Counter shown at the right of a link; alert = red instead of indigo. */
    public void setBadge(Route route, int count, boolean alert) {
        NavItem item = items.get(route);
        if (item != null) {
            item.setBadge(count, alert);
        }
    }

    public void setUser(User user) {
        avatar.setUser(user.getFullName(), user.getAvatarPath());
        name.setText(user.getFullName());
        email.setText(user.getEmail());
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(Theme.SURFACE);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Theme.BORDER);
        g.fillRect(getWidth() - 1, 0, 1, getHeight());
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(WIDTH, super.getPreferredSize().height);
    }

    /** One navigation link. */
    private final class NavItem extends JComponent {
        private final Route route;
        private boolean active;
        private int badge;
        private boolean alert;
        private final Anim.Hover hover;

        NavItem(Route route) {
            this.route = route;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            hover = Anim.Hover.install(this);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    onNavigate.accept(route);
                }
            });
        }

        void setActive(boolean active) {
            this.active = active;
            repaint();
        }

        void setBadge(int count, boolean alert) {
            this.badge = count;
            this.alert = alert;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            int w = getWidth();
            int h = getHeight();
            if (active) {
                g2.setColor(Theme.PRIMARY_SOFT);
                g2.fill(Gfx.round(0, 0, w, h, 9));
            } else if (hover.value() > 0) {
                g2.setColor(Theme.alpha(Theme.SURFACE_HOVER, (int) (255 * hover.value())));
                g2.fill(Gfx.round(0, 0, w, h, 9));
            }
            Color fg = active ? Theme.PRIMARY_TEXT : Theme.mix(Theme.TEXT_SECONDARY, Theme.TEXT, hover.value());
            Icons.get(route.getIcon(), 18, active ? Theme.PRIMARY : fg).paintIcon(this, g2, 12, (h - 18) / 2);
            g2.setFont(active ? Fonts.semibold(13.5f) : Fonts.regular(13.5f));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(active ? Theme.PRIMARY_TEXT : fg);
            g2.drawString(route.getLabel(), 42, (h - fm.getHeight()) / 2 + fm.getAscent());
            if (badge > 0) {
                String text = badge > 99 ? "99+" : String.valueOf(badge);
                g2.setFont(Fonts.semibold(11f));
                FontMetrics bfm = g2.getFontMetrics();
                int bw = Math.max(20, bfm.stringWidth(text) + 12);
                int bx = w - bw - 10;
                int by = (h - 20) / 2;
                g2.setColor(alert ? Theme.DANGER : (active ? Theme.PRIMARY : Theme.NEUTRAL_SOFT));
                g2.fill(Gfx.round(bx, by, bw, 20, 10));
                g2.setColor(alert || active ? Color.WHITE : Theme.TEXT_SECONDARY);
                g2.drawString(text, bx + (bw - bfm.stringWidth(text)) / 2, by + (20 - bfm.getHeight()) / 2 + bfm.getAscent());
            }
            g2.dispose();
        }
    }
}
