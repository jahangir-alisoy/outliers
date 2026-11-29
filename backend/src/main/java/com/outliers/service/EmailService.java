package com.outliers.service;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender sender;
    private final String from;

    public EmailService(JavaMailSender sender) {
        this.sender = sender;
        String username = "";
        if (sender instanceof JavaMailSenderImpl impl) {
            username = clean(impl.getUsername());
            impl.setUsername(username);
            impl.setPassword(clean(impl.getPassword()).replaceAll("\\s", ""));
        }
        this.from = username;
    }

    public boolean enabled() {
        return !from.isEmpty();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void report() {
        if (!enabled()) {
            log.info("Email: MAIL_USERNAME is not set, so emails and codes are written to this log instead");
            return;
        }
        String password = sender instanceof JavaMailSenderImpl impl ? impl.getPassword() : "";
        if (password.isEmpty()) {
            log.warn("Email: MAIL_APP_PASSWORD is not set, Gmail will reject the login for {}", mask(from));
        } else {
            log.info("Email: sending as {} with an app password of {} characters{}", mask(from), password.length(),
                    password.length() == 16 ? "" : " (a Gmail app password has 16)");
        }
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
            String reason = NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            log.warn("Mail to {} failed: {}", to, reason == null ? e.getMessage() : reason.replaceAll("\\s+", " ").trim());
            if (e instanceof MailAuthenticationException) {
                log.warn("Gmail did not accept the login for {}. MAIL_APP_PASSWORD must be a 16-letter app password "
                        + "created for this account (Google Account > Security > 2-Step Verification > App passwords), "
                        + "not the normal Google password", mask(from));
            }
        }
    }

    private static String clean(String value) {
        String v = value == null ? "" : value.strip();
        if (v.length() >= 2 && (v.startsWith("\"") && v.endsWith("\"") || v.startsWith("'") && v.endsWith("'"))) {
            v = v.substring(1, v.length() - 1).strip();
        }
        return v;
    }

    private static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 0) return "***";
        return email.charAt(0) + "***" + email.substring(at - 1);
    }
}
