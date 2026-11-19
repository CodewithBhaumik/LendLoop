package com.lendloop.controller;

import com.lendloop.model.BorrowRequest;
import com.lendloop.model.DateRange;
import com.lendloop.model.Item;
import com.lendloop.model.ReportReason;
import com.lendloop.model.RequestStatus;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Dialogs;
import com.lendloop.view.components.Toast;
import com.lendloop.view.dialogs.ReportDialog;
import com.lendloop.view.screens.ItemDetailsView;

import javax.swing.JComponent;
import java.time.LocalDate;
import java.util.List;

/** Item details and the borrow request form. */
public class ItemDetailsController extends BaseController {

    /** Data for the details page. */
    public record Data(Item item, List<DateRange> booked, BorrowRequest myPendingRequest, boolean own) {
    }

    private final int itemId;
    private final ItemDetailsView view;

    public ItemDetailsController(AppContext ctx, Navigator nav, Integer itemId) {
        super(ctx, nav);
        this.itemId = itemId == null ? 0 : itemId;
        this.view = new ItemDetailsView(this);
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> {
            Item item = ctx.items().getItem(itemId);
            List<DateRange> booked = ctx.items().bookedRanges(itemId);
            BorrowRequest pending = ctx.borrowing().outgoingRequests().stream()
                    .filter(r -> r.getItemId() == itemId && r.getStatus() == RequestStatus.PENDING)
                    .findFirst().orElse(null);
            return new Data(item, booked, pending, item.getOwnerId() == me().getId());
        }, view::render, error -> {
            Errors.log(error);
            view.showError(Errors.message(error));
        });
    }

    public void requestBorrow(LocalDate start, LocalDate end, String message) {
        view.setSubmitting(true);
        async(() -> ctx.borrowing().requestItem(itemId, start, end, message), id -> {
            Toast.success("Request sent! You'll be notified as soon as the owner responds.");
            nav.refreshBadges();
            load();
        }, error -> {
            view.setSubmitting(false);
            Errors.toast(error);
        });
    }

    public void cancelRequest(BorrowRequest request) {
        if (Dialogs.confirm(nav.window(), "Withdraw your request?",
                "The owner will be told that you no longer need " + request.getItemTitle() + ".", "Withdraw request", true)) {
            act(() -> ctx.borrowing().cancelRequest(request.getId()), "Your request was withdrawn.", this::load);
        }
    }

    public void report(Item item) {
        new ReportDialog(nav.window(), item.getTitle() + " (listed by " + item.getOwnerName() + ")",
                new ReportReason[]{ReportReason.INAPPROPRIATE_LISTING, ReportReason.FRAUD, ReportReason.OTHER},
                (data, onSuccess, onError) -> UiTask.run(() -> {
                    ctx.reports().submit(null, item.getId(), null, data.reason(), data.details());
                    return Boolean.TRUE;
                }, ok -> {
                    onSuccess.run();
                    Toast.success("Thanks. Our admin team will review this listing.");
                }, error -> onError.accept(Errors.message(error)))).open();
    }

    public void back() {
        nav.back();
    }

    public void edit() {
        nav.go(Route.EDIT_ITEM, itemId);
    }

    public void viewRequests() {
        nav.go(Route.LISTINGS, "requests");
    }

    public void openOwner(int ownerId) {
        nav.go(Route.PROFILE, ownerId);
    }
}
