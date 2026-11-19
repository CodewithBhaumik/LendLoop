package com.lendloop.devtools;

import com.lendloop.controller.MainController;
import com.lendloop.controller.Route;
import com.lendloop.model.User;
import com.lendloop.service.AppContext;
import com.lendloop.view.MainFrame;
import com.lendloop.view.theme.Theme;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Development tool (not used at runtime): signs in as the demo users, opens every screen
 * and saves a PNG of each into {@code docs/screenshots}. The window is rendered off-screen.
 *
 * <p>Run with: {@code mvn -q compile exec:java -Dexec.mainClass=com.lendloop.devtools.ScreenshotTool}</p>
 */
public final class ScreenshotTool {

    private static MainFrame frame;
    private static MainController controller;
    private static File out;

    private ScreenshotTool() {
    }

    public static void main(String[] args) throws Exception {
        out = new File(args.length > 0 ? args[0] : "docs/screenshots");
        if (!out.isDirectory() && !out.mkdirs()) {
            throw new IllegalStateException("Cannot create " + out);
        }
        int width = args.length > 1 ? Integer.parseInt(args[1]) : 1440;
        int height = args.length > 2 ? Integer.parseInt(args[2]) : 900;
        String only = args.length > 3 ? args[3] : "all";

        SwingUtilities.invokeAndWait(Theme::install);
        AppContext student = new AppContext();
        SwingUtilities.invokeAndWait(() -> {
            frame = new MainFrame();
            frame.setSize(width, height);
            frame.addNotify();
            controller = new MainController(student, frame);
            controller.showSignIn();
        });
        pause(1800);
        shot("01-sign-in");

        if (only.equals("all") || only.equals("student")) {
            User aarav = student.auth().login("aarav.sharma@campus.edu", "Student@123".toCharArray());
            SwingUtilities.invokeAndWait(() -> controller.enterApp(aarav));
            pause(2600);
            shot("02-dashboard");
            go(Route.EXPLORE, null, "03-explore");
            go(Route.ITEM_DETAILS, 7, "04-item-details");
            go(Route.BORROWINGS, null, "05-my-borrowings");
            go(Route.BORROWINGS, "overdue", "05b-borrowings-overdue");
            go(Route.LISTINGS, "requests", "06-listing-requests");
            go(Route.LISTINGS, null, "06b-my-listings");
            go(Route.ADD_ITEM, null, "07-add-item");
            go(Route.QR, null, "08-qr-handoff");
            go(Route.NOTIFICATIONS, null, "09-notifications");
            go(Route.PROFILE, null, "10-profile");
        }

        if (only.equals("all") || only.equals("dialogs")) {
            shootDialogs(student);
        }

        if (only.equals("all") || only.equals("admin")) {
            AppContext admin = new AppContext();
            SwingUtilities.invokeAndWait(() -> controller = new MainController(admin, frame));
            User meera = admin.auth().login("admin@campus.edu", "Admin@123".toCharArray());
            SwingUtilities.invokeAndWait(() -> controller.enterApp(meera));
            pause(2800);
            shot("11-admin-overview");
            go(Route.ADMIN_USERS, null, "12-admin-users");
            go(Route.ADMIN_LISTINGS, null, "13-admin-listings");
            go(Route.ADMIN_TRANSACTIONS, null, "14-admin-transactions");
            go(Route.ADMIN_REPORTS, null, "15-admin-reports");
        }
        System.exit(0);
    }

