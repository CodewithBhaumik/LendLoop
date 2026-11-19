package com.lendloop.controller;

import com.lendloop.database.DataAccessException;
import com.lendloop.service.ServiceException;
import com.lendloop.view.components.Toast;

/** Turns exceptions into messages that are safe and helpful to show to users. */
public final class Errors {

    private Errors() {
    }

    public static String message(Throwable t) {
        if (t instanceof ServiceException) {
            return t.getMessage();
        }
        if (t instanceof DataAccessException) {
            return "We couldn't reach the database. Check that MySQL is running and try again.";
        }
        return "Something unexpected happened. Please try again.";
    }

    /** Shows the error as a toast; technical details go to the console log only. */
    public static void toast(Throwable t) {
        if (t instanceof ServiceException) {
            Toast.warning(t.getMessage());
            return;
        }
        log(t);
        Toast.error(message(t));
    }

    public static void log(Throwable t) {
        if (!(t instanceof ServiceException)) {
            System.err.println("[LendLoop] " + t);
            t.printStackTrace();
        }
    }
}
