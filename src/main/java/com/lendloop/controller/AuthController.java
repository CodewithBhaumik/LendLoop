package com.lendloop.controller;

import com.lendloop.model.PlatformStats;
import com.lendloop.model.User;
import com.lendloop.service.AppContext;
import com.lendloop.service.AuthService;
import com.lendloop.view.screens.AuthView;

import javax.swing.JComponent;
import java.util.Arrays;
import java.util.function.Consumer;

/** Handles sign-in and registration on the start screen. */
public class AuthController {

    private final AppContext ctx;
    private final Consumer<User> onSignedIn;
    private final AuthView view;

    public AuthController(AppContext ctx, Consumer<User> onSignedIn) {
        this.ctx = ctx;
        this.onSignedIn = onSignedIn;
        this.view = new AuthView(this);
    }

    public JComponent getView() {
        return view;
    }

    public void load() {
        UiTask.run(() -> ctx.users().departments(), view::setDepartments, Errors::log);
        UiTask.run(ctx::communityStats, (PlatformStats s) ->
                view.setCommunityStats(s.getAvailableItems(), s.getTotalStudents(), s.getAverageRating()), Errors::log);
        view.focusFirstField();
    }

    public void login(String email, char[] password) {
        view.setBusy(true);
        UiTask.run(() -> ctx.auth().login(email, password), user -> {
            Arrays.fill(password, '\0');
            view.setBusy(false);
            onSignedIn.accept(user);
        }, error -> {
            Arrays.fill(password, '\0');
            view.setBusy(false);
            Errors.log(error);
            view.showLoginError(Errors.message(error));
        });
    }

    public void register(AuthService.Registration registration) {
        view.setBusy(true);
        UiTask.run(() -> ctx.auth().register(registration), user -> {
            view.setBusy(false);
            onSignedIn.accept(user);
        }, error -> {
            view.setBusy(false);
            Errors.log(error);
            view.showRegisterError(Errors.message(error));
        });
    }
}
