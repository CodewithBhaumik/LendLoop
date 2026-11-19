package com.lendloop;

import com.lendloop.controller.MainController;
import com.lendloop.database.Database;
import com.lendloop.service.AppContext;
import com.lendloop.view.MainFrame;
import com.lendloop.view.theme.Theme;

import javax.swing.SwingUtilities;

/**
 * LendLoop - Borrow. Return. Repeat.
 *
 * <p>Entry point: installs the look and feel, creates the services and the main window,
 * then lets {@link MainController} check the database and show the sign-in screen.</p>
 */
public final class LendLoopApp {

    private LendLoopApp() {
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("sun.java2d.uiScale.enabled", "true");
        Runtime.getRuntime().addShutdownHook(new Thread(Database::shutdown, "lendloop-shutdown"));

        SwingUtilities.invokeLater(() -> {
            Theme.install();
            AppContext context = new AppContext();
            MainFrame frame = new MainFrame();
            MainController controller = new MainController(context, frame);
            frame.setVisible(true);
            controller.startup();
        });
    }
}
