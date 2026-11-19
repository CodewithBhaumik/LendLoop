package com.lendloop.service;

import com.lendloop.dao.AdminActionDao;
import com.lendloop.dao.ComplaintDao;
import com.lendloop.dao.ItemDao;
import com.lendloop.dao.NegotiationDao;
import com.lendloop.dao.PaymentDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.dao.UserDao;
import com.lendloop.database.Database;
import com.lendloop.model.AdminAction;
import com.lendloop.model.AdminActionType;
import com.lendloop.model.Complaint;
import com.lendloop.model.ComplaintCategory;
import com.lendloop.model.ComplaintStatus;
import com.lendloop.model.DepositStatus;
import com.lendloop.model.DisputeEvidence;
import com.lendloop.model.Item;
import com.lendloop.model.Negotiation;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.PaymentMethod;
import com.lendloop.model.PaymentPurpose;
import com.lendloop.model.PaymentStatus;
import com.lendloop.model.Rental;
import com.lendloop.model.Sale;
import com.lendloop.model.User;
import com.lendloop.utils.ImageUtil;
import com.lendloop.utils.Money;
import com.lendloop.utils.ValidationUtil;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reporting and dispute resolution. Students file a complaint (with photos or screenshots as
 * evidence); admins review it, can ask for more information and record a resolution. Filing a
 * complaint never penalises the reported student by itself.
 */
public class ComplaintService {

    public static final int MAX_EVIDENCE_FILES = 5;

    /** What a student fills in when reporting a problem. */
    public record Draft(ComplaintCategory category, String description, Integer reportedUserId, Integer itemId,
                        Integer rentalId, Integer saleId, Integer negotiationId, List<File> images) {
    }

    /** A case with its evidence and the admin decisions taken on it. */
    public record CaseFile(Complaint complaint, List<DisputeEvidence> evidence, List<AdminAction> history) {
    }

    private final ComplaintDao complaintDao;
    private final AdminActionDao actionDao;
    private final UserDao userDao;
    private final ItemDao itemDao;
    private final RentalDao rentalDao;
    private final SaleDao saleDao;
    private final NegotiationDao negotiationDao;
    private final PaymentDao paymentDao;
    private final NotificationService notifications;
    private final Session session;

    public ComplaintService(ComplaintDao complaintDao, AdminActionDao actionDao, UserDao userDao, ItemDao itemDao,
                            RentalDao rentalDao, SaleDao saleDao, NegotiationDao negotiationDao, PaymentDao paymentDao,
                            NotificationService notifications, Session session) {
        this.complaintDao = complaintDao;
        this.actionDao = actionDao;
        this.userDao = userDao;
        this.itemDao = itemDao;
        this.rentalDao = rentalDao;
        this.saleDao = saleDao;
        this.negotiationDao = negotiationDao;
        this.paymentDao = paymentDao;
        this.notifications = notifications;
        this.session = session;
    }

    // ---- students ---------------------------------------------------------------------------

