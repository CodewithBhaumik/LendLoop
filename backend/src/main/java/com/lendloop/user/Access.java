package com.lendloop.user;

import com.lendloop.common.ApiException;
import com.lendloop.common.Format;

/** Who may trade and list. Checked by the services before every marketplace action. */
public final class Access {

    private Access() {
    }

    /** Making offers, accepting them, buying and renting. */
    public static void requireCanTrade(User me) {
        if (me.isAdmin()) {
            throw ApiException.forbidden("Admin accounts manage the marketplace and cannot trade. Use a student account.");
        }
        if (me.isSuspended()) {
            throw ApiException.forbidden("This account is suspended.");
        }
        if (!me.isVerified()) {
            throw ApiException.forbidden("Verify your college e-mail first. Verified students can make offers, chat and list items.");
        }
        if (me.isTradingRestricted()) {
            throw ApiException.forbidden("Your trading access is restricted by the LendLoop team until "
                    + Format.dateTime(me.getTradingRestrictedUntil()) + ".");
        }
    }

    /** Creating, editing and resuming listings. */
    public static void requireCanList(User me) {
        requireCanTrade(me);
        if (me.isListingRestricted()) {
            throw ApiException.forbidden("You cannot post listings until " + Format.dateTime(me.getListingRestrictedUntil())
                    + " (restriction set by the LendLoop team).");
        }
    }
}
