package com.lendloop.view.screens.admin;

import com.lendloop.controller.AdminController;
import com.lendloop.controller.Route;
import com.lendloop.model.PlatformStats;
import com.lendloop.model.Report;
import com.lendloop.model.User;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Avatar;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.Charts;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Admin analytics: key figures, activity chart, category charts, top lenders, open reports. */
public class AdminOverviewView extends JPanel {

    /** Data for the overview. */
    public record Data(PlatformStats stats, List<User> topLenders, List<Report> openReports) {
    }

    private final AdminController controller;

    public AdminOverviewView(AdminController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        add(new LoadingPanel("Crunching the numbers…"));
    }

    public void render(Data d) {
        removeAll();
        PlatformStats s = d.stats();
        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        page.add(new PageHeader("Platform overview", "Live statistics across the LendLoop community."), "gapbottom 22");

        JPanel row1 = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 16, fillx", "[grow,fill,sg stat][grow,fill,sg stat][grow,fill,sg stat][grow,fill,sg stat]"));
        row1.add(new StatCard("users", Theme.PRIMARY, "Students", String.valueOf(s.getTotalStudents()),
                "+" + s.getNewUsersThisMonth() + " joined in the last 90 days"));
        row1.add(new StatCard("package", new Color(0x14B8A6), "Listed items", String.valueOf(s.getListedItems()),
                s.getAvailableItems() + " available to borrow"));
        row1.add(new StatCard("repeat", new Color(0x0EA5E9), "Active loans", String.valueOf(s.getActiveLoans()),
                s.getAwaitingPickup() + " awaiting pickup"));
        StatCard overdue = new StatCard("triangle-alert", Theme.DANGER, "Overdue", String.valueOf(s.getOverdueLoans()), "");
        overdue.setCaption(s.getOverdueLoans() > 0 ? "Needs follow-up" : "Nothing overdue", s.getOverdueLoans() > 0 ? Theme.DANGER_TEXT : Theme.SUCCESS_TEXT);
        row1.add(overdue);
        page.add(row1, "gapbottom 16");

        JPanel row2 = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 16, fillx", "[grow,fill,sg stat][grow,fill,sg stat][grow,fill,sg stat][grow,fill,sg stat]"));
        row2.add(new StatCard("inbox", Theme.WARNING, "Pending requests", String.valueOf(s.getPendingRequests()), "Waiting for owners"));
        row2.add(new StatCard("circle-check", Theme.SUCCESS, "Completed loans", String.valueOf(s.getCompletedLoans()), "Returned items"));
        StatCard reports = new StatCard("flag", new Color(0xF97316), "Open reports", String.valueOf(s.getOpenReports()), "Open or in review");
        UI.onClick(reports, () -> controller.open(Route.ADMIN_REPORTS));
        row2.add(reports);
        row2.add(new StatCard("star", new Color(0xF59E0B), "Average rating", String.format(Locale.ROOT, "%.2f", s.getAverageRating()),
                "Across all reviews"));
        page.add(row2, "gapbottom 20");

        JPanel charts = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 20, fillx", "[grow,fill][360!]", "[top]"));
        RoundedPanel activity = card("Borrow requests", "Last 30 days");
        activity.add(new Charts.AreaChart(s.getRequestsPerDay()), "h 250!");
        charts.add(activity, "wmin 0");

        Map<String, Color> colors = new LinkedHashMap<>();
        s.getCategoryColors().forEach((k, v) -> colors.put(k, Color.decode(v)));
        RoundedPanel donut = card("Listings by category", null);
        donut.add(new Charts.DonutChart(s.getItemsByCategory(), colors, "listings"), "h 170!, gapbottom 14");
        JPanel legend = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 2, gap 8 16, fillx", "[grow,fill][grow,fill]"));
        s.getItemsByCategory().forEach((name, count) -> legend.add(legendItem(colors.get(name), name, count)));
        donut.add(legend);
        charts.add(donut);
        page.add(charts, "gapbottom 20");

        JPanel bottom = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 20, fillx", "[grow,fill][360!]", "[top]"));
        RoundedPanel bars = card("Loans by category", "All-time borrowings");
        bars.add(new Charts.BarChart(s.getLoansByCategory(), colors), "h 250!");
        bottom.add(bars, "wmin 0");
        JPanel side = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 20, fillx", "[grow,fill]"));
        side.add(topLenders(d.topLenders()));
        side.add(openReports(d.openReports()));
        bottom.add(side);
        page.add(bottom);

        add(UI.scroll(page));
        revalidate();
        repaint();
    }

