package com.lendloop.view.dialogs;

import com.lendloop.view.components.Avatar;
import com.lendloop.view.components.FormField;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.ModalDialog;
import com.lendloop.view.components.RatingStars;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JLabel;
import javax.swing.JTextArea;
import java.awt.Component;

/** Rate the other person after a completed loan. */
public class ReviewDialog extends ModalDialog {

    /** Data collected by the dialog. */
    public record Data(int rating, String comment) {
    }

    private static final String[] WORDS = {"", "Poor", "Fair", "Good", "Great", "Excellent"};
    private int rating;

    public ReviewDialog(Component parent, String personName, String personAvatar, boolean reviewingLender, String itemTitle,
                        Submitter<Data> submitter) {
        super(parent, "Leave a review", "Reviews build trust across the LendLoop community.", 460);

        RoundedPanel who = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 12", "[][grow,fill]", "[]2[]"));
        who.setFill(Theme.SURFACE_MUTED).setRadius(12).setPadding(12, 14, 12, 14);
        who.add(new Avatar(personName, personAvatar, 42), "cell 0 0 1 2");
        who.add(UI.label(personName, Fonts.semibold(14f), Theme.TEXT), "cell 1 0");
        who.add(UI.label((reviewingLender ? "Lent you " : "Borrowed ") + itemTitle, Fonts.regular(12.5f), Theme.TEXT_SECONDARY), "cell 1 1, wmin 0");
        body.add(who, "gapbottom 20");

        body.add(UI.label(reviewingLender ? "How was borrowing from " + personName.split(" ")[0] + "?"
                : "How was lending to " + personName.split(" ")[0] + "?", Fonts.semibold(14f), Theme.TEXT), "gapbottom 10");
        JLabel word = UI.label("Tap a star to rate", Fonts.regular(13f), Theme.TEXT_MUTED);
        LLButton[] send = new LLButton[1];
        RatingStars stars = RatingStars.picker(30, value -> {
            rating = value;
            word.setText(WORDS[value]);
            word.setForeground(Theme.TEXT);
            send[0].setEnabled(true);
        });
        body.add(stars, "split 2, growx 0");
        body.add(word, "gapleft 14");

        JTextArea comment = Inputs.area(reviewingLender ? "Was the item as described? Was the handoff smooth?"
                : "Did they return it on time and in good condition?", 4);
        Inputs.limit(comment, 500);
        body.add(new FormField("Your review", "Optional", Inputs.areaScroll(comment)), "h 130!, gaptop 18");

        addButton("Cancel", LLButton.Variant.SECONDARY, () -> close(false));
        send[0] = addButton("Submit review", LLButton.Variant.PRIMARY, () -> {
            send[0].setEnabled(false);
            submitter.submit(new Data(rating, comment.getText()), () -> close(true), message -> {
                send[0].setEnabled(true);
                showError(message);
            });
        });
        send[0].setEnabled(false);
    }
}
