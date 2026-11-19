package com.lendloop.review;

import com.lendloop.common.ApiException;
import com.lendloop.common.Refs;
import com.lendloop.deal.Rental;
import com.lendloop.deal.RentalRepository;
import com.lendloop.deal.Sale;
import com.lendloop.deal.SaleRepository;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Ratings after completed deals: both sides rate each other once per deal. */
@Service
public class ReviewService {

    public record ReviewRequest(@Min(value = 1, message = "Choose 1 to 5 stars.") @Max(value = 5, message = "Choose 1 to 5 stars.")
                                int rating, @Size(max = 500, message = "Keep the review under 500 characters.") String comment) {
    }

    public record ReviewDto(Long id, int rating, String comment, Refs.PersonRef reviewer, String role, String itemTitle,
                            LocalDateTime createdAt) {
        static ReviewDto of(Review r) {
            String title = r.getRental() != null ? r.getRental().getListing().getTitle() : r.getSale().getListing().getTitle();
            return new ReviewDto(r.getId(), r.getRating(), r.getComment(), Refs.PersonRef.of(r.getReviewer()),
                    r.getRevieweeRole().name(), title, r.getCreatedAt());
        }
    }

    private final ReviewRepository reviews;
    private final RentalRepository rentals;
    private final SaleRepository sales;
    private final UserRepository users;
    private final NotificationService notifications;

    public ReviewService(ReviewRepository reviews, RentalRepository rentals, SaleRepository sales, UserRepository users,
                         NotificationService notifications) {
        this.reviews = reviews;
        this.rentals = rentals;
        this.sales = sales;
        this.users = users;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<ReviewDto> reviewsOf(Long userId) {
        return reviews.findByRevieweeIdOrderByCreatedAtDesc(userId).stream().map(ReviewDto::of).toList();
    }

    @Transactional
    public void reviewRental(User me, Long rentalId, ReviewRequest request) {
        Rental r = rentals.findWithDetailsById(rentalId).orElseThrow(() -> ApiException.notFound("This rental no longer exists."));
        if (!r.isRenter(me) && !r.isOwner(me)) {
            throw ApiException.forbidden("You can only review deals you took part in.");
        }
        if (r.getStatus() != Rental.Status.RETURNED) {
            throw ApiException.badRequest("You can leave a review once the item has been returned.");
        }
        if (reviews.existsByRentalIdAndReviewerId(rentalId, me.getId())) {
            throw ApiException.conflict("You have already reviewed this deal.");
        }
        boolean iAmRenter = r.isRenter(me);
        User reviewee = iAmRenter ? r.getOwner() : r.getRenter();
        save(new Review(r, null, users.getReferenceById(me.getId()), reviewee, iAmRenter ? Review.Role.LENDER : Review.Role.BORROWER,
                request.rating(), clean(request.comment())), me, r.getListing().getTitle(), Notification.Link.rental(rentalId));
    }

    @Transactional
    public void reviewSale(User me, Long saleId, ReviewRequest request) {
        Sale s = sales.findWithDetailsById(saleId).orElseThrow(() -> ApiException.notFound("This sale no longer exists."));
        if (!s.isBuyer(me) && !s.isSeller(me)) {
            throw ApiException.forbidden("You can only review deals you took part in.");
        }
        if (s.getStatus() != Sale.Status.COMPLETED) {
            throw ApiException.badRequest("You can leave a review once the handoff is complete.");
        }
        if (reviews.existsBySaleIdAndReviewerId(saleId, me.getId())) {
            throw ApiException.conflict("You have already reviewed this deal.");
        }
        boolean iAmBuyer = s.isBuyer(me);
        User reviewee = iAmBuyer ? s.getSeller() : s.getBuyer();
        save(new Review(null, s, users.getReferenceById(me.getId()), reviewee, iAmBuyer ? Review.Role.SELLER : Review.Role.BUYER,
                request.rating(), clean(request.comment())), me, s.getListing().getTitle(), Notification.Link.sale(saleId));
    }

    private void save(Review review, User me, String itemTitle, Notification.Link link) {
        reviews.save(review);
        notifications.notify(review.getReviewee(), Notification.Type.REVIEW_RECEIVED, "New review",
                me.getFullName() + " rated you " + review.getRating() + (review.getRating() == 1 ? " star" : " stars")
                        + " for " + itemTitle + ".", link);
    }

    private static String clean(String comment) {
        return comment == null || comment.isBlank() ? null : comment.trim();
    }
}
