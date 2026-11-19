package com.lendloop;

import com.lendloop.admin.AdminService;
import com.lendloop.admin.MaintenanceJob;
import com.lendloop.common.ApiException;
import com.lendloop.complaint.Complaint;
import com.lendloop.complaint.ComplaintService;
import com.lendloop.deal.DealDtos;
import com.lendloop.deal.DealService;
import com.lendloop.deal.HandoffService;
import com.lendloop.listing.ListingDtos;
import com.lendloop.listing.ListingService;
import com.lendloop.negotiation.NegotiationDtos;
import com.lendloop.negotiation.OfferService;
import com.lendloop.notification.NotificationService;
import com.lendloop.review.ReviewService;
import com.lendloop.trust.AdminAction;
import com.lendloop.trust.TrustDtos;
import com.lendloop.trust.TrustSafetyService;
import com.lendloop.user.AuthService;
import com.lendloop.user.User;
import com.lendloop.user.UserDtos;
import com.lendloop.user.UserService;
import com.lendloop.user.VerificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** End-to-end marketplace workflows on a real PostgreSQL database. */
class MarketplaceFlowTest extends IntegrationTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired private ListingService listings;
    @Autowired private OfferService offers;
    @Autowired private DealService deals;
    @Autowired private HandoffService handoffs;
    @Autowired private ReviewService reviews;
    @Autowired private AuthService auth;
    @Autowired private VerificationService verification;
    @Autowired private UserService userService;
    @Autowired private ComplaintService complaints;
    @Autowired private TrustSafetyService trust;
    @Autowired private AdminService admin;
    @Autowired private MaintenanceJob maintenance;
    @Autowired private NotificationService notifications;

    private NegotiationDtos.OfferDto latestOffer(User user, Long conversationId) {
        List<NegotiationDtos.OfferDto> list = offers.conversation(user, conversationId).offers();
        return list.get(list.size() - 1);
    }

    private static NegotiationDtos.OfferRequest price(long amount) {
        return new NegotiationDtos.OfferRequest(rs(amount), null, null, null);
    }

    private static NegotiationDtos.OfferRequest dates(Long amount, LocalDate start, LocalDate end) {
        return new NegotiationDtos.OfferRequest(amount == null ? null : rs(amount), start, end, null);
    }

    private static DealDtos.PaymentDto payment(List<DealDtos.PaymentDto> list, String purpose) {
        return list.stream().filter(p -> p.purpose().equals(purpose)).findFirst().orElseThrow();
    }

    /** The example from the brief: listed at ₹1,500, offer ₹1,000, counter ₹1,250, accepted. */
    @Test
    void saleBargainingHandoffAndReviews() {
        User seller = user(AARAV);
        User buyer = user(BELA);
        User other = user(CHIRAG);
        Long item = listings.create(seller, sale("Casio FX-991EX calculator", 1500, true), null);

        Long chat = offers.makeOffer(buyer, item, new NegotiationDtos.OfferRequest(rs(1000), null, null, "Can you do 1000?"));
        NegotiationDtos.OfferDto first = latestOffer(seller, chat);
        assertThat(first.status()).isEqualTo("PENDING");
        offers.counterOffer(seller, first.id(), price(1250));
        List<NegotiationDtos.OfferDto> history = offers.conversation(buyer, chat).offers();
        assertThat(history.get(0).status()).isEqualTo("COUNTERED");
        NegotiationDtos.OfferDto counter = history.get(1);
        assertThat(counter.amount()).isEqualByComparingTo("1250");
        assertThat(counter.parentOfferId()).isEqualTo(first.id());

        Long otherChat = offers.makeOffer(other, item, price(1100));
        assertThatThrownBy(() -> offers.acceptOffer(seller, counter.id())).isInstanceOf(ApiException.class);

        Long saleId = offers.acceptOffer(buyer, counter.id()).saleId();
        DealDtos.SaleDetail detail = deals.saleDetail(buyer, saleId);
        assertThat(detail.sale().status()).isEqualTo("AWAITING_HANDOFF");
        assertThat(detail.sale().agreedPrice()).isEqualByComparingTo("1250");
        assertThat(listings.detail(seller, item).card().status()).isEqualTo("RESERVED");
        assertThat(latestOffer(other, otherChat).status()).isEqualTo("CANCELLED");
        assertThatThrownBy(() -> offers.makeOffer(other, item, price(1400))).isInstanceOf(ApiException.class);

        DealDtos.CodeDto code = detail.code();
        assertThat(code.purpose()).isEqualTo("HANDOFF");
        assertThatThrownBy(() -> handoffs.verify(other, code.payload())).hasMessageContaining("Only the item's owner");
        DealDtos.HandoffPreview preview = handoffs.preview(seller, code.displayCode());
        assertThat(preview.canVerify()).isTrue();
        assertThat(preview.cashToCollect()).isEqualByComparingTo("1250");
        assertThat(handoffs.verify(seller, code.payload()).cashCollected()).isEqualByComparingTo("1250");
        assertThatThrownBy(() -> handoffs.verify(seller, code.payload())).hasMessageContaining("already used");

        DealDtos.SaleDetail done = deals.saleDetail(buyer, saleId);
        assertThat(done.sale().status()).isEqualTo("COMPLETED");
        assertThat(done.payments().get(0).status()).isEqualTo("PAID");
        assertThat(done.payments().get(0).method()).isEqualTo("CASH");
        assertThat(done.payments().get(0).receiptNo()).matches("LL-\\d{4}-\\d{6}");
        assertThat(listings.detail(seller, item).card().status()).isEqualTo("SOLD");

        reviews.reviewSale(buyer, saleId, new ReviewService.ReviewRequest(5, "Exactly as described"));
        reviews.reviewSale(seller, saleId, new ReviewService.ReviewRequest(4, null));
        assertThatThrownBy(() -> reviews.reviewSale(buyer, saleId, new ReviewService.ReviewRequest(3, null)))
                .hasMessageContaining("already reviewed");
        assertThat(userService.stats(seller).avgRating()).isEqualTo(5.0);
    }

    @Test
    void rentalPaymentsPickupLateReturnAndDepositSettlement() {
        User owner = user(AARAV);
        User renter = user(BELA);
        Long item = listings.create(owner, rent("Trekking tent", 100, 500L, 1000, 50, 1, 14), null);
        assertThat(listings.quote(item, TODAY, TODAY.plusDays(9)).amount()).isEqualByComparingTo("800");
        assertThat(listings.quote(item, TODAY, TODAY.plusDays(2)).amount()).isEqualByComparingTo("300");

        assertThatThrownBy(() -> offers.makeOffer(renter, item, dates(400L, TODAY, TODAY.plusDays(2))))
                .hasMessageContaining("can't offer more");
        assertThatThrownBy(() -> offers.makeOffer(renter, item, dates(250L, TODAY, TODAY.plusDays(20))))
                .hasMessageContaining("at most");
        Long chat = offers.makeOffer(renter, item, dates(250L, TODAY, TODAY.plusDays(2)));
        Long rentalId = offers.acceptOffer(owner, latestOffer(owner, chat).id()).rentalId();

        DealDtos.RentalDetail r = deals.rentalDetail(renter, rentalId);
        assertThat(r.rental().kind()).isEqualTo("RENT");
        assertThat(r.rental().depositStatus()).isEqualTo("PENDING");
        assertThat(r.rental().amountDue()).isEqualByComparingTo("1250");

        DealDtos.PaymentDto fee = payment(r.payments(), "RENTAL_FEE");
        assertThatThrownBy(() -> deals.pay(owner, fee.id())).hasMessageContaining("Only the payer");
        DealDtos.PaymentDto paid = deals.pay(renter, fee.id());
        assertThat(paid.status()).isEqualTo("PAID");
        assertThat(paid.method()).isEqualTo("SIMULATED_UPI");
        assertThat(paid.reference()).startsWith("SIM");
        assertThat(paid.receiptNo()).isNotNull();

        DealDtos.CodeDto pickup = deals.rentalDetail(renter, rentalId).code();
        assertThat(handoffs.preview(owner, pickup.payload()).cashToCollect()).isEqualByComparingTo("1000");
        assertThat(handoffs.verify(owner, pickup.payload()).cashCollected()).isEqualByComparingTo("1000");
        assertThat(deals.rentalDetail(renter, rentalId).rental().depositStatus()).isEqualTo("HELD");

        jdbc.update("UPDATE rentals SET start_date = CURRENT_DATE - 4, end_date = CURRENT_DATE - 2, "
                + "picked_up_at = LOCALTIMESTAMP - INTERVAL '4 days' WHERE id = ?", rentalId);
        DealDtos.CodeDto ret = deals.rentalDetail(renter, rentalId).code();
        assertThat(ret.purpose()).isEqualTo("RETURN");
        DealDtos.HandoffResult returned = handoffs.verify(owner, ret.displayCode());
        assertThat(returned.lateDays()).isEqualTo(2);
        assertThat(returned.lateFee()).isEqualByComparingTo("100");

        assertThatThrownBy(() -> deals.settleDeposit(owner, rentalId, rs(200), "scratch")).hasMessageContaining("Explain");
        assertThatThrownBy(() -> deals.settleDeposit(renter, rentalId, rs(0), null)).hasMessageContaining("Only the owner");
        DealDtos.Settlement preview = deals.settlementPreview(owner, rentalId, rs(200));
        assertThat(preview.refund()).isEqualByComparingTo("700");
        assertThat(preview.deductedFromDeposit()).isEqualByComparingTo("300");

        DealDtos.RentalDto settled = deals.settleDeposit(owner, rentalId, rs(200), "Tent pole bent, needs a replacement part");
        assertThat(settled.depositStatus()).isEqualTo("PARTIALLY_REFUNDED");
        List<DealDtos.PaymentDto> all = deals.rentalDetail(renter, rentalId).payments();
        assertThat(payment(all, "LATE_FEE").method()).isEqualTo("DEPOSIT_ADJUSTMENT");
        assertThat(payment(all, "DAMAGE_CHARGE").amount()).isEqualByComparingTo("200");
        assertThat(payment(all, "DEPOSIT_REFUND").amount()).isEqualByComparingTo("700");
        assertThat(payment(all, "DEPOSIT_REFUND").payer().id()).isEqualTo(owner.getId());
        assertThat(notifications.list(renter)).anyMatch(n -> n.type().equals("DEPOSIT_SETTLED"));
    }

    @Test
    void bookingsNeverOverlapAndBlockedDatesAreRespected() {
        User owner = user(AARAV);
        User bela = user(BELA);
        User chirag = user(CHIRAG);
        Long item = listings.create(owner, free("Scientific calculator", 7), null);
        Long chatA = offers.makeOffer(bela, item, dates(null, TODAY.plusDays(1), TODAY.plusDays(3)));
        Long chatB = offers.makeOffer(chirag, item, dates(null, TODAY.plusDays(2), TODAY.plusDays(4)));
        Long offerB = latestOffer(owner, chatB).id();
        Long loan = offers.acceptOffer(owner, latestOffer(owner, chatA).id()).rentalId();

        DealDtos.RentalDetail detail = deals.rentalDetail(bela, loan);
        assertThat(detail.rental().kind()).isEqualTo("FREE");
        assertThat(detail.payments()).isEmpty();
        assertThat(latestOffer(chirag, chatB).status()).isEqualTo("CANCELLED");
        assertThatThrownBy(() -> offers.acceptOffer(owner, offerB)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> offers.makeOffer(chirag, item, dates(null, TODAY.plusDays(3), TODAY.plusDays(5))))
                .hasMessageContaining("already booked");
        offers.makeOffer(chirag, item, dates(null, TODAY.plusDays(5), TODAY.plusDays(6)));

        listings.blockDates(owner, item, new ListingDtos.BlockRequest(TODAY.plusDays(10), TODAY.plusDays(12), "Exam week"));
        assertThatThrownBy(() -> offers.makeOffer(user(ESHA), item, dates(null, TODAY.plusDays(11), TODAY.plusDays(11))))
                .hasMessageContaining("blocked");
    }

    @Test
    void twoSimultaneousAcceptsSellTheItemOnlyOnce() throws Exception {
        User seller = user(AARAV);
        Long item = listings.create(seller, sale("Mini fridge", 6000, true), null);
        Long chat1 = offers.makeOffer(user(BELA), item, price(5000));
        Long chat2 = offers.makeOffer(user(CHIRAG), item, price(5200));
        Long offer1 = latestOffer(seller, chat1).id();
        Long offer2 = latestOffer(seller, chat2).id();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> a = () -> {
            start.await();
            try {
                offers.acceptOffer(seller, offer1);
                return true;
            } catch (ApiException e) {
                return false;
            }
        };
        Callable<Boolean> b = () -> {
            start.await();
            try {
                offers.acceptOffer(seller, offer2);
                return true;
            } catch (ApiException e) {
                return false;
            }
        };
        Future<Boolean> fa = pool.submit(a);
        Future<Boolean> fb = pool.submit(b);
        start.countDown();
        int wins = (fa.get() ? 1 : 0) + (fb.get() ? 1 : 0);
        pool.shutdown();
        assertThat(wins).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sales WHERE listing_id = ? AND status <> 'CANCELLED'",
                Integer.class, item)).isEqualTo(1);
    }

    @Test
    void offerRules() {
        User seller = user(AARAV);
        User buyer = user(BELA);
        Long fixed = listings.create(seller, sale("Engineering drawing kit", 800, false), null);
        assertThatThrownBy(() -> offers.makeOffer(seller, fixed, price(800))).hasMessageContaining("own listing");
        assertThatThrownBy(() -> offers.makeOffer(user(DEV), fixed, price(800))).hasMessageContaining("Verify");
        assertThatThrownBy(() -> offers.makeOffer(buyer, fixed, price(700))).hasMessageContaining("fixed");
        offers.makeOffer(buyer, fixed, price(800));

        Long cycle = listings.create(seller, sale("Hero Sprint cycle", 4000, true), null);
        assertThatThrownBy(() -> offers.makeOffer(buyer, cycle, price(4500))).hasMessageContaining("higher than");
        assertThatThrownBy(() -> offers.makeOffer(buyer, cycle, price(500))).hasMessageContaining("too low");
        Long chat = offers.makeOffer(buyer, cycle, price(3000));
        Long first = latestOffer(buyer, chat).id();
        assertThatThrownBy(() -> offers.acceptOffer(buyer, first)).hasMessageContaining("You made this offer");
        offers.makeOffer(buyer, cycle, price(3200));
        List<NegotiationDtos.OfferDto> history = offers.conversation(buyer, chat).offers();
        assertThat(history.get(0).status()).isEqualTo("WITHDRAWN");
        Long latest = history.get(1).id();
        offers.withdrawOffer(buyer, latest);
        assertThatThrownBy(() -> offers.acceptOffer(seller, latest)).hasMessageContaining("withdrawn");

        Long late = offers.makeOffer(user(CHIRAG), cycle, price(3500));
        Long lateOffer = latestOffer(seller, late).id();
        jdbc.update("UPDATE offers SET expires_at = LOCALTIMESTAMP - INTERVAL '1 minute' WHERE id = ?", lateOffer);
        assertThatThrownBy(() -> offers.acceptOffer(seller, lateOffer)).hasMessageContaining("expired");
        assertThat(offers.expireOffers()).isEqualTo(1);
        assertThat(latestOffer(seller, late).status()).isEqualTo("EXPIRED");
        assertThat(notifications.list(user(CHIRAG))).anyMatch(n -> n.type().equals("OFFER_EXPIRED"));

        assertThatThrownBy(() -> auth.login("farhan@thapar.test", "Student@123")).hasMessageContaining("suspended");
        assertThatThrownBy(() -> offers.makeOffer(user(ADMIN), cycle, price(3500))).hasMessageContaining("Admin accounts");
    }

    @Test
    void registrationNeedsCollegeEmailAndOtpUnlocksTrading() {
        assertThatThrownBy(() -> auth.register(new UserDtos.RegisterRequest("Riya Sen", "TEST0100", "riya.sen@gmail.com",
                "+91 91111 11111", 1L, 2, 1L, "Campus2026"))).hasMessageContaining("official");
        assertThatThrownBy(() -> auth.register(new UserDtos.RegisterRequest("Riya Sen", "TEST0002", "riya.sen@thapar.edu",
                "+91 91111 11111", 1L, 2, 1L, "Campus2026"))).hasMessageContaining("roll number already exists");

        User riya = auth.register(new UserDtos.RegisterRequest("Riya Sen", "test 0100", "Riya.Sen@thapar.edu",
                "+91 91111 11111", 1L, 2, 1L, "Campus2026"));
        assertThat(riya.getRollNumber()).isEqualTo("TEST0100");
        assertThat(riya.getEmail()).isEqualTo("riya.sen@thapar.edu");
        VerificationService.Dispatch dispatch = verification.sendCode(riya);
        assertThat(dispatch.demo()).isTrue();

        Long item = listings.create(user(AARAV), sale("Desk lamp", 600, true), null);
        assertThatThrownBy(() -> offers.makeOffer(riya, item, price(500))).hasMessageContaining("Verify");

        List<UserDtos.OutboxMessage> inbox = userService.demoInbox(riya);
        assertThat(inbox).hasSize(1);
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(inbox.get(0).body());
        assertThat(m.find()).isTrue();
        String code = m.group(1);
        String wrong = code.equals("000000") ? "111111" : "000000";
        assertThat(verification.checkCode(riya, wrong).problem()).contains("4 attempts left");
        assertThatThrownBy(() -> verification.sendCode(riya)).hasMessageContaining("wait");
        assertThat(verification.checkCode(riya, code).verified()).isTrue();

        User verified = user("riya.sen@thapar.edu");
        assertThat(verified.isVerified()).isTrue();
        offers.makeOffer(verified, item, price(500));
        assertThat(auth.login("test0100", "Campus2026").getFullName()).isEqualTo("Riya Sen");
    }

    @Test
    void trustAndSafetyFlagsAreExplainedAndOnlyAdminsDecide() {
        User seller = user(AARAV);
        User adminUser = user(ADMIN);
        Long item = listings.create(seller, sale("AirPods Pro (sealed)", 2500, true), null);
        Long case1 = complaints.file(user(BELA), new ComplaintService.ComplaintRequest(Complaint.Category.FAKE_LISTING,
                "The photos are copied from a shopping site and the seller refuses to show the box.", null, item, null, null, null), null);
        complaints.file(user(CHIRAG), new ComplaintService.ComplaintRequest(Complaint.Category.MISLEADING_DESCRIPTION,
                "Listed as sealed, but the seller admitted in chat that they were used for a year.", null, item, null, null, null), null);

        TrustDtos.ScanResult scan = trust.scan();
        assertThat(scan.raised()).isGreaterThanOrEqualTo(4);
        TrustSafetyService.AccountReview review = trust.review(seller.getId());
        assertThat(review.flags()).anyMatch(f -> f.indicator().equals("MULTIPLE_COMPLAINTS")
                && f.evidence().contains("2 complaints from 2 different students"));
        assertThat(review.risk().score()).isGreaterThanOrEqualTo(40);
        assertThat(review.risk().priority()).isEqualTo("HIGH");
        User untouched = user(AARAV);
        assertThat(untouched.getStatus()).isEqualTo(User.Status.ACTIVE);
        assertThat(untouched.getTrustCategory()).isEqualTo(User.TrustCategory.NORMAL);
        assertThat(trust.accounts(true)).anyMatch(r -> r.userId().equals(user(ESHA).getId()));

        assertThatThrownBy(() -> trust.act(adminUser, seller.getId(), AdminAction.Type.SUSPEND, "bad", null))
                .hasMessageContaining("reason");
        assertThatThrownBy(() -> trust.act(adminUser, seller.getId(), AdminAction.Type.CONFIRM_VIOLATION,
                "Confirmed after reviewing the chat logs", null)).hasMessageContaining("investigation");
        trust.act(adminUser, seller.getId(), AdminAction.Type.OPEN_INVESTIGATION, "Two independent complaints about one listing", null);
        trust.act(adminUser, seller.getId(), AdminAction.Type.RESTRICT_TRADING, "Trading paused while we investigate", 7);
        Long other = listings.create(user(BELA), sale("Notebook bundle", 300, true), null);
        assertThatThrownBy(() -> offers.makeOffer(user(AARAV), other, price(250))).hasMessageContaining("restricted");
        trust.act(adminUser, seller.getId(), AdminAction.Type.SUSPEND, "Counterfeit goods confirmed by two buyers", null);
        assertThatThrownBy(() -> auth.login(AARAV, "Student@123")).hasMessageContaining("suspended");
        assertThatThrownBy(() -> trust.act(adminUser, adminUser.getId(), AdminAction.Type.WARN, "Self action is refused", null))
                .hasMessageContaining("own account");

        List<TrustDtos.AuditEntry> log = admin.auditLog();
        assertThat(log.get(0).action()).isEqualTo("SUSPEND");
        assertThat(log.get(0).reason()).isEqualTo("Counterfeit goods confirmed by two buyers");

        TrustDtos.FlagDto shared = trust.review(user(ESHA).getId()).flags().stream()
                .filter(f -> f.indicator().equals("SHARED_REGISTRATION_DETAILS")).findFirst().orElseThrow();
        trust.dismissFlag(adminUser, shared.id(), "Siblings sharing a family phone, checked in person");
        trust.scan();
        assertThat(trust.review(user(ESHA).getId()).flags()).anyMatch(f -> f.id().equals(shared.id()) && f.status().equals("DISMISSED"));

        complaints.startReview(adminUser, case1);
        complaints.requestInfo(adminUser, case1, "Please share the original purchase invoice.");
        trust.act(adminUser, seller.getId(), AdminAction.Type.RESTORE, "Appeal accepted after checking the invoice", null);
        complaints.addEvidence(user(AARAV), case1, "Here is the invoice from the store.", null);
        complaints.resolve(adminUser, case1, new ComplaintService.ResolveRequest(Complaint.Outcome.NOT_UPHELD,
                "Invoice confirms the product is genuine.", false));
        ComplaintService.CaseFile file = complaints.caseFile(adminUser, case1);
        assertThat(file.complaint().status()).isEqualTo("RESOLVED");
        assertThat(file.evidence()).hasSize(1);
        assertThat(file.history()).hasSize(3);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM admin_actions")).hasMessageContaining("append-only");
    }

    @Test
    void depositDisputeWithEvidenceIsResolvedByAdmin() throws IOException {
        User owner = user(AARAV);
        User renter = user(BELA);
        Long item = listings.create(owner, rent("Projector", 200, null, 1000, 50, 1, 7), null);
        Long chat = offers.makeOffer(renter, item, dates(400L, TODAY, TODAY.plusDays(1)));
        Long rentalId = offers.acceptOffer(owner, latestOffer(owner, chat).id()).rentalId();
        handoffs.verify(owner, deals.rentalDetail(renter, rentalId).code().payload());
        handoffs.verify(owner, deals.rentalDetail(renter, rentalId).code().payload());
        deals.settleDeposit(owner, rentalId, rs(400), "Lens cover cracked during the rental");

        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(160, 120, BufferedImage.TYPE_INT_RGB), "png", png);
        MockMultipartFile photo = new MockMultipartFile("images", "photo.png", "image/png", png.toByteArray());
        assertThatThrownBy(() -> complaints.file(renter, new ComplaintService.ComplaintRequest(Complaint.Category.PAYMENT_DISPUTE,
                "Short", null, null, rentalId, null, null), null)).hasMessageContaining("20 to 2000");
        Long caseId = complaints.file(renter, new ComplaintService.ComplaintRequest(Complaint.Category.PAYMENT_DISPUTE,
                "The lens cover was already cracked at pickup; see the photo I took at the handoff.", null, null, rentalId, null, null),
                List.of(photo));
        assertThat(deals.rentalDetail(owner, rentalId).rental().depositStatus()).isEqualTo("DISPUTED");
        ComplaintService.CaseFile file = complaints.caseFile(renter, caseId);
        assertThat(file.complaint().reportedUser().id()).isEqualTo(owner.getId());
        assertThat(file.complaint().dealReference()).isEqualTo("Rental #" + rentalId);
        assertThat(file.evidence()).hasSize(1);
        assertThat(file.evidence().get(0).privateImage()).isTrue();
        assertThat(complaints.caseFile(owner, caseId).evidence()).isEmpty();
        assertThat(complaints.evidenceImage(renter, caseId, file.evidence().get(0).id()).exists()).isTrue();

        complaints.resolve(user(ADMIN), caseId, new ComplaintService.ResolveRequest(Complaint.Outcome.UPHELD,
                "Pickup photo shows the crack was there before.", true));
        assertThat(deals.rentalDetail(owner, rentalId).rental().depositStatus()).isEqualTo("REFUNDED");
        List<DealDtos.PaymentDto> payments = deals.rentalDetail(owner, rentalId).payments();
        assertThat(payment(payments, "DAMAGE_CHARGE").status()).isEqualTo("REFUNDED");
        assertThat(payments.stream().filter(p -> p.purpose().equals("DEPOSIT_REFUND")).count()).isEqualTo(2);
    }

    @Test
    void adminListingRemovalCancelsOpenDealsAndIsAudited() {
        User seller = user(AARAV);
        User buyer = user(BELA);
        User adminUser = user(ADMIN);
        Long item = listings.create(seller, sale("Gaming mouse", 1200, true), null);
        Long chat = offers.makeOffer(buyer, item, price(1200));
        Long saleId = offers.acceptOffer(seller, latestOffer(seller, chat).id()).saleId();
        deals.pay(buyer, deals.saleDetail(buyer, saleId).payments().get(0).id());

        assertThatThrownBy(() -> admin.removeListing(adminUser, item, "spam")).hasMessageContaining("Explain");
        admin.removeListing(adminUser, item, "Prohibited item category on campus");
        DealDtos.SaleDetail cancelled = deals.saleDetail(buyer, saleId);
        assertThat(cancelled.sale().status()).isEqualTo("CANCELLED");
        assertThat(cancelled.sale().cancelledBy()).isEqualTo("LendLoop");
        assertThat(cancelled.payments().get(0).status()).isEqualTo("REFUNDED");
        assertThatThrownBy(() -> listings.detail(buyer, item)).hasMessageContaining("no longer available");
        admin.restoreListing(adminUser, item, "Owner showed the item is allowed");
        assertThat(listings.detail(seller, item).card().status()).isEqualTo("AVAILABLE");
        assertThat(admin.auditLog().get(0).action()).isEqualTo("RESTORE_LISTING");
    }

    @Test
    void maintenanceExpiresListingsClosesMissedPickupsAndRefundsForgottenDeposits() {
        User owner = user(AARAV);
        Long old = listings.create(owner, sale("Old monitor", 3000, true), null);
        Long chat = offers.makeOffer(user(BELA), old, price(2500));
        jdbc.update("UPDATE listings SET expires_at = LOCALTIMESTAMP - INTERVAL '1 hour' WHERE id = ?", old);

        Long umbrella = listings.create(owner, free("Umbrella", 5), null);
        Long chat2 = offers.makeOffer(user(CHIRAG), umbrella, dates(null, TODAY, TODAY.plusDays(1)));
        Long missed = offers.acceptOffer(owner, latestOffer(owner, chat2).id()).rentalId();
        jdbc.update("UPDATE rentals SET start_date = CURRENT_DATE - 5, end_date = CURRENT_DATE - 3 WHERE id = ?", missed);

        Long projector = listings.create(owner, rent("Projector", 200, null, 500, 50, 1, 7), null);
        Long chat3 = offers.makeOffer(user(ESHA), projector, dates(400L, TODAY, TODAY.plusDays(1)));
        Long forgotten = offers.acceptOffer(owner, latestOffer(owner, chat3).id()).rentalId();
        handoffs.verify(owner, deals.rentalDetail(user(ESHA), forgotten).code().payload());
        handoffs.verify(owner, deals.rentalDetail(user(ESHA), forgotten).code().payload());
        jdbc.update("UPDATE rentals SET returned_at = LOCALTIMESTAMP - INTERVAL '8 days', "
                + "picked_up_at = LOCALTIMESTAMP - INTERVAL '9 days' WHERE id = ?", forgotten);

        MaintenanceJob.Summary summary = maintenance.run();
        assertThat(summary.expiredListings()).isEqualTo(1);
        assertThat(summary.missedPickups()).isEqualTo(1);
        assertThat(summary.autoRefunds()).isEqualTo(1);
        assertThat(listings.detail(owner, old).card().status()).isEqualTo("EXPIRED");
        assertThat(latestOffer(owner, chat).status()).isEqualTo("CANCELLED");
        assertThat(deals.rentalDetail(owner, missed).rental().status()).isEqualTo("CANCELLED");
        assertThat(deals.rentalDetail(owner, forgotten).rental().depositStatus()).isEqualTo("REFUNDED");
        assertThat(maintenance.run().total()).isZero();

        listings.renew(owner, old);
        assertThat(listings.detail(owner, old).card().status()).isEqualTo("AVAILABLE");
    }

    @Test
    void discoveryFeatures() {
        User owner = user(AARAV);
        User viewer = user(BELA);
        Long a = listings.create(owner, sale("Arduino starter kit", 1500, true), null);
        listings.create(owner, sale("Arduino Uno board", 900, true), null);
        listings.create(owner, sale("Arduino Nano kit", 800, true), null);
        listings.create(owner, sale("Arduino Mega board", 1100, true), null);
        Long pendrive = listings.create(owner, sale("USB pen drive", 400, true), null);

        ListingDtos.Detail detail = listings.detail(viewer, a);
        assertThat(detail.insight().sampleSize()).isEqualTo(3);
        assertThat(detail.insight().verdict()).isEqualTo("ABOVE_TYPICAL");
        assertThat(listings.detail(viewer, pendrive).insight().verdict()).isNull();

        assertThat(listings.toggleSaved(viewer, a)).isTrue();
        assertThat(listings.saved(viewer)).extracting(ListingDtos.Card::id).containsExactly(a);
        ListingDtos.Discover discover = listings.discover(viewer);
        assertThat(discover.recentlyViewed()).extracting(ListingDtos.Card::id).contains(a);
        assertThat(discover.trending().get(0).id()).isEqualTo(a);
        assertThat(discover.recommended()).isNotEmpty();

        listings.update(owner, a, sale("Arduino starter kit", 1200, true), null, false);
        assertThat(notifications.list(viewer)).anyMatch(n -> n.type().equals("PRICE_DROP"));
        assertThat(listings.toggleSaved(viewer, a)).isFalse();
    }
}
