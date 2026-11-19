package com.lendloop.user;

import com.lendloop.common.AppProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Chooses between real SMTP and the demo inbox. */
@ExtendWith(MockitoExtension.class)
class MailServiceTest {

    @Mock private ObjectProvider<JavaMailSender> senderProvider;
    @Mock private JavaMailSender sender;
    @Mock private OutboxEmailRepository outbox;

    private final AppProperties props = mock(AppProperties.class);

    @Test
    void anEmptyMailHostKeepsMessagesInTheDemoInbox() {
        // Docker Compose passes unset variables as empty strings; that must not switch SMTP on.
        lenient().when(senderProvider.getIfAvailable()).thenReturn(sender);
        MailService mail = new MailService(senderProvider, outbox, props, "");

        OutboxEmail.Channel channel = mail.send("a@thapar.edu", "Code", "123456", "******");

        assertThat(mail.isSmtpConfigured()).isFalse();
        assertThat(channel).isEqualTo(OutboxEmail.Channel.DEMO_OUTBOX);
        verify(sender, never()).send(any(SimpleMailMessage.class));
        ArgumentCaptor<OutboxEmail> saved = ArgumentCaptor.forClass(OutboxEmail.class);
        verify(outbox).save(saved.capture());
        assertThat(saved.getValue().getBody()).isEqualTo("123456");
    }

    @Test
    void aConfiguredHostSendsByEmailAndDoesNotStoreTheCode() {
        when(senderProvider.getIfAvailable()).thenReturn(sender);
        when(props.mailFrom()).thenReturn("no-reply@lendloop.local");
        MailService mail = new MailService(senderProvider, outbox, props, "smtp.example.org");

        OutboxEmail.Channel channel = mail.send("a@thapar.edu", "Code", "123456", "******");

        assertThat(channel).isEqualTo(OutboxEmail.Channel.SMTP);
        verify(sender).send(any(SimpleMailMessage.class));
        ArgumentCaptor<OutboxEmail> saved = ArgumentCaptor.forClass(OutboxEmail.class);
        verify(outbox).save(saved.capture());
        assertThat(saved.getValue().getBody()).isEqualTo("******");
    }
}
