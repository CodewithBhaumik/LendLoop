package com.lendloop.controller;

import com.lendloop.database.Database;
import com.lendloop.database.DatabaseInstaller;
import com.lendloop.model.Notification;
import com.lendloop.model.User;
import com.lendloop.model.UserStats;
import com.lendloop.service.AppContext;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.MainFrame;
import com.lendloop.view.ShellView;
import com.lendloop.view.components.Dialogs;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.Logo;
import com.lendloop.view.components.Sidebar;
import com.lendloop.view.components.Toast;
import com.lendloop.view.components.TopBar;
import com.lendloop.view.components.UI;
import com.lendloop.view.dialogs.ChangePasswordDialog;
import com.lendloop.view.screens.SetupView;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Component;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Application controller: start-up checks, sign-in/out, screen navigation with a back
 * history, sidebar counters, and polling for new notifications (shown as toasts).
 */
public class MainController implements Navigator {

    private record Entry(Route route, Object parameter) {
    }

    private static final int POLL_MS = 20_000;

    private final AppContext ctx;
    private final MainFrame frame;
    private ShellView shell;
    private Sidebar sidebar;
    private TopBar topBar;
    private final Deque<Entry> history = new ArrayDeque<>();
    private Entry current;
    private Timer poller;
    private int lastNotificationId = -1;

    public MainController(AppContext ctx, MainFrame frame) {
        this.ctx = ctx;
        this.frame = frame;
    }

    // ---- start-up ------------------------------------------------------------------------

    public void startup() {
        frame.setScreen(startupScreen());
        UiTask.run(Database::checkStatus, status -> {
            switch (status) {
                case OK:
                    ctx.reminders().start();
                    showSignIn();
                    break;
                case DATABASE_MISSING:
                case SCHEMA_MISSING:
                    showInstaller();
                    break;
                case ACCESS_DENIED:
                    showConnectionProblem("MySQL refused the user name or password in the configuration file.");
                    break;
                default:
                    showConnectionProblem("LendLoop couldn't reach the MySQL server. Make sure the MySQL service is running.");
            }
        }, error -> showConnectionProblem("LendLoop couldn't reach the MySQL server. Make sure the MySQL service is running."));
    }

    private JPanel startupScreen() {
        JPanel panel = new JPanel(new MigLayout("novisualpadding, fill", "[center]", "[center]"));
        panel.setBackground(Theme.BG);
        JPanel stack = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0", "[center]"));
        stack.add(new Logo(48, false, true), "gapbottom 10");
        stack.add(UI.label("Borrow. Return. Repeat.", Fonts.regular(14f), Theme.TEXT_SECONDARY), "gapbottom 24");
        stack.add(new LoadingPanel.Spinner(26), "gapbottom 10");
        stack.add(UI.label("Connecting to the database…", Fonts.regular(12.5f), Theme.TEXT_MUTED));
        panel.add(stack);
        return panel;
    }

    private void showInstaller() {
        SetupView[] view = new SetupView[1];
        view[0] = new SetupView(true, "Set up the LendLoop database",
                "LendLoop is connected to MySQL, but the \"" + Database.getConfig().getDatabase()
                        + "\" database doesn't exist yet. Create it now with the full schema and realistic sample data?",
                "Server: " + Database.getConfig().getHost() + ":" + Database.getConfig().getPort()
                        + "\nThis runs database/lendloop.sql (tables, constraints, views and demo data).",
                () -> {
                    view[0].setWorking("Creating tables and sample data…");
                    UiTask.run(() -> {
                        DatabaseInstaller.installDefault();
                        return Boolean.TRUE;
                    }, ok -> startup(), error -> {
                        Errors.log(error);
                        view[0].setIdle(error.getMessage());
                    });
                }, () -> System.exit(0));
        frame.setScreen(view[0]);
    }

    private void showConnectionProblem(String message) {
        String source = Database.getConfig().getSource() == null
                ? "No config/db.properties file was found, so default settings were used."
                : "Settings file: " + Database.getConfig().getSource();
        SetupView view = new SetupView(false, "Can't connect to the database", message
                + " Then check the connection settings and try again.",
                "Server: " + Database.getConfig().getHost() + ":" + Database.getConfig().getPort()
                        + "   Database: " + Database.getConfig().getDatabase() + "\n" + source,
                this::startup, () -> System.exit(0));
        frame.setScreen(view);
    }

    // ---- session -------------------------------------------------------------------------

    public void showSignIn() {
        stopPolling();
        AuthController auth = new AuthController(ctx, this::enterApp);
        frame.setScreen((javax.swing.JComponent) auth.getView());
        auth.load();
    }

    /** Builds the signed-in shell for the user and opens their home screen. */
    public void enterApp(User user) {
        boolean admin = user.isAdmin();
        sidebar = new Sidebar(admin, this::go, this::signOut);
        sidebar.setUser(user);
        topBar = new TopBar(admin, new TopBar.Actions() {
            @Override
            public void search(String query) {
                go(Route.EXPLORE, query);
            }

            @Override
            public void scanQr() {
                go(Route.QR);
            }

            @Override
            public void openNotifications() {
                go(Route.NOTIFICATIONS);
            }

            @Override
            public void openProfile() {
                go(Route.PROFILE);
            }

            @Override
            public void changePassword() {
                openChangePassword();
            }

            @Override
            public void signOut() {
                MainController.this.signOut();
            }
        });
        topBar.setUser(user);
        shell = new ShellView(sidebar, topBar);
        frame.setScreen(shell);
        history.clear();
        current = null;
        go(admin ? Route.ADMIN_OVERVIEW : Route.DASHBOARD);
        refreshBadges();
        startPolling();
        Toast.info(DateUtil.greeting() + ", " + user.getFirstName(),
                admin ? "Welcome to the admin console." : "Welcome back to LendLoop.");
    }