    /** Files a complaint and returns its id. The reported student is resolved from the deal or listing. */
    public int file(Draft d) {
        User me = Access.fresh(session, userDao);
        if (me.isAdmin()) {
            throw new ServiceException("Admins handle complaints; they don't file them.");
        }
        if (d.category() == null) {
            throw new ServiceException("Choose what the problem is.");
        }
        String text = d.description() == null ? "" : d.description().trim();
        if (text.length() < 20 || text.length() > 2000) {
            throw new ServiceException("Describe what happened in 20 to 2000 characters, so an admin can understand it.");
        }
        List<File> images = d.images() == null ? List.of() : d.images();
        if (images.size() > MAX_EVIDENCE_FILES) {
            throw new ServiceException("Attach at most " + MAX_EVIDENCE_FILES + " images.");
        }

        Integer reported = d.reportedUserId();
        Integer itemId = d.itemId();
        if (d.rentalId() != null) {
            Rental r = rentalDao.findById(d.rentalId()).orElseThrow(() -> new ServiceException("That rental does not exist."));
            if (!r.isRenter(me.getId()) && !r.isOwner(me.getId())) {
                throw new ServiceException("You can only report deals you took part in.");
            }
            reported = r.isRenter(me.getId()) ? r.getOwnerId() : r.getRenterId();
            itemId = r.getItemId();
        } else if (d.saleId() != null) {
            Sale s = saleDao.findById(d.saleId()).orElseThrow(() -> new ServiceException("That sale does not exist."));
            if (!s.isBuyer(me.getId()) && !s.isSeller(me.getId())) {
                throw new ServiceException("You can only report deals you took part in.");
            }
            reported = s.isBuyer(me.getId()) ? s.getSellerId() : s.getBuyerId();
            itemId = s.getItemId();
        } else if (d.negotiationId() != null) {
            Negotiation n = negotiationDao.findById(d.negotiationId(), me.getId())
                    .orElseThrow(() -> new ServiceException("That conversation does not exist."));
            if (!n.isParty(me.getId())) {
                throw new ServiceException("You can only report conversations you took part in.");
            }
            reported = n.otherParty(me.getId());
            itemId = n.getItemId();
        } else if (itemId != null && reported == null) {
            Item item = itemDao.findById(itemId, me.getId()).orElseThrow(() -> new ServiceException("That listing does not exist."));
            reported = item.getOwnerId();
        }
        if (reported == null && itemId == null) {
            throw new ServiceException("Choose the listing, deal or student you are reporting.");
        }
        if (reported != null && reported == me.getId()) {
            throw new ServiceException("You can't report yourself.");
        }
        if (d.category().isTransactionDispute() && d.rentalId() == null && d.saleId() == null) {
            throw new ServiceException("Report this problem from the deal page, so the case is linked to the right deal.");
        }
        if (complaintDao.hasOpenDuplicate(me.getId(), reported, itemId)) {
            throw new ServiceException("You already have an open case about this. Add details to it instead.");
        }

        List<String> stored = new ArrayList<>();
        for (File f : images) {
            try {
                stored.add(ImageUtil.storeUpload(f));
            } catch (IOException e) {
                throw new ServiceException(e.getMessage());
            }
        }
        final Integer target = reported;
        final Integer listing = itemId;
        return Database.inTransaction(c -> {
            int id = complaintDao.insert(c, me.getId(), target, listing, d.rentalId(), d.saleId(), d.negotiationId(),
                    d.category(), text, d.category().getDefaultPriority());
            for (String path : stored) {
                complaintDao.addEvidence(c, id, me.getId(), path, null);
            }
            if (d.category() == ComplaintCategory.PAYMENT_DISPUTE && d.rentalId() != null) {
                markDepositDisputed(c, d.rentalId());
            }
            notifications.notify(c, me.getId(), NotificationType.COMPLAINT_UPDATE, "Report received",
                    "We received your report (" + Complaint.caseId(id) + "). An admin will review it; you'll be notified here.",
                    Notification.Link.complaint(id));
            for (int admin : userDao.findAdminIds(c)) {
                notifications.notify(c, admin, NotificationType.COMPLAINT_UPDATE, "New " + d.category().getLabel().toLowerCase(),
                        me.getFullName() + " opened " + Complaint.caseId(id) + ".", Notification.Link.complaint(id));
            }
            return id;
        });
    }

    /** A contested deposit deduction freezes the settlement until an admin decides. */
    private void markDepositDisputed(Connection c, int rentalId) throws SQLException {
        Rental r = rentalDao.lock(c, rentalId).orElseThrow();
        DepositStatus s = r.getDepositStatus();
        if (s == DepositStatus.PARTIALLY_REFUNDED || s == DepositStatus.FORFEITED || s == DepositStatus.HELD) {
            rentalDao.setDepositStatus(c, rentalId, DepositStatus.DISPUTED);
            paymentDao.markDisputed(c, rentalId, null, PaymentPurpose.DAMAGE_CHARGE);
            paymentDao.markDisputed(c, rentalId, null, PaymentPurpose.LATE_FEE);
        }
    }

    public List<Complaint> myComplaints() {
        return complaintDao.findByComplainant(session.require().getId());
    }

    /** Case details: visible to the complainant, to the reported student while info is requested, and to admins. */
    public CaseFile caseFile(int complaintId) {
        User me = session.require();
        Complaint c = complaintDao.findById(complaintId).orElseThrow(() -> new ServiceException("This case does not exist."));
        boolean reportedParty = c.reportedUserId() != null && c.reportedUserId() == me.getId();
        if (!me.isAdmin() && c.complainantId() != me.getId() && !reportedParty) {
            throw new ServiceException("You can only open your own cases.");
        }
        return new CaseFile(c, complaintDao.findEvidence(complaintId),
                me.isAdmin() ? actionDao.findForComplaint(complaintId) : List.of());
    }

