package com.lendloop.model;

import java.time.LocalDateTime;

/** One entry of the append-only admin audit log. */
public record AdminAction(int id, int adminId, String adminName, Integer targetUserId, String targetName,
                          Integer itemId, String itemTitle, Integer complaintId, AdminActionType action,
                          String reason, String details, LocalDateTime createdAt) {
}
