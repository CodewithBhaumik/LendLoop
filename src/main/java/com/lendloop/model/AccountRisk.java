package com.lendloop.model;

import java.util.List;

/**
 * Trust & Safety summary of one account: the explainable flags, the resulting review
 * priority score and the history an admin needs before deciding anything.
 *
 * @param score           sum of the points of open/reviewed flags, capped at 100
 * @param complaints      complaints filed against the account (dismissed ones excluded)
 * @param failedDeals     deals the account cancelled after agreeing, plus disputed payments
 * @param lastAction      most recent admin decision about the account, or null
 */
public record AccountRisk(User user, int score, int complaints, int failedDeals, List<RiskFlag> flags,
                          AdminAction lastAction) {

    /** Review priority derived from the score. It is a queue order, not a verdict. */
    public enum Priority {
        NONE("No signals"),
        LOW("Low"),
        ELEVATED("Elevated"),
        HIGH("High");

        private final String label;

        Priority(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public Priority priority() {
        return priorityOf(score);
    }

    public static Priority priorityOf(int score) {
        if (score <= 0) {
            return Priority.NONE;
        }
        if (score < 25) {
            return Priority.LOW;
        }
        if (score < 50) {
            return Priority.ELEVATED;
        }
        return Priority.HIGH;
    }

    /** Short list of reasons, e.g. "Multiple complaints, Details shared with other accounts". */
    public String reasons() {
        StringBuilder sb = new StringBuilder();
        for (RiskFlag f : flags) {
            if (!f.counts()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(f.indicator().getLabel());
        }
        return sb.length() == 0 ? "-" : sb.toString();
    }
}
