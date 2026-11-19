package com.lendloop.model;

import java.time.LocalDateTime;

/** A photo/screenshot and/or written statement attached to a complaint. */
public record DisputeEvidence(int id, int complaintId, int uploadedBy, String uploaderName, String filePath,
                              String statement, LocalDateTime createdAt) {

    public boolean hasImage() {
        return filePath != null && !filePath.isBlank();
    }
}
