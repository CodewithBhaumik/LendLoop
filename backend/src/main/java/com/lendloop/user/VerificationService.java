package com.lendloop.user;

import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * Proves that a student controls their official college e-mail: a 6-digit one-time code is
 * e-mailed and must be typed back. Only a salted SHA-256 hash of the code is stored; codes
 * expire after a few minutes, allow 5 attempts and can be re-sent after 60 seconds.
 */
@Service
public class VerificationService {

    static final int MAX_ATTEMPTS = 5;
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Where a code went and until when it is valid. */
    public record Dispatch(String channel, String maskedEmail, LocalDateTime expiresAt, boolean demo) {
    }

    /** Result of checking a code: {@code null} message means success. */
    public record CheckResult(boolean verified, String problem) {
    }

    private final StudentVerificationRepository verifications;
    private final UserRepository users;
    private final MailService mail;
    private final NotificationService notifications;
    private final AppProperties props;

    public VerificationService(StudentVerificationRepository verifications, UserRepository users, MailService mail,
                               NotificationService notifications, AppProperties props) {
        this.verifications = verifications;
        this.users = users;
        this.mail = mail;
        this.notifications = notifications;
        this.props = props;
    }

    public boolean isDemoMode() {
        return !mail.isSmtpConfigured();
    }

    /** Creates a new code for the student and e-mails it (or stores it in the demo inbox). */
    @Transactional
    public Dispatch sendCode(User me) {
        User user = users.findById(me.getId()).orElseThrow();
        if (user.isAdmin()) {
            throw ApiException.badRequest("Admin accounts do not need e-mail verification.");
        }
        if (user.isVerified()) {
            throw ApiException.badRequest("Your college e-mail is already verified.");
        }
        StudentVerification v = verifications.lockByUserId(user.getId())
                .orElseGet(() -> verifications.save(new StudentVerification(user)));
        if (v.getOtpSentAt() != null && v.getOtpSentAt().plus(RESEND_COOLDOWN).isAfter(LocalDateTime.now())) {
            long wait = Math.max(1, Duration.between(LocalDateTime.now(), v.getOtpSentAt().plus(RESEND_COOLDOWN)).getSeconds());
            throw ApiException.badRequest("Please wait " + wait + " seconds before requesting another code.");
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        String salt = randomHex(16);
        LocalDateTime expires = LocalDateTime.now().plusMinutes(props.rules().otpMinutes());
        v.newCode(hash(salt, code), salt, expires);

        String body = "Hi " + user.getFirstName() + ",\n\n"
                + "Your LendLoop verification code is " + code + ".\n"
                + "It expires in " + props.rules().otpMinutes() + " minutes. Do not share it with anyone.\n\n"
                + "If you did not create a LendLoop account, you can ignore this e-mail.\n\n"
                + "LendLoop - Borrow. Return. Repeat.";
        OutboxEmail.Channel channel = mail.send(user.getEmail(), "Your LendLoop verification code", body,
                body.replace(code, "******"));
        return new Dispatch(channel.name(), mask(user.getEmail()), expires, channel == OutboxEmail.Channel.DEMO_OUTBOX);
    }

    /**
     * Checks the typed code. A wrong code is not an exception at transaction level: the failed
     * attempt must be saved, so the result is returned and the controller reports the problem.
     */
    @Transactional
    public CheckResult checkCode(User me, String typed) {
        String code = typed == null ? "" : typed.replaceAll("\\s+", "");
        if (!code.matches("\\d{6}")) {
            return new CheckResult(false, "Enter the 6-digit code from the e-mail.");
        }
        User user = users.findById(me.getId()).orElseThrow();
        if (user.isVerified()) {
            return new CheckResult(true, null);
        }
        StudentVerification v = verifications.lockByUserId(user.getId()).orElse(null);
        if (v == null || v.getOtpHash() == null || v.getOtpExpiresAt() == null) {
            return new CheckResult(false, "Request a verification code first.");
        }
        if (v.getOtpAttempts() >= MAX_ATTEMPTS) {
            return new CheckResult(false, "Too many wrong attempts. Request a new code.");
        }
        if (v.getOtpExpiresAt().isBefore(LocalDateTime.now())) {
            return new CheckResult(false, "This code has expired. Request a new one.");
        }
        boolean matches = MessageDigest.isEqual(hash(v.getOtpSalt(), code).getBytes(StandardCharsets.US_ASCII),
                v.getOtpHash().getBytes(StandardCharsets.US_ASCII));
        if (!matches) {
            v.recordFailedAttempt();
            int left = MAX_ATTEMPTS - v.getOtpAttempts();
            return new CheckResult(false, left > 0
                    ? "That code is not correct. " + left + (left == 1 ? " attempt" : " attempts") + " left."
                    : "That code is not correct. Request a new code.");
        }
        v.markVerified(StudentVerification.Method.EMAIL_OTP, null, "College e-mail confirmed with a one-time code");
        user.setVerificationStatus(User.Verification.VERIFIED);
        notifications.notify(user, Notification.Type.VERIFICATION, "You're verified",
                "Your college e-mail is confirmed. You can now list items, make offers and chat with other students.",
                Notification.Link.NONE);
        return new CheckResult(true, null);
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
        return email.substring(0, Math.min(2, at)) + "***" + email.substring(at);
    }
}
