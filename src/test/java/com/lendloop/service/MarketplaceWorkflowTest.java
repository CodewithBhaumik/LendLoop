package com.lendloop.service;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.lendloop.dao.VerificationDao;
import com.lendloop.database.Database;
import com.lendloop.database.DatabaseConfig;
import com.lendloop.database.DatabaseInstaller;
import com.lendloop.model.AccountRisk;
import com.lendloop.model.AdminAction;
import com.lendloop.model.AdminActionType;
import com.lendloop.model.Complaint;
import com.lendloop.model.ComplaintCategory;
import com.lendloop.model.ComplaintStatus;
import com.lendloop.model.DepositStatus;
import com.lendloop.model.EmailMessage;
import com.lendloop.model.Item;
import com.lendloop.model.ItemCondition;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.ListingType;
import com.lendloop.model.NotificationType;
import com.lendloop.model.Offer;
import com.lendloop.model.OfferStatus;
import com.lendloop.model.Payment;
import com.lendloop.model.PaymentMethod;
import com.lendloop.model.PaymentPurpose;
import com.lendloop.model.PaymentStatus;
import com.lendloop.model.PriceInsight;
import com.lendloop.model.QrPurpose;
import com.lendloop.model.QrVerification;
import com.lendloop.model.Rental;
import com.lendloop.model.RentalStatus;
import com.lendloop.model.RiskFlag;
import com.lendloop.model.RiskIndicator;
import com.lendloop.model.Sale;
import com.lendloop.model.SaleStatus;
import com.lendloop.model.TrustCategory;
import com.lendloop.model.User;
import com.lendloop.model.UserStatus;
import com.lendloop.utils.AppConfig;
import com.lendloop.utils.Money;
import com.lendloop.utils.PasswordUtil;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests of the marketplace against a real MySQL database. A separate database
 * ({@code lendloop_test}) is rebuilt from {@code schema.sql} plus a small fixture before every
 * test, so the demo database is never touched. Skipped automatically when MySQL is not reachable.
 */
class MarketplaceWorkflowTest {

    private static final String ADMIN = "admin@thapar.test";
    private static final String AARAV = "aarav@thapar.test";
    private static final String BELA = "bela@thapar.test";
    private static final String CHIRAG = "chirag@thapar.test";
    private static final String DEV = "dev@thapar.test";
    private static final String ESHA = "esha@thapar.test";
    private static final String FARHAN = "farhan@thapar.test";
    private static final LocalDate TODAY = LocalDate.now();

    @TempDir
    static Path uploads;

