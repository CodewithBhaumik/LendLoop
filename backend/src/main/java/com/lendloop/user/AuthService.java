package com.lendloop.user;

import com.lendloop.catalog.CampusLocationRepository;
import com.lendloop.catalog.DepartmentRepository;
import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Campus registration, sign-in (with lockout after repeated failures) and password changes. */
@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCKOUT = Duration.ofMinutes(2);
    private static final Pattern NAME = Pattern.compile("^[\\p{L}][\\p{L} .'-]{1,99}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ()-]{7,20}$");

    private final UserRepository users;
    private final StudentVerificationRepository verifications;
    private final DepartmentRepository departments;
    private final CampusLocationRepository locations;
    private final PasswordEncoder encoder;
    private final NotificationService notifications;
    private final AppProperties props;
    /** A hash compared against when the account does not exist, so both failures take the same time. */
    private final String dummyHash;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    private static final class Attempts {
        int failures;
        Instant lockedUntil;
    }

    public AuthService(UserRepository users, StudentVerificationRepository verifications, DepartmentRepository departments,
                       CampusLocationRepository locations, PasswordEncoder encoder, NotificationService notifications,
                       AppProperties props) {
        this.users = users;
        this.verifications = verifications;
        this.departments = departments;
        this.locations = locations;
        this.encoder = encoder;
        this.notifications = notifications;
        this.props = props;
        this.dummyHash = encoder.encode("timing-equaliser");
    }

    /** Signs in with the college e-mail or the roll number. */
    @Transactional
    public User login(String emailOrRoll, String password) {
        String raw = emailOrRoll == null ? "" : emailOrRoll.trim();
        String login = raw.contains("@") ? normalizeEmail(raw) : normalizeRoll(raw);
        checkLockout(login);
        Optional<User> found = login.contains("@") ? users.findByEmail(login) : users.findByRollNumber(login);
        boolean valid = encoder.matches(password, found.map(User::getPasswordHash).orElse(dummyHash)) && found.isPresent();
        if (!valid) {
            registerFailure(login);
            // Same message for an unknown account and a wrong password: no account enumeration.
            throw ApiException.badRequest("Incorrect e-mail/roll number or password.");
        }
        User user = found.get();
        if (user.isSuspended()) {
            throw ApiException.forbidden("This account is suspended. Please contact the LendLoop team.");
        }
        attempts.remove(login);
        user.setLastLoginAt(LocalDateTime.now());
        return user;
    }

    /**
     * Creates a student account that is not verified yet. The student is signed in straight
     * away and can browse; trading unlocks after the e-mailed code is confirmed.
     */
    @Transactional
    public User register(UserDtos.RegisterRequest r) {
        String name = r.fullName().trim().replaceAll("\\s+", " ");
        String roll = normalizeRoll(r.rollNumber());
        String email = normalizeEmail(r.email());
        String phone = r.phone().trim();
        if (!NAME.matcher(name).matches()) {
            throw ApiException.badRequest("Enter your full name (letters only).");
        }
        if (!isValidRoll(roll)) {
            throw ApiException.badRequest("Enter your roll number as printed on your college ID card.");
        }
        if (!isCollegeEmail(email)) {
            throw ApiException.badRequest("Use your official " + props.college().shortName() + " e-mail (@"
                    + String.join(", @", props.college().domains()) + ").");
        }
        if (!PHONE.matcher(phone).matches()) {
            throw ApiException.badRequest("Enter a valid contact number, e.g. +91 98765 43210.");
        }
        String passwordProblem = passwordProblem(r.password());
        if (passwordProblem != null) {
            throw ApiException.badRequest(passwordProblem);
        }
        if (users.existsByRollNumber(roll)) {
            throw ApiException.conflict("An account with this roll number already exists. Try signing in.");
        }
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("An account with this e-mail already exists. Try signing in.");
        }
        User user = new User();
        user.setFullName(name);
        user.setRollNumber(roll);
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(encoder.encode(r.password()));
        user.setDepartment(departments.findById(r.departmentId())
                .orElseThrow(() -> ApiException.badRequest("Select your department.")));
        user.setYearOfStudy(r.yearOfStudy());
        if (r.hostelId() != null) {
            user.setHostel(locations.findById(r.hostelId()).orElse(null));
        }
        user.setLastLoginAt(LocalDateTime.now());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("An account with this roll number or e-mail already exists. Try signing in.");
        }
        verifications.save(new StudentVerification(user));
        notifications.notify(user, Notification.Type.SYSTEM, "Welcome to LendLoop",
                "Rent, buy or borrow from students on campus. Verify your college e-mail to start trading.",
                Notification.Link.NONE);
        return user;
    }

    @Transactional
    public void changePassword(User me, String current, String next) {
        User user = users.findById(me.getId()).orElseThrow();
        if (!encoder.matches(current, user.getPasswordHash())) {
            throw ApiException.badRequest("Your current password is incorrect.");
        }
        String problem = passwordProblem(next);
        if (problem != null) {
            throw ApiException.badRequest(problem);
        }
        if (current.equals(next)) {
            throw ApiException.badRequest("Choose a password different from your current one.");
        }
        user.setPasswordHash(encoder.encode(next));
    }

    // ---- rules ---------------------------------------------------------------------------

    static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Upper case without spaces: "1021 0300 1" and "10210300 1" are the same roll number. */
    static String normalizeRoll(String roll) {
        return roll == null ? "" : roll.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    /** Checked against the configurable rule (lendloop.college.roll-number-pattern). */
    boolean isValidRoll(String roll) {
        try {
            return !roll.isEmpty() && Pattern.compile(props.college().rollNumberPattern()).matcher(roll).matches();
        } catch (PatternSyntaxException e) {
            // A broken pattern in the configuration must not lock everybody out.
            return roll.length() >= 5 && roll.length() <= 20;
        }
    }

    /** The address belongs to one of the college domains (sub-domains allowed). */
    boolean isCollegeEmail(String email) {
        int at = email.indexOf('@');
        if (at < 1 || !email.matches("^[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}$")) {
            return false;
        }
        String domain = email.substring(at + 1);
        return props.college().domains().stream().anyMatch(d -> domain.equals(d) || domain.endsWith("." + d));
    }

    static String passwordProblem(String password) {
        if (password == null || password.length() < 8 || password.length() > 64) {
            return "Use a password of 8 to 64 characters.";
        }
        if (password.chars().noneMatch(Character::isLetter) || password.chars().noneMatch(Character::isDigit)) {
            return "Include at least one letter and one number in the password.";
        }
        return null;
    }

    private void checkLockout(String login) {
        Attempts a = attempts.get(login);
        if (a != null && a.lockedUntil != null && Instant.now().isBefore(a.lockedUntil)) {
            long seconds = Math.max(1, Duration.between(Instant.now(), a.lockedUntil).getSeconds());
            throw new ApiException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed attempts. Try again in " + seconds + " seconds.");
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
}
