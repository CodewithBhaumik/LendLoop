package com.lendloop.model;

import java.time.LocalDateTime;

/** A LendLoop account: a student (identified by college roll number) or an administrator. */
public class User {

    private int id;
    private String rollNumber;
    private String fullName;
    private String email;
    /** Only populated for authentication; never displayed. */
    private String passwordHash;
    private String phone;
    private Integer departmentId;
    private String departmentCode;
    private String departmentName;
    private Integer yearOfStudy;
    private Integer hostelLocationId;
    private String hostelName;
    private String bio;
    private String avatarPath;
    private Role role = Role.STUDENT;
    private UserStatus status = UserStatus.ACTIVE;
    private TrustCategory trustCategory = TrustCategory.NORMAL;
    private boolean emailVerified;
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;
    private LocalDateTime listingRestrictedUntil;
    private LocalDateTime tradingRestrictedUntil;
    private boolean demo;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;

    // Aggregates filled by admin / profile queries
    private double avgRating;
    private int reviewCount;
    private int itemCount;
    private int dealCount;
    private int riskScore;
    private int openComplaints;

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isSuspended() {
        return status == UserStatus.SUSPENDED;
    }

    /** Verified students (college e-mail confirmed by OTP or manually by an admin). */
    public boolean isVerifiedStudent() {
        return verificationStatus == VerificationStatus.VERIFIED;
    }

    public boolean isListingRestricted() {
        return listingRestrictedUntil != null && listingRestrictedUntil.isAfter(LocalDateTime.now());
    }

    public boolean isTradingRestricted() {
        return tradingRestrictedUntil != null && tradingRestrictedUntil.isAfter(LocalDateTime.now());
    }

    public String getFirstName() {
        if (fullName == null || fullName.isBlank()) {
            return "";
        }
        return fullName.trim().split("\\s+")[0];
    }

    public String getInitials() {
        return initialsOf(fullName);
    }

    public static String initialsOf(String name) {
        if (name == null || name.isBlank()) {
            return "?";
        }
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase();
    }

    /** Short line such as "CSE · Year 3". */
    public String getAcademicLine() {
        StringBuilder sb = new StringBuilder();
        if (departmentCode != null) {
            sb.append(departmentCode);
        }
        if (yearOfStudy != null) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append("Year ").append(yearOfStudy);
        }
        if (sb.length() == 0) {
            return isAdmin() ? "Administrator" : "Student";
        }
        return sb.toString();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public void setRollNumber(String rollNumber) {
        this.rollNumber = rollNumber;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Integer getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Integer departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartmentCode() {
        return departmentCode;
    }

    public void setDepartmentCode(String departmentCode) {
        this.departmentCode = departmentCode;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public Integer getYearOfStudy() {
        return yearOfStudy;
    }

    public void setYearOfStudy(Integer yearOfStudy) {
        this.yearOfStudy = yearOfStudy;
    }

    public Integer getHostelLocationId() {
        return hostelLocationId;
    }

    public void setHostelLocationId(Integer hostelLocationId) {
        this.hostelLocationId = hostelLocationId;
    }

    public String getHostelName() {
        return hostelName;
    }

    public void setHostelName(String hostelName) {
        this.hostelName = hostelName;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getAvatarPath() {
        return avatarPath;
    }

    public void setAvatarPath(String avatarPath) {
        this.avatarPath = avatarPath;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public void setStatus(UserStatus status) {
        this.status = status;
    }

    public TrustCategory getTrustCategory() {
        return trustCategory;
    }

    public void setTrustCategory(TrustCategory trustCategory) {
        this.trustCategory = trustCategory;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(VerificationStatus verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public LocalDateTime getListingRestrictedUntil() {
        return listingRestrictedUntil;
    }

    public void setListingRestrictedUntil(LocalDateTime listingRestrictedUntil) {
        this.listingRestrictedUntil = listingRestrictedUntil;
    }

    public LocalDateTime getTradingRestrictedUntil() {
        return tradingRestrictedUntil;
    }

    public void setTradingRestrictedUntil(LocalDateTime tradingRestrictedUntil) {
        this.tradingRestrictedUntil = tradingRestrictedUntil;
    }

    public boolean isDemo() {
        return demo;
    }

    public void setDemo(boolean demo) {
        this.demo = demo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(LocalDateTime lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public double getAvgRating() {
        return avgRating;
    }

    public void setAvgRating(double avgRating) {
        this.avgRating = avgRating;
    }

    public int getReviewCount() {
        return reviewCount;
    }

    public void setReviewCount(int reviewCount) {
        this.reviewCount = reviewCount;
    }

    public int getItemCount() {
        return itemCount;
    }

    public void setItemCount(int itemCount) {
        this.itemCount = itemCount;
    }

    public int getDealCount() {
        return dealCount;
    }

    public void setDealCount(int dealCount) {
        this.dealCount = dealCount;
    }

    public int getRiskScore() {
        return riskScore;
    }

    public void setRiskScore(int riskScore) {
        this.riskScore = riskScore;
    }

    public int getOpenComplaints() {
        return openComplaints;
    }

    public void setOpenComplaints(int openComplaints) {
        this.openComplaints = openComplaints;
    }
}
