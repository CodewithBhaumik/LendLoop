package com.lendloop.controller;

import com.lendloop.model.User;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Toast;

import javax.swing.JComponent;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Common base of the screen controllers. A controller owns one view, loads its data
 * through the services (in the background) and reacts to the user's actions.
 */
public abstract class BaseController {

    protected final AppContext ctx;
    protected final Navigator nav;

    protected BaseController(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;
    }

    /** The Swing component that displays this screen. */
    public abstract JComponent getView();

    /** Called each time the screen is shown; loads fresh data. */
    public abstract void load();

    protected User me() {
        return ctx.session().current();
    }

    protected <T> void async(Callable<T> work, Consumer<T> onSuccess) {
        UiTask.run(work, onSuccess, Errors::toast);
    }

    protected <T> void async(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        UiTask.run(work, onSuccess, onError);
    }

    /** Runs a user action, shows a success toast, then refreshes counters and the screen. */
    protected void act(Runnable work, String successMessage, Runnable afterSuccess) {
        UiTask.run(() -> {
            work.run();
            return Boolean.TRUE;
        }, ok -> {
            if (successMessage != null) {
                Toast.success(successMessage);
            }
            nav.refreshBadges();
            if (afterSuccess != null) {
                afterSuccess.run();
            }
        }, Errors::toast);
    }
}
