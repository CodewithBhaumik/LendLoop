package com.lendloop.view.screens;

import com.lendloop.controller.AuthController;
import com.lendloop.model.Department;
import com.lendloop.service.AuthService;
import com.lendloop.utils.AppConfig;
import com.lendloop.view.components.FormField;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.Logo;
import com.lendloop.view.components.PasswordStrengthMeter;
import com.lendloop.view.components.SegmentedControl;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.Locale;

/** Split-screen sign-in / registration page with the LendLoop brand panel on the left. */
public class AuthView extends JPanel {

    private final AuthController controller;

    private final CardLayout forms = new CardLayout();
    /** Card stack sized to the visible form only (sign-in is much shorter than registration). */
    private final JPanel formStack = new JPanel(forms) {
        @Override
        public java.awt.Dimension getPreferredSize() {
            for (java.awt.Component c : getComponents()) {
                if (c.isVisible()) {
                    return c.getPreferredSize();
                }
            }
            return super.getPreferredSize();
        }
    };
    private final SegmentedControl tabs = new SegmentedControl("Sign in", "Create account");
    private final JLabel heading = UI.label("Welcome back", Fonts.bold(27f), Theme.TEXT);
    private final JLabel subheading = UI.label("Sign in with your college account to continue.", Fonts.regular(14f), Theme.TEXT_SECONDARY);

    // Sign-in form
    private final JTextField loginEmail = Inputs.text("you@" + AppConfig.allowedEmailDomains().get(0), "mail");
    private final JPasswordField loginPassword = Inputs.password("Your password");
    private final FormField loginEmailField = new FormField("College email", loginEmail);
    private final FormField loginPasswordField = new FormField("Password", loginPassword);
    private final LLButton loginButton = new LLButton("Sign in", LLButton.Variant.PRIMARY, LLButton.Size.LG, "arrow-right").iconTrailing();
    private final JLabel loginError = errorLabel();

    // Registration form
    private final JTextField regName = Inputs.text("e.g. Aarav Sharma", "user");
    private final JTextField regEmail = Inputs.text("firstname.lastname@" + AppConfig.allowedEmailDomains().get(0), "mail");
    private final JComboBox<Department> regDepartment = Inputs.combo();
    private final JComboBox<String> regYear = Inputs.combo("Year 1", "Year 2", "Year 3", "Year 4", "Year 5", "Year 6");
    private final JPasswordField regPassword = Inputs.password("At least 8 characters");
    private final JPasswordField regConfirm = Inputs.password("Repeat your password");
    private final PasswordStrengthMeter meter = new PasswordStrengthMeter();
    private final FormField regNameField = new FormField("Full name", regName);
    private final FormField regEmailField = new FormField("College email", "@" + AppConfig.allowedEmailDomains().get(0) + " only", regEmail);
    private final FormField regDepartmentField = new FormField("Department", regDepartment);
    private final FormField regYearField = new FormField("Year", regYear);
    private final FormField regPasswordField = new FormField("Password", regPassword);
    private final FormField regConfirmField = new FormField("Confirm password", regConfirm);
    private final LLButton registerButton = new LLButton("Create account", LLButton.Variant.PRIMARY, LLButton.Size.LG, "arrow-right").iconTrailing();
    private final JLabel registerError = errorLabel();

    private final BrandPanel brand = new BrandPanel();

    public AuthView(AuthController controller) {
        super(new MigLayout("novisualpadding, insets 0, gap 0, fill", "[46%,fill][54%,fill]", "[fill]"));
        this.controller = controller;
        setBackground(Theme.BG);
        formStack.setOpaque(false);
        add(brand);
        add(buildFormSide());
    }

