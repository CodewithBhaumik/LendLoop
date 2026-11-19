package com.lendloop.view.screens;

import com.lendloop.controller.BorrowingsController;
import com.lendloop.model.BorrowRequest;
import com.lendloop.model.Loan;
import com.lendloop.model.LoanState;
import com.lendloop.model.RequestStatus;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.ItemImage;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.PageHeader;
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
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** My Borrowings: active, overdue, pending, completed and closed. */
public class BorrowingsView extends JPanel {

    private static final String[] TABS = {"Active", "Overdue", "Pending", "Completed", "Closed"};
    private final BorrowingsController controller;
    private final SegmentedControl tabs = new SegmentedControl(TABS);
    private final JPanel list = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 12, fillx", "[grow,fill]"));
    private BorrowingsController.Data data;

    public BorrowingsView(BorrowingsController controller, String initialTab) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        int initial = 0;
        if (initialTab != null) {
            for (int i = 0; i < TABS.length; i++) {
                if (TABS[i].equalsIgnoreCase(initialTab)) {
                    initial = i;
                }
            }
        }
        tabs.setSelected(initial, false);
        tabs.onChange(i -> showTab());

        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        LLButton explore = new LLButton("Find something to borrow", LLButton.Variant.SECONDARY, LLButton.Size.MD, "compass");
        explore.addActionListener(e -> controller.explore());
        page.add(new PageHeader("My Borrowings", "Track pickups, due dates and returns for items you borrow.", explore), "gapbottom 22");
        page.add(tabs, "growx 0, gapbottom 18");
        page.add(list);
        list.add(new LoadingPanel("Loading your borrowings…"));
        add(UI.scroll(page));
    }

    public void render(BorrowingsController.Data d) {
        this.data = d;
        tabs.setCount(0, active().size(), null);
        tabs.setCount(1, overdue().size(), Theme.DANGER);
        tabs.setCount(2, pending().size(), null);
        tabs.setCount(3, completed().size(), null);
        tabs.setCount(4, (int) (closedLoans().size() + closedRequests().size()), null);
        showTab();
    }

    private List<Loan> active() {
        return data.loans().stream().filter(l -> l.getState() == LoanState.ACTIVE || l.getState() == LoanState.AWAITING_PICKUP)
                .sorted(Comparator.comparing(Loan::getEndDate)).collect(Collectors.toList());
    }

    private List<Loan> overdue() {
        return data.loans().stream().filter(l -> l.getState() == LoanState.OVERDUE).collect(Collectors.toList());
    }

    private List<BorrowRequest> pending() {
        return data.requests().stream().filter(r -> r.getStatus() == RequestStatus.PENDING).collect(Collectors.toList());
    }

    private List<Loan> completed() {
        return data.loans().stream().filter(l -> l.getState() == LoanState.COMPLETED).collect(Collectors.toList());
    }

    private List<Loan> closedLoans() {
        return data.loans().stream().filter(l -> l.getState() == LoanState.CANCELLED).collect(Collectors.toList());
    }

    private List<BorrowRequest> closedRequests() {
        return data.requests().stream().filter(r -> r.getStatus() != RequestStatus.PENDING).collect(Collectors.toList());
    }

    private void showTab() {
        if (data == null) {
            return;
        }
        list.removeAll();
        switch (tabs.getSelected()) {
            case 0:
                addLoans(active(), "repeat", "Nothing borrowed right now", "Approved requests appear here with their pickup QR code.");
                break;
            case 1:
                addLoans(overdue(), "circle-check", "No overdue items", "You're returning everything on time. Great job!");
                break;
            case 2:
                List<BorrowRequest> p = pending();
                if (p.isEmpty()) {
                    list.add(empty("send", "No pending requests", "Requests you send to owners wait here until they respond."));
                }
                p.forEach(r -> list.add(requestCard(r)));
                break;
            case 3:
                addLoans(completed(), "history", "No completed loans yet", "Finished loans are kept here so you can review your lenders.");
                break;
            default:
                List<Loan> closed = closedLoans();
                List<BorrowRequest> closedReq = closedRequests();
                if (closed.isEmpty() && closedReq.isEmpty()) {
                    list.add(empty("archive", "Nothing here", "Cancelled bookings and declined requests are listed here."));
                }
                closed.forEach(l -> list.add(loanCard(l)));
                closedReq.forEach(r -> list.add(requestCard(r)));
        }
        list.revalidate();
        list.repaint();
    }

    private void addLoans(List<Loan> loans, String icon, String title, String message) {
        if (loans.isEmpty()) {
            LLButton explore = new LLButton("Explore items", LLButton.Variant.PRIMARY, LLButton.Size.MD, "compass");
            explore.addActionListener(e -> controller.explore());
            list.add(empty(icon, title, message, explore));
            return;
        }
        loans.forEach(l -> list.add(loanCard(l)));
    }

    private JComponent loanCard(Loan loan) {
        List<JComponent> actions = new ArrayList<>();
        switch (loan.getState()) {
            case AWAITING_PICKUP:
                actions.add(button("Show pickup QR", LLButton.Variant.PRIMARY, "qr-code", () -> controller.showCode(loan)));
                actions.add(button("Cancel booking", LLButton.Variant.GHOST, "x", () -> controller.cancelBooking(loan)));
                break;
            case ACTIVE:
            case OVERDUE:
                actions.add(button("Show return QR", LLButton.Variant.PRIMARY, "qr-code", () -> controller.showCode(loan)));
                actions.add(button("Report a problem", LLButton.Variant.GHOST, "flag", () -> controller.report(loan)));
                break;
            case COMPLETED:
                if (!loan.isBorrowerReviewed()) {
                    actions.add(button("Leave a review", LLButton.Variant.SOFT, "star", () -> controller.review(loan)));
                } else {
                    JLabel done = UI.label("Reviewed", Fonts.semibold(12.5f), Theme.SUCCESS_TEXT);
                    done.setIcon(Icons.get("circle-check", 14, Theme.SUCCESS));
                    done.setIconTextGap(6);
                    actions.add(done);
                }
                actions.add(button("Borrow again", LLButton.Variant.GHOST, "repeat", () -> controller.openItem(loan.getItemId())));
                break;
            default:
                actions.add(button("View item", LLButton.Variant.GHOST, "arrow-up-right", () -> controller.openItem(loan.getItemId())));
        }
        return new LoanCard(loan, true, actions, () -> controller.openItem(loan.getItemId()));
    }

    private JComponent requestCard(BorrowRequest r) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[]18[grow,fill]18[]", "[top]"));
        card.setPadding(16, 16, 16, 18);
        ItemImage thumb = new ItemImage(r.getItemImage(), r.getCategoryColor() == null ? Theme.PRIMARY
                : java.awt.Color.decode(r.getCategoryColor()), "package", 64, 64);
        UI.onClick(thumb, () -> controller.openItem(r.getItemId()));
        card.add(thumb, "w 64!, h 64!");
        JPanel info = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1, fillx", "[grow,fill]"));
        JPanel titleRow = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10", "[][]", "[center]"));
        titleRow.add(UI.label(UI.shorten(r.getItemTitle(), 52), Fonts.semibold(14.5f), Theme.TEXT));
        titleRow.add(Badge.of(r.getStatus()));
        info.add(titleRow, "gapbottom 4");
        info.add(UI.label("Owner: " + r.getOwnerName() + "  ·  requested " + DateUtil.relative(r.getCreatedAt()),
                Fonts.regular(12.5f), Theme.TEXT_SECONDARY), "gapbottom 8");
        info.add(UI.iconText("calendar-days", DateUtil.range(r.getStartDate(), r.getEndDate()) + " · " + DateUtil.days(r.getDays()),
                Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        if (r.getResponseNote() != null && r.getStatus() != RequestStatus.PENDING) {
            JLabel note = UI.label("“" + r.getResponseNote() + "”", Fonts.regular(12.5f), Theme.TEXT_MUTED);
            note.setIcon(Icons.get("message-square", 13, Theme.TEXT_MUTED));
            note.setIconTextGap(6);
            info.add(note, "gaptop 8");
        }
        card.add(info, "wmin 0");
        if (r.getStatus() == RequestStatus.PENDING) {
            card.add(button("Withdraw", LLButton.Variant.SECONDARY, "undo-2", () -> controller.withdraw(r)), "aligny center");
        } else {
            card.add(button("View item", LLButton.Variant.GHOST, "arrow-up-right", () -> controller.openItem(r.getItemId())), "aligny center");
        }
        return card;
    }

    private static LLButton button(String text, LLButton.Variant variant, String icon, Runnable action) {
        LLButton b = new LLButton(text, variant, LLButton.Size.SM, icon);
        b.addActionListener(e -> action.run());
        return b;
    }

    private static JComponent empty(String icon, String title, String message) {
        return empty(icon, title, message, null);
    }

    private static JComponent empty(String icon, String title, String message, LLButton action) {
        RoundedPanel card = new RoundedPanel(new BorderLayout());
        card.add(new EmptyState(icon, title, message, action));
        return card;
    }
}
