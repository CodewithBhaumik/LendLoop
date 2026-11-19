package com.lendloop.model;

import java.time.LocalDateTime;

/**
 * One explainable risk signal for an account, with the evidence that raised it. Flags only
 * prioritise human review; an admin decides what, if anything, to do.
 */
public record RiskFlag(int id, int userId, RiskIndicator indicator, RiskIndicator.Severity severity, int points,
                       String evidence, RiskIndicator.FlagStatus status, LocalDateTime firstDetectedAt,
                       LocalDateTime lastDetectedAt, Integer reviewedBy, String reviewedByName, LocalDateTime reviewedAt) {

    /** Open and reviewed flags count towards the score; dismissed and cleared ones do not. */
    public boolean counts() {
        return status == RiskIndicator.FlagStatus.OPEN || status == RiskIndicator.FlagStatus.REVIEWED;
    }
}
