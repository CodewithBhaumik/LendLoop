package com.lendloop.model;

import java.time.LocalDateTime;

/** A chat message inside a negotiation. */
public class ChatMessage {

    private int id;
    private int negotiationId;
    private int senderId;
    private String senderName;
    private String body;
    private LocalDateTime createdAt;
    private LocalDateTime readAt;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getNegotiationId() {
        return negotiationId;
    }

    public void setNegotiationId(int negotiationId) {
        this.negotiationId = negotiationId;
    }

    public int getSenderId() {
        return senderId;
    }

    public void setSenderId(int senderId) {
        this.senderId = senderId;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }
}
