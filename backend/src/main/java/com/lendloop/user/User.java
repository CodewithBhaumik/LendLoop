package com.lendloop.user;

import com.lendloop.catalog.CampusLocation;
import com.lendloop.catalog.Department;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A LendLoop account: a student (identified by college roll number) or an administrator. */
@Entity
@Table(name = "users")
public class User {

    public enum Role { STUDENT, ADMIN }

    public enum Status { ACTIVE, SUSPENDED }

    /** Changed only by admins; risk scores never set it automatically. */
    public enum TrustCategory { TRUSTED, NORMAL, FLAGGED, UNDER_INVESTIGATION, CONFIRMED_VIOLATION }

    public enum Verification { PENDING, VERIFIED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String rollNumber;
    private String fullName;
    private String email;
    private String passwordHash;
    private String phone;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;
    private Integer yearOfStudy;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hostel_id")
    private CampusLocation hostel;
    private String bio;
    private String avatarPath;
    @Enumerated(EnumType.STRING)
    private Role role = Role.STUDENT;
    @Enumerated(EnumType.STRING)
    private Status status = Status.ACTIVE;
    @Enumerated(EnumType.STRING)
    private TrustCategory trustCategory = TrustCategory.NORMAL;
    @Enumerated(EnumType.STRING)
    private Verification verificationStatus = Verification.PENDING;
    private LocalDateTime listingRestrictedUntil;
    private LocalDateTime tradingRestrictedUntil;
    private boolean demo;
    @Column(updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isSuspended() {
        return status == Status.SUSPENDED;
    }

    public boolean isVerified() {
        return verificationStatus == Verification.VERIFIED;
    }

    public boolean isListingRestricted() {
        return listingRestrictedUntil != null && listingRestrictedUntil.isAfter(LocalDateTime.now());
    }

    public boolean isTradingRestricted() {
        return tradingRestrictedUntil != null && tradingRestrictedUntil.isAfter(LocalDateTime.now());
    }

    public String getFirstName() {
        return fullName == null ? "" : fullName.trim().split("\\s+")[0];
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRollNumber() { return rollNumber; }
    public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public Department getDepartment() { return department; }
    public void setDepartment(Department department) { this.department = department; }
    public Integer getYearOfStudy() { return yearOfStudy; }
    public void setYearOfStudy(Integer yearOfStudy) { this.yearOfStudy = yearOfStudy; }
    public CampusLocation getHostel() { return hostel; }
    public void setHostel(CampusLocation hostel) { this.hostel = hostel; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getAvatarPath() { return avatarPath; }
    public void setAvatarPath(String avatarPath) { this.avatarPath = avatarPath; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public TrustCategory getTrustCategory() { return trustCategory; }
    public void setTrustCategory(TrustCategory trustCategory) { this.trustCategory = trustCategory; }
    public Verification getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(Verification verificationStatus) { this.verificationStatus = verificationStatus; }
    public LocalDateTime getListingRestrictedUntil() { return listingRestrictedUntil; }
    public void setListingRestrictedUntil(LocalDateTime t) { this.listingRestrictedUntil = t; }
    public LocalDateTime getTradingRestrictedUntil() { return tradingRestrictedUntil; }
    public void setTradingRestrictedUntil(LocalDateTime t) { this.tradingRestrictedUntil = t; }
    public boolean isDemo() { return demo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(LocalDateTime lastLoginAt) { this.lastLoginAt = lastLoginAt; }
}
