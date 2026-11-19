package com.lendloop.model;

/** A QR code is single-use: PENDING until scanned once, then VERIFIED. */
public enum QrStatus {
    PENDING,
    VERIFIED,
    REVOKED
}
