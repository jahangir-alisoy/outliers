package com.outliers.service;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends HTML mail through Google SMTP (MAIL_USERNAME + MAIL_APP_PASSWORD).
 * When MAIL_USERNAME is empty, mails are only logged, so local development works without credentials.
 */
@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender sender;
    private final String from;

    public EmailService(JavaMailSender sender, @Value("${spring.mail.username:}") String from) {
        this.sender = sender;
        this.from = from;
    }

    public boolean enabled() {
        return from != null && !from.isBlank();
    }

    @Async
    public void send(String to, String subject, String html) {
        if (!enabled()) {
            log.info("Mail disabled (MAIL_USERNAME not set). Skipped \"{}\" to {}", subject, to);
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(new InternetAddress(from, "Outliers", "UTF-8"));
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            sender.send(message);
            log.info("Mail sent \"{}\" to {}", subject, to);
        } catch (Exception e) {
            log.warn("Mail to {} failed: {}", to, e.getMessage());
        }
    }
}
