package com.lendloop.complaint;

import com.lendloop.common.ApiException;
import com.lendloop.common.FileStorageService;
import com.lendloop.common.Money;
import com.lendloop.common.Refs;
import com.lendloop.deal.Payment;
import com.lendloop.deal.PaymentRepository;
import com.lendloop.deal.Rental;
import com.lendloop.deal.RentalRepository;
import com.lendloop.deal.Sale;
import com.lendloop.deal.SaleRepository;
import com.lendloop.listing.Listing;
import com.lendloop.listing.ListingRepository;
import com.lendloop.negotiation.Negotiation;
import com.lendloop.negotiation.NegotiationRepository;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import com.lendloop.trust.AdminAction;
import com.lendloop.trust.AdminActionRepository;
import com.lendloop.trust.AuditLog;
import com.lendloop.trust.TrustDtos;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import jakarta.validation.constraints.NotNull;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

/**
 * Reporting and dispute resolution. Students file a complaint with photos or screenshots as
 * evidence; admins review it, may ask for more information and record a resolution. Filing a
 * complaint never penalises the reported student by itself.
 */
@Service
public class ComplaintService {

    public static final int MAX_IMAGES = 5;

    public record ComplaintRequest(@NotNull(message = "Choose what the problem is.") Complaint.Category category,
                                   String description, Long reportedUserId, Long listingId, Long rentalId, Long saleId,
                                   Long negotiationId) {
    }

    public record ComplaintDto(Long id, String caseNumber, String category, String description, String status, String priority,
                               String outcome, String resolutionNotes, Refs.PersonRef complainant, Refs.PersonRef reportedUser,
                               Long listingId, String listingTitle, Long rentalId, Long saleId, Long negotiationId,
                               String dealReference, String assignedAdmin, LocalDateTime createdAt, LocalDateTime updatedAt,
                               LocalDateTime resolvedAt) {
        public static ComplaintDto of(Complaint c) {
            return new ComplaintDto(c.getId(), c.getCaseNumber(), c.getCategory().name(), c.getDescription(), c.getStatus().name(),
                    c.getPriority().name(), c.getOutcome() == null ? null : c.getOutcome().name(), c.getResolutionNotes(),
                    Refs.PersonRef.of(c.getComplainant()), Refs.PersonRef.of(c.getReportedUser()),
                    c.getListing() == null ? null : c.getListing().getId(), c.getListing() == null ? null : c.getListing().getTitle(),
                    c.getRental() == null ? null : c.getRental().getId(), c.getSale() == null ? null : c.getSale().getId(),
                    c.getNegotiation() == null ? null : c.getNegotiation().getId(), c.getDealReference(),
                    c.getAssignedAdmin() == null ? null : c.getAssignedAdmin().getFullName(), c.getCreatedAt(), c.getUpdatedAt(),
                    c.getResolvedAt());
        }
    }

    public record EvidenceDto(Long id, Refs.PersonRef uploadedBy, String imageUrl, boolean privateImage, String statement,
                              LocalDateTime createdAt) {
    }

    public record CaseFile(ComplaintDto complaint, List<EvidenceDto> evidence, List<TrustDtos.AuditEntry> history,
                           boolean canAddEvidence) {
    }

    public record ResolveRequest(@NotNull(message = "Choose whether the complaint is upheld.") Complaint.Outcome outcome,
                                 String notes, boolean refundDeduction) {
    }

    public record NoteRequest(String text) {
    }

    private static final EnumSet<Complaint.Status> OPEN = EnumSet.of(Complaint.Status.OPEN, Complaint.Status.UNDER_REVIEW,
            Complaint.Status.AWAITING_INFO);

    private final ComplaintRepository complaints;
    private final EvidenceRepository evidence;
    private final UserRepository users;
    private final ListingRepository listings;
    private final RentalRepository rentals;
    private final SaleRepository sales;
    private final NegotiationRepository negotiations;
    private final PaymentRepository payments;
    private final AdminActionRepository actions;
    private final AuditLog audit;
    private final NotificationService notifications;
    private final FileStorageService files;

