package com.lendloop.service;

import com.lendloop.dao.VerificationDao;
import com.lendloop.model.EmailMessage;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.IOException;
import java.io.Reader;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Date;
import java.util.List;
import java.util.Properties;

/**
 * Sends e-mails. With a {@code config/mail.properties} file (SMTP host, port, account) messages
 * are really sent through SMTP. Without it the app runs in demo mode: messages are only stored
 * in the {@code email_outbox} table and the recipient can read them in the in-app demo inbox.
 */
public class MailService {

    private final VerificationDao dao;
    private final Properties smtp;

    public MailService(VerificationDao dao) {
        this(dao, loadConfig());
    }

    /** For tests: explicit SMTP settings, or null for demo mode. */
    public MailService(VerificationDao dao, Properties smtp) {
        this.dao = dao;
        this.smtp = smtp;
    }

    private static Properties loadConfig() {
        String explicit = System.getProperty("lendloop.mail.config");
        Path path = explicit != null ? Paths.get(explicit) : Paths.get("config", "mail.properties");
        if (!Files.isRegularFile(path)) {
            return null;
        }
        Properties p = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            p.load(reader);
        } catch (IOException e) {
            return null;
        }
        return p.getProperty("mail.smtp.host", "").isBlank() ? null : p;
    }

    /** True when real e-mails are sent; false in demo mode. */
    public boolean isSmtpConfigured() {
        return smtp != null;
    }

    /**
     * Sends (or, in demo mode, stores) a message.
     *
     * @param loggedBody the text kept in the outbox when the mail really leaves the system, so
     *                   secrets such as one-time codes are not stored in plain text
     */
    public EmailMessage.Channel send(String to, String subject, String body, String loggedBody) {
        if (smtp == null) {
            dao.insertEmail(to, subject, body, EmailMessage.Channel.DEMO_OUTBOX, EmailMessage.Status.SENT, null);
            return EmailMessage.Channel.DEMO_OUTBOX;
        }
        try {
            deliver(to, subject, body);
            dao.insertEmail(to, subject, loggedBody, EmailMessage.Channel.SMTP, EmailMessage.Status.SENT, null);
            return EmailMessage.Channel.SMTP;
        } catch (MessagingException | UnsupportedEncodingException e) {
            String error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            dao.insertEmail(to, subject, loggedBody, EmailMessage.Channel.SMTP, EmailMessage.Status.FAILED,
                    error.length() > 290 ? error.substring(0, 290) : error);
            throw new ServiceException("The e-mail could not be sent. Please try again later or ask an admin to verify you.");
        }
    }

    private void deliver(String to, String subject, String body) throws MessagingException, UnsupportedEncodingException {
        Properties props = new Properties();
        props.put("mail.smtp.host", smtp.getProperty("mail.smtp.host"));
        props.put("mail.smtp.port", smtp.getProperty("mail.smtp.port", "587"));
        props.put("mail.smtp.starttls.enable", smtp.getProperty("mail.smtp.starttls", "true"));
        props.put("mail.smtp.ssl.enable", smtp.getProperty("mail.smtp.ssl", "false"));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        String user = smtp.getProperty("mail.smtp.username", "");
        String password = smtp.getProperty("mail.smtp.password", "");
        jakarta.mail.Session mailSession;
        if (user.isBlank()) {
            mailSession = jakarta.mail.Session.getInstance(props);
        } else {
            props.put("mail.smtp.auth", "true");
            mailSession = jakarta.mail.Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(user, password);
                }
            });
        }
        MimeMessage message = new MimeMessage(mailSession);
        String from = smtp.getProperty("mail.from", user);
        message.setFrom(new InternetAddress(from, smtp.getProperty("mail.from-name", "LendLoop"), "UTF-8"));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
        message.setSubject(subject, "UTF-8");
        message.setText(body, "UTF-8");
        message.setSentDate(new Date());
        Transport.send(message);
    }

    /** Messages stored for one address (demo inbox). */
    public List<EmailMessage> inbox(String address, int limit) {
        return dao.findEmails(address, limit);
    }
}
