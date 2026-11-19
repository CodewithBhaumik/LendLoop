package com.lendloop.user;

import com.lendloop.common.Refs;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Request and response bodies of the account endpoints. */
public final class UserDtos {

    private UserDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Enter your full name.") @Size(max = 100) String fullName,
            @NotBlank(message = "Enter your roll number.") String rollNumber,
            @NotBlank(message = "Enter your college e-mail.") @Email(message = "Enter a valid e-mail address.") String email,
            @NotBlank(message = "Enter a contact number.") String phone,
            @NotNull(message = "Select your department.") Long departmentId,
            @NotNull(message = "Select your academic year.") @Min(1) @Max(6) Integer yearOfStudy,
            Long hostelId,
            @NotBlank(message = "Choose a password.") @Size(min = 8, max = 64, message = "Use 8 to 64 characters.") String password) {
    }

    public record LoginRequest(@NotBlank(message = "Enter your college e-mail or roll number.") String login,
                               @NotBlank(message = "Enter your password.") String password) {
    }

    public record CodeRequest(@NotBlank(message = "Enter the 6-digit code.") String code) {
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 64, message = "Use 8 to 64 characters.") String newPassword) {
    }

    public record ProfileRequest(@NotBlank(message = "Enter your full name.") @Size(max = 100) String fullName,
                                 Long departmentId, @Min(1) @Max(6) Integer yearOfStudy, String phone, Long hostelId,
                                 @Size(max = 300, message = "Keep your bio under 300 characters.") String bio) {
    }

    /** The signed-in user's own account (includes private details). */
    public record Me(Long id, String fullName, String email, String rollNumber, String phone, Long departmentId,
                     String departmentName, Integer yearOfStudy, Long hostelId, String hostelName, String bio, String avatarUrl,
                     String role, String status, String verificationStatus, String trustCategory,
                     LocalDateTime listingRestrictedUntil, LocalDateTime tradingRestrictedUntil, boolean demo,
                     LocalDateTime createdAt) {
        public static Me of(User u) {
            return new Me(u.getId(), u.getFullName(), u.getEmail(), u.getRollNumber(), u.getPhone(),
                    u.getDepartment() == null ? null : u.getDepartment().getId(),
                    u.getDepartment() == null ? null : u.getDepartment().getName(), u.getYearOfStudy(),
                    u.getHostel() == null ? null : u.getHostel().getId(), u.getHostel() == null ? null : u.getHostel().getName(),
                    u.getBio(), Refs.imageUrl(u.getAvatarPath()), u.getRole().name(), u.getStatus().name(),
                    u.getVerificationStatus().name(), u.getTrustCategory().name(),
                    u.isListingRestricted() ? u.getListingRestrictedUntil() : null,
                    u.isTradingRestricted() ? u.getTradingRestrictedUntil() : null, u.isDemo(), u.getCreatedAt());
        }
    }

    public record AuthResponse(String token, Me user, VerificationService.Dispatch verification) {
    }

    /** Personal dashboard / profile numbers. */
    public record Stats(long activeListings, long dealsAsOwner, long dealsAsCustomer, long itemsWithMe, long itemsLentOut,
                       long overdueWithMe, long offersToAnswer, long offersWaiting, long awaitingHandoff, long depositsToSettle,
                       BigDecimal amountDue, BigDecimal earned, BigDecimal spent, long savedItems, long unreadMessages,
                       double avgRating, long reviewCount, double ownerRating, double customerRating,
                       long returnsCompleted, long returnsOnTime) {

        /** Share of returns made on time; 100 when nothing was returned yet. */
        public int getReliabilityPercent() {
            return returnsCompleted == 0 ? 100 : (int) Math.round(returnsOnTime * 100.0 / returnsCompleted);
        }

        public long getCompletedDeals() {
            return dealsAsOwner + dealsAsCustomer;
        }
    }

    public record OutboxMessage(Long id, String subject, String body, String channel, LocalDateTime createdAt) {
        public static OutboxMessage of(OutboxEmail e) {
            return new OutboxMessage(e.getId(), e.getSubject(), e.getBody(), e.getChannel().name(), e.getCreatedAt());
        }
    }
}
