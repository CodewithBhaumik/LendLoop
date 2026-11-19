package com.lendloop.view.screens;

import com.lendloop.controller.ListingsController;
import com.lendloop.model.BorrowRequest;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.Loan;
import com.lendloop.model.LoanState;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Avatar;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.ItemImage;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.RatingStars;
import com.lendloop.view.components.ResponsiveGrid;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.SegmentedControl;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** My Listings: items, incoming requests, items currently lent out, and lending history. */
public class ListingsView extends JPanel {

    private static final String[] TABS = {"Items", "Requests", "Lent out", "History"};
    private final ListingsController controller;
    private final SegmentedControl tabs = new SegmentedControl(TABS);
    private final JPanel content = UI.transparent(new BorderLayout());
    private ListingsController.Data data;

    public ListingsView(ListingsController controller, String initialTab) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        int initial = 0;
        if ("requests".equalsIgnoreCase(initialTab)) {
            initial = 1;
        } else if ("lent".equalsIgnoreCase(initialTab)) {
            initial = 2;
        } else if ("history".equalsIgnoreCase(initialTab)) {
            initial = 3;
        }
        tabs.setSelected(initial, false);
        tabs.onChange(i -> showTab());

        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        LLButton add = new LLButton("List an item", LLButton.Variant.PRIMARY, LLButton.Size.MD, "plus");
        add.addActionListener(e -> controller.addItem());
        page.add(new PageHeader("My Listings", "Manage what you lend, answer requests and track your items.", add), "gapbottom 22");
        page.add(tabs, "growx 0, gapbottom 18");
        page.add(content);
        content.add(new LoadingPanel("Loading your listings…"));
        add(UI.scroll(page));
    }

    public void render(ListingsController.Data d) {
        this.data = d;
        tabs.setCount(0, d.items().size(), null);
        tabs.setCount(1, d.requests().size(), Theme.WARNING);
        tabs.setCount(2, lentOut().size(), overdueCount() > 0 ? Theme.DANGER : null);
        tabs.setCount(3, history().size(), null);
        showTab();
    }

    private List<Loan> lentOut() {
        return data.lendings().stream().filter(l -> l.getState() == LoanState.AWAITING_PICKUP
                || l.getState() == LoanState.ACTIVE || l.getState() == LoanState.OVERDUE).collect(Collectors.toList());
    }

    private long overdueCount() {
        return data.lendings().stream().filter(l -> l.getState() == LoanState.OVERDUE).count();
    }

    private List<Loan> history() {
        return data.lendings().stream().filter(l -> l.getState() == LoanState.COMPLETED || l.getState() == LoanState.CANCELLED)
                .collect(Collectors.toList());
    }

    private void showTab() {
        if (data == null) {
            return;
        }
        content.removeAll();
        switch (tabs.getSelected()) {
            case 0:
                content.add(itemsTab());
                break;
            case 1:
                content.add(listOf(data.requests().stream().map(this::requestCard).collect(Collectors.toList()),
                        "inbox", "No requests waiting", "When students ask to borrow your items, you approve or decline them here."));
                break;
            case 2:
                content.add(listOf(lentOut().stream().map(this::lentCard).collect(Collectors.toList()),
                        "package-check", "Nothing lent out", "Approved bookings and items currently with borrowers appear here."));
                break;
            default:
                content.add(listOf(history().stream().map(this::lentCard).collect(Collectors.toList()),
                        "history", "No lending history yet", "Completed loans appear here so you can rate your borrowers."));
        }
        content.revalidate();
        content.repaint();
    }

    private JComponent listOf(List<JComponent> cards, String icon, String title, String message) {
        JPanel list = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 12, fillx", "[grow,fill]"));
        if (cards.isEmpty()) {
            RoundedPanel empty = new RoundedPanel(new BorderLayout());
            empty.add(new EmptyState(icon, title, message));
            list.add(empty);
        }
        cards.forEach(list::add);
        return list;
    }

    // ---- items grid ----------------------------------------------------------------------

    private JComponent itemsTab() {
        if (data.items().isEmpty()) {
            RoundedPanel empty = new RoundedPanel(new BorderLayout());
            LLButton add = new LLButton("List your first item", LLButton.Variant.PRIMARY, LLButton.Size.MD, "plus");
            add.addActionListener(e -> controller.addItem());
            empty.add(new EmptyState("package-plus", "You haven't listed anything yet",
                    "That calculator or lab coat sitting in your drawer could help someone this week.", add));
            return empty;
        }
        ResponsiveGrid grid = new ResponsiveGrid(270, 352, 16);
        data.items().forEach(item -> grid.add(itemCard(item)));
        return grid;
    }

    private JComponent itemCard(Item item) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fill", "[grow,fill]", "[]14[]6[]push[]"));
        card.setPadding(10, 10, 14, 10);
        ItemImage image = new ItemImage(item.getImagePath(), item.getCategoryColorValue(), item.getCategoryIcon(), 260, 150);
        UI.onClick(image, () -> controller.open(item));
        card.add(image, "h 150!");
        JPanel title = UI.transparent(new MigLayout("novisualpadding, insets 0 6 0 6, gap 8, fillx", "[grow,fill][]", "[top]"));
        title.add(UI.paragraph(UI.shorten(item.getTitle(), 60), Fonts.semibold(14f), Theme.TEXT), "wmin 0");
        title.add(Badge.of(item.getStatus()));
        card.add(title);
        String stats = "Borrowed " + item.getTimesBorrowed() + "×";
        if (item.getPendingRequests() > 0) {
            stats += "  ·  " + item.getPendingRequests() + " pending";
        }
        if (item.getBusyUntil() != null) {
            stats += "  ·  out until " + DateUtil.shortDate(item.getBusyUntil());
        }
        card.add(UI.label(stats, Fonts.regular(12.5f), item.getPendingRequests() > 0 ? Theme.WARNING_TEXT : Theme.TEXT_MUTED), "gapleft 6");
        JPanel actions = UI.transparent(new MigLayout("novisualpadding, insets 0 6 0 6, gap 8, fillx", "[grow,fill][grow,fill][]"));
        if (item.getStatus() == ItemStatus.REMOVED) {
            javax.swing.JTextArea removed = UI.paragraph("Removed by an admin: " + item.getRemovedReason(), Fonts.regular(12f), Theme.DANGER_TEXT);
            actions.add(removed, "span 3");
        } else {
            LLButton edit = new LLButton("Edit", LLButton.Variant.SECONDARY, LLButton.Size.SM, "pencil");
            edit.addActionListener(e -> controller.edit(item));
            boolean paused = item.getStatus() == ItemStatus.PAUSED;
            LLButton pause = new LLButton(paused ? "Resume" : "Pause", LLButton.Variant.SECONDARY, LLButton.Size.SM, paused ? "play" : "pause");
            pause.addActionListener(e -> controller.togglePause(item));
            LLButton delete = LLButton.icon("trash-2", "Delete listing", LLButton.Variant.DANGER_SOFT);
            delete.addActionListener(e -> controller.delete(item));
            actions.add(edit);
            actions.add(pause);
            actions.add(delete, "w 32!, h 32!");
        }
        card.add(actions);
        return card;
    }

    // ---- requests ------------------------------------------------------------------------

    private JComponent requestCard(BorrowRequest r) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[]16[grow,fill]16[]", "[top]"));
        card.setPadding(18, 18, 18, 18);
        Avatar avatar = new Avatar(r.getBorrowerName(), r.getBorrowerAvatar(), 46);
        UI.onClick(avatar, () -> controller.openProfile(r.getBorrowerId()));
        card.add(avatar);

        JPanel info = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1, fillx", "[grow,fill]"));
        JPanel who = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8", "[][][][]", "[center]"));
        JLabel name = UI.label(r.getBorrowerName(), Fonts.semibold(14.5f), Theme.TEXT);
        UI.onClick(name, () -> controller.openProfile(r.getBorrowerId()));
        who.add(name);
        who.add(new RatingStars(r.getBorrowerRating(), 12));
        who.add(UI.label(r.getBorrowerReviewCount() == 0 ? "New borrower"
                        : String.format(Locale.ROOT, "%.1f (%d)", r.getBorrowerRating(), r.getBorrowerReviewCount()),
                Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        if (r.getBorrowerDepartment() != null) {
            who.add(UI.label("·  " + r.getBorrowerDepartment(), Fonts.regular(12.5f), Theme.TEXT_MUTED));
        }
        info.add(who, "gapbottom 4");
        info.add(UI.label("<html>wants to borrow <b>" + r.getItemTitle() + "</b></html>", Fonts.regular(13f), Theme.TEXT_SECONDARY), "gapbottom 10");
        JPanel facts = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 18"));
        facts.add(UI.iconText("calendar-days", DateUtil.range(r.getStartDate(), r.getEndDate()) + " · " + DateUtil.days(r.getDays()),
                Fonts.semibold(12.5f), Theme.TEXT));
        facts.add(UI.iconText("clock", "Requested " + DateUtil.relative(r.getCreatedAt()), Fonts.regular(12.5f), Theme.TEXT_MUTED));
        info.add(facts);
        if (r.getMessage() != null) {
            RoundedPanel bubble = new RoundedPanel(new BorderLayout());
            bubble.setFill(Theme.SURFACE_MUTED).setRadius(10).setPadding(10, 12, 10, 12);
            bubble.add(UI.paragraph("“" + r.getMessage() + "”", Fonts.regular(13f), Theme.TEXT_SECONDARY));
            info.add(bubble, "gaptop 12");
        }
        if (r.isConflicting()) {
            JLabel warn = UI.label("These dates overlap a booking you already approved. Approving is blocked to prevent double booking.",
                    Fonts.regular(12.5f), Theme.DANGER_TEXT);
            warn.setIcon(Icons.get("triangle-alert", 14, Theme.DANGER));
            warn.setIconTextGap(6);
            info.add(warn, "gaptop 10");
        }
        card.add(info, "wmin 0");

        JPanel buttons = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 8", "[fill]"));
        LLButton approve = new LLButton("Approve", LLButton.Variant.SUCCESS, LLButton.Size.MD, "check");
        approve.setEnabled(!r.isConflicting());
        approve.addActionListener(e -> controller.approve(r));
        LLButton decline = new LLButton("Decline", LLButton.Variant.DANGER_SOFT, LLButton.Size.MD, "x");
        decline.addActionListener(e -> controller.decline(r));
        buttons.add(approve);
        buttons.add(decline);
        card.add(buttons, "aligny center");
        return card;
    }

    // ---- loans of my items ----------------------------------------------------------------

    private JComponent lentCard(Loan loan) {
        List<JComponent> actions = new ArrayList<>();
        switch (loan.getState()) {
            case AWAITING_PICKUP:
                actions.add(button("Verify pickup", LLButton.Variant.PRIMARY, "scan-qr-code", controller::verifyHandoff));
                actions.add(button("Cancel booking", LLButton.Variant.GHOST, "x", () -> controller.cancelBooking(loan)));
                break;
            case ACTIVE:
            case OVERDUE:
                actions.add(button("Verify return", LLButton.Variant.PRIMARY, "scan-qr-code", controller::verifyHandoff));
                actions.add(button("Confirm manually", LLButton.Variant.SECONDARY, "check", () -> controller.confirmReturn(loan)));
                actions.add(button("Report a problem", LLButton.Variant.GHOST, "flag", () -> controller.report(loan)));
                break;
            case COMPLETED:
                if (!loan.isLenderReviewed()) {
                    actions.add(button("Rate borrower", LLButton.Variant.SOFT, "star", () -> controller.review(loan)));
                } else {
                    JLabel done = UI.label("Reviewed", Fonts.semibold(12.5f), Theme.SUCCESS_TEXT);
                    done.setIcon(Icons.get("circle-check", 14, Theme.SUCCESS));
                    done.setIconTextGap(6);
                    actions.add(done);
                }
                actions.add(button("Report a problem", LLButton.Variant.GHOST, "flag", () -> controller.report(loan)));
                break;
            default:
                break;
        }
        return new LoanCard(loan, false, actions, () -> controller.openItem(loan.getItemId()));
    }

    private static LLButton button(String text, LLButton.Variant variant, String icon, Runnable action) {
        LLButton b = new LLButton(text, variant, LLButton.Size.SM, icon);
        b.addActionListener(e -> action.run());
        return b;
    }
}
