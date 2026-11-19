package com.lendloop.view.dialogs;

import com.lendloop.utils.ValidationUtil;
import com.lendloop.view.components.FormField;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.ModalDialog;
import com.lendloop.view.components.PasswordStrengthMeter;

import javax.swing.JPasswordField;
import java.awt.Component;
import java.util.Arrays;

/** Lets a signed-in user change their password. */
public class ChangePasswordDialog extends ModalDialog {

    /** Data collected by the dialog. */
    public record Data(char[] current, char[] next, char[] confirm) {
    }

    public ChangePasswordDialog(Component parent, Submitter<Data> submitter) {
        super(parent, "Change password", "Use at least 8 characters with letters and numbers.", 440);
        JPasswordField current = Inputs.password("Current password");
        JPasswordField next = Inputs.password("New password");
        JPasswordField confirm = Inputs.password("Repeat new password");
        PasswordStrengthMeter meter = new PasswordStrengthMeter();
        Inputs.onChange(next, () -> meter.update(next.getPassword()));
        FormField currentField = new FormField("Current password", current);
        FormField nextField = new FormField("New password", next);
        FormField confirmField = new FormField("Confirm new password", confirm);
        body.add(currentField, "gapbottom 12");
        body.add(nextField, "gapbottom 6");
        body.add(meter, "h 18!, gapbottom 12");
        body.add(confirmField);

        addButton("Cancel", LLButton.Variant.SECONDARY, () -> close(false));
        LLButton[] save = new LLButton[1];
        save[0] = addButton("Update password", LLButton.Variant.PRIMARY, () -> {
            showError(null);
            String problem = ValidationUtil.passwordProblem(next.getPassword());
            boolean ok = true;
            currentField.setError(current.getPassword().length == 0 ? "Enter your current password." : null);
            ok &= current.getPassword().length > 0;
            nextField.setError(problem);
            ok &= problem == null;
            boolean same = Arrays.equals(next.getPassword(), confirm.getPassword());
            confirmField.setError(same ? null : "Passwords don't match.");
            ok &= same;
            if (!ok) {
                pack();
                return;
            }
            save[0].setEnabled(false);
            submitter.submit(new Data(current.getPassword(), next.getPassword(), confirm.getPassword()),
                    () -> close(true),
                    message -> {
                        save[0].setEnabled(true);
                        showError(message);
                    });
        });
        setDefault(save[0]);
    }
}
