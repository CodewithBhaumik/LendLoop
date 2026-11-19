package com.lendloop.view.screens;

import com.lendloop.controller.NotificationsController;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Anim;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.SegmentedControl;
import com.lendloop.view.components.StatCard;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Notification centre grouped by day, with an unread filter. */
public class NotificationsView extends JPanel {

    private final NotificationsController controller;
    private final SegmentedControl filter = new SegmentedControl("All", "Unread");
    private final JPanel list = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
    private List<Notification> all = new ArrayList<>();

    public NotificationsView(NotificationsController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        filter.onChange(i -> showList());

        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        LLButton markAll = new LLButton("Mark all as read", LLButton.Variant.SECONDARY, LLButton.Size.MD, "check");
        markAll.addActionListener(e -> controller.markAllRead());
        page.add(new PageHeader("Notifications", "Requests, approvals, reminders and handoff updates.", markAll), "gapbottom 22");
        page.add(filter, "growx 0, gapbottom 18");
        page.add(list, "w ::920");
        list.add(new LoadingPanel("Loading notifications…"));
        add(UI.scroll(page));
    }

    public void render(List<Notification> notifications) {
        this.all = notifications;
        filter.setCount(0, notifications.size(), null);
        filter.setCount(1, (int) notifications.stream().filter(n -> !n.isRead()).count(), Theme.PRIMARY);
        showList();
    }

    private void showList() {
        list.removeAll();
        List<Notification> shown = filter.getSelected() == 1
                ? all.stream().filter(n -> !n.isRead()).collect(Collectors.toList()) : all;
        if (shown.isEmpty()) {
            RoundedPanel empty = new RoundedPanel(new BorderLayout());
            empty.add(new EmptyState("bell", filter.getSelected() == 1 ? "You're all caught up" : "No notifications yet",
                    "We'll let you know about new requests, approvals, pickups and return dates."));
            list.add(empty);
        } else {
            Map<String, List<Notification>> groups = new LinkedHashMap<>();
            LocalDate today = LocalDate.now();
            for (Notification n : shown) {
                LocalDate d = n.getCreatedAt().toLocalDate();
                String key = d.equals(today) ? "Today" : d.equals(today.minusDays(1)) ? "Yesterday"
                        : d.isAfter(today.minusDays(7)) ? "This week" : "Earlier";
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(n);
            }
            groups.forEach((title, items) -> {
                list.add(UI.caption(title), "gapbottom 8, gapleft 4, gaptop 6");
                RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
                card.setPadding(6, 6, 6, 6);
                for (int i = 0; i < items.size(); i++) {
                    if (i > 0) {
                        card.add(UI.divider(), "h 1!, gapleft 64, gapright 14");
                    }
                    card.add(row(items.get(i)));
                }
                list.add(card, "gapbottom 18");
            });
        }
        list.revalidate();
        list.repaint();
    }

    private JComponent row(Notification n) {
        JPanel row = new JPanel(new MigLayout("novisualpadding, insets 12 14 12 10, gap 0, fillx", "[]14[grow,fill]10[]4[]", "[top]")) {
            @Override
            protected void paintComponent(Graphics g) {
                Object hv = getClientProperty("hover");
                double h = hv instanceof Double ? (Double) hv : 0;
                Color bg = !n.isRead() ? Theme.mix(new Color(0xF7F8FF), Theme.PRIMARY_SOFT, h) : Theme.alpha(Theme.SURFACE_HOVER, (int) (255 * h));
                Graphics2D g2 = Gfx.smooth(g);
                g2.setColor(bg);
                g2.fill(Gfx.round(0, 0, getWidth(), getHeight(), 10));
                g2.dispose();
            }
        };
        row.setOpaque(false);
        Color color = colorFor(n.getType());
        row.add(new StatCard.IconTile(iconFor(n.getType()), color, 38));
        JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0", "[grow,fill]"));
        text.add(UI.label(n.getTitle(), n.isRead() ? Fonts.regular(13.5f) : Fonts.semibold(13.5f), Theme.TEXT), "wmin 0");
        text.add(UI.paragraph(n.getMessage(), Fonts.regular(13f), Theme.TEXT_SECONDARY), "gaptop 3, wmin 0");
        text.add(UI.label(DateUtil.relative(n.getCreatedAt()), Fonts.regular(12f), Theme.TEXT_MUTED), "gaptop 5");
        row.add(text, "wmin 0");
        JComponent dot = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                if (!n.isRead()) {
                    Graphics2D g2 = Gfx.smooth(g);
                    g2.setColor(Theme.PRIMARY);
                    g2.fillOval(0, 4, 8, 8);
                    g2.dispose();
                }
            }
        };
        dot.setPreferredSize(new java.awt.Dimension(8, 14));
        dot.setMinimumSize(new java.awt.Dimension(8, 14));
        row.add(dot, "gaptop 4");
        LLButton remove = LLButton.icon("x", "Remove");
        remove.addActionListener(e -> controller.delete(n));
        row.add(remove, "w 30!, h 30!");
        UI.onClick(row, () -> controller.open(n));
        Anim.Hover hover = Anim.Hover.install(row);
        hover.onChange(() -> row.putClientProperty("hover", hover.value()));
        return row;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public static Color colorFor(NotificationType type) {
        switch (type) {
            case REQUEST_RECEIVED:
                return Theme.WARNING;
            case REQUEST_APPROVED:
            case RETURN_CONFIRMED:
            case PICKUP_CONFIRMED:
                return Theme.SUCCESS;
            case REQUEST_REJECTED:
            case OVERDUE:
            case LISTING_REMOVED:
            case ACCOUNT:
                return Theme.DANGER;
            case RETURN_REMINDER:
                return new Color(0xF97316);
            case REVIEW_RECEIVED:
                return new Color(0xF59E0B);
            case REQUEST_CANCELLED:
                return Theme.TEXT_MUTED;
            default:
                return Theme.PRIMARY;
        }
    }

    public static String iconFor(NotificationType type) {
        switch (type) {
            case REQUEST_RECEIVED:
                return "inbox";
            case REQUEST_APPROVED:
                return "circle-check";
            case REQUEST_REJECTED:
                return "circle-x";
            case REQUEST_CANCELLED:
                return "ban";
            case PICKUP_CONFIRMED:
                return "package-open";
            case RETURN_REMINDER:
                return "timer";
            case OVERDUE:
                return "triangle-alert";
            case RETURN_CONFIRMED:
                return "package-check";
            case REVIEW_RECEIVED:
                return "star";
            case LISTING_REMOVED:
                return "shield-alert";
            case REPORT_UPDATE:
                return "flag";
            case ACCOUNT:
                return "user-cog";
            default:
                return "sparkles";
        }
    }
}
