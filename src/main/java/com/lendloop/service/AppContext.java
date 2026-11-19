package com.lendloop.service;

import com.lendloop.dao.AdminActionDao;
import com.lendloop.dao.AvailabilityDao;
import com.lendloop.dao.CampusLocationDao;
import com.lendloop.dao.CategoryDao;
import com.lendloop.dao.ComplaintDao;
import com.lendloop.dao.DepartmentDao;
import com.lendloop.dao.ItemDao;
import com.lendloop.dao.MessageDao;
import com.lendloop.dao.NegotiationDao;
import com.lendloop.dao.NotificationDao;
import com.lendloop.dao.OfferDao;
import com.lendloop.dao.PaymentDao;
import com.lendloop.dao.QrVerificationDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.dao.ReviewDao;
import com.lendloop.dao.RiskDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.dao.StatsDao;
import com.lendloop.dao.UserDao;
import com.lendloop.dao.VerificationDao;
import com.lendloop.dao.WishlistDao;

/**
 * Composition root: creates every DAO and service once and wires them together through
 * their constructors (dependency injection by hand, no framework). Controllers receive
 * this object and ask it for the services they need.
 */
public class AppContext {

    /** Public, non-personal figures shown on the sign-in screen. */
    public record Community(int liveListings, int students, double averageRating) {
    }

    private final Session session = new Session();
    private final NotificationService notificationService;
    private final MailService mailService;
    private final VerificationService verificationService;
    private final AuthService authService;
    private final UserService userService;
    private final ItemService itemService;
    private final DealService dealService;
    private final OfferService offerService;
    private final QrService qrService;
    private final ReviewService reviewService;
    private final ComplaintService complaintService;
    private final TrustSafetyService trustService;
    private final AdminService adminService;
    private final ReminderService reminderService;
    private final StatsDao statsDao;

    public AppContext() {
        this(null);
    }

    /**
     * @param mail a preconfigured mail service (tests), or null to read config/mail.properties
     */
    public AppContext(MailService mail) {
        UserDao userDao = new UserDao();
        DepartmentDao departmentDao = new DepartmentDao();
        CampusLocationDao locationDao = new CampusLocationDao();
        CategoryDao categoryDao = new CategoryDao();
        ItemDao itemDao = new ItemDao();
        AvailabilityDao availabilityDao = new AvailabilityDao();
        WishlistDao wishlistDao = new WishlistDao();
        NegotiationDao negotiationDao = new NegotiationDao();
        OfferDao offerDao = new OfferDao();
        MessageDao messageDao = new MessageDao();
        RentalDao rentalDao = new RentalDao();
        SaleDao saleDao = new SaleDao();
        PaymentDao paymentDao = new PaymentDao();
        QrVerificationDao qrDao = new QrVerificationDao();
        ReviewDao reviewDao = new ReviewDao();
        NotificationDao notificationDao = new NotificationDao();
        VerificationDao verificationDao = new VerificationDao();
        ComplaintDao complaintDao = new ComplaintDao();
        RiskDao riskDao = new RiskDao();
        AdminActionDao actionDao = new AdminActionDao();
        statsDao = new StatsDao();

        notificationService = new NotificationService(notificationDao, session);
        mailService = mail != null ? mail : new MailService(verificationDao);
        verificationService = new VerificationService(verificationDao, userDao, mailService, notificationService, session);
        authService = new AuthService(userDao, verificationDao, verificationService, notificationService, session);
        userService = new UserService(userDao, departmentDao, locationDao, statsDao, reviewDao, itemDao, session);
        itemService = new ItemService(itemDao, categoryDao, locationDao, availabilityDao, wishlistDao, rentalDao, saleDao,
                offerDao, negotiationDao, userDao, notificationService, session);
        dealService = new DealService(rentalDao, saleDao, paymentDao, itemDao, negotiationDao, qrDao, notificationService, session);
        offerService = new OfferService(negotiationDao, offerDao, messageDao, itemDao, rentalDao, saleDao, availabilityDao,
                userDao, dealService, notificationService, session);
        qrService = new QrService(qrDao, rentalDao, saleDao, paymentDao, itemDao, negotiationDao, dealService,
                notificationService, session);
        reviewService = new ReviewService(reviewDao, rentalDao, saleDao, notificationService, session);
        complaintService = new ComplaintService(complaintDao, actionDao, userDao, itemDao, rentalDao, saleDao, negotiationDao,
                paymentDao, notificationService, session);
        trustService = new TrustSafetyService(riskDao, userDao, actionDao, complaintDao, rentalDao, saleDao, reviewDao, itemDao,
                notificationService, session);
        adminService = new AdminService(statsDao, userDao, verificationDao, itemDao, rentalDao, saleDao, paymentDao, actionDao,
                itemService, dealService, notificationService, session);
        reminderService = new ReminderService(itemDao, rentalDao, itemService, offerService, dealService, trustService,
                notificationService);
    }

    public Session session() {
        return session;
    }

    public NotificationService notifications() {
        return notificationService;
    }

    public MailService mail() {
        return mailService;
    }

    public VerificationService verification() {
        return verificationService;
    }

    public AuthService auth() {
        return authService;
    }

    public UserService users() {
        return userService;
    }

    public ItemService items() {
        return itemService;
    }

    public DealService deals() {
        return dealService;
    }

    public OfferService offers() {
        return offerService;
    }

    public QrService qr() {
        return qrService;
    }

    public ReviewService reviews() {
        return reviewService;
    }

    public ComplaintService complaints() {
        return complaintService;
    }

    public TrustSafetyService trust() {
        return trustService;
    }

    public AdminService admin() {
        return adminService;
    }

    public ReminderService reminders() {
        return reminderService;
    }

    public Community communityStats() {
        int[] n = statsDao.communityNumbers();
        return new Community(n[0], n[1], n[2] / 10.0);
    }
}