    /**
     * Adds a statement and/or image. The complainant can do this while the case is open; the
     * reported student only after an admin asked for information.
     */
    public void addEvidence(int complaintId, String statement, File image) {
        User me = session.require();
        String text = ValidationUtil.trimToNull(statement);
        if (text == null && image == null) {
            throw new ServiceException("Write a statement or attach an image.");
        }
        if (text != null && text.length() > 1000) {
            throw new ServiceException("Keep the statement under 1000 characters.");
        }
        String path = null;
        if (image != null) {
            try {
                path = ImageUtil.storeUpload(image);
            } catch (IOException e) {
                throw new ServiceException(e.getMessage());
            }
        }
        final String stored = path;
        Database.inTransaction(c -> {
            Complaint complaint = complaintDao.lock(c, complaintId).orElseThrow(() -> new ServiceException("This case does not exist."));
            boolean complainant = complaint.complainantId() == me.getId();
            boolean reported = complaint.reportedUserId() != null && complaint.reportedUserId() == me.getId();
            if (!complaint.isOpen()) {
                throw new ServiceException("This case is closed.");
            }
            if (!complainant && !(reported && complaint.status() == ComplaintStatus.AWAITING_INFO)) {
                throw new ServiceException("You can't add information to this case.");
            }
            if (complaintDao.findEvidence(complaintId).size() >= 12) {
                throw new ServiceException("This case already has a lot of evidence. An admin will contact you if more is needed.");
            }
            complaintDao.addEvidence(c, complaintId, me.getId(), stored, text);
            if (complaint.assignedAdminId() != null) {
                notifications.notify(c, complaint.assignedAdminId(), NotificationType.COMPLAINT_UPDATE, "New evidence",
                        me.getFullName() + " added information to " + complaint.caseId() + ".", Notification.Link.complaint(complaintId));
            }
            return null;
        });
    }

    // ---- admins ------------------------------------------------------------------------------

    public List<Complaint> all(ComplaintStatus status, ComplaintCategory category, String text, boolean openOnly) {
        session.requireAdmin();
        return complaintDao.findAll(status, category, text, openOnly);
    }

    public void startReview(int complaintId) {
        User admin = session.requireAdmin();
        Database.inTransaction(c -> {
            Complaint complaint = lockOpen(c, complaintId);
            complaintDao.updateStatus(c, complaintId, ComplaintStatus.UNDER_REVIEW, admin.getId());
            actionDao.insert(c, admin.getId(), complaint.reportedUserId(), complaint.itemId(), complaintId,
                    AdminActionType.START_CASE_REVIEW, "Case picked up for review", null);
            notifications.notify(c, complaint.complainantId(), NotificationType.COMPLAINT_UPDATE, "Report under review",
                    "An admin is now reviewing " + complaint.caseId() + ".", Notification.Link.complaint(complaintId));
            return null;
        });
    }

    /** Asks both sides for more information; the reported student may then add a statement. */
    public void requestInfo(int complaintId, String question) {
        User admin = session.requireAdmin();
        String text = requireNote(question, "Write what information you need (at least 10 characters).");
        Database.inTransaction(c -> {
            Complaint complaint = lockOpen(c, complaintId);
            complaintDao.updateStatus(c, complaintId, ComplaintStatus.AWAITING_INFO, admin.getId());
            actionDao.insert(c, admin.getId(), complaint.reportedUserId(), complaint.itemId(), complaintId,
                    AdminActionType.REQUEST_INFO, text, null);
            notifications.notify(c, complaint.complainantId(), NotificationType.COMPLAINT_UPDATE, "More information needed",
                    complaint.caseId() + ": " + text, Notification.Link.complaint(complaintId));
            if (complaint.reportedUserId() != null) {
                notifications.notify(c, complaint.reportedUserId(), NotificationType.COMPLAINT_UPDATE, "Your side of the story",
                        "A report involving you (" + complaint.caseId() + ") is being reviewed. " + text
                                + " You can add a statement from this notification.", Notification.Link.complaint(complaintId));
            }
            return null;
        });
    }