    /** Called after the profile changes so the sidebar and top bar show the new name/photo. */
    public void refreshUser() {
        User me = ctx.session().current();
        if (me != null && sidebar != null) {
            sidebar.setUser(me);
            topBar.setUser(me);
        }
    }

    private void openChangePassword() {
        new ChangePasswordDialog(frame, (data, onSuccess, onError) -> UiTask.run(() -> {
            ctx.auth().changePassword(data.current(), data.next(), data.confirm());
            return Boolean.TRUE;
        }, ok -> {
            onSuccess.run();
            Toast.success("Your password was updated.");
        }, error -> {
            Errors.log(error);
            onError.accept(Errors.message(error));
        })).open();
    }

    @Override
    public void signOut() {
        if (!Dialogs.confirm(frame, "Sign out of LendLoop?", "You'll need your college email and password to sign in again.",
                "Sign out", false)) {
            return;
        }
        stopPolling();
        ctx.auth().logout();
        history.clear();
        current = null;
        showSignIn();
    }

    // ---- navigation ----------------------------------------------------------------------

    @Override
    public void go(Route route, Object parameter) {
        if (current != null) {
            history.push(current);
            while (history.size() > 30) {
                history.removeLast();
            }
        }
        show(new Entry(route, parameter));
    }

    @Override
    public void back() {
        if (history.isEmpty()) {
            User me = ctx.session().current();
            show(new Entry(me != null && me.isAdmin() ? Route.ADMIN_OVERVIEW : Route.DASHBOARD, null));
        } else {
            show(history.pop());
        }
    }

    private void show(Entry entry) {
        current = entry;
        BaseController controller = create(entry.route(), entry.parameter());
        shell.setContent(controller.getView());
        sidebar.setActive(entry.route());
        controller.load();
    }

    private BaseController create(Route route, Object p) {
        switch (route) {
            case DASHBOARD:
                return new DashboardController(ctx, this);
            case EXPLORE:
                return new ExploreController(ctx, this, p);
            case ITEM_DETAILS:
                return new ItemDetailsController(ctx, this, (Integer) p);
            case BORROWINGS:
                return new BorrowingsController(ctx, this, p);
            case LISTINGS:
                return new ListingsController(ctx, this, p);
            case ADD_ITEM:
                return new ItemFormController(ctx, this, null);
            case EDIT_ITEM:
                return new ItemFormController(ctx, this, (Integer) p);
            case QR:
                return new QrController(ctx, this);
            case NOTIFICATIONS:
                return new NotificationsController(ctx, this);
            case PROFILE:
                return new ProfileController(ctx, this, (Integer) p, this::refreshUser);
            default:
                return new AdminController(ctx, this, route);
        }
    }

    @Override
    public Component window() {
        return frame;
    }

    // ---- counters and live notifications ---------------------------------------------------

    @Override
    public void refreshBadges() {
        User me = ctx.session().current();
        if (me == null || sidebar == null) {
            return;
        }
        if (me.isAdmin()) {
            UiTask.run(() -> new int[]{ctx.notifications().unreadCount(), ctx.admin().stats().getOpenReports()}, counts -> {
                topBar.setUnread(counts[0]);
                sidebar.setBadge(Route.NOTIFICATIONS, counts[0], false);
                sidebar.setBadge(Route.ADMIN_REPORTS, counts[1], true);
            }, Errors::log);
        } else {
            UiTask.run(() -> {
                UserStats stats = ctx.users().stats(me.getId());
                return new int[]{ctx.notifications().unreadCount(), stats.getPendingIncoming(),
                        stats.getOverdueBorrowings(), stats.getActiveBorrowings()};
            }, counts -> {
                topBar.setUnread(counts[0]);
                sidebar.setBadge(Route.NOTIFICATIONS, counts[0], false);
                sidebar.setBadge(Route.LISTINGS, counts[1], false);
                sidebar.setBadge(Route.BORROWINGS, counts[2] > 0 ? counts[2] : counts[3], counts[2] > 0);
            }, Errors::log);
        }
    }

    private void startPolling() {
        stopPolling();
        UiTask.run(() -> ctx.notifications().latestId(), id -> lastNotificationId = id, Errors::log);
        poller = new Timer(POLL_MS, e -> poll());
        poller.start();
    }

    private void stopPolling() {
        if (poller != null) {
            poller.stop();
            poller = null;
        }
    }

    private void poll() {
        if (!ctx.session().isActive() || lastNotificationId < 0) {
            return;
        }
        int myId = ctx.session().current().getId();
        // An administrator may suspend this account while it is signed in: end the session if so
        UiTask.run(() -> ctx.users().getUser(myId).isSuspended(), suspended -> {
            if (suspended && ctx.session().isActive()) {
                stopPolling();
                ctx.auth().logout();
                history.clear();
                current = null;
                showSignIn();
                Toast.error("Your account has been suspended. Contact the Student Affairs Office.");
            }
        }, Errors::log);
        UiTask.run(() -> ctx.notifications().newerThan(lastNotificationId), (List<Notification> fresh) -> {
            if (fresh.isEmpty()) {
                return;
            }
            lastNotificationId = fresh.get(fresh.size() - 1).getId();
            fresh.stream().skip(Math.max(0, fresh.size() - 2))
                    .forEach(n -> Toast.info(n.getTitle(), n.getMessage()));
            refreshBadges();
        }, Errors::log);
    }

    /** Lets screens that created notifications locally skip toasting them again. */
    public void markNotificationsSeen() {
        UiTask.run(() -> ctx.notifications().latestId(), id -> lastNotificationId = id, Errors::log);
    }
}
