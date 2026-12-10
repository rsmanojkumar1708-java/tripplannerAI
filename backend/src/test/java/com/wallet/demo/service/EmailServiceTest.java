package com.wallet.demo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void sendsSimpleMailMessageWhenSenderAndRecipientArePresent() {
        EmailService emailService = new EmailService(mailSender, "noreply@wallet.demo");

        emailService.sendTransactionNotification(
                "arjun@demo.com",
                "Wallet top-up successful",
                "Your wallet was credited."
        );

        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());

        SimpleMailMessage sent = messageCaptor.getValue();
        assertEquals("noreply@wallet.demo", sent.getFrom());
        assertArrayEquals(new String[]{"arjun@demo.com"}, sent.getTo());
        assertEquals("Wallet top-up successful", sent.getSubject());
        assertEquals("Your wallet was credited.", sent.getText());
    }

    @Test
    void skipsSendingWhenRecipientEmailIsBlankOrNull() {
        EmailService emailService = new EmailService(mailSender, "noreply@wallet.demo");

        emailService.sendTransactionNotification(null, "Subject", "Body");
        emailService.sendTransactionNotification("   ", "Subject", "Body");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void skipsSendingWhenFromAddressIsBlankOrNull() {
        EmailService blankFrom = new EmailService(mailSender, "   ");
        EmailService nullFrom = new EmailService(mailSender, null);

        blankFrom.sendTransactionNotification("arjun@demo.com", "Subject", "Body");
        nullFrom.sendTransactionNotification("arjun@demo.com", "Subject", "Body");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void swallowsMailExceptionWithoutFailingTransactionFlow() {
        EmailService emailService = new EmailService(mailSender, "noreply@wallet.demo");
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender)
                .send(any(SimpleMailMessage.class));

        assertDoesNotThrow(() -> emailService.sendTransactionNotification(
                "arjun@demo.com",
                "Wallet transfer sent",
                "Details"
        ));
    }
}