    /**
     * Closes a case with a decision. For an upheld deposit dispute the admin can order the
     * deducted amount to be refunded (recorded as a simulated refund).
     */
    public void resolve(int complaintId, Complaint.Outcome outcome, String notes, boolean refundDeduction) {
        User admin = session.requireAdmin();
        if (outcome == null) {
            throw new ServiceException("Choose whether the complaint is upheld.");
        }
        String text = requireNote(notes, "Write resolution notes (at least 10 characters). Both students will see them.");
        Database.inTransaction(c -> {
            Complaint complaint = lockOpen(c, complaintId);
            String details = null;
            if (complaint.rentalId() != null) {
                details = finishDepositDispute(c, complaint.rentalId(), outcome == Complaint.Outcome.UPHELD && refundDeduction);
            }
            complaintDao.close(c, complaintId, ComplaintStatus.RESOLVED, outcome, text, admin.getId());
            actionDao.insert(c, admin.getId(), complaint.reportedUserId(), complaint.itemId(), complaintId,
                    AdminActionType.RESOLVE_COMPLAINT, text, outcome.getLabel() + (details == null ? "" : "; " + details));
            notifyClosed(c, complaint, "resolved (" + outcome.getLabel().toLowerCase() + ")", text);
            return null;
        });
    }

    public void dismiss(int complaintId, String notes) {
        User admin = session.requireAdmin();
        String text = requireNote(notes, "Explain why the case is dismissed (at least 10 characters).");
        Database.inTransaction(c -> {
            Complaint complaint = lockOpen(c, complaintId);
            if (complaint.rentalId() != null) {
                finishDepositDispute(c, complaint.rentalId(), false);
            }
            complaintDao.close(c, complaintId, ComplaintStatus.DISMISSED, Complaint.Outcome.NOT_UPHELD, text, admin.getId());
            actionDao.insert(c, admin.getId(), complaint.reportedUserId(), complaint.itemId(), complaintId,
                    AdminActionType.DISMISS_COMPLAINT, text, null);
            notifyClosed(c, complaint, "closed without action", text);
            return null;
        });
    }

    /** Ends a deposit dispute: disputed payments count as paid again, optionally refunding the deduction. */
    private String finishDepositDispute(Connection c, int rentalId, boolean refund) throws SQLException {
        Rental r = rentalDao.lock(c, rentalId).orElse(null);
        if (r == null || r.getDepositStatus() != DepositStatus.DISPUTED) {
            return null;
        }
        for (com.lendloop.model.Payment p : paymentDao.findByRental(rentalId)) {
            if (p.getStatus() == PaymentStatus.DISPUTED) {
                paymentDao.setStatus(c, p.getId(), refund ? PaymentStatus.REFUNDED : PaymentStatus.PAID);
            }
        }
        if (refund && r.getDepositDeduction().signum() > 0) {
            paymentDao.insert(c, rentalId, null, r.getOwnerId(), r.getRenterId(), PaymentPurpose.DEPOSIT_REFUND,
                    r.getDepositDeduction(), PaymentStatus.PAID, PaymentMethod.SIMULATED_UPI);
            rentalDao.setDepositStatus(c, rentalId, DepositStatus.REFUNDED);
            return "deducted " + Money.format(r.getDepositDeduction()) + " refunded to the renter";
        }
        DepositStatus back = r.getDepositDeduction().signum() == 0 ? DepositStatus.REFUNDED
                : r.getDepositDeduction().compareTo(r.getSecurityDeposit()) >= 0 ? DepositStatus.FORFEITED
                : DepositStatus.PARTIALLY_REFUNDED;
        rentalDao.setDepositStatus(c, rentalId, back);
        return "deposit deduction confirmed";
    }

    private void notifyClosed(Connection c, Complaint complaint, String how, String notes) throws SQLException {
        notifications.notify(c, complaint.complainantId(), NotificationType.COMPLAINT_UPDATE, "Report " + how.split(" ")[0],
                complaint.caseId() + " was " + how + ": " + notes, Notification.Link.complaint(complaint.id()));
        if (complaint.reportedUserId() != null && complaint.status() == ComplaintStatus.AWAITING_INFO) {
            notifications.notify(c, complaint.reportedUserId(), NotificationType.COMPLAINT_UPDATE, "Case closed",
                    complaint.caseId() + " was " + how + ".", Notification.Link.complaint(complaint.id()));
        }
    }

    private Complaint lockOpen(Connection c, int complaintId) throws SQLException {
        Complaint complaint = complaintDao.lock(c, complaintId).orElseThrow(() -> new ServiceException("This case does not exist."));
        if (!complaint.isOpen()) {
            throw new ServiceException("This case is already closed.");
        }
        return complaint;
    }

    static String requireNote(String note, String message) {
        String text = ValidationUtil.trimToNull(note);
        if (text == null || text.length() < 10) {
            throw new ServiceException(message);
        }
        if (text.length() > 500) {
            throw new ServiceException("Keep it under 500 characters.");
        }
        return text;
    }
}
