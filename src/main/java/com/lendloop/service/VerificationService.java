package com.lendloop.service;

import com.lendloop.dao.UserDao;
import com.lendloop.dao.VerificationDao;
import com.lendloop.database.Database;
import com.lendloop.model.EmailMessage;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.User;
import com.lendloop.model.VerificationStatus;
import com.lendloop.utils.AppConfig;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

/**
 * Proves that a student controls their official college e-mail: a 6-digit one-time code is
 * e-mailed to them and must be typed back within a few minutes. Only a salted SHA-256 hash
 * of the code is stored; codes expire, allow 5 attempts and can be re-sent after 60 seconds.
 */
public class VerificationService {

    static final int MAX_ATTEMPTS = 5;
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Where the code went and until when it is valid. */
    public record Dispatch(EmailMessage.Channel channel, String maskedEmail, LocalDateTime expiresAt) {
        public boolean isDemo() {
            return channel == EmailMessage.Channel.DEMO_OUTBOX;
        }
    }

    private final VerificationDao dao;
    private final UserDao userDao;
    private final MailService mail;
    private final NotificationService notifications;
    private final Session session;

    public VerificationService(VerificationDao dao, UserDao userDao, MailService mail, NotificationService notifications,
                               Session session) {
        this.dao = dao;
        this.userDao = userDao;
        this.mail = mail;
        this.notifications = notifications;
        this.session = session;
    }

    public boolean isDemoMode() {
        return !mail.isSmtpConfigured();
    }

    public VerificationStatus status() {
        User me = session.require();
        return dao.find(me.getId()).map(VerificationDao.Record::status).orElse(VerificationStatus.PENDING);
    }

    /** Sends a new code to the signed-in student. */
    public Dispatch sendCode() {
        return sendCode(session.require().getId());
    }

    Dispatch sendCode(int userId) {
        User user = userDao.findById(userId).orElseThrow(() -> new ServiceException("Account not found."));
        if (user.isAdmin()) {
            throw new ServiceException("Admin accounts do not need e-mail verification.");
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        String salt = randomHex(16);
        LocalDateTime expires = LocalDateTime.now().plusMinutes(AppConfig.otpValidityMinutes());
        Database.inTransaction(c -> {
            VerificationDao.Record record = dao.lock(c, userId).orElse(null);
            if (record == null) {
                dao.insertPending(c, userId);
                record = dao.lock(c, userId).orElseThrow();
            }
            if (record.status() == VerificationStatus.VERIFIED) {
                throw new ServiceException("Your college e-mail is already verified.");
            }
            if (record.otpSentAt() != null && record.otpSentAt().plus(RESEND_COOLDOWN).isAfter(LocalDateTime.now())) {
                long wait = Math.max(1, Duration.between(LocalDateTime.now(), record.otpSentAt().plus(RESEND_COOLDOWN)).getSeconds());
                throw new ServiceException("Please wait " + wait + " seconds before requesting another code.");
            }
            dao.storeOtp(c, userId, hash(salt, code), salt, expires);
            return null;
        });
        String body = "Hi " + user.getFirstName() + ",\n\n"
                + "Your LendLoop verification code is " + code + ".\n"
                + "It expires in " + AppConfig.otpValidityMinutes() + " minutes. Do not share it with anyone.\n\n"
                + "If you did not create a LendLoop account, you can ignore this e-mail.\n\n"
                + "LendLoop - Borrow. Return. Repeat.";
        String logged = body.replace(code, "******");
        EmailMessage.Channel channel = mail.send(user.getEmail(), "Your LendLoop verification code", body, logged);
        return new Dispatch(channel, mask(user.getEmail()), expires);
    }

    /** Checks the code typed by the signed-in student. */
    public User verifyCode(String typed) {
        User me = session.require();
        String code = typed == null ? "" : typed.replaceAll("\\s+", "");
        if (!code.matches("\\d{6}")) {
            throw new ServiceException("Enter the 6-digit code from the e-mail.");
        }
        String failure = Database.inTransaction(c -> {
            VerificationDao.Record record = dao.lock(c, me.getId())
                    .orElseThrow(() -> new ServiceException("Request a verification code first."));
            if (record.status() == VerificationStatus.VERIFIED) {
                return null;
            }
            if (record.otpHash() == null || record.otpExpiresAt() == null) {
                return "Request a verification code first.";
            }
            if (record.otpAttempts() >= MAX_ATTEMPTS) {
                return "Too many wrong attempts. Request a new code.";
            }
            if (record.otpExpiresAt().isBefore(LocalDateTime.now())) {
                return "This code has expired. Request a new one.";
            }
            boolean matches = MessageDigest.isEqual(
                    hash(record.otpSalt(), code).getBytes(StandardCharsets.US_ASCII),
                    record.otpHash().getBytes(StandardCharsets.US_ASCII));
            if (!matches) {
                // commit the counter even though the check failed
                dao.recordFailedAttempt(c, me.getId());
                int left = MAX_ATTEMPTS - record.otpAttempts() - 1;
                return left > 0 ? "That code is not correct. " + left + (left == 1 ? " attempt" : " attempts") + " left."
                        : "That code is not correct. Request a new code.";
            }
            dao.markVerified(c, me.getId(), "EMAIL_OTP", null, "College e-mail confirmed with a one-time code");
            userDao.setEmailVerified(c, me.getId(), true);
            notifications.notify(c, me.getId(), NotificationType.VERIFICATION, "You're verified",
                    "Your college e-mail is confirmed. You can now list items, make offers and chat with other students.",
                    Notification.Link.NONE);
            return null;
        });
        if (failure != null) {
            throw new ServiceException(failure);
        }
        User fresh = userDao.findById(me.getId()).orElseThrow();
        session.refresh(fresh);
        return fresh;
    }

    /** Messages in the demo outbox addressed to the signed-in user. */
    public List<EmailMessage> demoInbox() {
        User me = session.require();
        return mail.inbox(me.getEmail(), 20);
    }

    static String hash(String salt, String code) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest((salt + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    /** "an***@thapar.edu" */
    static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return email;
        }
        String local = email.substring(0, at);
        return local.substring(0, Math.min(2, local.length())) + "***" + email.substring(at);
    }
}
