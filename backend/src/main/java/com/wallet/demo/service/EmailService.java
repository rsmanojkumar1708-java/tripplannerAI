package com.wallet.demo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public EmailService(JavaMailSender mailSender,
                        @Value("${spring.mail.username}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    public void sendTransactionNotification(String recipientEmail,
                                            String subject,
                                            String text) {
        if (recipientEmail == null || recipientEmail.isBlank()
                || fromAddress == null || fromAddress.isBlank()) {
            log.warn("Email notification skipped because SMTP sender or recipient is missing");
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(recipientEmail);
            message.setSubject(subject);
            message.setText(text);
            mailSender.send(message);
            log.info("Sent email notification to {}", recipientEmail);
        } catch (MailException exception) {
            log.warn("Could not send email notification to {}: {}",
                    recipientEmail, exception.getMessage());
        }
    }
}
