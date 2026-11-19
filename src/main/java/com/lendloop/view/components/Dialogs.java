package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;

import javax.swing.JTextArea;
import java.awt.Component;

/** Ready-made confirmation and input dialogs. */
public final class Dialogs {

    private Dialogs() {
    }

    /** Asks a yes/no question; returns true when the user confirms. */
    public static boolean confirm(Component parent, String title, String message, String confirmText, boolean danger) {
        ModalDialog dialog = new ModalDialog(parent, title, null, 440) {
            {
                body.add(UI.paragraph(message, Fonts.regular(13.5f), Theme.TEXT_SECONDARY), "w 380!");
                addButton("Cancel", LLButton.Variant.SECONDARY, () -> close(false));
                LLButton ok = addButton(confirmText, danger ? LLButton.Variant.DANGER : LLButton.Variant.PRIMARY, () -> close(true));
                setDefault(ok);
            }
        };
        return dialog.open();
    }

    /**
     * Asks for a short text (e.g. a reason). Returns the text, an empty string when an
     * optional answer was left blank, or null when cancelled.
     */
    public static String prompt(Component parent, String title, String message, String fieldLabel, String placeholder,
                                String confirmText, boolean required, boolean danger, int maxLength) {
        String[] result = {null};
        ModalDialog dialog = new ModalDialog(parent, title, null, 460) {
            {
                if (message != null) {
                    body.add(UI.paragraph(message, Fonts.regular(13.5f), Theme.TEXT_SECONDARY), "w 400!, gapbottom 16");
                }
                JTextArea area = Inputs.area(placeholder, 3);
                Inputs.limit(area, maxLength);
                FormField field = new FormField(fieldLabel, required ? null : "Optional", Inputs.areaScroll(area));
                body.add(field, "h 120!");
                addButton("Cancel", LLButton.Variant.SECONDARY, () -> close(false));
                addButton(confirmText, danger ? LLButton.Variant.DANGER : LLButton.Variant.PRIMARY, () -> {
                    String text = area.getText().trim();
                    if (required && text.length() < 3) {
                        field.setError("Please add a short note.");
                        return;
                    }
                    result[0] = text;
                    close(true);
                });
            }
        };
        return dialog.open() ? result[0] : null;
    }
}
