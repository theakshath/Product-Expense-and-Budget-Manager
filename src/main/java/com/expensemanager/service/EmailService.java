package com.expensemanager.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final String mailHost;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider,
                        @Value("${spring.mail.from:no-reply@expensemanager.local}") String fromAddress,
                        @Value("${spring.mail.host:}") String mailHost) {
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.fromAddress = fromAddress;
        this.mailHost = mailHost;
    }

    public void sendPasswordResetEmail(String toEmail, String resetUrl) {
        if (mailSender == null || mailHost == null || mailHost.isBlank()) {
            log.info("SMTP not configured; password reset link for {} is: {}", toEmail, resetUrl);
            return;
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(fromAddress);
        msg.setTo(toEmail);
        msg.setSubject("Expense Manager - Password Reset");
        msg.setText("You requested a password reset. Use the link below within 30 minutes:\n\n" + resetUrl
                + "\n\nIf you did not request this, you can safely ignore this email.");
        mailSender.send(msg);
    }
}
