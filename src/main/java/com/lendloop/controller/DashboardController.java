package com.lendloop.controller;

import com.lendloop.model.BorrowRequest;
import com.lendloop.model.Item;
import com.lendloop.model.Loan;
import com.lendloop.model.Notification;
import com.lendloop.model.User;
import com.lendloop.model.UserStats;
import com.lendloop.service.AppContext;
import com.lendloop.view.screens.DashboardView;

import javax.swing.JComponent;
import java.util.List;

/** Student home screen: stats, loans due soon, incoming requests, activity and new items. */
public class DashboardController extends BaseController {

    /** Everything the dashboard shows, loaded in one background task. */
    public record Data(User me, UserStats stats, List<Loan> borrowings, List<BorrowRequest> incoming,
                       List<Notification> activity, List<Item> freshItems) {
    }

    private final DashboardView view;

    public DashboardController(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        view = new DashboardView(this);
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> new Data(me(), ctx.users().stats(me().getId()), ctx.borrowing().myBorrowings(),
                ctx.borrowing().incomingRequests(), ctx.notifications().recent(6), ctx.items().recentlyAdded(4)), view::render);
    }

    public void open(Route route) {
        nav.go(route);
    }

    public void open(Route route, Object parameter) {
        nav.go(route, parameter);
    }

    public void openItem(Item item) {
        nav.go(Route.ITEM_DETAILS, item.getId());
    }

    public void showCode(Loan loan) {
        HandoffCodes.show(ctx, nav, loan);
    }
}
