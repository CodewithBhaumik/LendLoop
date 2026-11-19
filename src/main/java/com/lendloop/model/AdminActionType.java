package com.lendloop.model;

/** Every kind of decision recorded in the admin audit log. */
public enum AdminActionType {
    VERIFY_STUDENT("Verified student"),
    REJECT_VERIFICATION("Rejected verification"),
    MARK_TRUSTED("Marked as trusted"),
    FLAG_ACCOUNT("Flagged account"),
    OPEN_INVESTIGATION("Opened investigation"),
    WARN("Sent warning"),
    RESTRICT_LISTINGS("Restricted listings"),
    RESTRICT_TRADING("Restricted trading"),
    SUSPEND("Suspended account"),
    RESTORE("Restored account"),
    CONFIRM_VIOLATION("Confirmed violation"),
    DISMISS_FLAG("Dismissed risk flag"),
    START_CASE_REVIEW("Started case review"),
    REQUEST_INFO("Requested information"),
    RESOLVE_COMPLAINT("Resolved complaint"),
    DISMISS_COMPLAINT("Dismissed complaint"),
    REMOVE_LISTING("Removed listing"),
    RESTORE_LISTING("Restored listing"),
    CHANGE_ROLE("Changed role");

    private final String label;

    AdminActionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
