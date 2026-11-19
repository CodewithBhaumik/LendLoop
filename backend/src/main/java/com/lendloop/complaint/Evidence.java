package com.lendloop.complaint;

import com.lendloop.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A photo/screenshot and/or written statement attached to a complaint. */
@Entity
@Table(name = "complaint_evidence")
public class Evidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id")
    private Complaint complaint;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by")
    private User uploadedBy;
    private String filePath;
    private String statement;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Evidence() {
    }

    public Evidence(Complaint complaint, User uploadedBy, String filePath, String statement) {
        this.complaint = complaint;
        this.uploadedBy = uploadedBy;
        this.filePath = filePath;
        this.statement = statement;
    }

    public Long getId() { return id; }
    public Complaint getComplaint() { return complaint; }
    public User getUploadedBy() { return uploadedBy; }
    public String getFilePath() { return filePath; }
    public String getStatement() { return statement; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
