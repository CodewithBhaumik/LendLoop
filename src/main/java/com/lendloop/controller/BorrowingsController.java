package com.lendloop.controller;

import com.lendloop.model.BorrowRequest;
import com.lendloop.model.Loan;
import com.lendloop.model.ReportReason;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Dialogs;
import com.lendloop.view.components.Toast;
import com.lendloop.view.dialogs.ReportDialog;
import com.lendloop.view.dialogs.ReviewDialog;
import com.lendloop.view.screens.BorrowingsView;

import javax.swing.JComponent;
import java.util.List;

/** The student's borrowing side: loans and requests they made. */
public class BorrowingsController extends BaseController {

    /** Data for the screen. */
    public record Data(List<Loan> loans, List<BorrowRequest> requests) {
    }

    private final BorrowingsView view;

    public BorrowingsController(AppContext ctx, Navigator nav, Object initialTab) {
        super(ctx, nav);
        view = new BorrowingsView(this, initialTab instanceof String ? (String) initialTab : null);
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> new Data(ctx.borrowing().myBorrowings(), ctx.borrowing().outgoingRequests()), view::render);
    }

    public void showCode(Loan loan) {
        HandoffCodes.show(ctx, nav, loan);
    }

    public void cancelBooking(Loan loan) {
        if (Dialogs.confirm(nav.window(), "Cancel this booking?", "The owner will be notified and the dates become free again.",
                "Cancel booking", true)) {
            act(() -> ctx.borrowing().cancelBooking(loan.getId()), "Booking cancelled.", this::load);
        }
    }

    public void withdraw(BorrowRequest request) {
        if (Dialogs.confirm(nav.window(), "Withdraw your request?", "The owner will be told you no longer need "
                + request.getItemTitle() + ".", "Withdraw", true)) {
            act(() -> ctx.borrowing().cancelRequest(request.getId()), "Request withdrawn.", this::load);
        }
    }

    public void review(Loan loan) {
        new ReviewDialog(nav.window(), loan.getLenderName(), null, true, loan.getItemTitle(),
                (data, onSuccess, onError) -> UiTask.run(() -> {
                    ctx.reviews().submit(loan.getId(), data.rating(), data.comment());
                    return Boolean.TRUE;
                }, ok -> {
                    onSuccess.run();
                    Toast.success("Thanks for your review!");
                    load();
                }, error -> onError.accept(Errors.message(error)))).open();
    }

    public void report(Loan loan) {
        new ReportDialog(nav.window(), loan.getLenderName() + " (" + loan.getItemTitle() + ")",
                new ReportReason[]{ReportReason.NO_SHOW, ReportReason.FRAUD, ReportReason.MISCONDUCT, ReportReason.OTHER},
                (data, onSuccess, onError) -> UiTask.run(() -> {
                    ctx.reports().submit(loan.getLenderId(), loan.getItemId(), loan.getId(), data.reason(), data.details());
                    return Boolean.TRUE;
                }, ok -> {
                    onSuccess.run();
                    Toast.success("Report submitted. An admin will look into it.");
                }, error -> onError.accept(Errors.message(error)))).open();
    }

    public void openItem(int itemId) {
        nav.go(Route.ITEM_DETAILS, itemId);
    }

    public void explore() {
        nav.go(Route.EXPLORE);
    }
}