    /** Renders each dialog off-screen on a dimmed background. */
    private static void shootDialogs(AppContext ctx) throws Exception {
        if (!ctx.session().isActive()) {
            ctx.auth().login("aarav.sharma@campus.edu", "Student@123".toCharArray());
        }
        com.lendloop.model.Loan loan = ctx.borrowing().getLoan(3);
        com.lendloop.model.QrVerification code = ctx.qr().currentCode(3).orElseThrow();
        java.awt.image.BufferedImage qr = ctx.qr().render(code, 600);
        java.util.List<com.lendloop.model.Department> departments = ctx.users().departments();
        com.lendloop.model.User me = ctx.session().current();
        dialog("16-dialog-qr-code", () -> new com.lendloop.view.dialogs.QrCodeDialog(frame, loan, code, qr, f -> { }));
        dialog("17-dialog-review", () -> new com.lendloop.view.dialogs.ReviewDialog(frame, "Diya Kapoor", null, true,
                "Atomic Habits - James Clear", (d, ok, err) -> { }));
        dialog("18-dialog-report", () -> new com.lendloop.view.dialogs.ReportDialog(frame, "Kabir Singh (HDMI 2.1 Cable)",
                com.lendloop.model.ReportReason.values(), (d, ok, err) -> { }));
        dialog("19-dialog-edit-profile", () -> new com.lendloop.view.dialogs.EditProfileDialog(frame, me, departments, (d, ok, err) -> { }));
        dialog("20-dialog-change-password", () -> new com.lendloop.view.dialogs.ChangePasswordDialog(frame, (d, ok, err) -> { }));
        dialog("21-dialog-camera", () -> new com.lendloop.view.dialogs.CameraScanDialog(frame));
    }

    private static void dialog(String name, java.util.function.Supplier<javax.swing.JDialog> factory) throws Exception {
        BufferedImage[] image = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            javax.swing.JDialog d = factory.get();
            d.pack();
            d.getRootPane().validate();
            double scale = frame.getGraphicsConfiguration().getDefaultTransform().getScaleX();
            int w = d.getWidth() + 80;
            int h = d.getHeight() + 80;
            BufferedImage img = new BufferedImage((int) Math.ceil(w * scale), (int) Math.ceil(h * scale), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.scale(scale, scale);
            g.setColor(new java.awt.Color(0x8D919C));
            g.fillRect(0, 0, w, h);
            Object desktopHints = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
            if (desktopHints instanceof java.util.Map<?, ?>) {
                g.addRenderingHints((java.util.Map<?, ?>) desktopHints);
            }
            g.translate(40, 40);
            d.getContentPane().paint(g);
            g.dispose();
            d.dispose();
            image[0] = img;
        });
        ImageIO.write(image[0], "png", new File(out, name + ".png"));
        System.out.println("saved " + name + ".png");
    }

    private static void go(Route route, Object parameter, String name) throws Exception {
        SwingUtilities.invokeAndWait(() -> controller.go(route, parameter));
        pause(1900);
        shot(name);
    }

    private static void pause(long ms) throws InterruptedException {
        Thread.sleep(ms);
    }

    private static void shot(String name) throws Exception {
        BufferedImage[] image = new BufferedImage[1];
        // Off-screen components are not re-validated automatically: validate, let resize events run, validate again
        SwingUtilities.invokeAndWait(() -> frame.getRootPane().validate());
        pause(150);
        SwingUtilities.invokeAndWait(() -> {
            frame.getRootPane().validate();
            int w = frame.getLayeredPane().getWidth();
            int h = frame.getLayeredPane().getHeight();
            // Render at the display's scale: Swing measures text for that scale, so a 1x render would clip text
            double scale = frame.getGraphicsConfiguration().getDefaultTransform().getScaleX();
            BufferedImage img = new BufferedImage((int) Math.ceil(w * scale), (int) Math.ceil(h * scale), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.scale(scale, scale);
            // Use the same text rendering hints Swing uses on screen so measurements match
            Object desktopHints = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
            if (desktopHints instanceof java.util.Map<?, ?>) {
                g.addRenderingHints((java.util.Map<?, ?>) desktopHints);
            } else {
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            }
            frame.getLayeredPane().paint(g);
            g.dispose();
            image[0] = img;
        });
        ImageIO.write(image[0], "png", new File(out, name + ".png"));
        System.out.println("saved " + name + ".png");
    }
}