    public ComplaintService(ComplaintRepository complaints, EvidenceRepository evidence, UserRepository users,
                            ListingRepository listings, RentalRepository rentals, SaleRepository sales,
                            NegotiationRepository negotiations, PaymentRepository payments, AdminActionRepository actions,
                            AuditLog audit, NotificationService notifications, FileStorageService files) {
        this.complaints = complaints;
        this.evidence = evidence;
        this.users = users;
        this.listings = listings;
        this.rentals = rentals;
        this.sales = sales;
        this.negotiations = negotiations;
        this.payments = payments;
        this.actions = actions;
        this.audit = audit;
        this.notifications = notifications;
        this.files = files;
    }

    // ---- students ------------------------------------------------------------------------------

    /** Files a complaint. The reported student is worked out from the deal, chat or listing. */
    @Transactional
    public Long file(User me, ComplaintRequest r, List<MultipartFile> images) {
        User complainant = users.findById(me.getId()).orElseThrow();
        if (complainant.isAdmin()) {
            throw ApiException.badRequest("Admins handle complaints; they don't file them.");
        }
        String text = r.description() == null ? "" : r.description().trim();
        if (text.length() < 20 || text.length() > 2000) {
            throw ApiException.badRequest("Describe what happened in 20 to 2000 characters, so an admin can understand it.");
        }
        List<MultipartFile> files = images == null ? List.of() : images.stream().filter(f -> !f.isEmpty()).toList();
        if (files.size() > MAX_IMAGES) {
            throw ApiException.badRequest("Attach at most " + MAX_IMAGES + " images.");
        }
        User reported = r.reportedUserId() == null ? null : users.findById(r.reportedUserId()).orElse(null);
        Listing listing = r.listingId() == null ? null : listings.findById(r.listingId()).orElse(null);
        Rental rental = null;
        Sale sale = null;
        Negotiation negotiation = null;
        if (r.rentalId() != null) {
            rental = rentals.findWithDetailsById(r.rentalId()).orElseThrow(() -> ApiException.notFound("That rental does not exist."));
            if (!rental.isRenter(me) && !rental.isOwner(me)) {
                throw ApiException.forbidden("You can only report deals you took part in.");
            }
            reported = rental.isRenter(me) ? rental.getOwner() : rental.getRenter();
            listing = rental.getListing();
        } else if (r.saleId() != null) {
            sale = sales.findWithDetailsById(r.saleId()).orElseThrow(() -> ApiException.notFound("That sale does not exist."));
            if (!sale.isBuyer(me) && !sale.isSeller(me)) {
                throw ApiException.forbidden("You can only report deals you took part in.");
            }
            reported = sale.isBuyer(me) ? sale.getSeller() : sale.getBuyer();
            listing = sale.getListing();
        } else if (r.negotiationId() != null) {
            negotiation = negotiations.findWithDetailsById(r.negotiationId())
                    .orElseThrow(() -> ApiException.notFound("That conversation does not exist."));
            if (!negotiation.isParty(me)) {
                throw ApiException.forbidden("You can only report conversations you took part in.");
            }
            reported = negotiation.otherParty(me);
            listing = negotiation.getListing();
        } else if (listing != null && reported == null) {
            reported = listing.getOwner();
        }
        if (reported == null && listing == null) {
            throw ApiException.badRequest("Choose the listing, deal or student you are reporting.");
        }
        if (reported != null && reported.getId().equals(me.getId())) {
            throw ApiException.badRequest("You can't report yourself.");
        }
        if (r.category().isDealDispute() && rental == null && sale == null) {
            throw ApiException.badRequest("Report this problem from the deal page, so the case is linked to the right deal.");
        }
        Long reportedId = reported == null ? null : reported.getId();
        Long listingId = listing == null ? null : listing.getId();
        boolean duplicate = complaints.findByComplainantIdAndStatusIn(me.getId(), OPEN).stream().anyMatch(c ->
                Objects.equals(c.getReportedUser() == null ? null : c.getReportedUser().getId(), reportedId)
                        && Objects.equals(c.getListing() == null ? null : c.getListing().getId(), listingId));
        if (duplicate) {
            throw ApiException.conflict("You already have an open case about this. Add details to it instead.");
        }
        Complaint c = complaints.save(new Complaint(complainant, reported, listing, rental, sale, negotiation, r.category(), text));
        for (MultipartFile f : files) {
            evidence.save(new Evidence(c, complainant, this.files.store(f, FileStorageService.Folder.EVIDENCE), null));
        }
        if (r.category() == Complaint.Category.PAYMENT_DISPUTE && rental != null) {
            freezeDeposit(rental);
        }
        notifications.notify(complainant, Notification.Type.COMPLAINT_UPDATE, "Report received",
                "We received your report (" + c.getCaseNumber() + "). An admin will review it; you will be notified here.",
                Notification.Link.complaint(c.getId()));
        for (User admin : users.findByRoleAndStatus(User.Role.ADMIN, User.Status.ACTIVE)) {
            notifications.notify(admin, Notification.Type.COMPLAINT_UPDATE, "New report: " + label(r.category()),
                    complainant.getFullName() + " opened " + c.getCaseNumber() + ".", Notification.Link.complaint(c.getId()));
        }
        return c.getId();
    }

