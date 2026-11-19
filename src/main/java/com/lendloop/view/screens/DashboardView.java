package com.lendloop.view.screens;

import com.lendloop.controller.DashboardController;
import com.lendloop.controller.Route;
import com.lendloop.model.BorrowRequest;
import com.lendloop.model.Item;
import com.lendloop.model.Loan;
import com.lendloop.model.LoanState;
import com.lendloop.model.Notification;
import com.lendloop.model.UserStats;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Avatar;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.components.ItemCard;
import com.lendloop.view.components.ItemImage;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.ProgressLine;
import com.lendloop.view.components.ResponsiveGrid;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.StatCard;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Student dashboard. */
public class DashboardView extends JPanel {

    private final DashboardController controller;

    public DashboardView(DashboardController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        add(new LoadingPanel("Loading your dashboard…"));
    }

    public void render(DashboardController.Data d) {
        removeAll();
        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        page.add(hero(d), "gapbottom 22");
        page.add(stats(d.stats()), "gapbottom 22");

        JPanel columns = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 20, fillx", "[62%,fill][38%,fill]", "[top]"));
        JPanel left = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 20, fillx", "[grow,fill]"));
        left.add(dueSoon(d.borrowings()));
        left.add(incoming(d.incoming()));
        JPanel right = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 20, fillx", "[grow,fill]"));
        right.add(quickActions());
        right.add(activity(d.activity()));
        columns.add(left);
        columns.add(right);
        page.add(columns, "gapbottom 26");

        page.add(sectionTitle("Fresh on LendLoop", "Recently listed by students on campus",
                UI.link("Browse all items", () -> controller.open(Route.EXPLORE))), "gapbottom 12");
        if (d.freshItems().isEmpty()) {
            page.add(card(new EmptyState("package", "No items yet", "Be the first to list something on LendLoop.")));
        } else {
            ResponsiveGrid grid = new ResponsiveGrid(240, ItemCard.HEIGHT, 12);
            for (Item item : d.freshItems()) {
                grid.add(new ItemCard(item, controller::openItem, controller::openItem));
            }
            page.add(grid);
        }
        add(UI.scroll(page));
        revalidate();
        repaint();
    }

    // ---- sections ------------------------------------------------------------------------

    private JComponent hero(DashboardController.Data d) {
        long dueSoon = d.borrowings().stream().filter(l -> l.getState() == LoanState.ACTIVE && l.getDaysRemaining() <= 2).count();
        long overdue = d.borrowings().stream().filter(l -> l.getState() == LoanState.OVERDUE).count();
        int requests = d.incoming().size();
        StringBuilder summary = new StringBuilder();
        if (overdue > 0) {
            summary.append(overdue).append(overdue == 1 ? " item is overdue" : " items are overdue");
        } else if (dueSoon > 0) {
            summary.append(dueSoon).append(dueSoon == 1 ? " item is due soon" : " items are due soon");
        } else {
            summary.append("Nothing is due right now");
        }
        summary.append(requests > 0 ? " and " + requests + (requests == 1 ? " request is" : " requests are") + " waiting for you."
                : ". Find something useful to borrow today.");

        HeroBanner hero = new HeroBanner();
        hero.setLayout(new MigLayout("novisualpadding, insets 30 32 30 32, fillx, gap 0", "[grow,fill][]", "[]8[]"));
        hero.add(UI.label(DateUtil.greeting() + ", " + d.me().getFirstName(), Fonts.bold(26f), Color.WHITE), "cell 0 0");
        hero.add(UI.label(summary.toString(), Fonts.regular(14f), new Color(0xE0E7FF)), "cell 0 1");
        JPanel actions = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10"));
        LLButton explore = new LLButton("Explore items", LLButton.Variant.WHITE, LLButton.Size.LG, "compass");
        explore.addActionListener(e -> controller.open(Route.EXPLORE));
        LLButton scan = new LLButton("Scan QR", LLButton.Variant.PRIMARY, LLButton.Size.LG, "scan-qr-code");
        scan.addActionListener(e -> controller.open(Route.QR));
        actions.add(scan);
        actions.add(explore);
        hero.add(actions, "cell 1 0 1 2, aligny center");
        return hero;
    }

