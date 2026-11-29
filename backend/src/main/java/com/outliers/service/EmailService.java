package com.outliers.service;

import jakarta.annotation.PostConstruct;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {
    private static final String SENDER_NAME = "Outliers";
    private static final int APP_PASSWORD_LENGTH = 16;
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final String LOGIN_HINT = """
            Gmail did not accept the login for {}. MAIL_APP_PASSWORD must be a 16-letter app password \
            created for this account (Google Account > Security > 2-Step Verification > App passwords), \
            not the normal Google password""";

    private final JavaMailSender mailSender;
    private String from = "";

    @PostConstruct
    void normalizeCredentials() {
        if (mailSender instanceof JavaMailSenderImpl sender) {
            from = clean(sender.getUsername());
            sender.setUsername(from);
            sender.setPassword(WHITESPACE.matcher(clean(sender.getPassword())).replaceAll(""));
        }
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
        String password = mailSender instanceof JavaMailSenderImpl sender ? sender.getPassword() : "";
        if (password == null || password.isEmpty()) {
            log.warn("Email: MAIL_APP_PASSWORD is not set, Gmail will reject the login for {}", mask(from));
            return;
        }
        log.info("Email: sending as {} with an app password of {} characters{}", mask(from), password.length(),
                password.length() == APP_PASSWORD_LENGTH ? "" : " (a Gmail app password has 16)");
    }

    @Async
    public void send(String to, String subject, String html) {
        if (!enabled()) {
            log.info("Mail disabled (MAIL_USERNAME not set). Skipped \"{}\" to {}", subject, to);
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(new InternetAddress(from, SENDER_NAME, StandardCharsets.UTF_8.name()));
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            log.info("Mail sent \"{}\" to {}", subject, to);
        } catch (Exception exception) {
            String reason = NestedExceptionUtils.getMostSpecificCause(exception).getMessage();
            log.warn("Mail to {} failed: {}", to, reason == null ? exception.getMessage() : WHITESPACE.matcher(reason).replaceAll(" ").strip());
            if (exception instanceof MailAuthenticationException) {
                log.warn(LOGIN_HINT, mask(from));
            }
        }
    }

    private static String clean(String value) {
        String stripped = value == null ? "" : value.strip();
        boolean quoted = stripped.length() >= 2
                && (stripped.startsWith("\"") && stripped.endsWith("\"") || stripped.startsWith("'") && stripped.endsWith("'"));
        return quoted ? stripped.substring(1, stripped.length() - 1).strip() : stripped;
    }

    private static String mask(String email) {
        int at = email.indexOf('@');
        return at <= 0 ? "***" : "%c***%s".formatted(email.charAt(0), email.substring(at - 1));
    }
}
