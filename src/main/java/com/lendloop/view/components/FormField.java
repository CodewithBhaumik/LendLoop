package com.lendloop.view.components;

import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import net.miginfocom.swing.MigLayout;

/**
 * A labelled form control with optional hint text and an inline error message, e.g.
 * <pre>
 *   Email address                      (hint)
 *   [ aarav.sharma@campus.edu        ]
 *   ! Use your college email address
 * </pre>
 */
public class FormField extends JPanel {

    private final JComponent input;
    private final JLabel error;

    public FormField(String label, JComponent input) {
        this(label, null, input);
    }

    public FormField(String label, String hint, JComponent input) {
        super(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1, fillx", "[grow,fill]"));
        setOpaque(false);
        this.input = input;

        JPanel header = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[]push[]"));
        header.add(UI.label(label, Fonts.semibold(12.5f), Theme.TEXT));
        if (hint != null) {
            header.add(UI.label(hint, Fonts.regular(12f), Theme.TEXT_MUTED));
        }
        add(header, "gapbottom 6");
        add(input, input instanceof JScrollPane ? "growx" : "growx, h " + Inputs.HEIGHT + "!");

        error = UI.label(" ", Fonts.regular(12f), Theme.DANGER_TEXT);
        error.setIcon(Icons.get("circle-alert", 13, Theme.DANGER));
        error.setIconTextGap(5);
        error.setVisible(false);
        add(error, "gaptop 5");
    }

    public JComponent getInput() {
        return input;
    }

    /** Shows the message under the control (and a red outline); null clears it. */
    public void setError(String message) {
        boolean show = message != null && !message.isBlank();
        error.setText(show ? message : " ");
        error.setVisible(show);
        Inputs.setError(input, show);
        revalidate();
        repaint();
    }

    public boolean hasError() {
        return error.isVisible();
    }
}
