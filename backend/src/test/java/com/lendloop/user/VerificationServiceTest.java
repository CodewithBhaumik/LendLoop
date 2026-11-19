package com.lendloop.user;

import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import com.lendloop.notification.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** One-time e-mail codes: only hashes are stored, attempts are limited and codes expire. */
@ExtendWith(MockitoExtension.class)
class VerificationServiceTest {

    @Mock private StudentVerificationRepository verifications;
    @Mock private UserRepository users;
    @Mock private MailService mail;
    @Mock private NotificationService notifications;

    private VerificationService service;
    private User student;
    private StudentVerification record;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(null, null, "uploads", "", "no-reply@test", false,
                new AppProperties.Rules(48, 60, 10, 60, 7), 300000);
        service = new VerificationService(verifications, users, mail, notifications, props);
        student = new User();
        student.setId(7L);
        student.setFullName("Riya Sen");
        student.setEmail("riya@thapar.edu");
        record = new StudentVerification(student);
        record.newCode(VerificationService.hash("salt", "123456"), "salt", LocalDateTime.now().plusMinutes(10));
        lenient().when(users.findById(7L)).thenReturn(Optional.of(student));
    }

    @Test
    void wrongCodeCountsAnAttemptAndDoesNotVerify() {
        when(verifications.lockByUserId(7L)).thenReturn(Optional.of(record));
        VerificationService.CheckResult result = service.checkCode(student, "000000");
        assertThat(result.verified()).isFalse();
        assertThat(result.problem()).contains("4 attempts left");
        assertThat(record.getOtpAttempts()).isEqualTo(1);
        assertThat(student.isVerified()).isFalse();
        verify(notifications, never()).notify(any(), any(), any(), any(), any());
    }

    @Test
    void correctCodeVerifiesTheStudentAndForgetsTheCode() {
        when(verifications.lockByUserId(7L)).thenReturn(Optional.of(record));
        assertThat(service.checkCode(student, " 123 456 ").verified()).isTrue();
        assertThat(student.getVerificationStatus()).isEqualTo(User.Verification.VERIFIED);
        assertThat(record.getOtpHash()).isNull();
        assertThat(record.getMethod()).isEqualTo(StudentVerification.Method.EMAIL_OTP);
        verify(notifications).notify(eq(student), any(), eq("You're verified"), any(), any());
    }

    @Test
    void expiredOrExhaustedCodesAreRefused() {
        record.newCode(VerificationService.hash("salt", "123456"), "salt", LocalDateTime.now().minusMinutes(1));
        when(verifications.lockByUserId(7L)).thenReturn(Optional.of(record));
        assertThat(service.checkCode(student, "123456").problem()).contains("expired");

        record.newCode(VerificationService.hash("salt", "123456"), "salt", LocalDateTime.now().plusMinutes(5));
        for (int i = 0; i < VerificationService.MAX_ATTEMPTS; i++) {
            record.recordFailedAttempt();
        }
        assertThat(service.checkCode(student, "123456").problem()).contains("Too many");
    }

    @Test
    void codesCannotBeRequestedTooOften() {
        when(verifications.lockByUserId(7L)).thenReturn(Optional.of(record));
        assertThatThrownBy(() -> service.sendCode(student)).isInstanceOf(ApiException.class).hasMessageContaining("wait");
        verify(mail, never()).send(any(), any(), any(), any());
    }

    @Test
    void emailsAreMaskedInResponses() {
        assertThat(VerificationService.mask("riya.sen@thapar.edu")).isEqualTo("ri***@thapar.edu");
    }
}