    private JComponent stats(UserStats s) {
        JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 16, fillx", "[grow,fill,sg stat][grow,fill,sg stat][grow,fill,sg stat][grow,fill,sg stat]"));
        StatCard borrowing = new StatCard("repeat", Theme.PRIMARY, "Active borrowings", String.valueOf(s.getActiveBorrowings()),
                s.getOverdueBorrowings() > 0 ? s.getOverdueBorrowings() + " overdue" : "All on schedule");
        if (s.getOverdueBorrowings() > 0) {
            borrowing.setCaption(s.getOverdueBorrowings() + " overdue — please return", Theme.DANGER_TEXT);
        } else {
            borrowing.setCaption("All on schedule", Theme.SUCCESS_TEXT);
        }
        StatCard listed = new StatCard("package", new Color(0x14B8A6), "Items listed", String.valueOf(s.getItemsListed()),
                "Lent " + s.getTimesLent() + (s.getTimesLent() == 1 ? " time" : " times"));
        StatCard waiting = new StatCard("inbox", Theme.WARNING, "Requests waiting", String.valueOf(s.getPendingIncoming()),
                s.getPendingIncoming() > 0 ? "Respond to keep your rating high" : "You're all caught up");
        StatCard rep = new StatCard("star", new Color(0xF59E0B), "Reputation",
                s.getReviewCount() > 0 ? String.format(Locale.ROOT, "%.1f", s.getAvgRating()) : "New",
                s.getReliabilityPercent() + "% on-time returns · " + s.getReviewCount() + (s.getReviewCount() == 1 ? " review" : " reviews"));
        for (StatCard c : new StatCard[]{borrowing, listed, waiting, rep}) {
            row.add(c);
        }
        UI.onClick(borrowing, () -> controller.open(Route.BORROWINGS));
        UI.onClick(listed, () -> controller.open(Route.LISTINGS));
        UI.onClick(waiting, () -> controller.open(Route.LISTINGS, "requests"));
        UI.onClick(rep, () -> controller.open(Route.PROFILE));
        return row;
    }

