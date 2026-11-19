package com.lendloop.view.screens.admin;

import com.lendloop.controller.AdminController;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.Report;
import com.lendloop.model.ReportStatus;
import com.lendloop.model.UserStatus;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.SegmentedControl;
import com.lendloop.view.components.StatCard;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.util.List;

/** Reports and disputes, with moderation actions. */
public class AdminReportsView extends JPanel {

    private static final ReportStatus[] FILTERS = {ReportStatus.OPEN, ReportStatus.IN_REVIEW, ReportStatus.RESOLVED,
            ReportStatus.DISMISSED, null};

    private final AdminController controller;
    private final SegmentedControl filter = new SegmentedControl("Open", "In review", "Resolved", "Dismissed", "All");
    private final JPanel list = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 12, fillx", "[grow,fill]"));

    public AdminReportsView(AdminController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        page.add(new PageHeader("Reports & disputes", "Review problems reported by students and take action."), "gapbottom 20");
        page.add(filter, "growx 0, gapbottom 18");
        page.add(list);
        list.add(new LoadingPanel("Loading reports…"));
        filter.onChange(i -> controller.loadReports(status()));
        add(UI.scroll(page));
    }

    public ReportStatus status() {
        return FILTERS[filter.getSelected()];
    }

    public void render(List<Report> reports) {
        list.removeAll();
        if (reports.isEmpty()) {
            RoundedPanel empty = new RoundedPanel(new BorderLayout());
            empty.add(new EmptyState("shield-check", "Nothing here", "No reports in this category. The community is behaving!"));
            list.add(empty);
        }
        for (Report r : reports) {
            list.add(card(r));
        }
        list.revalidate();
        list.repaint();
    }

    private JComponent card(Report r) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[]16[grow,fill]", "[top]"));
        card.setPadding(18, 18, 18, 18);
        Color accent = r.isOpen() ? new Color(0xF97316) : Theme.TEXT_MUTED;
        card.add(new StatCard.IconTile("flag", accent, 42));

        JPanel info = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        JPanel top = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8, fillx", "[][][]push[]", "[center]"));
        top.add(UI.label(r.getReason().getLabel(), Fonts.semibold(15f), Theme.TEXT));
        top.add(Badge.of(r.getStatus()));
        if (r.getTransactionId() != null) {
            top.add(Badge.neutral("Loan #" + r.getTransactionId()));
        } else {
            top.add(UI.hgap(1));
        }
        top.add(UI.label(DateUtil.relative(r.getCreatedAt()), Fonts.regular(12f), Theme.TEXT_MUTED));
        info.add(top, "gapbottom 6");

        JPanel subject = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 18"));
        if (r.getReportedUserName() != null) {
            JLabel user = UI.iconText("user-round", r.getReportedUserName()
                    + (r.getReportedUserStatus() == UserStatus.SUSPENDED ? " (suspended)" : ""), Fonts.semibold(12.5f), Theme.TEXT);
            UI.onClick(user, () -> controller.viewProfile(r.getReportedUserId()));
            subject.add(user);
        }
        if (r.getItemTitle() != null) {
            JLabel item = UI.iconText("package", r.getItemTitle()
                    + (r.getItemStatus() == ItemStatus.REMOVED ? " (removed)" : ""), Fonts.semibold(12.5f), Theme.TEXT);
            UI.onClick(item, () -> controller.viewItem(r.getItemId()));
            subject.add(item);
        }
        subject.add(UI.iconText("send", "Reported by " + r.getReporterName(), Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        info.add(subject, "gapbottom 10");
        info.add(UI.paragraph(r.getDetails(), Fonts.regular(13.5f), Theme.TEXT_SECONDARY), "gapbottom 10");
        if (r.getAdminNote() != null) {
            RoundedPanel note = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 8", "[][grow,fill]", "[top]"));
            note.setFill(Theme.SURFACE_MUTED).setRadius(10).setPadding(10, 12, 10, 12);
            note.add(new JLabel(Icons.get("shield-check", 15, Theme.PRIMARY)));
            note.add(UI.paragraph((r.getHandledByName() == null ? "Admin" : r.getHandledByName()) + ": " + r.getAdminNote()
                    + (r.getResolvedAt() != null ? "  (" + DateUtil.dateTime(r.getResolvedAt()) + ")" : ""),
                    Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
            info.add(note, "gapbottom 10");
        }

        JPanel actions = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8"));
        if (r.getStatus() == ReportStatus.OPEN) {
            actions.add(button("Start review", LLButton.Variant.SECONDARY, "eye", () -> controller.setReportStatus(r, ReportStatus.IN_REVIEW)));
        }
        if (r.isOpen()) {
            actions.add(button("Resolve", LLButton.Variant.SUCCESS, "circle-check", () -> controller.setReportStatus(r, ReportStatus.RESOLVED)));
            actions.add(button("Dismiss", LLButton.Variant.SECONDARY, "x", () -> controller.setReportStatus(r, ReportStatus.DISMISSED)));
            if (r.getReportedUserId() != null && r.getReportedUserStatus() != UserStatus.SUSPENDED) {
                actions.add(button("Suspend user", LLButton.Variant.DANGER_SOFT, "ban", () -> controller.suspendReported(r)));
            }
            if (r.getItemId() != null && r.getItemStatus() != ItemStatus.REMOVED && r.getItemStatus() != ItemStatus.DELETED) {
                actions.add(button("Remove listing", LLButton.Variant.DANGER_SOFT, "trash-2", () -> controller.removeReportedListing(r)));
            }
        }
        info.add(actions);
        card.add(info, "wmin 0");
        return card;
    }

    private static LLButton button(String text, LLButton.Variant variant, String icon, Runnable action) {
        LLButton b = new LLButton(text, variant, LLButton.Size.SM, icon);
        b.addActionListener(e -> action.run());
        return b;
    }
}
