package com.lendloop.view.dialogs;

import com.lendloop.model.ReportReason;
import com.lendloop.view.components.FormField;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.ModalDialog;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import java.awt.Component;

/** Report a user or a listing to the administrators. */
public class ReportDialog extends ModalDialog {

    /** Data collected by the dialog. */
    public record Data(ReportReason reason, String details) {
    }

    public ReportDialog(Component parent, String subject, ReportReason[] reasons, Submitter<Data> submitter) {
        super(parent, "Report a problem", "Our admin team reviews every report.", 480);

        RoundedPanel about = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 8", "[][grow,fill]", "[center]"));
        about.setFill(Theme.SURFACE_MUTED).setRadius(10).setPadding(10, 12, 10, 12);
        about.add(UI.icon("flag", 15, Theme.DANGER));
        about.add(UI.label("<html>Reporting <b>" + subject + "</b></html>", Fonts.regular(13f), Theme.TEXT));
        body.add(about, "gapbottom 16");

        JComboBox<ReportReason> reason = Inputs.combo(reasons);
        FormField reasonField = new FormField("Reason", reason);
        body.add(reasonField, "gapbottom 12");

        JTextArea details = Inputs.area("What happened? Include dates and anything that helps us understand.", 5);
        Inputs.limit(details, 1000);
        JLabel counter = UI.label("0 / 1000", Fonts.regular(11.5f), Theme.TEXT_MUTED);
        Inputs.onChange(details, () -> counter.setText(details.getText().length() + " / 1000"));
        FormField detailsField = new FormField("Details", Inputs.areaScroll(details));
        body.add(detailsField, "h 150!");
        body.add(counter, "align right, gaptop 4, gapbottom 8");
        body.add(UI.paragraph("Please report honestly. Misuse of reports can lead to account suspension.", Fonts.regular(12f), Theme.TEXT_MUTED));

        addButton("Cancel", LLButton.Variant.SECONDARY, () -> close(false));
        LLButton[] send = new LLButton[1];
        send[0] = addButton("Submit report", LLButton.Variant.DANGER, () -> {
            showError(null);
            String text = details.getText().trim();
            if (text.length() < 15) {
                detailsField.setError("Please describe the problem in at least 15 characters.");
                pack();
                return;
            }
            detailsField.setError(null);
            send[0].setEnabled(false);
            submitter.submit(new Data((ReportReason) reason.getSelectedItem(), text), () -> close(true), message -> {
                send[0].setEnabled(true);
                showError(message);
            });
        });
    }
}