    private JComponent dueSoon(List<Loan> loans) {
        List<Loan> open = loans.stream()
                .filter(l -> l.getState() == LoanState.ACTIVE || l.getState() == LoanState.OVERDUE || l.getState() == LoanState.AWAITING_PICKUP)
                .sorted(Comparator.comparing(Loan::getEndDate))
                .collect(Collectors.toList());
        RoundedPanel card = card(null);
        card.setLayout(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.add(sectionTitle("Your borrowings", "Return dates and handoff codes",
                UI.link("View all", () -> controller.open(Route.BORROWINGS))), "gapbottom 8");
        if (open.isEmpty()) {
            card.add(new EmptyState("repeat", "Nothing borrowed right now",
                    "When an owner approves your request, the item and its due date appear here."));
            return card;
        }
        for (int i = 0; i < Math.min(4, open.size()); i++) {
            Loan loan = open.get(i);
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 12 0 12 0, gap 0, fillx", "[]14[grow,fill]16[180!]12[]", "[center]"));
            ItemImage thumb = new ItemImage(loan.getImagePath(), Theme.PRIMARY, "package", 52, 52);
            row.add(thumb, "w 52!, h 52!");
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1", "[grow,fill]"));
            text.add(UI.label(UI.shorten(loan.getItemTitle(), 46), Fonts.semibold(13.5f), Theme.TEXT), "wmin 0");
            text.add(UI.label("from " + loan.getLenderName() + "  ·  " + DateUtil.range(loan.getStartDate(), loan.getEndDate()),
                    Fonts.regular(12.5f), Theme.TEXT_MUTED), "gaptop 3, wmin 0");
            row.add(text, "wmin 0");

            JPanel due = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1, fillx", "[grow,fill]"));
            Color color;
            String label;
            if (loan.getState() == LoanState.AWAITING_PICKUP) {
                color = Theme.PRIMARY;
                label = "Pickup " + (loan.getStartDate().isAfter(java.time.LocalDate.now())
                        ? "from " + DateUtil.shortDate(loan.getStartDate()) : "ready");
            } else if (loan.getState() == LoanState.OVERDUE) {
                color = Theme.DANGER;
                label = DateUtil.dueText(loan.getEndDate());
            } else {
                color = loan.getDaysRemaining() <= 1 ? Theme.WARNING : Theme.SUCCESS;
                label = DateUtil.dueText(loan.getEndDate());
            }
            JLabel dueLabel = UI.label(label, Fonts.semibold(12.5f), Theme.shade(color, 0.1));
            due.add(dueLabel, "gapbottom 6");
            due.add(new ProgressLine(loan.getState() == LoanState.AWAITING_PICKUP ? 0 : loan.getProgress(), color, 6), "h 6!");
            row.add(due);
            LLButton qr = new LLButton("QR", LLButton.Variant.SOFT, LLButton.Size.SM, "qr-code");
            qr.setToolTipText(loan.getState() == LoanState.AWAITING_PICKUP ? "Show pickup code" : "Show return code");
            qr.addActionListener(e -> controller.showCode(loan));
            row.add(qr);
            if (i > 0) {
                card.add(UI.divider(), "h 1!");
            }
            card.add(row);
        }
        return card;
    }

    private JComponent incoming(List<BorrowRequest> requests) {
        RoundedPanel card = card(null);
        card.setLayout(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.add(sectionTitle("Requests for your items", requests.isEmpty() ? "No one is waiting on you"
                        : requests.size() + " waiting for your decision",
                UI.link("Manage requests", () -> controller.open(Route.LISTINGS, "requests"))), "gapbottom 8");
        if (requests.isEmpty()) {
            card.add(new EmptyState("inbox", "No pending requests",
                    "List more items to start lending. Requests from other students will show up here."));
            return card;
        }
        for (int i = 0; i < Math.min(3, requests.size()); i++) {
            BorrowRequest r = requests.get(i);
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 12 0 12 0, gap 0, fillx", "[]12[grow,fill]12[]", "[center]"));
            row.add(new Avatar(r.getBorrowerName(), r.getBorrowerAvatar(), 38));
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1", "[grow,fill]"));
            text.add(UI.label("<html><b>" + r.getBorrowerName() + "</b> wants <b>" + UI.shorten(r.getItemTitle(), 40) + "</b></html>",
                    Fonts.regular(13f), Theme.TEXT), "wmin 0");
            text.add(UI.label(DateUtil.range(r.getStartDate(), r.getEndDate()) + "  ·  " + DateUtil.days(r.getDays())
                    + "  ·  " + DateUtil.relative(r.getCreatedAt()), Fonts.regular(12.5f), Theme.TEXT_MUTED), "gaptop 3");
            row.add(text, "wmin 0");
            LLButton review = new LLButton("Review", LLButton.Variant.SECONDARY, LLButton.Size.SM, null);
            review.addActionListener(e -> controller.open(Route.LISTINGS, "requests"));
            row.add(review);
            if (i > 0) {
                card.add(UI.divider(), "h 1!");
            }
            card.add(row);
        }
        return card;
    }

    private JComponent quickActions() {
        RoundedPanel card = card(null);
        card.setLayout(new MigLayout("novisualpadding, insets 0, wrap 2, gap 10, fillx", "[grow,fill][grow,fill]"));
        card.add(UI.label("Quick actions", Fonts.semibold(15f), Theme.TEXT), "span 2, gapbottom 4");
        card.add(action("circle-plus", Theme.PRIMARY, "List an item", Route.ADD_ITEM));
        card.add(action("scan-qr-code", new Color(0x0EA5E9), "Verify handoff", Route.QR));
        card.add(action("compass", new Color(0x14B8A6), "Explore", Route.EXPLORE));
        card.add(action("user-round", new Color(0xF59E0B), "My profile", Route.PROFILE));
        return card;
    }

    private JComponent action(String icon, Color color, String label, Route route) {
        RoundedPanel tile = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 10", "[][grow,fill]", "[center]"));
        tile.setRadius(12).setFill(Theme.SURFACE_MUTED).setBorderColor(Theme.BORDER).setPadding(12, 12, 12, 12);
        tile.add(new StatCard.IconTile(icon, color, 32));
        tile.add(UI.label(label, Fonts.semibold(13f), Theme.TEXT));
        UI.onClick(tile, () -> controller.open(route));
        com.lendloop.view.components.Anim.Hover hover = com.lendloop.view.components.Anim.Hover.install(tile);
        hover.onChange(() -> tile.setFill(Theme.mix(Theme.SURFACE_MUTED, Theme.PRIMARY_SOFT, hover.value())));
        return tile;
    }

    private JComponent activity(List<Notification> items) {
        RoundedPanel card = card(null);
        card.setLayout(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.add(sectionTitle("Recent activity", null, UI.link("See all", () -> controller.open(Route.NOTIFICATIONS))), "gapbottom 10");
        if (items.isEmpty()) {
            card.add(new EmptyState("activity", "No activity yet", "Requests, approvals and reminders will appear here."));
            return card;
        }
        for (Notification n : items) {
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 8 0 8 0, gap 0, fillx", "[]12[grow,fill]", "[top]"));
            row.add(new TimelineDot(NotificationsView.colorFor(n.getType()), !n.isRead()), "gaptop 4");
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1", "[grow,fill]"));
            text.add(UI.label(n.getTitle(), Fonts.semibold(13f), Theme.TEXT), "wmin 0");
            text.add(UI.label(UI.shorten(n.getMessage(), 58), Fonts.regular(12.5f), Theme.TEXT_SECONDARY), "gaptop 2, wmin 0");
            text.add(UI.label(DateUtil.relative(n.getCreatedAt()), Fonts.regular(11.5f), Theme.TEXT_MUTED), "gaptop 3");
            row.add(text, "wmin 0");
            card.add(row);
        }
        return card;
    }

    // ---- helpers -------------------------------------------------------------------------

    static RoundedPanel card(JComponent content) {
        RoundedPanel card = new RoundedPanel(new BorderLayout());
        card.setPadding(20, 22, 18, 22);
        if (content != null) {
            card.add(content);
        }
        return card;
    }

    static JComponent sectionTitle(String title, String subtitle, JComponent right) {
        JPanel p = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[grow,fill][]", "[]2[]"));
        p.add(UI.label(title, Fonts.semibold(15.5f), Theme.TEXT), "cell 0 0");
        if (subtitle != null) {
            p.add(UI.label(subtitle, Fonts.regular(12.5f), Theme.TEXT_MUTED), "cell 0 1");
        }
        if (right != null) {
            p.add(right, "cell 1 0 1 2, aligny center");
        }
        return p;
    }

    /** Small coloured dot for the activity timeline. */
    private static final class TimelineDot extends JComponent {
        private final Color color;
        private final boolean filled;

        TimelineDot(Color color, boolean filled) {
            this.color = color;
            this.filled = filled;
            setPreferredSize(new java.awt.Dimension(12, 12));
            setMinimumSize(new java.awt.Dimension(12, 12));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            g2.setColor(Theme.tint(color, 0.8));
            g2.fillOval(0, 0, 12, 12);
            g2.setColor(filled ? color : Theme.tint(color, 0.45));
            g2.fillOval(3, 3, 6, 6);
            g2.dispose();
        }
    }

    /** Indigo gradient welcome banner with decorative loop rings. */
    private static final class HeroBanner extends JPanel {
        HeroBanner() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            int w = getWidth();
            int h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, new Color(0x4338CA), w, h, new Color(0x6366F1)));
            g2.fill(Gfx.round(0, 0, w, h, 18));
            g2.setClip(Gfx.round(0, 0, w, h, 18));
            g2.setStroke(new BasicStroke(1.5f));
            for (int i = 0; i < 4; i++) {
                int r = 70 + i * 46;
                g2.setColor(new Color(255, 255, 255, 40 - i * 8));
                g2.drawOval((int) (w * 0.62) - r, h / 2 - r, r * 2, r * 2);
            }
            g2.setColor(new Color(255, 255, 255, 18));
            for (int y = 14; y < h; y += 20) {
                for (int x = (int) (w * 0.45); x < w; x += 20) {
                    g2.fillOval(x, y, 2, 2);
                }
            }
            g2.dispose();
        }
    }
}
