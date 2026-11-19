package com.lendloop.controller;

import com.lendloop.model.BorrowRequest;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.Loan;
import com.lendloop.model.ReportReason;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Dialogs;
import com.lendloop.view.components.Toast;
import com.lendloop.view.dialogs.ReportDialog;
import com.lendloop.view.dialogs.ReviewDialog;
import com.lendloop.view.screens.ListingsView;

import javax.swing.JComponent;
import java.util.List;

/** The student's lending side: their items, incoming requests and loans of their items. */
public class ListingsController extends BaseController {

    /** Data for the screen. */
    public record Data(List<Item> items, List<BorrowRequest> requests, List<Loan> lendings) {
    }

    private final ListingsView view;

    public ListingsController(AppContext ctx, Navigator nav, Object initialTab) {
        super(ctx, nav);
        view = new ListingsView(this, initialTab instanceof String ? (String) initialTab : null);
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> new Data(ctx.items().myListings(), ctx.borrowing().incomingRequests(), ctx.borrowing().myLendings()),
                view::render);
    }

    // ---- items ---------------------------------------------------------------------------

    public void addItem() {
        nav.go(Route.ADD_ITEM);
    }

    public void edit(Item item) {
        nav.go(Route.EDIT_ITEM, item.getId());
    }

    public void open(Item item) {
        nav.go(Route.ITEM_DETAILS, item.getId());
    }

    public void togglePause(Item item) {
        boolean pause = item.getStatus() == ItemStatus.AVAILABLE;
        act(() -> ctx.items().setPaused(item.getId(), pause),
                pause ? "Listing paused. It's hidden from Explore." : "Listing is live again.", this::load);
    }

    public void delete(Item item) {
        if (Dialogs.confirm(nav.window(), "Delete this listing?", "\"" + item.getTitle()
                + "\" will be removed from LendLoop. Pending requests are cancelled and the borrowers notified. "
                + "Past loans and reviews stay in your history.", "Delete listing", true)) {
            act(() -> ctx.items().delete(item.getId()), "Listing deleted.", this::load);
        }
    }

    // ---- requests ------------------------------------------------------------------------

    public void approve(BorrowRequest r) {
        String note = Dialogs.prompt(nav.window(), "Approve request",
                r.getBorrowerName() + " will get a pickup QR code for " + r.getItemTitle()
                        + ". Overlapping pending requests are declined automatically.",
                "Note for " + r.getBorrowerName().split(" ")[0], "e.g. Pick it up after 5 pm at the CSE block.",
                "Approve", false, false, 300);
        if (note != null) {
            act(() -> ctx.borrowing().approve(r.getId(), note), "Request approved. " + r.getBorrowerName().split(" ")[0]
                    + " now has a pickup code.", this::load);
        }
    }

    public void decline(BorrowRequest r) {
        String note = Dialogs.prompt(nav.window(), "Decline request", "Let " + r.getBorrowerName().split(" ")[0]
                        + " know why (optional).", "Reason", "e.g. I need it myself that week.",
                "Decline", false, true, 300);
        if (note != null) {
            act(() -> ctx.borrowing().reject(r.getId(), note), "Request declined.", this::load);
        }
    }

    // ---- loans ---------------------------------------------------------------------------

    public void verifyHandoff() {
        nav.go(Route.QR);
    }

    public void confirmReturn(Loan loan) {
        String note = Dialogs.prompt(nav.window(), "Confirm return", "Confirm that " + loan.getBorrowerName()
                        + " returned " + loan.getItemTitle() + ". Tip: scanning their return QR code does this automatically.",
                "Condition note", "e.g. Returned in perfect condition.", "Confirm return", false, false, 300);
        if (note != null) {
            act(() -> ctx.borrowing().confirmReturn(loan.getId(), note), "Return confirmed. The item is available again.", this::load);
        }
    }

    public void cancelBooking(Loan loan) {
        if (Dialogs.confirm(nav.window(), "Cancel this booking?", loan.getBorrowerName()
                + " will be notified and their pickup code stops working.", "Cancel booking", true)) {
            act(() -> ctx.borrowing().cancelBooking(loan.getId()), "Booking cancelled.", this::load);
        }
    }

    public void review(Loan loan) {
        new ReviewDialog(nav.window(), loan.getBorrowerName(), null, false, loan.getItemTitle(),
                (data, onSuccess, onError) -> UiTask.run(() -> {
                    ctx.reviews().submit(loan.getId(), data.rating(), data.comment());
                    return Boolean.TRUE;
                }, ok -> {
                    onSuccess.run();
                    Toast.success("Review saved. Thanks for keeping LendLoop trustworthy!");
                    load();
                }, error -> onError.accept(Errors.message(error)))).open();
    }

    public void report(Loan loan) {
        new ReportDialog(nav.window(), loan.getBorrowerName() + " (" + loan.getItemTitle() + ")",
                new ReportReason[]{ReportReason.DAMAGED_ITEM, ReportReason.LATE_RETURN, ReportReason.NO_SHOW,
                        ReportReason.MISCONDUCT, ReportReason.OTHER},
                (data, onSuccess, onError) -> UiTask.run(() -> {
                    ctx.reports().submit(loan.getBorrowerId(), loan.getItemId(), loan.getId(), data.reason(), data.details());
                    return Boolean.TRUE;
                }, ok -> {
                    onSuccess.run();
                    Toast.success("Report submitted. An admin will look into it.");
                }, error -> onError.accept(Errors.message(error)))).open();
    }

    public void openProfile(int userId) {
        nav.go(Route.PROFILE, userId);
    }

    public void openItem(int itemId) {
        nav.go(Route.ITEM_DETAILS, itemId);
    }
}
