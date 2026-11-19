package com.lendloop.controller;

import java.awt.Component;

/** Lets controllers move between screens without knowing how the window is built. */
public interface Navigator {

    void go(Route route, Object parameter);

    default void go(Route route) {
        go(route, null);
    }

    /** Returns to the previous screen (or the home screen). */
    void back();

    /** Refreshes sidebar and top-bar counters after something changed. */
    void refreshBadges();

    void signOut();

    /** Parent component for dialogs. */
    Component window();
}