    private static JLabel errorLabel() {
        JLabel l = UI.label("", Fonts.regular(13f), Theme.DANGER_TEXT);
        l.setIcon(Icons.get("circle-alert", 16, Theme.DANGER));
        l.setIconTextGap(8);
        l.setOpaque(true);
        l.setBackground(Theme.DANGER_SOFT);
        l.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 12, 10, 12));
        l.setVisible(false);
        return l;
    }

    private JComponent buildFormSide() {
        // Scrollable so the taller registration form never stretches the window on small screens
        com.lendloop.view.components.ScrollablePanel side = new com.lendloop.view.components.ScrollablePanel(
                new MigLayout("novisualpadding, insets 40, fill", "[center]", "[center]"));
        side.setOpaque(true);
        side.setBackground(Color.WHITE);

        JPanel column = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[420!,fill]"));
        column.add(heading, "gapbottom 6");
        column.add(subheading, "gapbottom 26");
        column.add(tabs, "growx 0, gapbottom 24");
        tabs.onChange(i -> switchTo(i == 0));

        formStack.add(buildLoginForm(), "login");
        formStack.add(buildRegisterForm(), "register");
        column.add(formStack);

        JLabel footer = UI.label("© 2026 LendLoop · Built for " + AppConfig.collegeName(), Fonts.regular(12f), Theme.TEXT_MUTED);
        column.add(footer, "gaptop 28, growx 0");
        side.add(column);
        javax.swing.JScrollPane scroll = UI.scroll(side);
        scroll.getViewport().setBackground(Color.WHITE);
        return scroll;
    }

    private JComponent buildLoginForm() {
        JPanel form = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        form.add(loginError, "gapbottom 16, hidemode 3");
        form.add(loginEmailField, "gapbottom 14");
        form.add(loginPasswordField, "gapbottom 22");
        loginButton.addActionListener(e -> submitLogin());
        loginEmail.addActionListener(e -> loginPassword.requestFocusInWindow());
        loginPassword.addActionListener(e -> submitLogin());
        form.add(loginButton, "h 46!");

        if (AppConfig.demoQuickLogin()) {
            JPanel divider = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 12, fillx", "[grow,fill][][grow,fill]", "[center]"));
            divider.add(UI.divider());
            divider.add(UI.label("or try a demo account", Fonts.regular(12f), Theme.TEXT_MUTED));
            divider.add(UI.divider());
            form.add(divider, "gaptop 24, gapbottom 14");
            JPanel demos = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10, fillx", "[grow,fill][grow,fill]"));
            demos.add(demoButton("Student demo", "graduation-cap", "aarav.sharma@campus.edu", "Student@123"));
            demos.add(demoButton("Admin demo", "shield-check", "admin@campus.edu", "Admin@123"));
            form.add(demos);
        }
        return form;
    }

    private LLButton demoButton(String text, String icon, String email, String password) {
        LLButton b = new LLButton(text, LLButton.Variant.SECONDARY, LLButton.Size.MD, icon);
        b.addActionListener(e -> {
            loginEmail.setText(email);
            loginPassword.setText(password);
            loginEmailField.setError(null);
            loginPasswordField.setError(null);
            loginButton.requestFocusInWindow();
        });
        return b;
    }

    private JComponent buildRegisterForm() {
        JPanel form = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 2, gap 0, fillx", "[grow,fill]12[grow,fill]"));
        form.add(registerError, "span 2, gapbottom 14, hidemode 3");
        form.add(regNameField, "span 2, gapbottom 12");
        form.add(regEmailField, "span 2, gapbottom 12");
        Inputs.placeholder(regDepartment, "Select department");
        Inputs.placeholder(regYear, "Select year");
        regYear.setSelectedIndex(-1);
        form.add(regDepartmentField, "gapbottom 12, wmin 0");
        form.add(regYearField, "gapbottom 12, wmin 0");
        form.add(regPasswordField, "span 2, gapbottom 6");
        form.add(meter, "span 2, h 18!, gapbottom 12");
        form.add(regConfirmField, "span 2, gapbottom 20");
        Inputs.onChange(regPassword, () -> meter.update(regPassword.getPassword()));
        registerButton.addActionListener(e -> submitRegistration());
        regConfirm.addActionListener(e -> submitRegistration());
        form.add(registerButton, "span 2, h 46!");
        JLabel note = UI.label("Only verified college email addresses can join LendLoop.", Fonts.regular(12f), Theme.TEXT_MUTED);
        note.setIcon(Icons.get("shield-check", 14, Theme.SUCCESS));
        note.setIconTextGap(6);
        form.add(note, "span 2, gaptop 14, growx 0");
        return form;
    }

    private void switchTo(boolean login) {
        forms.show(formStack, login ? "login" : "register");
        formStack.revalidate();
        heading.setText(login ? "Welcome back" : "Join your campus loop");
        subheading.setText(login ? "Sign in with your college account to continue."
                : "Create your account with your college email.");
        SwingUtilities.invokeLater(() -> (login ? loginEmail : regName).requestFocusInWindow());
    }

    private void submitLogin() {
        loginError.setVisible(false);
        boolean ok = true;
        if (loginEmail.getText().isBlank()) {
            loginEmailField.setError("Enter your college email.");
            ok = false;
        } else {
            loginEmailField.setError(null);
        }
        if (loginPassword.getPassword().length == 0) {
            loginPasswordField.setError("Enter your password.");
            ok = false;
        } else {
            loginPasswordField.setError(null);
        }
        if (ok) {
            controller.login(loginEmail.getText(), loginPassword.getPassword());
        }
    }

    private void submitRegistration() {
        registerError.setVisible(false);
        boolean ok = true;
        ok &= check(regNameField, com.lendloop.utils.ValidationUtil.isValidName(regName.getText().trim()), "Enter your full name.");
        ok &= check(regEmailField, com.lendloop.utils.ValidationUtil.isCollegeEmail(regEmail.getText()),
                "Use your college email (@" + AppConfig.allowedEmailDomains().get(0) + ").");
        ok &= check(regDepartmentField, regDepartment.getSelectedItem() != null, "Select a department.");
        ok &= check(regYearField, regYear.getSelectedIndex() >= 0, "Select your year.");
        String problem = com.lendloop.utils.ValidationUtil.passwordProblem(regPassword.getPassword());
        ok &= check(regPasswordField, problem == null, problem);
        ok &= check(regConfirmField, java.util.Arrays.equals(regPassword.getPassword(), regConfirm.getPassword()), "Passwords don't match.");
        if (!ok) {
            return;
        }
        Department dept = (Department) regDepartment.getSelectedItem();
        controller.register(new AuthService.Registration(regName.getText(), regEmail.getText(), regPassword.getPassword(),
                regConfirm.getPassword(), dept == null ? null : dept.getId(), regYear.getSelectedIndex() + 1));
    }

    private static boolean check(FormField field, boolean valid, String message) {
        field.setError(valid ? null : message);
        return valid;
    }

    // ---- called by the controller ---------------------------------------------------------

    public void setDepartments(List<Department> departments) {
        regDepartment.removeAllItems();
        for (Department d : departments) {
            regDepartment.addItem(d);
        }
        regDepartment.setSelectedIndex(-1);
    }

    public void setCommunityStats(int items, int students, double rating) {
        brand.setStats(items, students, rating);
    }

    public void setBusy(boolean busy) {
        loginButton.setEnabled(!busy);
        registerButton.setEnabled(!busy);
        loginButton.setText(busy ? "Signing in…" : "Sign in");
        registerButton.setText(busy ? "Creating account…" : "Create account");
    }

    public void showLoginError(String message) {
        loginError.setText(message);
        loginError.setVisible(true);
        loginPassword.setText("");
        loginPassword.requestFocusInWindow();
    }

    public void showRegisterError(String message) {
        registerError.setText(message);
        registerError.setVisible(true);
    }

    public void focusFirstField() {
        loginEmail.requestFocusInWindow();
    }

    /** Indigo brand panel with the logo, tagline, how-it-works steps and live stats. */
    private static final class BrandPanel extends JPanel {
        private final JLabel stats = UI.label(" ", Fonts.regular(13f), new Color(0xC7D2FE));

        BrandPanel() {
            super(new MigLayout("novisualpadding, insets 36 52 30 52, wrap 1, gap 0, fill", "[grow,fill]", "[]push[]push[]"));
            setOpaque(true);

            add(new Logo(36, true, true), "growx 0");

            JPanel middle = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
            JLabel eyebrow = UI.label("THE CAMPUS SHARING NETWORK", Fonts.semibold(12f), new Color(0xA5B4FC));
            middle.add(eyebrow, "gapbottom 12");
            JLabel headline = UI.label("<html>Borrow. Return.<br>Repeat.</html>", Fonts.bold(40f), Color.WHITE);
            middle.add(headline, "gapbottom 14");
            middle.add(UI.paragraph("Why buy something you need for a week? Borrow calculators, lab coats, kits and more "
                    + "from students around you, and build a reputation by lending what you own.",
                    Fonts.regular(14.5f), new Color(0xE0E7FF)), "gapbottom 26, wmax 520");
            JPanel steps = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 12, fillx", "[grow,fill,sg][grow,fill,sg][grow,fill,sg]"));
            steps.add(new StepCard("search", "1. Find it", "Browse items on campus."));
            steps.add(new StepCard("calendar-check", "2. Request it", "Pick dates to borrow."));
            steps.add(new StepCard("scan-qr-code", "3. Scan & go", "QR-verified handoffs."));
            middle.add(steps);
            middle.add(stats, "gaptop 20");
            add(middle);

            JPanel badges = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 18", "[][][]", "[center]"));
            badges.add(trust("shield-check", "Verified students"));
            badges.add(trust("star", "Two-way ratings"));
            badges.add(trust("lock", "Encrypted passwords"));
            add(badges);
        }

        private static JLabel trust(String icon, String text) {
            JLabel l = UI.label(text, Fonts.semibold(12.5f), new Color(0xE0E7FF));
            l.setIcon(Icons.get(icon, 15, new Color(0xA5B4FC)));
            l.setIconTextGap(7);
            return l;
        }

        void setStats(int items, int students, double rating) {
            stats.setText(items + " items available  ·  " + students + " students  ·  "
                    + String.format(Locale.ROOT, "%.1f", rating) + " average rating");
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            int w = getWidth();
            int h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, new Color(0x312E81), w, h, new Color(0x4F46E5)));
            g2.fillRect(0, 0, w, h);
            // Soft glow
            g2.setPaint(new RadialGradientPaint(new Point2D.Float(w * 0.85f, h * 0.15f), Math.max(w, h) * 0.6f,
                    new float[]{0f, 1f}, new Color[]{new Color(129, 140, 248, 120), new Color(129, 140, 248, 0)}));
            g2.fillRect(0, 0, w, h);
            // Dot grid
            g2.setColor(new Color(255, 255, 255, 22));
            for (int y = 24; y < h; y += 26) {
                for (int x = 24; x < w; x += 26) {
                    g2.fillOval(x, y, 2, 2);
                }
            }
            // Concentric loop rings (echo of the logo)
            g2.setStroke(new BasicStroke(1.5f));
            int cx = (int) (w * 0.98);
            int cy = (int) (h * 0.96);
            for (int i = 0; i < 5; i++) {
                int r = 120 + i * 70;
                g2.setColor(new Color(255, 255, 255, 34 - i * 6));
                g2.drawOval(cx - r, cy - r, r * 2, r * 2);
            }
            g2.dispose();
        }
    }

    /** Frosted-glass "how it works" card on the brand panel. */
    private static final class StepCard extends JPanel {
        StepCard(String icon, String title, String text) {
            super(new MigLayout("novisualpadding, insets 16, wrap 1, gap 0", "[grow,fill]"));
            setOpaque(false);
            JLabel iconLabel = new JLabel(Icons.get(icon, 20, Color.WHITE));
            add(iconLabel, "gapbottom 12");
            add(UI.label(title, Fonts.semibold(13.5f), Color.WHITE), "gapbottom 4");
            add(UI.paragraph(text, Fonts.regular(12f), new Color(0xC7D2FE)), "wmin 0");
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            g2.setColor(new Color(255, 255, 255, 26));
            g2.fill(Gfx.round(0, 0, getWidth(), getHeight(), 14));
            g2.setColor(new Color(255, 255, 255, 46));
            g2.draw(Gfx.round(0.5, 0.5, getWidth() - 1, getHeight() - 1, 14));
            g2.dispose();
        }
    }
}
