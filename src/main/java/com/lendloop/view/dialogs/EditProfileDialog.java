package com.lendloop.view.dialogs;

import com.lendloop.model.Department;
import com.lendloop.model.User;
import com.lendloop.utils.ValidationUtil;
import com.lendloop.view.components.FormField;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.ModalDialog;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.Component;
import java.util.List;

/** Edit name, department, year, phone and bio. */
public class EditProfileDialog extends ModalDialog {

    /** Data collected by the dialog. */
    public record Data(String fullName, Integer departmentId, Integer year, String phone, String bio) {
    }

    public EditProfileDialog(Component parent, User user, List<Department> departments, Submitter<Data> submitter) {
        super(parent, "Edit profile", "This is what other students see on your profile.", 520);
        JTextField name = Inputs.text("Full name", "user");
        name.setText(user.getFullName());
        Inputs.limit(name, 100);
        JComboBox<Department> department = Inputs.combo(departments.toArray(new Department[0]));
        department.setSelectedIndex(-1);
        for (int i = 0; i < department.getItemCount(); i++) {
            if (user.getDepartmentId() != null && department.getItemAt(i).getId() == user.getDepartmentId()) {
                department.setSelectedIndex(i);
            }
        }
        JComboBox<String> year = Inputs.combo("Year 1", "Year 2", "Year 3", "Year 4", "Year 5", "Year 6");
        Inputs.placeholder(department, "Select department");
        Inputs.placeholder(year, "Select year");
        year.setSelectedIndex(user.getYearOfStudy() == null ? -1 : user.getYearOfStudy() - 1);
        JTextField phone = Inputs.text("+91 98100 22002", "phone");
        phone.setText(user.getPhone() == null ? "" : user.getPhone());
        Inputs.limit(phone, 20);
        JTextArea bio = Inputs.area("A line about you: department clubs, what you like to lend…", 3);
        bio.setText(user.getBio() == null ? "" : user.getBio());
        Inputs.limit(bio, 300);
        JLabel counter = UI.label(bio.getText().length() + " / 300", Fonts.regular(11.5f), Theme.TEXT_MUTED);
        Inputs.onChange(bio, () -> counter.setText(bio.getText().length() + " / 300"));

        FormField nameField = new FormField("Full name", name);
        FormField phoneField = new FormField("Phone", "Optional", phone);
        body.add(nameField, "gapbottom 12");
        JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 12, fillx", "[grow,fill][160!]"));
        row.add(new FormField("Department", department), "wmin 0");
        row.add(new FormField("Year", year));
        if (!user.isAdmin()) {
            body.add(row, "gapbottom 12");
        }
        body.add(phoneField, "gapbottom 12");
        body.add(new FormField("Bio", "Optional", Inputs.areaScroll(bio)), "h 112!");
        body.add(counter, "align right, gaptop 4");

        addButton("Cancel", LLButton.Variant.SECONDARY, () -> close(false));
        LLButton[] save = new LLButton[1];
        save[0] = addButton("Save changes", LLButton.Variant.PRIMARY, () -> {
            showError(null);
            boolean ok = true;
            nameField.setError(ValidationUtil.isValidName(name.getText().trim()) ? null : "Enter a valid name.");
            ok &= ValidationUtil.isValidName(name.getText().trim());
            phoneField.setError(ValidationUtil.isValidPhone(phone.getText()) ? null : "Enter a valid phone number.");
            ok &= ValidationUtil.isValidPhone(phone.getText());
            if (!ok) {
                pack();
                return;
            }
            Department d = (Department) department.getSelectedItem();
            save[0].setEnabled(false);
            submitter.submit(new Data(name.getText(), d == null ? user.getDepartmentId() : Integer.valueOf(d.getId()),
                    year.getSelectedIndex() < 0 ? user.getYearOfStudy() : Integer.valueOf(year.getSelectedIndex() + 1),
                    phone.getText(), bio.getText()), () -> close(true), message -> {
                save[0].setEnabled(true);
                showError(message);
            });
        });
        setDefault(save[0]);
    }
}
