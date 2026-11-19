package com.lendloop.service;

import com.lendloop.dao.UserDao;
import com.lendloop.model.User;
import com.lendloop.utils.DateUtil;

/**
 * Who may do what. Rules are checked against fresh database values (not the copy cached in
 * the session) so that a suspension or restriction applies immediately.
 */
final class Access {

    private Access() {
    }

    /** The signed-in user, re-read from the database. */
    static User fresh(Session session, UserDao userDao) {
        int id = session.require().getId();
        User me = userDao.findById(id).orElseThrow(() -> new ServiceException("Your account could not be found."));
        if (me.isSuspended()) {
            throw new ServiceException("This account is suspended. Please contact the LendLoop admin team.");
        }
        return me;
    }

    /** Making offers, chatting about deals, buying and renting. */
    static void requireCanTrade(User me) {
        if (me.isAdmin()) {
            throw new ServiceException("Admin accounts manage the marketplace and cannot trade. Use a student account.");
        }
        if (!me.isVerifiedStudent()) {
            throw new ServiceException("Verify your college e-mail first. Verified students can make offers, chat and list items.");
        }
        if (me.isTradingRestricted()) {
            throw new ServiceException("Your trading access is restricted by the LendLoop team until "
                    + DateUtil.dateTime(me.getTradingRestrictedUntil()) + ".");
        }
    }

    /** Creating or editing listings. */
    static void requireCanList(User me) {
        requireCanTrade(me);
        if (me.isListingRestricted()) {
            throw new ServiceException("You cannot post listings until " + DateUtil.dateTime(me.getListingRestrictedUntil())
                    + " (restriction set by the LendLoop team).");
        }
    }
}