    private JComponent topLenders(List<User> lenders) {
        RoundedPanel card = card("Top lenders", "Most items lent");
        int rank = 1;
        for (User u : lenders) {
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 6 0 6 0, gap 0, fillx", "[22!][]10[grow,fill][]", "[center]"));
            row.add(UI.label(String.valueOf(rank++), Fonts.semibold(13f), Theme.TEXT_MUTED));
            row.add(new Avatar(u.getFullName(), u.getAvatarPath(), 32));
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 1", "[grow,fill]"));
            text.add(UI.label(u.getFullName(), Fonts.semibold(13f), Theme.TEXT));
            text.add(UI.label(String.format(Locale.ROOT, "★ %.1f · %s", u.getAvgRating(), u.getDepartmentCode() == null ? "" : u.getDepartmentCode()),
                    Fonts.regular(12f), Theme.TEXT_MUTED));
            row.add(text);
            row.add(Badge.info(u.getLoanCount() + " loans"));
            UI.onClick(row, () -> controller.viewProfile(u.getId()));
            card.add(row);
        }
        if (lenders.isEmpty()) {
            card.add(UI.label("No loans yet.", Fonts.regular(13f), Theme.TEXT_MUTED));
        }
        return card;
    }

    private JComponent openReports(List<Report> reports) {
        RoundedPanel card = card("Needs attention", reports.size() + " open reports");
        for (int i = 0; i < Math.min(4, reports.size()); i++) {
            Report r = reports.get(i);
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 6 0 6 0, wrap 1, gap 2, fillx", "[grow,fill]"));
            row.add(UI.label(r.getReason().getLabel(), Fonts.semibold(13f), Theme.TEXT));
            row.add(UI.label(r.getSubject() + " · " + DateUtil.relative(r.getCreatedAt()), Fonts.regular(12f), Theme.TEXT_MUTED));
            UI.onClick(row, () -> controller.open(Route.ADMIN_REPORTS));
            card.add(row);
        }
        if (reports.isEmpty()) {
            card.add(UI.label("No open reports. All clear!", Fonts.regular(13f), Theme.SUCCESS_TEXT));
        }
        return card;
    }

    private static RoundedPanel card(String title, String subtitle) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(20, 22, 18, 22);
        card.add(UI.label(title, Fonts.semibold(15.5f), Theme.TEXT), subtitle == null ? "gapbottom 14" : "gapbottom 2");
        if (subtitle != null) {
            card.add(UI.label(subtitle, Fonts.regular(12.5f), Theme.TEXT_MUTED), "gapbottom 14");
        }
        return card;
    }

    private static JComponent legendItem(Color color, String name, int count) {
        JPanel p = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8", "[][grow,fill][]", "[center]"));
        JComponent swatch = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = Gfx.smooth(g);
                g2.setColor(color);
                g2.fill(Gfx.round(0, 0, 10, 10, 3));
                g2.dispose();
            }
        };
        swatch.setPreferredSize(new java.awt.Dimension(10, 10));
        swatch.setMinimumSize(new java.awt.Dimension(10, 10));
        p.add(swatch);
        p.add(UI.label(name, Fonts.regular(12f), Theme.TEXT_SECONDARY), "wmin 0");
        p.add(UI.label(String.valueOf(count), Fonts.semibold(12f), Theme.TEXT));
        return p;
    }
}
