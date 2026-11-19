package com.lendloop.user;

import com.lendloop.catalog.CampusLocationRepository;
import com.lendloop.catalog.DepartmentRepository;
import com.lendloop.common.ApiException;
import com.lendloop.common.FileStorageService;
import com.lendloop.common.Refs;
import com.lendloop.listing.ListingDtos;
import com.lendloop.listing.ListingService;
import com.lendloop.review.ReviewService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/** Profiles, public seller pages and personal statistics. */
@Service
public class UserService {

    /** A student's public page. Contact details are never included. */
    public record PublicProfile(Refs.PersonRef person, String department, Integer yearOfStudy, String hostel, String bio,
                                boolean trusted, LocalDateTime memberSince, double rating, long reviewCount, long completedDeals,
                                int onTimeReturnPercent, List<ReviewService.ReviewDto> reviews, List<ListingDtos.Card> listings) {
    }

    private final UserRepository users;
    private final DepartmentRepository departments;
    private final CampusLocationRepository locations;
    private final FileStorageService files;
    private final UserStatsQuery statsQuery;
    private final ReviewService reviews;
    private final ListingService listings;
    private final MailService mail;

    public UserService(UserRepository users, DepartmentRepository departments, CampusLocationRepository locations,
                       FileStorageService files, UserStatsQuery statsQuery, ReviewService reviews, ListingService listings,
                       MailService mail) {
        this.users = users;
        this.departments = departments;
        this.locations = locations;
        this.files = files;
        this.statsQuery = statsQuery;
        this.reviews = reviews;
        this.listings = listings;
        this.mail = mail;
    }

    @Transactional(readOnly = true)
    public UserDtos.Me me(User me) {
        return UserDtos.Me.of(users.findById(me.getId()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public UserDtos.Stats stats(User me) {
        return statsQuery.forUser(me.getId());
    }

    @Transactional
    public UserDtos.Me updateProfile(User me, UserDtos.ProfileRequest r) {
        User user = users.findById(me.getId()).orElseThrow();
        String name = r.fullName().trim().replaceAll("\\s+", " ");
        if (!name.matches("^[\\p{L}][\\p{L} .'-]{1,99}$")) {
            throw ApiException.badRequest("Enter a valid full name.");
        }
        String phone = r.phone() == null || r.phone().isBlank() ? null : r.phone().trim();
        if ((phone == null && !user.isAdmin()) || (phone != null && !phone.matches("^\\+?[0-9 ()-]{7,20}$"))) {
            throw ApiException.badRequest("Enter a valid contact number, e.g. +91 98765 43210.");
        }
        if (!user.isAdmin() && r.yearOfStudy() == null) {
            throw ApiException.badRequest("Select your academic year.");
        }
        user.setFullName(name);
        user.setPhone(phone);
        user.setYearOfStudy(r.yearOfStudy());
        user.setDepartment(r.departmentId() == null ? null : departments.findById(r.departmentId()).orElse(null));
        user.setHostel(r.hostelId() == null ? null : locations.findById(r.hostelId()).orElse(null));
        user.setBio(r.bio() == null || r.bio().isBlank() ? null : r.bio().trim());
        return UserDtos.Me.of(user);
    }

    @Transactional
    public UserDtos.Me updateAvatar(User me, MultipartFile image) {
        User user = users.findById(me.getId()).orElseThrow();
        user.setAvatarPath(files.store(image, FileStorageService.Folder.PUBLIC));
        return UserDtos.Me.of(user);
    }

    @Transactional
    public UserDtos.Me removeAvatar(User me) {
        User user = users.findById(me.getId()).orElseThrow();
        user.setAvatarPath(null);
        return UserDtos.Me.of(user);
    }

    @Transactional(readOnly = true)
    public PublicProfile publicProfile(User viewer, Long userId) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("This user could not be found."));
        if ((u.isSuspended() || u.isAdmin()) && !viewer.isAdmin()) {
            throw ApiException.notFound("This profile is not available.");
        }
        UserDtos.Stats s = statsQuery.forUser(userId);
        return new PublicProfile(Refs.PersonRef.of(u), u.getDepartment() == null ? null : u.getDepartment().getName(),
                u.getYearOfStudy(), u.getHostel() == null ? null : u.getHostel().getName(), u.getBio(),
                u.getTrustCategory() == User.TrustCategory.TRUSTED, u.getCreatedAt(), s.avgRating(), s.reviewCount(),
                s.getCompletedDeals(), s.getReliabilityPercent(), reviews.reviewsOf(userId), listings.liveListingsOf(userId, viewer));
    }

    /** E-mails stored for the signed-in user in demo mode (no SMTP configured). */
    @Transactional(readOnly = true)
    public List<UserDtos.OutboxMessage> demoInbox(User me) {
        if (mail.isSmtpConfigured()) {
            return List.of();
        }
        return mail.inbox(me.getEmail()).stream().map(UserDtos.OutboxMessage::of).toList();
    }
}
