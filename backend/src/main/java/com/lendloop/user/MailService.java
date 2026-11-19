package com.lendloop.user;

import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Sends e-mails. When SMTP is configured (SPRING_MAIL_HOST ...) Spring Boot provides a
 * {@link JavaMailSender} and messages are really sent. Otherwise LendLoop runs in demo mode:
 * messages are only stored in the {@code email_outbox} table and shown in the in-app demo inbox.
 * An empty host (as Docker Compose passes for an unset variable) also means demo mode.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> sender;
    private final OutboxEmailRepository outbox;
    private final AppProperties props;
    private final String mailHost;

    public MailService(ObjectProvider<JavaMailSender> sender, OutboxEmailRepository outbox, AppProperties props,
                       @Value("${spring.mail.host:}") String mailHost) {
        this.sender = sender;
        this.outbox = outbox;
        this.props = props;
        this.mailHost = mailHost;
    }

    public boolean isSmtpConfigured() {
        return smtp() != null;
    }

    /** The SMTP sender, or {@code null} in demo mode. */
    private JavaMailSender smtp() {
        return StringUtils.hasText(mailHost) ? sender.getIfAvailable() : null;
    }

    /**
     * Sends (or, in demo mode, stores) a message.
     *
     * @param loggedBody what is kept in the outbox when the mail really leaves the system, so
     *                   secrets such as one-time codes are not stored in plain text
     */
    public OutboxEmail.Channel send(String to, String subject, String body, String loggedBody) {
        JavaMailSender mail = smtp();
        if (mail == null) {
            outbox.save(new OutboxEmail(to, subject, body, OutboxEmail.Channel.DEMO_OUTBOX, OutboxEmail.Status.SENT, null));
            return OutboxEmail.Channel.DEMO_OUTBOX;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(props.mailFrom());
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mail.send(message);
            outbox.save(new OutboxEmail(to, subject, loggedBody, OutboxEmail.Channel.SMTP, OutboxEmail.Status.SENT, null));
            return OutboxEmail.Channel.SMTP;
        } catch (MailException e) {
            log.warn("E-mail to {} failed: {}", to, e.getMessage());
            String error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            outbox.save(new OutboxEmail(to, subject, loggedBody, OutboxEmail.Channel.SMTP, OutboxEmail.Status.FAILED,
                    error.length() > 290 ? error.substring(0, 290) : error));
            throw ApiException.badRequest("The e-mail could not be sent. Try again later or ask an admin to verify you.");
        }
    }

    /** Messages stored for one address (the demo inbox). */
    public List<OutboxEmail> inbox(String address) {
        return outbox.findTop20ByToAddressOrderByCreatedAtDescIdDesc(address);
    }
}
