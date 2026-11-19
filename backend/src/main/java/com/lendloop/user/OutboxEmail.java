package com.lendloop.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** An e-mail produced by the app. In demo mode it is only stored here, never sent. */
@Entity
@Table(name = "email_outbox")
public class OutboxEmail {

    public enum Channel { DEMO_OUTBOX, SMTP }

    public enum Status { SENT, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String toAddress;
    private String subject;
    private String body;
    @Enumerated(EnumType.STRING)
    private Channel channel;
    @Enumerated(EnumType.STRING)
    private Status status;
    private String error;
    @Column(updatable = false)
    private LocalDateTime createdAt;

    protected OutboxEmail() {
    }

    public OutboxEmail(String toAddress, String subject, String body, Channel channel, Status status, String error) {
        this.toAddress = toAddress;
        this.subject = subject;
        this.body = body;
        this.channel = channel;
        this.status = status;
        this.error = error;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getToAddress() { return toAddress; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public Channel getChannel() { return channel; }
    public Status getStatus() { return status; }
    public String getError() { return error; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
