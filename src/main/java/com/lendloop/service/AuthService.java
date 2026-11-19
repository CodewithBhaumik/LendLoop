package com.lendloop.service;

import com.lendloop.dao.UserDao;
import com.lendloop.dao.VerificationDao;
import com.lendloop.database.DataAccessException;
import com.lendloop.database.Database;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.Role;
import com.lendloop.model.User;
import com.lendloop.model.UserStatus;
import com.lendloop.utils.AppConfig;
import com.lendloop.utils.PasswordUtil;
import com.lendloop.utils.ValidationUtil;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Sign-in, campus registration, sign-out and password changes. */
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCKOUT = Duration.ofMinutes(2);
    /** Verified when the account is unknown, so both failure paths take the same time. */
    private static final String DUMMY_HASH = PasswordUtil.hash("timing-equaliser".toCharArray());

    /** Data captured by the registration form. */
    public record Registration(String fullName, String rollNumber, String email, String phone, Integer departmentId,
                               Integer yearOfStudy, Integer hostelLocationId, char[] password, char[] confirmPassword) {
    }

    /** Result of a registration: the new account and where its verification code was sent. */
    public record Registered(User user, VerificationService.Dispatch dispatch) {
    }

    private static final class Attempts {
        int failures;
        Instant lockedUntil;
    }

    private final UserDao userDao;
    private final VerificationDao verificationDao;
    private final VerificationService verification;
    private final NotificationService notifications;
    private final Session session;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    public AuthService(UserDao userDao, VerificationDao verificationDao, VerificationService verification,
                       NotificationService notifications, Session session) {
        this.userDao = userDao;
        this.verificationDao = verificationDao;
        this.verification = verification;
        this.notifications = notifications;
        this.session = session;
    }

    /** Signs in with the college e-mail or the roll number. */
    public User login(String emailOrRoll, char[] password) {
        String raw = emailOrRoll == null ? "" : emailOrRoll.trim();
        String login = raw.contains("@") ? ValidationUtil.normalizeEmail(raw) : ValidationUtil.normalizeRollNumber(raw);
        if (login.isEmpty() || password == null || password.length == 0) {
            throw new ServiceException("Enter your college e-mail (or roll number) and password.");
        }
        checkLockout(login);

        Optional<User> found = userDao.findForLogin(login);
        boolean valid = PasswordUtil.verify(password, found.map(User::getPasswordHash).orElse(DUMMY_HASH))
                && found.isPresent();
        if (!valid) {
            registerFailure(login);
            // Same message for an unknown account and a wrong password: no account enumeration.
            throw new ServiceException("Incorrect e-mail/roll number or password.");
        }
        User user = found.get();
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new ServiceException("This account is suspended. Please contact the LendLoop admin team.");
        }
        attempts.remove(login);
        userDao.touchLastLogin(user.getId());
        user.setPasswordHash(null);
        session.start(user);
        return user;
    }

    private void checkLockout(String login) {
        Attempts a = attempts.get(login);
        if (a != null && a.lockedUntil != null && Instant.now().isBefore(a.lockedUntil)) {
            long seconds = Math.max(1, Duration.between(Instant.now(), a.lockedUntil).getSeconds());
            throw new ServiceException("Too many failed attempts. Try again in " + seconds + " seconds.");
        }
    }

    private void registerFailure(String login) {
        Attempts a = attempts.computeIfAbsent(login, k -> new Attempts());
        synchronized (a) {
            a.failures++;
            if (a.failures >= MAX_FAILED_ATTEMPTS) {
                a.lockedUntil = Instant.now().plus(LOCKOUT);
                a.failures = 0;
            }
        }
    }

    /**
     * Creates a student account (not yet verified) and e-mails a verification code to the
     * college address. The student is signed in and can browse; trading unlocks after
     * the code is confirmed.
     */
    public Registered register(Registration r) {
        String name = r.fullName() == null ? "" : r.fullName().trim().replaceAll("\\s+", " ");
        String roll = ValidationUtil.normalizeRollNumber(r.rollNumber());
        String email = ValidationUtil.normalizeEmail(r.email());
        String phone = ValidationUtil.trimToNull(r.phone());

        if (!ValidationUtil.isValidName(name)) {
            throw new ServiceException("Enter your full name (letters only).");
        }
        if (!ValidationUtil.isValidRollNumber(roll)) {
            throw new ServiceException("Enter your roll number as printed on your college ID card.");
        }
        if (!ValidationUtil.isValidEmail(email)) {
            throw new ServiceException("Enter a valid e-mail address.");
        }
        if (!ValidationUtil.isCollegeEmail(email)) {
            throw new ServiceException("Use your official " + AppConfig.collegeShortName() + " e-mail (@"
                    + String.join(", @", AppConfig.allowedEmailDomains()) + ").");
        }
        if (phone == null || !ValidationUtil.isValidPhone(phone)) {
            throw new ServiceException("Enter a contact number, e.g. +91 98765 43210.");
        }
        if (r.departmentId() == null) {
            throw new ServiceException("Select your department.");
        }
        if (r.yearOfStudy() == null || r.yearOfStudy() < 1 || r.yearOfStudy() > 6) {
            throw new ServiceException("Select your academic year.");
        }
        String problem = ValidationUtil.passwordProblem(r.password());
        if (problem != null) {
            throw new ServiceException("Password: " + problem);
        }
        if (!Arrays.equals(r.password(), r.confirmPassword())) {
            throw new ServiceException("The passwords do not match.");
        }
        if (userDao.rollNumberExists(roll)) {
            throw new ServiceException("An account with this roll number already exists. Try signing in.");
        }
        if (userDao.emailExists(email)) {
            throw new ServiceException("An account with this e-mail already exists. Try signing in.");
        }

        User user = new User();
        user.setRollNumber(roll);
        user.setFullName(name);
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(PasswordUtil.hash(r.password()));
        user.setDepartmentId(r.departmentId());
        user.setYearOfStudy(r.yearOfStudy());
        user.setHostelLocationId(r.hostelLocationId());
        user.setRole(Role.STUDENT);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(false);
        int id;
        try {
            id = Database.inTransaction(c -> {
                int newId = userDao.insert(c, user);
                verificationDao.insertPending(c, newId);
                notifications.notify(c, newId, NotificationType.SYSTEM, "Welcome to LendLoop",
                        "Rent, buy or borrow from students on campus. Verify your college e-mail to start trading.",
                        Notification.Link.NONE);
                return newId;
            });
        } catch (DataAccessException e) {
            if (e.isDuplicateKey()) {
                throw new ServiceException("An account with this roll number or e-mail already exists. Try signing in.");
            }
            throw e;
        }
        User created = userDao.findById(id).orElseThrow(() -> new ServiceException("Registration failed. Please try again."));
        session.start(created);
        VerificationService.Dispatch dispatch;
        try {
            dispatch = verification.sendCode(id);
        } catch (ServiceException e) {
            // The account exists; the student can request the code again from the verification screen.
            dispatch = null;
        }
        return new Registered(created, dispatch);
    }

    public void changePassword(char[] current, char[] next, char[] confirm) {
        User me = session.require();
        String hash = userDao.findPasswordHash(me.getId()).orElseThrow(() -> new ServiceException("Account not found."));
        if (!PasswordUtil.verify(current, hash)) {
            throw new ServiceException("Your current password is incorrect.");
        }
        String problem = ValidationUtil.passwordProblem(next);
        if (problem != null) {
            throw new ServiceException("New password: " + problem);
        }
        if (!Arrays.equals(next, confirm)) {
            throw new ServiceException("The new passwords do not match.");
        }
        if (Arrays.equals(current, next)) {
            throw new ServiceException("Choose a password different from your current one.");
        }
        userDao.updatePassword(me.getId(), PasswordUtil.hash(next));
    }

    public void logout() {
        session.end();
    }
}
