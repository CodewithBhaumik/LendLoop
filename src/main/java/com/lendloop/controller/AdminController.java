package com.lendloop.controller;

import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.LoanState;
import com.lendloop.model.Report;
import com.lendloop.model.ReportStatus;
import com.lendloop.model.Role;
import com.lendloop.model.User;
import com.lendloop.model.UserStatus;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Dialogs;
import com.lendloop.view.screens.admin.AdminListingsView;
import com.lendloop.view.screens.admin.AdminOverviewView;
import com.lendloop.view.screens.admin.AdminReportsView;
import com.lendloop.view.screens.admin.AdminTransactionsView;
import com.lendloop.view.screens.admin.AdminUsersView;

import javax.swing.JComponent;

/** Administrator console: overview, users, listings, transactions and reports. */
public class AdminController extends BaseController {

    private final Route route;
    private AdminOverviewView overview;
    private AdminUsersView users;
    private AdminListingsView listings;
    private AdminTransactionsView transactions;
    private AdminReportsView reports;

    public AdminController(AppContext ctx, Navigator nav, Route route) {
        super(ctx, nav);
        this.route = route;
        switch (route) {
            case ADMIN_USERS:
                users = new AdminUsersView(this);
                break;
            case ADMIN_LISTINGS:
                listings = new AdminListingsView(this);
                break;
            case ADMIN_TRANSACTIONS:
                transactions = new AdminTransactionsView(this);
                break;
            case ADMIN_REPORTS:
                reports = new AdminReportsView(this);
                break;
            default:
                overview = new AdminOverviewView(this);
        }
    }

    @Override
    public JComponent getView() {
        switch (route) {
            case ADMIN_USERS:
                return users;
            case ADMIN_LISTINGS:
                return listings;
            case ADMIN_TRANSACTIONS:
                return transactions;
            case ADMIN_REPORTS:
                return reports;
            default:
                return overview;
        }
    }

    @Override
    public void load() {
        switch (route) {
            case ADMIN_USERS:
                searchUsers(users.query(), users.role(), users.status());
                break;
            case ADMIN_LISTINGS:
                searchListings(listings.query(), listings.status());
                break;
            case ADMIN_TRANSACTIONS:
                searchTransactions(transactions.state(), transactions.query());
                break;
            case ADMIN_REPORTS:
                loadReports(reports.status());
                break;
            default:
                async(() -> new AdminOverviewView.Data(ctx.admin().stats(), ctx.admin().topLenders(),
                        ctx.admin().reports(ReportStatus.OPEN)), overview::render);
        }
    }

    public void open(Route target) {
        nav.go(target);
    }

    // ---- users ---------------------------------------------------------------------------

    public void searchUsers(String text, Role role, UserStatus status) {
        async(() -> ctx.admin().users(text, role, status), users::render);
    }

    public void viewProfile(int userId) {
        nav.go(Route.PROFILE, userId);
    }

    public void suspend(User user) {
        String reason = Dialogs.prompt(nav.window(), "Suspend " + user.getFullName() + "?",
                "They will be signed out of new sessions and can't sign in until reactivated.", "Reason (sent to the user)",
                "e.g. Repeated late returns and an unresolved damage report.", "Suspend account", true, true, 250);
        if (reason != null) {
            act(() -> ctx.admin().suspendUser(user.getId(), reason), user.getFullName() + " was suspended.", this::load);
        }
    }

    public void reactivate(User user) {
        if (Dialogs.confirm(nav.window(), "Reactivate " + user.getFullName() + "?", "They will be able to sign in and borrow again.",
                "Reactivate", false)) {
            act(() -> ctx.admin().reactivateUser(user.getId()), user.getFullName() + " is active again.", this::load);
        }
    }

    public void toggleAdmin(User user) {
        Role next = user.isAdmin() ? Role.STUDENT : Role.ADMIN;
        String question = next == Role.ADMIN ? "Give " + user.getFullName() + " administrator rights?"
                : "Remove administrator rights from " + user.getFullName() + "?";
        if (Dialogs.confirm(nav.window(), question, next == Role.ADMIN
                        ? "Administrators can suspend users, remove listings and resolve reports."
                        : "They will become a regular student account.",
                next == Role.ADMIN ? "Make admin" : "Remove rights", next != Role.ADMIN)) {
            act(() -> ctx.admin().changeRole(user.getId(), next), "Role updated.", this::load);
        }
    }

    // ---- listings ------------------------------------------------------------------------

    public void searchListings(String text, ItemStatus status) {
        async(() -> ctx.admin().listings(text, status), listings::render);
    }

    public void viewItem(int itemId) {
        nav.go(Route.ITEM_DETAILS, itemId);
    }

    public void removeListing(Item item) {
        String reason = Dialogs.prompt(nav.window(), "Remove \"" + item.getTitle() + "\"?",
                "The listing disappears from Explore. Pending requests and bookings not yet picked up are cancelled.",
                "Reason (shown to the owner)", "e.g. Violates the academic integrity policy.", "Remove listing", true, true, 250);
        if (reason != null) {
            act(() -> ctx.admin().removeListing(item.getId(), reason), "Listing removed and the owner notified.", this::load);
        }
    }

    public void restoreListing(Item item) {
        if (Dialogs.confirm(nav.window(), "Restore this listing?", "\"" + item.getTitle() + "\" becomes visible again.",
                "Restore", false)) {
            act(() -> ctx.admin().restoreListing(item.getId()), "Listing restored.", this::load);
        }
    }

    // ---- transactions --------------------------------------------------------------------

    public void searchTransactions(LoanState state, String text) {
        async(() -> ctx.admin().transactions(state, text), transactions::render);
    }

    // ---- reports -------------------------------------------------------------------------

    public void loadReports(ReportStatus status) {
        async(() -> ctx.admin().reports(status), reports::render);
    }

    public void setReportStatus(Report report, ReportStatus status) {
        boolean closing = status == ReportStatus.RESOLVED || status == ReportStatus.DISMISSED;
        String note = Dialogs.prompt(nav.window(), status == ReportStatus.IN_REVIEW ? "Start reviewing this report"
                        : status == ReportStatus.RESOLVED ? "Resolve report" : "Dismiss report",
                "The reporter, " + report.getReporterName() + ", will be notified.", "Note to the reporter",
                closing ? "Explain the outcome and any action taken." : "Optional: what you're checking.",
                status == ReportStatus.IN_REVIEW ? "Mark in review" : status == ReportStatus.RESOLVED ? "Resolve" : "Dismiss",
                closing, false, 500);
        if (note != null) {
            act(() -> ctx.admin().updateReport(report.getId(), status, note), "Report updated.", this::load);
        }
    }

    public void suspendReported(Report report) {
        async(() -> ctx.users().getUser(report.getReportedUserId()), this::suspend);
    }

    public void removeReportedListing(Report report) {
        async(() -> ctx.items().getItem(report.getItemId()), this::removeListing);
    }
}
