package com.lendloop.service;

import com.lendloop.model.User;

/**
 * Holds the signed-in user for the lifetime of the login. Services ask the session who
 * is calling, so authorization decisions are made in the service layer and cannot be
 * bypassed from the UI.
 */
public class Session {

    private volatile User currentUser;

    public void start(User user) {
        this.currentUser = user;
    }

    public void end() {
        this.currentUser = null;
    }

    public boolean isActive() {
        return currentUser != null;
    }

    public User current() {
        return currentUser;
    }

    /** The current user, or an exception when nobody is signed in. */
    public User require() {
        User user = currentUser;
        if (user == null) {
            throw new ServiceException("Your session has ended. Please sign in again.");
        }
        return user;
    }

    public User requireAdmin() {
        User user = require();
        if (!user.isAdmin()) {
            throw new ServiceException("This action needs administrator rights.");
        }
        return user;
    }

    /** Replaces the cached profile after the user edits it. */
    public void refresh(User updated) {
        if (currentUser != null && updated != null && updated.getId() == currentUser.getId()) {
            this.currentUser = updated;
        }
    }
}