    /** In-memory SMTP server on port 3025 for the e-mail test. */
    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP).withPerMethodLifecycle(false);

    private static DatabaseConfig original;
    private static String fixture;

    @BeforeAll
    static void connect() throws IOException {
        original = DatabaseConfig.load();
        Database.configure(original);
        Database.Status status = Database.checkStatus();
        Assumptions.assumeTrue(status == Database.Status.OK || status == Database.Status.DATABASE_MISSING
                || status == Database.Status.SCHEMA_MISSING, "MySQL not available: " + status);
        try (InputStream in = MarketplaceWorkflowTest.class.getResourceAsStream("/fixture.sql")) {
            fixture = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("{{ADMIN_HASH}}", PasswordUtil.hash("Admin@123".toCharArray()))
                    .replace("{{STUDENT_HASH}}", PasswordUtil.hash("Student@123".toCharArray()));
        }
        AppConfig.set("uploads.dir", uploads.toString());
    }

    @BeforeEach
    void freshDatabase() {
        Database.configure(original);
        DatabaseInstaller.installSchemaInto("lendloop_test", fixture);
        Database.configure(original.withDatabase("lendloop_test"));
    }

    @AfterAll
    static void restore() {
        if (original != null) {
            Database.configure(original);
        }
    }

    // ---- helpers ----------------------------------------------------------------------------

    private static AppContext as(String email) {
        AppContext ctx = new AppContext(new MailService(new VerificationDao(), null));
        ctx.auth().login(email, (email.equals(ADMIN) ? "Admin@123" : "Student@123").toCharArray());
        return ctx;
    }

    private static BigDecimal rs(long rupees) {
        return Money.of(rupees);
    }

    private static void sql(String statement, Object... params) {
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(statement)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String scalar(String query, Object... params) {
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Item base(String title) {
        Item i = new Item();
        i.setTitle(title);
        i.setDescription("A well kept " + title.toLowerCase() + " for campus use.");
        i.setCategoryId(1);
        i.setCondition(ItemCondition.GOOD);
        i.setPickupLocationId(1);
        return i;
    }

    private static Item sale(String title, long price, boolean negotiable) {
        Item i = base(title);
        i.setListingType(ListingType.SALE);
        i.setSalePrice(rs(price));
        i.setNegotiable(negotiable);
        return i;
    }

    private static Item rent(String title, long daily, Long weekly, long deposit, long lateFee, int min, int max) {
        Item i = base(title);
        i.setListingType(ListingType.RENT);
        i.setRentDaily(rs(daily));
        i.setRentWeekly(weekly == null ? null : rs(weekly));
        i.setSecurityDeposit(rs(deposit));
        i.setLateFeeDaily(rs(lateFee));
        i.setMinDays(min);
        i.setMaxDays(max);
        i.setNegotiable(true);
        return i;
    }

    private static Item free(String title, int maxDays) {
        Item i = base(title);
        i.setListingType(ListingType.FREE);
        i.setMinDays(1);
        i.setMaxDays(maxDays);
        return i;
    }

    private static Offer latestOffer(AppContext ctx, int negotiationId) {
        List<Offer> offers = ctx.offers().conversation(negotiationId).offers();
        return offers.get(offers.size() - 1);
    }

    private static int userId(String email) {
        return Integer.parseInt(scalar("SELECT user_id FROM users WHERE email = ?", email));
    }

    private static Payment payment(List<Payment> payments, PaymentPurpose purpose) {
        return payments.stream().filter(p -> p.getPurpose() == purpose).findFirst().orElseThrow();
    }

    /** Creates a rental with a deposit, picks it up and returns it on time. */
    private static int rentedAndReturned(AppContext owner, AppContext renter, long deposit) {
        int item = owner.items().create(rent("Projector", 200, null, deposit, 50, 1, 7), null);
        int neg = renter.offers().makeOffer(item, rs(400), TODAY, TODAY.plusDays(1), null);
        int rentalId = owner.offers().acceptOffer(latestOffer(owner, neg).getId()).rentalId();
        owner.qr().verify(renter.qr().codeForRental(rentalId).orElseThrow().getPayload());
        owner.qr().verify(renter.qr().codeForRental(rentalId).orElseThrow().getPayload());
        return rentalId;
    }

    // ---- tests --------------------------------------------------------------------------------

    /** The example from the brief: listed at ₹1,500, offer ₹1,000, counter ₹1,250, accepted. */
    @Test
    void saleBargainingHandoffAndReviews() {
        AppContext seller = as(AARAV);
        int item = seller.items().create(sale("Casio FX-991EX calculator", 1500, true), null);
        AppContext buyer = as(BELA);
        AppContext other = as(CHIRAG);

        int neg = buyer.offers().makeOffer(item, rs(1000), null, null, "Can you do 1000?");
        Offer first = latestOffer(seller, neg);
        assertEquals(OfferStatus.PENDING, first.getStatus());
        assertEquals(rs(1000), first.getAmount());

        seller.offers().counterOffer(first.getId(), rs(1250), null, null, "Let's meet halfway");
        List<Offer> history = buyer.offers().conversation(neg).offers();
        assertEquals(OfferStatus.COUNTERED, history.get(0).getStatus());
        Offer counter = history.get(1);
        assertEquals(rs(1250), counter.getAmount());
        assertEquals(first.getId(), counter.getParentOfferId());

        int otherNeg = other.offers().makeOffer(item, rs(1100), null, null, null);
        assertThrows(ServiceException.class, () -> seller.offers().acceptOffer(counter.getId()), "own counter");

        OfferService.Deal deal = buyer.offers().acceptOffer(counter.getId());
        assertNotNull(deal.saleId());
        Sale sale = buyer.deals().sale(deal.saleId());
        assertEquals(SaleStatus.AWAITING_HANDOFF, sale.getStatus());
        assertEquals(rs(1250), sale.getAgreedPrice());
        assertEquals(rs(250), sale.getSaving());
        assertEquals(ItemStatus.RESERVED, seller.items().getItem(item).getStatus());
        assertEquals(OfferStatus.CANCELLED, latestOffer(other, otherNeg).getStatus(), "competing offer closed");
        assertThrows(ServiceException.class, () -> other.offers().makeOffer(item, rs(1400), null, null, null));

        QrVerification code = buyer.qr().codeForSale(sale.getId()).orElseThrow();
        assertEquals(QrPurpose.HANDOFF, code.getPurpose());
        assertThrows(ServiceException.class, () -> other.qr().verify(code.getPayload()), "only the seller verifies");
        QrService.Preview preview = seller.qr().preview(code.getDisplayCode());
        assertTrue(preview.canVerify());
        assertEquals(rs(1250), preview.cashToCollect());
        QrService.Result result = seller.qr().verify(code.getPayload());
        assertEquals(rs(1250), result.cashCollected());
        assertThrows(ServiceException.class, () -> seller.qr().verify(code.getPayload()), "single use");

        assertEquals(SaleStatus.COMPLETED, buyer.deals().sale(sale.getId()).getStatus());
        assertEquals(ItemStatus.SOLD, seller.items().getItem(item).getStatus());
        Payment paid = buyer.deals().paymentsForSale(sale.getId()).get(0);
        assertEquals(PaymentStatus.PAID, paid.getStatus());
        assertEquals(PaymentMethod.CASH, paid.getMethod());
        assertTrue(paid.getReceiptNo().matches("LL-\\d{4}-\\d{6}"), paid.getReceiptNo());

        buyer.reviews().reviewSale(sale.getId(), 5, "Exactly as described");
        seller.reviews().reviewSale(sale.getId(), 4, null);
        assertThrows(ServiceException.class, () -> buyer.reviews().reviewSale(sale.getId(), 3, null), "one review each");
        assertEquals(5.0, seller.users().stats(userId(AARAV)).avgRating(), 0.001);
    }

    @Test
    void rentalPaymentsPickupLateReturnAndDepositSettlement() {
        AppContext owner = as(AARAV);
        AppContext renter = as(BELA);
        int item = owner.items().create(rent("Trekking tent", 100, 500L, 1000, 50, 1, 14), null);
        Item listing = renter.items().viewItem(item);
        assertEquals(rs(800), OfferService.quote(listing, TODAY, TODAY.plusDays(9)).amount(), "1 week + 3 days");
        assertEquals(rs(300), OfferService.quote(listing, TODAY, TODAY.plusDays(2)).amount());

        assertThrows(ServiceException.class, () -> renter.offers().makeOffer(item, rs(400), TODAY, TODAY.plusDays(2), null),
                "more than the calculated rent");
        assertThrows(ServiceException.class, () -> renter.offers().makeOffer(item, rs(250), TODAY, TODAY.plusDays(20), null),
                "longer than the maximum");
        int neg = renter.offers().makeOffer(item, rs(250), TODAY, TODAY.plusDays(2), "Weekend trek");
        int rentalId = owner.offers().acceptOffer(latestOffer(owner, neg).getId()).rentalId();

        Rental rental = renter.deals().rental(rentalId);
        assertEquals(ListingType.RENT, rental.getKind());
        assertEquals(rs(250), rental.getRentalCharge());
        assertEquals(DepositStatus.PENDING, rental.getDepositStatus());
        assertEquals(rs(1250), rental.getAmountDue());

        Payment fee = payment(renter.deals().paymentsForRental(rentalId), PaymentPurpose.RENTAL_FEE);
        assertThrows(ServiceException.class, () -> owner.deals().pay(fee.getId()), "only the payer pays");
        Payment paid = renter.deals().pay(fee.getId());
        assertEquals(PaymentStatus.PAID, paid.getStatus());
        assertEquals(PaymentMethod.SIMULATED_UPI, paid.getMethod());
        assertTrue(paid.getReference().startsWith("SIM"));
        assertNotNull(paid.getReceiptNo());

        QrVerification pickup = renter.qr().codeForRental(rentalId).orElseThrow();
        assertEquals(rs(1000), owner.qr().preview(pickup.getPayload()).cashToCollect(), "deposit still unpaid");
        assertEquals(rs(1000), owner.qr().verify(pickup.getPayload()).cashCollected());
        rental = renter.deals().rental(rentalId);
        assertEquals(RentalStatus.ACTIVE, rental.getStatus());
        assertEquals(DepositStatus.HELD, rental.getDepositStatus());

        // Two days late
        sql("UPDATE rental_transactions SET start_date = CURDATE() - INTERVAL 4 DAY, end_date = CURDATE() - INTERVAL 2 DAY, "
                + "picked_up_at = NOW() - INTERVAL 4 DAY WHERE rental_id = ?", rentalId);
        QrVerification ret = renter.qr().codeForRental(rentalId).orElseThrow();
        assertEquals(QrPurpose.RETURN, ret.getPurpose());
        QrService.Result returned = owner.qr().verify(ret.getDisplayCode());
        assertEquals(2, returned.lateDays());
        assertEquals(rs(100), returned.lateFee());

        Rental done = owner.deals().rental(rentalId);
        assertEquals(RentalStatus.RETURNED, done.getStatus());
        assertEquals(rs(100), done.getLateFeeCharged());
        assertThrows(ServiceException.class, () -> owner.deals().settleDeposit(rentalId, rs(200), "scratch"), "reason too short");
        assertThrows(ServiceException.class, () -> renter.deals().settleDeposit(rentalId, BigDecimal.ZERO, null), "owner only");
        DealService.Settlement preview = DealService.previewSettlement(done, rs(200));
        assertEquals(rs(700), preview.refund());
        assertEquals(rs(300), preview.deductedFromDeposit());

        Rental settled = owner.deals().settleDeposit(rentalId, rs(200), "Tent pole bent, needs a replacement part");
        assertEquals(DepositStatus.PARTIALLY_REFUNDED, settled.getDepositStatus());
        assertEquals(rs(300), settled.getDepositDeduction());
        List<Payment> payments = renter.deals().paymentsForRental(rentalId);
        assertEquals(PaymentMethod.DEPOSIT_ADJUSTMENT, payment(payments, PaymentPurpose.LATE_FEE).getMethod());
        assertEquals(rs(200), payment(payments, PaymentPurpose.DAMAGE_CHARGE).getAmount());
        Payment refund = payment(payments, PaymentPurpose.DEPOSIT_REFUND);
        assertEquals(rs(700), refund.getAmount());
        assertEquals(userId(AARAV), refund.getPayerId());
        assertTrue(as(BELA).notifications().list(false).stream().anyMatch(n -> n.getType() == NotificationType.DEPOSIT_SETTLED));
    }

    @Test
    void bookingsNeverOverlapAndBlockedDatesAreRespected() {
        AppContext owner = as(AARAV);
        AppContext bela = as(BELA);
        AppContext chirag = as(CHIRAG);
        int item = owner.items().create(free("Scientific calculator", 7), null);

        int negA = bela.offers().makeOffer(item, null, TODAY.plusDays(1), TODAY.plusDays(3), "For my exam");
        int negB = chirag.offers().makeOffer(item, null, TODAY.plusDays(2), TODAY.plusDays(4), null);
        Offer b = latestOffer(owner, negB);
        OfferService.Deal deal = owner.offers().acceptOffer(latestOffer(owner, negA).getId());
        Rental loan = bela.deals().rental(deal.rentalId());
        assertEquals(ListingType.FREE, loan.getKind());
        assertEquals(0, loan.getRentalCharge().signum());
        assertTrue(bela.deals().paymentsForRental(loan.getId()).isEmpty(), "free loans have no payments");

        assertEquals(OfferStatus.CANCELLED, latestOffer(chirag, negB).getStatus(), "overlapping request closed");
        assertThrows(ServiceException.class, () -> owner.offers().acceptOffer(b.getId()));
        assertThrows(ServiceException.class,
                () -> chirag.offers().makeOffer(item, null, TODAY.plusDays(3), TODAY.plusDays(5), null), "dates taken");
        chirag.offers().makeOffer(item, null, TODAY.plusDays(5), TODAY.plusDays(6), null);

        owner.items().blockDates(item, TODAY.plusDays(10), TODAY.plusDays(12), "Exam week");
        assertThrows(ServiceException.class,
                () -> as(ESHA).offers().makeOffer(item, null, TODAY.plusDays(11), TODAY.plusDays(11), null), "blocked by owner");
    }

    @Test
    void twoSimultaneousAcceptsSellTheItemOnlyOnce() throws Exception {
        AppContext seller1 = as(AARAV);
        AppContext seller2 = as(AARAV);
        int item = seller1.items().create(sale("Mini fridge", 6000, true), null);
        int n1 = as(BELA).offers().makeOffer(item, rs(5000), null, null, null);
        int n2 = as(CHIRAG).offers().makeOffer(item, rs(5200), null, null, null);
        int o1 = latestOffer(seller1, n1).getId();
        int o2 = latestOffer(seller1, n2).getId();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> a = () -> {
            start.await();
            try {
                seller1.offers().acceptOffer(o1);
                return true;
            } catch (ServiceException e) {
                return false;
            }
        };
        Callable<Boolean> b = () -> {
            start.await();
            try {
                seller2.offers().acceptOffer(o2);
                return true;
            } catch (ServiceException e) {
                return false;
            }
        };
        Future<Boolean> fa = pool.submit(a);
        Future<Boolean> fb = pool.submit(b);
        start.countDown();
        int wins = (fa.get() ? 1 : 0) + (fb.get() ? 1 : 0);
        pool.shutdown();
        assertEquals(1, wins);
        assertEquals("1", scalar("SELECT COUNT(*) FROM sale_transactions WHERE item_id = ? AND status <> 'CANCELLED'", item));
    }

    @Test
    void offerRules() {
        AppContext seller = as(AARAV);
        AppContext buyer = as(BELA);
        int fixed = seller.items().create(sale("Engineering drawing kit", 800, false), null);
        assertThrows(ServiceException.class, () -> seller.offers().makeOffer(fixed, rs(800), null, null, null), "own listing");
        ServiceException unverified = assertThrows(ServiceException.class,
                () -> as(DEV).offers().makeOffer(fixed, rs(800), null, null, null));
        assertTrue(unverified.getMessage().contains("Verify"));
        assertThrows(ServiceException.class, () -> buyer.offers().makeOffer(fixed, rs(700), null, null, null), "fixed price");
        buyer.offers().makeOffer(fixed, rs(800), null, null, null);

        int cycle = seller.items().create(sale("Hero Sprint cycle", 4000, true), null);
        assertThrows(ServiceException.class, () -> buyer.offers().makeOffer(cycle, rs(4500), null, null, null), "above price");
        assertThrows(ServiceException.class, () -> buyer.offers().makeOffer(cycle, rs(500), null, null, null), "below 25%");
        int neg = buyer.offers().makeOffer(cycle, rs(3000), null, null, null);
        Offer o = latestOffer(buyer, neg);
        assertThrows(ServiceException.class, () -> buyer.offers().acceptOffer(o.getId()), "maker cannot accept");
        buyer.offers().makeOffer(cycle, rs(3200), null, null, "Slightly better");
        List<Offer> offers = buyer.offers().conversation(neg).offers();
        assertEquals(OfferStatus.WITHDRAWN, offers.get(0).getStatus(), "superseded by the new offer");
        Offer latest = offers.get(1);
        buyer.offers().withdrawOffer(latest.getId());
        assertThrows(ServiceException.class, () -> seller.offers().acceptOffer(latest.getId()));

        int negC = as(CHIRAG).offers().makeOffer(cycle, rs(3500), null, null, null);
        Offer late = latestOffer(seller, negC);
        sql("UPDATE offers SET expires_at = NOW() - INTERVAL 1 MINUTE WHERE offer_id = ?", late.getId());
        assertThrows(ServiceException.class, () -> seller.offers().acceptOffer(late.getId()), "expired");
        assertEquals(1, seller.offers().expireOffers());
        assertEquals(OfferStatus.EXPIRED, latestOffer(seller, negC).getStatus());
        assertTrue(as(CHIRAG).notifications().list(false).stream().anyMatch(n -> n.getType() == NotificationType.OFFER_EXPIRED));

        assertThrows(ServiceException.class, () -> as(FARHAN), "suspended account cannot sign in");
        assertThrows(ServiceException.class, () -> as(ADMIN).offers().makeOffer(cycle, rs(3500), null, null, null), "admins don't trade");
    }

    @Test
    void registrationNeedsCollegeEmailAndOtpUnlocksTrading() {
        AppContext ctx = new AppContext(new MailService(new VerificationDao(), null));
        char[] pw = "Campus@2026".toCharArray();
        assertThrows(ServiceException.class, () -> ctx.auth().register(new AuthService.Registration("Riya Sen", "TEST0100",
                "riya.sen@gmail.com", "+91 91111 11111", 1, 2, 1, pw, pw)), "personal e-mail rejected");
        assertThrows(ServiceException.class, () -> ctx.auth().register(new AuthService.Registration("Riya Sen", "TEST0002",
                "riya.sen@thapar.edu", "+91 91111 11111", 1, 2, 1, pw, pw)), "duplicate roll number");

        AuthService.Registered reg = ctx.auth().register(new AuthService.Registration("Riya Sen", "test 0100",
                "Riya.Sen@thapar.edu", "+91 91111 11111", 1, 2, 1, pw, pw));
        assertEquals("TEST0100", reg.user().getRollNumber());
        assertEquals("riya.sen@thapar.edu", reg.user().getEmail());
        assertFalse(reg.user().isVerifiedStudent());
        assertTrue(reg.dispatch().isDemo());

        int item = as(AARAV).items().create(sale("Desk lamp", 600, true), null);
        assertThrows(ServiceException.class, () -> ctx.offers().makeOffer(item, rs(500), null, null, null));

        List<EmailMessage> inbox = ctx.verification().demoInbox();
        assertEquals(1, inbox.size());
        String code = extractCode(inbox.get(0).body());
        String wrong = code.equals("000000") ? "111111" : "000000";
        ServiceException e = assertThrows(ServiceException.class, () -> ctx.verification().verifyCode(wrong));
        assertTrue(e.getMessage().contains("4 attempts left"), e.getMessage());
        assertThrows(ServiceException.class, () -> ctx.verification().sendCode(), "resend cooldown");

        User verified = ctx.verification().verifyCode(code);
        assertTrue(verified.isVerifiedStudent());
        assertTrue(verified.isEmailVerified());
        ctx.offers().makeOffer(item, rs(500), null, null, null);

        AppContext again = new AppContext();
        assertEquals("Riya Sen", again.auth().login("test0100", pw).getFullName(), "login with roll number");
    }

    @Test
    void verificationCodeIsDeliveredOverSmtp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        Properties smtp = new Properties();
        smtp.setProperty("mail.smtp.host", "127.0.0.1");
        smtp.setProperty("mail.smtp.port", String.valueOf(ServerSetupTest.SMTP.getPort()));
        smtp.setProperty("mail.smtp.starttls", "false");
        smtp.setProperty("mail.from", "no-reply@lendloop.test");
        AppContext ctx = new AppContext(new MailService(new VerificationDao(), smtp));
        char[] pw = "Campus@2026".toCharArray();
        AuthService.Registered reg = ctx.auth().register(new AuthService.Registration("Kabir Gill", "TEST0200",
                "kabir.gill@thapar.edu", "+91 92222 22222", 2, 3, 1, pw, pw));
        assertEquals(EmailMessage.Channel.SMTP, reg.dispatch().channel());

        MimeMessage[] received = greenMail.getReceivedMessages();
        assertEquals(1, received.length);
        assertEquals("kabir.gill@thapar.edu", received[0].getAllRecipients()[0].toString());
        String code = extractCode(GreenMailUtil.getBody(received[0]));
        String logged = ctx.mail().inbox("kabir.gill@thapar.edu", 5).get(0).body();
        assertFalse(logged.contains(code), "the outbox must not store the code when it was really e-mailed");
        assertTrue(logged.contains("******"));
        assertTrue(ctx.verification().verifyCode(code).isVerifiedStudent());
    }

    private static String extractCode(String body) {
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(body);
        assertTrue(m.find(), body);
        return m.group(1);
    }

    @Test
    void trustAndSafetyFlagsAreExplainedAndOnlyAdminsDecide() {
        AppContext seller = as(AARAV);
        int aarav = userId(AARAV);
        int esha = userId(ESHA);
        int item = seller.items().create(sale("AirPods Pro (sealed)", 2500, true), null);
        int case1 = as(BELA).complaints().file(new ComplaintService.Draft(ComplaintCategory.FAKE_LISTING,
                "The photos are copied from a shopping site and the seller refuses to show the box.", null, item,
                null, null, null, List.of()));
        as(CHIRAG).complaints().file(new ComplaintService.Draft(ComplaintCategory.MISLEADING_DESCRIPTION,
                "Listed as sealed, but the seller admitted in chat that they were used for a year.", null, item,
                null, null, null, List.of()));

        AppContext admin = as(ADMIN);
        TrustSafetyService.ScanResult scan = admin.trust().scan();
        assertTrue(scan.raised() >= 3, "complaints, misleading listing, shared phone x2: " + scan);

        TrustSafetyService.AccountReview review = admin.trust().review(aarav);
        RiskFlag complaints = review.risk().flags().stream()
                .filter(f -> f.indicator() == RiskIndicator.MULTIPLE_COMPLAINTS).findFirst().orElseThrow();
        assertTrue(complaints.evidence().contains("2 complaints from 2 different students"), complaints.evidence());
        assertTrue(review.risk().score() >= 40);
        assertEquals(AccountRisk.Priority.HIGH, review.risk().priority());
        User untouched = admin.users().getUser(aarav);
        assertEquals(UserStatus.ACTIVE, untouched.getStatus(), "a score never acts on its own");
        assertEquals(TrustCategory.NORMAL, untouched.getTrustCategory());
        assertTrue(admin.trust().accounts(true, null).stream().anyMatch(r -> r.user().getId() == esha), "shared phone");

        assertThrows(ServiceException.class, () -> admin.trust().act(aarav, AdminActionType.SUSPEND, "bad", 0), "reason required");
        assertThrows(ServiceException.class, () -> admin.trust().act(aarav, AdminActionType.CONFIRM_VIOLATION,
                "Confirmed after reviewing the chat logs", 0), "investigate first");
        admin.trust().act(aarav, AdminActionType.OPEN_INVESTIGATION, "Two independent complaints about one listing", 0);
        admin.trust().act(aarav, AdminActionType.RESTRICT_TRADING, "Trading paused while we investigate", 7);
        int other = as(BELA).items().create(sale("Notebook bundle", 300, true), null);
        ServiceException restricted = assertThrows(ServiceException.class,
                () -> seller.offers().makeOffer(other, rs(250), null, null, null));
        assertTrue(restricted.getMessage().contains("restricted"));
        admin.trust().act(aarav, AdminActionType.SUSPEND, "Counterfeit goods confirmed by two buyers", 0);
        assertThrows(ServiceException.class, () -> as(AARAV), "suspended");
        assertThrows(ServiceException.class, () -> admin.trust().act(userId(ADMIN), AdminActionType.WARN,
                "Testing self action is refused", 0));

        List<AdminAction> log = admin.admin().auditLog(null, null);
        assertEquals(AdminActionType.SUSPEND, log.get(0).action());
        assertEquals("Counterfeit goods confirmed by two buyers", log.get(0).reason());
        assertEquals(3, log.stream().filter(a -> a.targetUserId() != null && a.targetUserId() == aarav).count());

        RiskFlag shared = admin.trust().review(esha).risk().flags().stream()
                .filter(f -> f.indicator() == RiskIndicator.SHARED_REGISTRATION_DETAILS).findFirst().orElseThrow();
        admin.trust().dismissFlag(shared.id(), "Siblings sharing a family phone, checked in person");
        admin.trust().scan();
        assertEquals(RiskIndicator.FlagStatus.DISMISSED, admin.trust().review(esha).risk().flags().stream()
                .filter(f -> f.id() == shared.id()).findFirst().orElseThrow().status(), "stays dismissed");

        admin.complaints().startReview(case1);
        admin.complaints().requestInfo(case1, "Please share the original purchase invoice.");
        admin.trust().act(aarav, AdminActionType.RESTORE, "Appeal accepted after checking the invoice", 0);
        as(AARAV).complaints().addEvidence(case1, "Here is the invoice from the store.", null);
        admin.complaints().resolve(case1, Complaint.Outcome.NOT_UPHELD, "Invoice confirms the product is genuine.", false);
        ComplaintService.CaseFile file = admin.complaints().caseFile(case1);
        assertEquals(ComplaintStatus.RESOLVED, file.complaint().status());
        assertEquals(1, file.evidence().size());
        assertEquals(3, file.history().size());
    }

    @Test
    void depositDisputeWithEvidenceIsResolvedByAdmin() throws IOException {
        AppContext owner = as(AARAV);
        AppContext renter = as(BELA);
        int rentalId = rentedAndReturned(owner, renter, 1000);
        owner.deals().settleDeposit(rentalId, rs(400), "Lens cover cracked during the rental");

        File photo = uploads.resolve("evidence.png").toFile();
        ImageIO.write(new BufferedImage(160, 120, BufferedImage.TYPE_INT_RGB), "png", photo);
        assertThrows(ServiceException.class, () -> renter.complaints().file(new ComplaintService.Draft(
                ComplaintCategory.PAYMENT_DISPUTE, "Short", null, null, rentalId, null, null, List.of())), "too short");
        int caseId = renter.complaints().file(new ComplaintService.Draft(ComplaintCategory.PAYMENT_DISPUTE,
                "The lens cover was already cracked at pickup; see the photo I took at the handoff.", null, null,
                rentalId, null, null, List.of(photo)));
        assertEquals(DepositStatus.DISPUTED, owner.deals().rental(rentalId).getDepositStatus());
        assertEquals(PaymentStatus.DISPUTED,
                payment(owner.deals().paymentsForRental(rentalId), PaymentPurpose.DAMAGE_CHARGE).getStatus());
        Complaint c = renter.complaints().caseFile(caseId).complaint();
        assertEquals(userId(AARAV), c.reportedUserId());
        assertEquals("Rental #" + rentalId, c.transactionReference());
        assertEquals(1, c.evidenceCount());

        AppContext admin = as(ADMIN);
        assertThrows(ServiceException.class, () -> renter.complaints().all(null, null, null, false), "admins only");
        admin.complaints().resolve(caseId, Complaint.Outcome.UPHELD, "Pickup photo shows the crack was there before.", true);
        Rental rental = owner.deals().rental(rentalId);
        assertEquals(DepositStatus.REFUNDED, rental.getDepositStatus());
        List<Payment> payments = owner.deals().paymentsForRental(rentalId);
        assertEquals(PaymentStatus.REFUNDED, payment(payments, PaymentPurpose.DAMAGE_CHARGE).getStatus());
        assertEquals(2, payments.stream().filter(p -> p.getPurpose() == PaymentPurpose.DEPOSIT_REFUND).count());
    }

    @Test
    void adminListingRemovalCancelsOpenDealsAndIsAudited() {
        AppContext seller = as(AARAV);
        AppContext buyer = as(BELA);
        int item = seller.items().create(sale("Gaming mouse", 1200, true), null);
        int neg = buyer.offers().makeOffer(item, rs(1200), null, null, null);
        int saleId = seller.offers().acceptOffer(latestOffer(seller, neg).getId()).saleId();
        buyer.deals().pay(buyer.deals().paymentsForSale(saleId).get(0).getId());

        AppContext admin = as(ADMIN);
        assertThrows(ServiceException.class, () -> admin.admin().removeListing(item, "spam"));
        admin.admin().removeListing(item, "Prohibited item category on campus");
        assertEquals(ItemStatus.REMOVED, admin.items().getItem(item).getStatus());
        Sale sale = buyer.deals().sale(saleId);
        assertEquals(SaleStatus.CANCELLED, sale.getStatus());
        assertNull(sale.getCancelledBy(), "cancelled by the system");
        assertEquals(PaymentStatus.REFUNDED, buyer.deals().paymentsForSale(saleId).get(0).getStatus());
        assertThrows(ServiceException.class, () -> buyer.items().getItem(item), "hidden from students");
        admin.admin().restoreListing(item, "Owner showed the item is allowed");
        assertEquals(ItemStatus.AVAILABLE, admin.items().getItem(item).getStatus());
        assertEquals(AdminActionType.RESTORE_LISTING, admin.admin().auditLog(null, null).get(0).action());
    }

    @Test
    void maintenanceExpiresListingsClosesMissedPickupsAndRefundsForgottenDeposits() {
        AppContext owner = as(AARAV);
        AppContext chirag = as(CHIRAG);
        int old = owner.items().create(sale("Old monitor", 3000, true), null);
        int neg = as(BELA).offers().makeOffer(old, rs(2500), null, null, null);
        sql("UPDATE items SET expires_at = NOW() - INTERVAL 1 HOUR WHERE item_id = ?", old);

        int umbrella = owner.items().create(free("Umbrella", 5), null);
        int n2 = chirag.offers().makeOffer(umbrella, null, TODAY, TODAY.plusDays(1), null);
        int missed = owner.offers().acceptOffer(latestOffer(owner, n2).getId()).rentalId();
        sql("UPDATE rental_transactions SET start_date = CURDATE() - INTERVAL 5 DAY, end_date = CURDATE() - INTERVAL 3 DAY "
                + "WHERE rental_id = ?", missed);

        int forgotten = rentedAndReturned(owner, as(ESHA), 500);
        sql("UPDATE rental_transactions SET returned_at = NOW() - INTERVAL 8 DAY, picked_up_at = NOW() - INTERVAL 9 DAY "
                + "WHERE rental_id = ?", forgotten);

        ReminderService.Summary summary = owner.reminders().runMaintenance();
        assertEquals(1, summary.expiredListings());
        assertEquals(1, summary.missedPickups());
        assertEquals(1, summary.autoRefunds());
        assertEquals(ItemStatus.EXPIRED, owner.items().getItem(old).getStatus());
        assertEquals(OfferStatus.CANCELLED, latestOffer(owner, neg).getStatus());
        assertEquals(RentalStatus.CANCELLED, owner.deals().rental(missed).getStatus());
        assertEquals(DepositStatus.REFUNDED, owner.deals().rental(forgotten).getDepositStatus());
        assertEquals(0, owner.reminders().runMaintenance().total(), "nothing is done twice");

        owner.items().renew(old);
        assertEquals(ItemStatus.AVAILABLE, owner.items().getItem(old).getStatus());
    }

    @Test
    void discoveryFeatures() {
        AppContext owner = as(AARAV);
        AppContext viewer = as(BELA);
        int a = owner.items().create(sale("Arduino starter kit", 1500, true), null);
        owner.items().create(sale("Arduino Uno board", 900, true), null);
        owner.items().create(sale("Arduino Nano kit", 800, true), null);
        owner.items().create(sale("Arduino Mega board", 1100, true), null);
        owner.items().create(sale("Breadboard set", 300, true), null);
        owner.items().create(sale("Soldering iron", 700, true), null);
        int pendrive = owner.items().create(sale("USB pen drive", 400, true), null);

        viewer.items().viewItem(a);
        assertEquals(a, viewer.items().recentlyViewed(5).get(0).getId());
        assertTrue(viewer.items().toggleSaved(a));
        assertTrue(viewer.items().getItem(a).isSavedByMe());
        assertEquals(1, viewer.items().saved().size());
        assertFalse(viewer.items().recommended(5).isEmpty());
        assertEquals(a, viewer.items().trending(5).get(0).getId());

        PriceInsight insight = viewer.items().priceInsight(viewer.items().getItem(a));
        assertTrue(insight.isUseful());
        assertEquals(3, insight.sampleSize(), "only the other Arduino listings are comparable");
        assertEquals(PriceInsight.Verdict.ABOVE_AVERAGE, insight.verdict());
        assertFalse(viewer.items().priceInsight(viewer.items().getItem(pendrive)).isUseful(), "nothing similar to compare with");

        Item cheaper = owner.items().getItem(a);
        cheaper.setSalePrice(rs(1200));
        owner.items().update(a, cheaper, null, false);
        assertTrue(viewer.notifications().list(false).stream().anyMatch(n -> n.getType() == NotificationType.PRICE_DROP));
        assertFalse(viewer.items().toggleSaved(a));
    }
}
