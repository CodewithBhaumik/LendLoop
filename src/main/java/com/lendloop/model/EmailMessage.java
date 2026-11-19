package com.lendloop.model;

import java.time.LocalDateTime;

/** An e-mail produced by the app. In demo mode it is only stored, never sent. */
public record EmailMessage(int id, String toAddress, String subject, String body, Channel channel, Status status,
                           String error, LocalDateTime createdAt) {

    /** How the message was delivered. */
    public enum Channel { DEMO_OUTBOX, SMTP }

    /** Delivery result. */
    public enum Status { SENT, FAILED }
}