    /** A contested deposit deduction is frozen (DISPUTED) until an admin decides. */
    private void freezeDeposit(Rental rental) {
        Rental r = rentals.lockById(rental.getId()).orElseThrow();
        Rental.DepositStatus s = r.getDepositStatus();
        if (s == Rental.DepositStatus.PARTIALLY_REFUNDED || s == Rental.DepositStatus.FORFEITED || s == Rental.DepositStatus.HELD) {
            r.setDepositStatus(Rental.DepositStatus.DISPUTED);
            for (Payment p : payments.findByRentalIdOrderById(r.getId())) {
                if (p.getStatus() == Payment.Status.PAID && (p.getPurpose() == Payment.Purpose.DAMAGE_CHARGE
                        || p.getPurpose() == Payment.Purpose.LATE_FEE)) {
                    p.setStatus(Payment.Status.DISPUTED);
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public List<ComplaintDto> mine(User me) {
        return complaints.findByComplainantIdOrderByCreatedAtDesc(me.getId()).stream().map(ComplaintDto::of).toList();
    }

    /**
     * A case with its evidence. The complainant and admins see everything; the reported
     * student sees the case and only the statements they added themselves.
     */
    @Transactional(readOnly = true)
    public CaseFile caseFile(User me, Long id) {
        Complaint c = complaints.findWithDetailsById(id).orElseThrow(() -> ApiException.notFound("This case does not exist."));
        boolean complainant = c.getComplainant().getId().equals(me.getId());
        boolean reported = c.isReported(me);
        if (!me.isAdmin() && !complainant && !reported) {
            throw ApiException.forbidden("You can only open your own cases.");
        }
        List<EvidenceDto> items = evidence.findByComplaintIdOrderByCreatedAtAscIdAsc(id).stream()
                .filter(e -> me.isAdmin() || complainant || e.getUploadedBy().getId().equals(me.getId()))
                .map(e -> toDto(c, e)).toList();
        boolean canAdd = c.getStatus().isOpen() && (complainant || (reported && c.getStatus() == Complaint.Status.AWAITING_INFO));
        List<TrustDtos.AuditEntry> history = me.isAdmin()
                ? actions.findByComplaintIdOrderByCreatedAtAscIdAsc(id).stream().map(TrustDtos.AuditEntry::of).toList() : List.of();
        return new CaseFile(ComplaintDto.of(c), items, history, canAdd);
    }

    private static EvidenceDto toDto(Complaint c, Evidence e) {
        String path = e.getFilePath();
        boolean uploaded = path != null && path.startsWith("evidence:");
        String url = uploaded ? "/api/complaints/" + c.getId() + "/evidence/" + e.getId() + "/image" : Refs.imageUrl(path);
        return new EvidenceDto(e.getId(), Refs.PersonRef.of(e.getUploadedBy()), url, uploaded, e.getStatement(), e.getCreatedAt());
    }

    /** An uploaded evidence image, for the people allowed to see it. */
    @Transactional(readOnly = true)
    public Resource evidenceImage(User me, Long complaintId, Long evidenceId) {
        CaseFile file = caseFile(me, complaintId);
        if (file.evidence().stream().noneMatch(e -> e.id().equals(evidenceId))) {
            throw ApiException.notFound("Evidence not found.");
        }
        Evidence e = evidence.findByIdAndComplaintId(evidenceId, complaintId).orElseThrow();
        if (e.getFilePath() == null || !e.getFilePath().startsWith("evidence:")) {
            throw ApiException.notFound("Evidence not found.");
        }
        return files.load(e.getFilePath().substring("evidence:".length()), FileStorageService.Folder.EVIDENCE)
                .orElseThrow(() -> ApiException.notFound("Evidence not found."));
    }

    /** Adds a statement and/or an image to an open case. */
    @Transactional
    public void addEvidence(User me, Long complaintId, String statement, MultipartFile image) {
        String text = statement == null || statement.isBlank() ? null : statement.trim();
        boolean hasImage = image != null && !image.isEmpty();
        if (text == null && !hasImage) {
            throw ApiException.badRequest("Write a statement or attach an image.");
        }
        if (text != null && text.length() > 1000) {
            throw ApiException.badRequest("Keep the statement under 1000 characters.");
        }
        Complaint c = complaints.lockById(complaintId).orElseThrow(() -> ApiException.notFound("This case does not exist."));
        boolean complainant = c.getComplainant().getId().equals(me.getId());
        boolean reported = c.isReported(me);
        if (!c.getStatus().isOpen()) {
            throw ApiException.badRequest("This case is closed.");
        }
        if (!complainant && !(reported && c.getStatus() == Complaint.Status.AWAITING_INFO)) {
            throw ApiException.forbidden("You can't add information to this case.");
        }
        if (evidence.countByComplaintId(complaintId) >= 12) {
            throw ApiException.badRequest("This case already has a lot of evidence. An admin will contact you if more is needed.");
        }
        String path = hasImage ? files.store(image, FileStorageService.Folder.EVIDENCE) : null;
        evidence.save(new Evidence(c, users.getReferenceById(me.getId()), path, text));
        if (c.getAssignedAdmin() != null) {
            notifications.notify(c.getAssignedAdmin(), Notification.Type.COMPLAINT_UPDATE, "New evidence",
                    me.getFullName() + " added information to " + c.getCaseNumber() + ".", Notification.Link.complaint(complaintId));
        }
    }

    // ---- admins ---------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ComplaintDto> all() {
        return complaints.findAllByOrderByCreatedAtDesc().stream().map(ComplaintDto::of).toList();
    }

    @Transactional
    public void startReview(User admin, Long id) {
        Complaint c = lockOpen(id);
        c.moveTo(Complaint.Status.UNDER_REVIEW, admin);
        audit.record(admin, c.getReportedUser(), c.getListing(), c, AdminAction.Type.START_CASE_REVIEW, "Case picked up for review", null);
        notifications.notify(c.getComplainant(), Notification.Type.COMPLAINT_UPDATE, "Report under review",
                "An admin is now reviewing " + c.getCaseNumber() + ".", Notification.Link.complaint(id));
    }

    /** Asks for more information; the reported student may then add their statement. */
    @Transactional
    public void requestInfo(User admin, Long id, String question) {
        String text = AuditLog.requireReason(question, "Write what information you need (at least 10 characters).");
        Complaint c = lockOpen(id);
        c.moveTo(Complaint.Status.AWAITING_INFO, admin);
        audit.record(admin, c.getReportedUser(), c.getListing(), c, AdminAction.Type.REQUEST_INFO, text, null);
        notifications.notify(c.getComplainant(), Notification.Type.COMPLAINT_UPDATE, "More information needed",
                c.getCaseNumber() + ": " + text, Notification.Link.complaint(id));
        if (c.getReportedUser() != null) {
            notifications.notify(c.getReportedUser(), Notification.Type.COMPLAINT_UPDATE, "Your side of the story",
                    "A report involving you (" + c.getCaseNumber() + ") is being reviewed. " + text
                            + " You can add a statement from the case page.", Notification.Link.complaint(id));
        }
    }

    /**
     * Closes a case with a decision. For an upheld deposit dispute the admin can order the deducted
     * amount to be refunded (recorded as a simulated refund).
     */
    @Transactional
    public void resolve(User admin, Long id, ResolveRequest r) {
        String notes = AuditLog.requireReason(r.notes(), "Write resolution notes (at least 10 characters). Both students will see them.");
        Complaint c = lockOpen(id);
        String details = c.getRental() == null ? null
                : finishDepositDispute(c.getRental().getId(), r.outcome() == Complaint.Outcome.UPHELD && r.refundDeduction());
        Complaint.Status before = c.getStatus();
        c.close(Complaint.Status.RESOLVED, r.outcome(), notes, admin);
        String outcome = r.outcome() == Complaint.Outcome.UPHELD ? "Complaint upheld" : "Not upheld";
        audit.record(admin, c.getReportedUser(), c.getListing(), c, AdminAction.Type.RESOLVE_COMPLAINT, notes,
                outcome + (details == null ? "" : "; " + details));
        notifyClosed(c, before, "resolved (" + outcome.toLowerCase() + ")", notes);
    }

    @Transactional
    public void dismiss(User admin, Long id, String notes) {
        String text = AuditLog.requireReason(notes, "Explain why the case is dismissed (at least 10 characters).");
        Complaint c = lockOpen(id);
        if (c.getRental() != null) {
            finishDepositDispute(c.getRental().getId(), false);
        }
        Complaint.Status before = c.getStatus();
        c.close(Complaint.Status.DISMISSED, Complaint.Outcome.NOT_UPHELD, text, admin);
        audit.record(admin, c.getReportedUser(), c.getListing(), c, AdminAction.Type.DISMISS_COMPLAINT, text, null);
        notifyClosed(c, before, "closed without action", text);
    }

    /** Ends a deposit dispute: disputed payments count again, optionally refunding the deduction. */
    private String finishDepositDispute(Long rentalId, boolean refund) {
        Rental r = rentals.lockById(rentalId).orElse(null);
        if (r == null || r.getDepositStatus() != Rental.DepositStatus.DISPUTED) {
            return null;
        }
        for (Payment p : payments.findByRentalIdOrderById(rentalId)) {
            if (p.getStatus() == Payment.Status.DISPUTED) {
                p.setStatus(refund ? Payment.Status.REFUNDED : Payment.Status.PAID);
            }
        }
        BigDecimal deducted = r.getDepositDeduction();
        if (refund && deducted.signum() > 0) {
            Payment back = Payment.forRental(r, r.getOwner(), r.getRenter(), Payment.Purpose.DEPOSIT_REFUND, deducted);
            back.markPaid(Payment.Method.SIMULATED_UPI, "SIM-ADMIN-" + rentalId);
            payments.saveAndFlush(back).assignReceipt();
            r.setDepositStatus(Rental.DepositStatus.REFUNDED);
            return "deducted " + Money.format(deducted) + " refunded to the renter";
        }
        r.setDepositStatus(deducted.signum() == 0 ? Rental.DepositStatus.REFUNDED
                : deducted.compareTo(r.getSecurityDeposit()) >= 0 ? Rental.DepositStatus.FORFEITED
                : Rental.DepositStatus.PARTIALLY_REFUNDED);
        return "deposit deduction confirmed";
    }

    private void notifyClosed(Complaint c, Complaint.Status before, String how, String notes) {
        notifications.notify(c.getComplainant(), Notification.Type.COMPLAINT_UPDATE, "Report " + how.split(" ")[0],
                c.getCaseNumber() + " was " + how + ": " + notes, Notification.Link.complaint(c.getId()));
        if (c.getReportedUser() != null && before == Complaint.Status.AWAITING_INFO) {
            notifications.notify(c.getReportedUser(), Notification.Type.COMPLAINT_UPDATE, "Case closed",
                    c.getCaseNumber() + " was " + how + ".", Notification.Link.complaint(c.getId()));
        }
    }

    private Complaint lockOpen(Long id) {
        Complaint c = complaints.lockById(id).orElseThrow(() -> ApiException.notFound("This case does not exist."));
        if (!c.getStatus().isOpen()) {
            throw ApiException.badRequest("This case is already closed.");
        }
        return c;
    }

    static String label(Complaint.Category category) {
        return category.name().toLowerCase().replace('_', ' ');
    }
}
