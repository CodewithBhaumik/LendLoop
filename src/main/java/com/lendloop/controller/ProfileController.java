package com.lendloop.controller;

import com.lendloop.model.Department;
import com.lendloop.model.Loan;
import com.lendloop.model.ReportReason;
import com.lendloop.model.Review;
import com.lendloop.model.User;
import com.lendloop.model.UserStats;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Toast;
import com.lendloop.view.dialogs.EditProfileDialog;
import com.lendloop.view.dialogs.ReportDialog;
import com.lendloop.view.screens.ProfileView;

import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.util.Collections;
import java.util.List;

/** A student's profile: reputation, reviews and history. Editable when it is your own. */
public class ProfileController extends BaseController {

    /** Data for the profile page. */
    public record Data(User user, UserStats stats, List<Review> reviews, List<Loan> history,
                       List<Department> departments, boolean own) {
    }

    private final Integer userId;
    private final Runnable onProfileChanged;
    private final ProfileView view;

    public ProfileController(AppContext ctx, Navigator nav, Integer userId, Runnable onProfileChanged) {
        super(ctx, nav);
        this.userId = userId;
        this.onProfileChanged = onProfileChanged;
        this.view = new ProfileView(this);
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> {
            int id = userId == null ? me().getId() : userId;
            boolean own = id == me().getId();
            User user = ctx.users().getUser(id);
            List<Loan> history = own || me().isAdmin() ? ctx.users().history(id) : Collections.emptyList();
            return new Data(user, ctx.users().stats(id), ctx.users().reviews(id), history,
                    own ? ctx.users().departments() : Collections.emptyList(), own);
        }, view::render, error -> {
            Errors.log(error);
            view.showError(Errors.message(error));
        });
    }

    public void edit(Data d) {
        new EditProfileDialog(nav.window(), d.user(), d.departments(), (data, onSuccess, onError) -> UiTask.run(
                () -> ctx.users().updateProfile(data.fullName(), data.departmentId(), data.year(), data.phone(), data.bio()),
                user -> {
                    onSuccess.run();
                    Toast.success("Profile updated.");
                    onProfileChanged.run();
                    load();
                }, error -> onError.accept(Errors.message(error)))).open();
    }

    public void changePhoto() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose a profile picture");
        chooser.setFileFilter(new FileNameExtensionFilter("Images (PNG, JPG, GIF, BMP)", "png", "jpg", "jpeg", "gif", "bmp"));
        if (chooser.showOpenDialog(nav.window()) == JFileChooser.APPROVE_OPTION) {
            async(() -> ctx.users().updateAvatar(chooser.getSelectedFile()), user -> {
                Toast.success("Profile picture updated.");
                onProfileChanged.run();
                load();
            });
        }
    }

    public void removePhoto() {
        async(() -> ctx.users().removeAvatar(), user -> {
            Toast.success("Profile picture removed.");
            onProfileChanged.run();
            load();
        });
    }

    public void report(User user) {
        new ReportDialog(nav.window(), user.getFullName(),
                new ReportReason[]{ReportReason.MISCONDUCT, ReportReason.LATE_RETURN, ReportReason.DAMAGED_ITEM,
                        ReportReason.NO_SHOW, ReportReason.FRAUD, ReportReason.OTHER},
                (data, onSuccess, onError) -> UiTask.run(() -> {
                    ctx.reports().submit(user.getId(), null, null, data.reason(), data.details());
                    return Boolean.TRUE;
                }, ok -> {
                    onSuccess.run();
                    Toast.success("Report submitted. An admin will review it.");
                }, error -> onError.accept(Errors.message(error)))).open();
    }

    public void openItem(int itemId) {
        nav.go(Route.ITEM_DETAILS, itemId);
    }

    public void back() {
        nav.back();
    }
}
