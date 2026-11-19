package com.lendloop.trust;

import com.lendloop.complaint.Complaint;
import com.lendloop.listing.Listing;
import com.lendloop.user.User;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Records administrative decisions. Every admin action in the app goes through here. */
@Component
public class AuditLog {

    private final AdminActionRepository actions;

    public AuditLog(AdminActionRepository actions) {
        this.actions = actions;
    }

    @Transactional
    public void record(User admin, User target, Listing listing, Complaint complaint, AdminAction.Type action, String reason,
                       String details) {
        actions.save(new AdminAction(admin, target, listing, complaint, action, reason, details));
    }

    /** Admin decisions must always come with a written reason. */
    public static String requireReason(String reason, String message) {
        String text = reason == null ? null : reason.trim();
        if (text == null || text.length() < 10) {
            throw com.lendloop.common.ApiException.badRequest(message);
        }
        if (text.length() > 500) {
            throw com.lendloop.common.ApiException.badRequest("Keep it under 500 characters.");
        }
        return text;
    }
}
