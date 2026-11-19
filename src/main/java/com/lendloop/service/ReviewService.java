package com.lendloop.service;

import com.lendloop.dao.RentalDao;
import com.lendloop.dao.ReviewDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.database.DataAccessException;
import com.lendloop.model.ListingType;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.Rental;
import com.lendloop.model.RentalStatus;
import com.lendloop.model.Review;
import com.lendloop.model.ReviewRole;
import com.lendloop.model.Sale;
import com.lendloop.model.SaleStatus;
import com.lendloop.model.User;
import com.lendloop.utils.ValidationUtil;

/**
 * Ratings after completed deals. Both sides may rate each other once per deal: renter and
 * owner after a return, buyer and seller after a completed sale.
 */
public class ReviewService {

    private final ReviewDao reviewDao;
    private final RentalDao rentalDao;
    private final SaleDao saleDao;
    private final NotificationService notifications;
    private final Session session;

    public ReviewService(ReviewDao reviewDao, RentalDao rentalDao, SaleDao saleDao, NotificationService notifications,
                         Session session) {
        this.reviewDao = reviewDao;
        this.rentalDao = rentalDao;
        this.saleDao = saleDao;
        this.notifications = notifications;
        this.session = session;
    }

    public void reviewRental(int rentalId, int rating, String comment) {
        User me = session.require();
        Rental r = rentalDao.findById(rentalId).orElseThrow(() -> new ServiceException("This rental no longer exists."));
        if (!r.isRenter(me.getId()) && !r.isOwner(me.getId())) {
            throw new ServiceException("You can only review deals you took part in.");
        }
        if (r.getStatus() != RentalStatus.RETURNED) {
            throw new ServiceException("You can leave a review once the item has been returned.");
        }
        Review review = build(me, rating, comment);
        review.setRentalId(rentalId);
        boolean iAmRenter = r.isRenter(me.getId());
        review.setRevieweeId(iAmRenter ? r.getOwnerId() : r.getRenterId());
        review.setRevieweeRole(iAmRenter ? ReviewRole.LENDER : ReviewRole.BORROWER);
        save(review, r.getItemTitle(), Notification.Link.rental(rentalId), r.getKind() == ListingType.RENT ? "rental" : "loan");
    }

    public void reviewSale(int saleId, int rating, String comment) {
        User me = session.require();
        Sale s = saleDao.findById(saleId).orElseThrow(() -> new ServiceException("This sale no longer exists."));
        if (!s.isBuyer(me.getId()) && !s.isSeller(me.getId())) {
            throw new ServiceException("You can only review deals you took part in.");
        }
        if (s.getStatus() != SaleStatus.COMPLETED) {
            throw new ServiceException("You can leave a review once the handoff is complete.");
        }
        Review review = build(me, rating, comment);
        review.setSaleId(saleId);
        boolean iAmBuyer = s.isBuyer(me.getId());
        review.setRevieweeId(iAmBuyer ? s.getSellerId() : s.getBuyerId());
        review.setRevieweeRole(iAmBuyer ? ReviewRole.SELLER : ReviewRole.BUYER);
        save(review, s.getItemTitle(), Notification.Link.sale(saleId), "sale");
    }

    private static Review build(User me, int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new ServiceException("Choose a rating from 1 to 5 stars.");
        }
        String text = ValidationUtil.trimToNull(comment);
        if (text != null && text.length() > 500) {
            throw new ServiceException("Keep the review under 500 characters.");
        }
        Review review = new Review();
        review.setReviewerId(me.getId());
        review.setRating(rating);
        review.setComment(text);
        return review;
    }

    private void save(Review review, String itemTitle, Notification.Link link, String dealWord) {
        try {
            reviewDao.insert(review);
        } catch (DataAccessException e) {
            if (e.isDuplicateKey()) {
                throw new ServiceException("You have already reviewed this " + dealWord + ".");
            }
            throw e;
        }
        User me = session.require();
        notifications.notify(review.getRevieweeId(), NotificationType.REVIEW_RECEIVED, "New review",
                me.getFullName() + " rated you " + review.getRating() + " star" + (review.getRating() == 1 ? "" : "s")
                        + " for the " + dealWord + " of " + itemTitle + ".", link);
    }
}
