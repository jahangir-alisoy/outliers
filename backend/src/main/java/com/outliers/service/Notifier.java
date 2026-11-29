package com.outliers.service;

import com.outliers.config.AppProperties;
import com.outliers.dto.response.LeaderboardEntryResponse;
import com.outliers.model.Achievement;
import com.outliers.model.Event;
import com.outliers.model.Submission;
import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.util.constants.AppLinks;
import com.outliers.util.constants.MailKeys;
import com.outliers.util.enums.Language;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class Notifier {
    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)}");
    private static final String DATE_PATTERN = "d MMM";
    private static final int QUOTE_LIMIT = 600;
    private static final String ELLIPSIS = "…";
    private static final String SEPARATOR = " · ";
    private static final String OVERDUE_COLOR = "#b23b3b";
    private static final String MUTED_COLOR = "#6b717c";
    private static final String CODE_BLOCK = """
            %s<div style="margin:20px 0 8px;font-family:ui-monospace,Menlo,Consolas,monospace;font-size:32px;\
            font-weight:700;letter-spacing:10px;color:#0b0c0f">%s</div><div style="font-size:13px;color:#6b717c">%s</div>""";
    private static final String QUOTE_BLOCK = """
            <div style="margin-top:16px;padding:12px 14px;background:#f4f5f7;border-radius:12px;color:#3d424b;\
            font-size:14px;line-height:1.55;white-space:pre-wrap">%s</div>""";
    private static final String LINK_LIST = """
            <ul style="margin:14px 0 0;padding-left:18px;font-size:14px;line-height:1.8">%s</ul>""";
    private static final String LINK_ITEM = """
            <li><a href="%s" style="color:#0b0c0f">%s</a></li>""";
    private static final String DIGEST_TABLE = """
            <table role="presentation" style="width:100%%;border-collapse:collapse;margin-top:4px">%s</table>""";
    private static final String DIGEST_ROW = """
            <tr><td style="padding:11px 0;border-bottom:1px solid #eceef1;font-size:15px;color:#0b0c0f">%s</td>\
            <td style="padding:11px 0 11px 12px;border-bottom:1px solid #eceef1;text-align:right;font-size:13px;\
            white-space:nowrap;color:%s">%s</td></tr>""";
    private static final String LAYOUT = """
            <div style="background:#eceef1;padding:32px 12px;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Inter,Helvetica,Arial,sans-serif;color:#0b0c0f">
              <div style="max-width:520px;margin:0 auto;background:#ffffff;border:1px solid #e3e5e9;border-radius:20px;padding:32px 28px">
                <div style="font-size:15px;font-weight:700;letter-spacing:-0.02em;margin-bottom:28px">
                  <span style="display:inline-block;width:10px;height:10px;border-radius:50%%;background:#0b0c0f;margin-right:8px;vertical-align:middle"></span>Outliers
                </div>
                <h1 style="font-size:21px;line-height:1.3;margin:0 0 12px;letter-spacing:-0.02em;font-weight:650">%s</h1>
                <div style="font-size:15px;line-height:1.6;color:#3d424b">%s</div>
                <a href="%s" style="display:inline-block;margin-top:26px;background:#0b0c0f;color:#ffffff;text-decoration:none;padding:12px 22px;border-radius:999px;font-weight:600;font-size:14px">%s</a>
              </div>
              <p style="max-width:520px;margin:16px auto 0;text-align:center;color:#8a909a;font-size:12px;line-height:1.5">%s</p>
            </div>
            """;

    private final EmailService emailService;
    private final MessageSource messageSource;
    private final AppProperties properties;

    public void verificationCode(User user, String code) {
        send(user, text(user, MailKeys.VERIFY_SUBJECT),
                codeBlock(user, MailKeys.VERIFY_BODY, MailKeys.VERIFY_EXPIRES, code),
                text(user, MailKeys.CTA_OPEN), AppLinks.SETTINGS);
    }

    public void passwordReset(User user, String code) {
        send(user, text(user, MailKeys.RESET_SUBJECT),
                codeBlock(user, MailKeys.RESET_BODY, MailKeys.RESET_EXPIRES, code),
                text(user, MailKeys.RESET_CTA),
                AppLinks.RESET_PASSWORD.formatted(URLEncoder.encode(user.getEmail(), StandardCharsets.UTF_8)));
    }

    public void welcome(User user) {
        String title = fill(text(user, MailKeys.WELCOME_TITLE), Map.of(MailKeys.VAR_NAME, escape(user.getFirstName())));
        sendWithTitle(user, text(user, MailKeys.WELCOME_SUBJECT), title, text(user, MailKeys.WELCOME_BODY),
                text(user, MailKeys.CTA_OPEN), AppLinks.HOME);
    }

    public void connectionRequest(User recipient, User sender) {
        send(recipient,
                fill(text(recipient, MailKeys.CONNECTION_REQUEST_SUBJECT), Map.of(MailKeys.VAR_NAME, sender.fullName())),
                fill(text(recipient, MailKeys.CONNECTION_REQUEST_BODY), Map.of(MailKeys.VAR_NAME, escape(sender.fullName()))),
                text(recipient, MailKeys.CTA_OPEN), AppLinks.PEOPLE);
    }

    public void connectionAccepted(User recipient, User acceptedBy) {
        send(recipient,
                fill(text(recipient, MailKeys.CONNECTION_ACCEPTED_SUBJECT), Map.of(MailKeys.VAR_NAME, acceptedBy.fullName())),
                fill(text(recipient, MailKeys.CONNECTION_ACCEPTED_BODY), Map.of(MailKeys.VAR_NAME, escape(acceptedBy.fullName()))),
                text(recipient, MailKeys.CTA_OPEN), AppLinks.CHAT.formatted(acceptedBy.getId()));
    }

    public void taskAssigned(Task task) {
        User mentee = task.getMentee();
        String body = fill(text(mentee, MailKeys.TASK_ASSIGNED_BODY), Map.of(
                MailKeys.VAR_MENTOR, escape(task.getMentor().fullName()),
                MailKeys.VAR_TITLE, escape(task.getTitle()),
                MailKeys.VAR_DUE, due(mentee, task.getDueDate())))
                .concat(quote(task.getDescription()));
        send(mentee, taskSubject(mentee, MailKeys.TASK_ASSIGNED_SUBJECT, task), body,
                text(mentee, MailKeys.CTA_TASK), AppLinks.TASKS);
    }

    public void taskSubmitted(Task task, Submission submission) {
        User mentor = task.getMentor();
        String body = fill(text(mentor, MailKeys.TASK_SUBMITTED_BODY), Map.of(
                MailKeys.VAR_MENTEE, escape(task.getMentee().fullName()),
                MailKeys.VAR_TITLE, escape(task.getTitle())))
                .concat(quote(submission.getNote()))
                .concat(attachments(submission));
        send(mentor, taskSubject(mentor, MailKeys.TASK_SUBMITTED_SUBJECT, task), body,
                text(mentor, MailKeys.CTA_REVIEW), AppLinks.TASKS);
    }

    public void taskReviewed(Task task, boolean approved, String feedback) {
        User mentee = task.getMentee();
        String bodyKey = approved ? MailKeys.TASK_APPROVED_BODY : MailKeys.TASK_CHANGES_BODY;
        String subjectKey = approved ? MailKeys.TASK_APPROVED_SUBJECT : MailKeys.TASK_CHANGES_SUBJECT;
        String body = fill(text(mentee, bodyKey), Map.of(
                MailKeys.VAR_MENTOR, escape(task.getMentor().fullName()),
                MailKeys.VAR_TITLE, escape(task.getTitle())))
                .concat(quote(feedback));
        send(mentee, taskSubject(mentee, subjectKey, task), body, text(mentee, MailKeys.CTA_TASK), AppLinks.TASKS);
    }

    public void taskReminder(Task task, String message) {
        User mentee = task.getMentee();
        String body = fill(text(mentee, MailKeys.TASK_REMINDER_BODY), Map.of(
                MailKeys.VAR_MENTOR, escape(task.getMentor().fullName()),
                MailKeys.VAR_TITLE, escape(task.getTitle()),
                MailKeys.VAR_DUE, due(mentee, task.getDueDate())))
                .concat(quote(message));
        send(mentee, taskSubject(mentee, MailKeys.TASK_REMINDER_SUBJECT, task), body,
                text(mentee, MailKeys.CTA_TASK), AppLinks.TASKS);
    }

    public void achievement(Achievement achievement) {
        User mentee = achievement.getMentee();
        String body = fill(text(mentee, MailKeys.ACHIEVEMENT_BODY), Map.of(
                MailKeys.VAR_MENTOR, escape(achievement.getMentor().fullName()),
                MailKeys.VAR_TITLE, escape(achievement.getTitle())))
                .concat(quote(achievement.getDescription()));
        send(mentee, fill(text(mentee, MailKeys.ACHIEVEMENT_SUBJECT), Map.of(MailKeys.VAR_TITLE, achievement.getTitle())),
                body, text(mentee, MailKeys.CTA_OPEN), AppLinks.TRACK);
    }

    public void digest(User mentee, List<Task> tasks, LocalDate today) {
        String rows = tasks.stream().map(task -> digestRow(mentee, task, today)).collect(Collectors.joining());
        sendWithTitle(mentee, text(mentee, MailKeys.DIGEST_SUBJECT), escape(text(mentee, MailKeys.DIGEST_TITLE)),
                DIGEST_TABLE.formatted(rows), text(mentee, MailKeys.CTA_OPEN), AppLinks.TASKS);
    }

    public void reviewDigest(User mentor, long count) {
        send(mentor, fill(text(mentor, MailKeys.REVIEW_SUBJECT), Map.of(MailKeys.VAR_COUNT, String.valueOf(count))),
                text(mentor, MailKeys.REVIEW_BODY), text(mentor, MailKeys.CTA_OPEN), AppLinks.TASKS);
    }

    public void eventInvitation(Event event, User participant, User addedBy) {
        String body = fill(text(participant, MailKeys.EVENT_INVITE_BODY), Map.of(
                MailKeys.VAR_NAME, escape(addedBy.fullName()),
                MailKeys.VAR_TITLE, escape(event.getTitle())))
                .concat(quote(event.getDescription()));
        send(participant, fill(text(participant, MailKeys.EVENT_INVITE_SUBJECT), Map.of(
                        MailKeys.VAR_NAME, addedBy.fullName(),
                        MailKeys.VAR_TITLE, event.getTitle())),
                body, text(participant, MailKeys.CTA_EVENT), AppLinks.EVENT.formatted(event.getId()));
    }

    public void eventReminder(Event event, User participant, User sender, String message) {
        String body = fill(text(participant, MailKeys.EVENT_REMINDER_BODY), Map.of(
                MailKeys.VAR_NAME, escape(sender.fullName()),
                MailKeys.VAR_TITLE, escape(event.getTitle())))
                .concat(quote(message));
        send(participant, fill(text(participant, MailKeys.EVENT_REMINDER_SUBJECT), Map.of(MailKeys.VAR_TITLE, event.getTitle())),
                body, text(participant, MailKeys.CTA_EVENT), AppLinks.EVENT.formatted(event.getId()));
    }

    public void eventDigest(User participant, Map<Event, LeaderboardEntryResponse> items) {
        String rows = items.entrySet().stream()
                .map(item -> DIGEST_ROW.formatted(escape(item.getKey().getTitle()), MUTED_COLOR,
                        escape(eventProgress(participant, item.getValue()))))
                .collect(Collectors.joining());
        boolean single = items.size() == 1;
        String path = single ? AppLinks.EVENT.formatted(items.keySet().iterator().next().getId()) : AppLinks.EVENTS;
        sendWithTitle(participant, text(participant, MailKeys.EVENT_DIGEST_SUBJECT),
                escape(text(participant, MailKeys.EVENT_DIGEST_TITLE)), DIGEST_TABLE.formatted(rows),
                text(participant, single ? MailKeys.CTA_EVENT : MailKeys.CTA_OPEN), path);
    }

    private void send(User recipient, String subject, String body, String cta, String path) {
        sendWithTitle(recipient, subject, escape(subject), body, cta, path);
    }

    private void sendWithTitle(User recipient, String subject, String title, String body, String cta, String path) {
        String html = LAYOUT.formatted(title, body, properties.url().concat(path), cta,
                escape(text(recipient, MailKeys.FOOTER)));
        emailService.send(recipient.getEmail(), subject, html);
    }

    private String taskSubject(User recipient, String key, Task task) {
        return fill(text(recipient, key), Map.of(MailKeys.VAR_TITLE, task.getTitle()));
    }

    private String codeBlock(User user, String bodyKey, String expiresKey, String code) {
        return CODE_BLOCK.formatted(escape(text(user, bodyKey)), code, escape(text(user, expiresKey)));
    }

    private String digestRow(User mentee, Task task, LocalDate today) {
        boolean overdue = task.getDueDate() != null && task.getDueDate().isBefore(today);
        String when = "";
        if (overdue) {
            when = text(mentee, MailKeys.DIGEST_OVERDUE);
        } else if (task.getDueDate() != null) {
            when = fill(text(mentee, MailKeys.DIGEST_DUE), Map.of(MailKeys.VAR_DATE, date(mentee, task.getDueDate())));
        }
        return DIGEST_ROW.formatted(escape(task.getTitle()), overdue ? OVERDUE_COLOR : MUTED_COLOR, escape(when));
    }

    private String eventProgress(User user, LeaderboardEntryResponse entry) {
        List<String> parts = new ArrayList<>();
        if (entry.total() > 0) {
            parts.add(fill(text(user, MailKeys.EVENT_DIGEST_STEPS), Map.of(
                    MailKeys.VAR_DONE, String.valueOf(entry.done()),
                    MailKeys.VAR_TOTAL, String.valueOf(entry.total()))));
        }
        parts.add(entry.streak() > 0
                ? fill(text(user, MailKeys.EVENT_DIGEST_STREAK), Map.of(MailKeys.VAR_COUNT, String.valueOf(entry.streak())))
                : text(user, MailKeys.EVENT_DIGEST_START));
        return String.join(SEPARATOR, parts);
    }

    private String attachments(Submission submission) {
        if (submission.getLinks().isEmpty() && submission.getFiles().isEmpty()) {
            return "";
        }
        Stream<String> links = submission.getLinks().stream()
                .map(link -> LINK_ITEM.formatted(escape(link), escape(link)));
        Stream<String> files = submission.getFiles().stream()
                .map(file -> LINK_ITEM.formatted(escape(properties.apiUrl().concat(file.getUrl())), escape(file.getName())));
        return LINK_LIST.formatted(Stream.concat(links, files).collect(Collectors.joining()));
    }

    private String due(User user, LocalDate date) {
        if (date == null) {
            return "";
        }
        return fill(text(user, MailKeys.DUE), Map.of(MailKeys.VAR_DATE, date(user, date)));
    }

    private String text(User user, String key) {
        return messageSource.getMessage(key, null, language(user).locale());
    }

    private static String date(User user, LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern(DATE_PATTERN, language(user).locale()));
    }

    private static Language language(User user) {
        return Language.of(user.getLanguage());
    }

    private static String quote(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String shortened = text.length() > QUOTE_LIMIT ? text.substring(0, QUOTE_LIMIT).concat(ELLIPSIS) : text;
        return QUOTE_BLOCK.formatted(escape(shortened));
    }

    private static String escape(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }

    private static String fill(String template, Map<String, String> values) {
        return VARIABLE.matcher(template)
                .replaceAll(match -> Matcher.quoteReplacement(values.getOrDefault(match.group(1), match.group())));
    }
}
