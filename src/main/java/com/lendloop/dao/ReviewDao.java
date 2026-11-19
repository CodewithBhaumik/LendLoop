package com.lendloop.dao;

import com.lendloop.model.Review;
import com.lendloop.model.ReviewRole;

import java.util.List;

/** Data access for the {@code reviews} table. */
public class ReviewDao extends BaseDao {

    /**
     * Inserts a review. The UNIQUE (rental_id, reviewer_id) and (sale_id, reviewer_id)
     * constraints guarantee one review per person and deal, even under concurrency.
     */
    public int insert(Review review) {
        return insert("INSERT INTO reviews (rental_id, sale_id, reviewer_id, reviewee_id, reviewee_role, rating, comment) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                review.getRentalId(), review.getSaleId(), review.getReviewerId(), review.getRevieweeId(),
                review.getRevieweeRole(), review.getRating(), review.getComment());
    }

    public boolean existsForRental(int rentalId, int reviewerId) {
        return queryInt("SELECT COUNT(*) FROM reviews WHERE rental_id = ? AND reviewer_id = ?", rentalId, reviewerId) > 0;
    }

    public boolean existsForSale(int saleId, int reviewerId) {
        return queryInt("SELECT COUNT(*) FROM reviews WHERE sale_id = ? AND reviewer_id = ?", saleId, reviewerId) > 0;
    }

    /** Reviews received by a user, newest first. */
    public List<Review> findForUser(int revieweeId) {
        return query("SELECT rv.*, u.full_name AS reviewer_name, u.avatar_path AS reviewer_avatar, "
                        + "COALESCE(ri.title, si.title) AS item_title "
                        + "FROM reviews rv "
                        + "JOIN users u ON u.user_id = rv.reviewer_id "
                        + "LEFT JOIN rental_transactions r ON r.rental_id = rv.rental_id "
                        + "LEFT JOIN items ri ON ri.item_id = r.item_id "
                        + "LEFT JOIN sale_transactions s ON s.sale_id = rv.sale_id "
                        + "LEFT JOIN items si ON si.item_id = s.item_id "
                        + "WHERE rv.reviewee_id = ? ORDER BY rv.created_at DESC",
                rs -> {
                    Review rv = new Review();
                    rv.setId(rs.getInt("review_id"));
                    rv.setRentalId(nullableInt(rs, "rental_id"));
                    rv.setSaleId(nullableInt(rs, "sale_id"));
                    rv.setReviewerId(rs.getInt("reviewer_id"));
                    rv.setRevieweeId(rs.getInt("reviewee_id"));
                    rv.setRevieweeRole(enumOf(ReviewRole.class, rs.getString("reviewee_role")));
                    rv.setRating(rs.getInt("rating"));
                    rv.setComment(rs.getString("comment"));
                    rv.setCreatedAt(dateTime(rs, "created_at"));
                    rv.setReviewerName(rs.getString("reviewer_name"));
                    rv.setReviewerAvatar(rs.getString("reviewer_avatar"));
                    rv.setItemTitle(rs.getString("item_title"));
                    return rv;
                }, revieweeId);
    }
}
