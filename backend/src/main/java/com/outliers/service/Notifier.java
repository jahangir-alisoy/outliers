package com.outliers.service;

import com.outliers.model.Achievement;
import com.outliers.model.Attachment;
import com.outliers.model.Submission;
import com.outliers.model.Task;
import com.outliers.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class Notifier {
    public static final Set<String> LANGS = Set.of("en", "ru", "az");
    private static final Pattern VAR = Pattern.compile("\\{(\\w+)}");

    private static final Map<String, Map<String, String>> T = Map.of(
            "en", m(
                    "verify.subject", "Your Outliers verification code",
                    "verify.body", "Use this code to verify your email address:",
                    "verify.expires", "The code expires in 10 minutes. If you didn't ask for it, you can ignore this email.",
                    "reset.subject", "Reset your Outliers password",
                    "reset.body", "Use this code to set a new password:",
                    "reset.expires", "The code expires in 15 minutes. If you didn't ask to reset your password, you can ignore this email.",
                    "reset.cta", "Set a new password",
                    "welcome.subject", "Welcome to Outliers",
                    "welcome.title", "Welcome, {name}",
                    "welcome.body", "Your account is ready. Complete your profile and connect with people who push you further.",
                    "conn.request.subject", "{name} wants to connect",
                    "conn.request.body", "{name} wants to connect with you on Outliers.",
                    "conn.accepted.subject", "{name} accepted your request",
                    "conn.accepted.body", "You and {name} are now connected. Say hello in Messages.",
                    "task.assigned.subject", "New task: {title}",
                    "task.assigned.body", "{mentor} assigned you a new task: <b>{title}</b>{due}.",
                    "task.submitted.subject", "Submitted for review: {title}",
                    "task.submitted.body", "{mentee} submitted <b>{title}</b> for your review.",
                    "task.approved.subject", "Approved: {title}",
                    "task.approved.body", "{mentor} approved <b>{title}</b>. Nice work.",
                    "task.changes.subject", "Changes requested: {title}",
                    "task.changes.body", "{mentor} asked for changes on <b>{title}</b>.",
                    "task.reminder.subject", "Reminder: {title}",
                    "task.reminder.body", "{mentor} reminds you about <b>{title}</b>{due}.",
                    "achievement.subject", "New achievement: {title}",
                    "achievement.body", "{mentor} awarded you <b>{title}</b>.",
                    "digest.subject", "Your tasks for today",
                    "digest.title", "Here is what needs your attention",
                    "digest.overdue", "overdue",
                    "digest.due", "due {date}",
                    "review.subject", "Tasks waiting for your review: {count}",
                    "review.body", "Your mentees submitted work that is waiting for your review.",
                    "due", " (due {date})",
                    "cta.open", "Open Outliers",
                    "cta.task", "View task",
                    "cta.review", "Review submission",
                    "footer", "You receive this email because you have an Outliers account. Reminders can be turned off in Settings."),
            "ru", m(
                    "verify.subject", "Код подтверждения Outliers",
                    "verify.body", "Введите этот код, чтобы подтвердить email:",
                    "verify.expires", "Код действует 10 минут. Если вы его не запрашивали, просто проигнорируйте письмо.",
                    "reset.subject", "Сброс пароля Outliers",
                    "reset.body", "Введите этот код, чтобы задать новый пароль:",
                    "reset.expires", "Код действует 15 минут. Если вы не запрашивали сброс пароля, просто проигнорируйте письмо.",
                    "reset.cta", "Задать новый пароль",
                    "welcome.subject", "Добро пожаловать в Outliers",
                    "welcome.title", "Добро пожаловать, {name}",
                    "welcome.body", "Аккаунт готов. Заполните профиль и найдите людей, которые помогут вам расти.",
                    "conn.request.subject", "{name} хочет связаться с вами",
                    "conn.request.body", "{name} хочет добавить вас в контакты в Outliers.",
                    "conn.accepted.subject", "{name} принял(а) ваш запрос",
                    "conn.accepted.body", "Запрос принят: {name} теперь в ваших контактах. Напишите в сообщениях.",
                    "task.assigned.subject", "Новая задача: {title}",
                    "task.assigned.body", "{mentor} назначил(а) вам задачу: <b>{title}</b>{due}.",
                    "task.submitted.subject", "На проверке: {title}",
                    "task.submitted.body", "{mentee} отправил(а) задачу <b>{title}</b> на проверку.",
                    "task.approved.subject", "Принято: {title}",
                    "task.approved.body", "{mentor} принял(а) задачу <b>{title}</b>. Отличная работа.",
                    "task.changes.subject", "Нужны правки: {title}",
                    "task.changes.body", "{mentor} просит доработать задачу <b>{title}</b>.",
                    "task.reminder.subject", "Напоминание: {title}",
                    "task.reminder.body", "{mentor} напоминает о задаче <b>{title}</b>{due}.",
                    "achievement.subject", "Новое достижение: {title}",
                    "achievement.body", "{mentor} наградил(а) вас достижением <b>{title}</b>.",
                    "digest.subject", "Ваши задачи на сегодня",
                    "digest.title", "Что требует вашего внимания",
                    "digest.overdue", "просрочено",
                    "digest.due", "срок {date}",
                    "review.subject", "Задач ждут проверки: {count}",
                    "review.body", "Ваши менти отправили работы, которые ждут вашей проверки.",
                    "due", " (срок {date})",
                    "cta.open", "Открыть Outliers",
                    "cta.task", "Открыть задачу",
                    "cta.review", "Проверить работу",
                    "footer", "Вы получили это письмо, потому что у вас есть аккаунт Outliers. Напоминания можно отключить в настройках."),
            "az", m(
                    "verify.subject", "Outliers təsdiq kodu",
                    "verify.body", "E-poçt ünvanınızı təsdiqləmək üçün bu koddan istifadə edin:",
                    "verify.expires", "Kod 10 dəqiqə etibarlıdır. Əgər siz istəməmisinizsə, bu məktubu nəzərə almayın.",
                    "reset.subject", "Outliers şifrəsinin bərpası",
                    "reset.body", "Yeni şifrə təyin etmək üçün bu koddan istifadə edin:",
                    "reset.expires", "Kod 15 dəqiqə etibarlıdır. Əgər şifrənin bərpasını istəməmisinizsə, bu məktubu nəzərə almayın.",
                    "reset.cta", "Yeni şifrə təyin et",
                    "welcome.subject", "Outliers-ə xoş gəlmisiniz",
                    "welcome.title", "Xoş gəlmisiniz, {name}",
                    "welcome.body", "Hesabınız hazırdır. Profilinizi tamamlayın və sizi irəli aparan insanlarla əlaqə qurun.",
                    "conn.request.subject", "{name} sizinlə əlaqə qurmaq istəyir",
                    "conn.request.body", "{name} Outliers-də sizinlə əlaqə qurmaq istəyir.",
                    "conn.accepted.subject", "{name} sorğunuzu qəbul etdi",
                    "conn.accepted.body", "Artıq {name} ilə əlaqədəsiniz. Mesajlarda salam yazın.",
                    "task.assigned.subject", "Yeni tapşırıq: {title}",
                    "task.assigned.body", "{mentor} sizə yeni tapşırıq verdi: <b>{title}</b>{due}.",
                    "task.submitted.subject", "Yoxlamaya göndərildi: {title}",
                    "task.submitted.body", "{mentee} <b>{title}</b> tapşırığını yoxlamağa göndərdi.",
                    "task.approved.subject", "Təsdiqləndi: {title}",
                    "task.approved.body", "{mentor} <b>{title}</b> tapşırığını təsdiqlədi. Əla iş.",
                    "task.changes.subject", "Düzəliş lazımdır: {title}",
                    "task.changes.body", "{mentor} <b>{title}</b> tapşırığında düzəliş istəyir.",
                    "task.reminder.subject", "Xatırlatma: {title}",
                    "task.reminder.body", "{mentor} <b>{title}</b> tapşırığını xatırladır{due}.",
                    "achievement.subject", "Yeni nailiyyət: {title}",
                    "achievement.body", "{mentor} sizi <b>{title}</b> nailiyyəti ilə təltif etdi.",
                    "digest.subject", "Bugünkü tapşırıqlarınız",
                    "digest.title", "Diqqətinizi tələb edənlər",
                    "digest.overdue", "gecikib",
                    "digest.due", "son tarix {date}",
                    "review.subject", "Yoxlama gözləyən tapşırıqlar: {count}",
                    "review.body", "Mentiləriniz yoxlamanızı gözləyən işlər göndərib.",
                    "due", " (son tarix {date})",
                    "cta.open", "Outliers-i aç",
                    "cta.task", "Tapşırığa bax",
                    "cta.review", "İşi yoxla",
                    "footer", "Bu məktubu Outliers hesabınız olduğu üçün alırsınız. Xatırlatmaları Ayarlarda söndürə bilərsiniz."));

    private final EmailService mail;
    private final String appUrl;
    private final String apiUrl;

    public Notifier(EmailService mail, @Value("${app.url}") String appUrl, @Value("${app.api-url}") String apiUrl) {
        this.mail = mail;
        this.appUrl = appUrl.replaceAll("/+$", "");
        this.apiUrl = apiUrl.replaceAll("/+$", "");
    }

    public void verificationCode(User u, String code) {
        send(u, t(u, "verify.subject"), null, codeBody(u, "verify", code), t(u, "cta.open"), "/app/settings");
    }

    public void passwordReset(User u, String code) {
        send(u, t(u, "reset.subject"), null, codeBody(u, "reset", code), t(u, "reset.cta"),
                "/forgot?email=" + URLEncoder.encode(u.getEmail(), StandardCharsets.UTF_8));
    }

    private String codeBody(User u, String key, String code) {
        return esc(t(u, key + ".body"))
                + "<div style=\"margin:20px 0 8px;font-family:ui-monospace,Menlo,Consolas,monospace;font-size:32px;font-weight:700;letter-spacing:10px;color:#0b0c0f\">"
                + code + "</div><div style=\"font-size:13px;color:#6b717c\">" + esc(t(u, key + ".expires")) + "</div>";
    }

    public void welcome(User u) {
        send(u, t(u, "welcome.subject"), fill(t(u, "welcome.title"), "name", esc(u.getFirstName())),
                t(u, "welcome.body"), t(u, "cta.open"), "/app");
    }

    public void connectionRequest(User to, User from) {
        send(to, fill(t(to, "conn.request.subject"), "name", from.fullName()), null,
                fill(t(to, "conn.request.body"), "name", esc(from.fullName())), t(to, "cta.open"), "/app/people");
    }

    public void connectionAccepted(User to, User by) {
        send(to, fill(t(to, "conn.accepted.subject"), "name", by.fullName()), null,
                fill(t(to, "conn.accepted.body"), "name", esc(by.fullName())), t(to, "cta.open"), "/app/chat/" + by.getId());
    }

    public void taskAssigned(Task task) {
        User u = task.getMentee();
        String body = fill(t(u, "task.assigned.body"), "mentor", esc(task.getMentor().fullName()),
                "title", esc(task.getTitle()), "due", due(u, task.getDueDate())) + quote(task.getDescription());
        send(u, fill(t(u, "task.assigned.subject"), "title", task.getTitle()), null, body, t(u, "cta.task"), "/app/tasks");
    }

    public void taskSubmitted(Task task, Submission submission) {
        User u = task.getMentor();
        String body = fill(t(u, "task.submitted.body"), "mentee", esc(task.getMentee().fullName()), "title", esc(task.getTitle()))
                + quote(submission.getNote()) + attachments(submission);
        send(u, fill(t(u, "task.submitted.subject"), "title", task.getTitle()), null, body, t(u, "cta.review"), "/app/tasks");
    }

    public void taskReviewed(Task task, boolean approved, String feedback) {
        User u = task.getMentee();
        String key = approved ? "task.approved" : "task.changes";
        String body = fill(t(u, key + ".body"), "mentor", esc(task.getMentor().fullName()), "title", esc(task.getTitle()))
                + quote(feedback);
        send(u, fill(t(u, key + ".subject"), "title", task.getTitle()), null, body, t(u, "cta.task"), "/app/tasks");
    }

    public void taskReminder(Task task, String message) {
        User u = task.getMentee();
        String body = fill(t(u, "task.reminder.body"), "mentor", esc(task.getMentor().fullName()),
                "title", esc(task.getTitle()), "due", due(u, task.getDueDate())) + quote(message);
        send(u, fill(t(u, "task.reminder.subject"), "title", task.getTitle()), null, body, t(u, "cta.task"), "/app/tasks");
    }

    public void achievement(Achievement a) {
        User u = a.getMentee();
        String body = fill(t(u, "achievement.body"), "mentor", esc(a.getMentor().fullName()), "title", esc(a.getTitle()))
                + quote(a.getDescription());
        send(u, fill(t(u, "achievement.subject"), "title", a.getTitle()), null, body, t(u, "cta.open"), "/app/track");
    }

    public void digest(User u, List<Task> tasks, LocalDate today) {
        StringBuilder rows = new StringBuilder("<table role=\"presentation\" style=\"width:100%;border-collapse:collapse;margin-top:4px\">");
        for (Task task : tasks) {
            boolean overdue = task.getDueDate() != null && task.getDueDate().isBefore(today);
            String when = overdue ? t(u, "digest.overdue")
                    : task.getDueDate() == null ? "" : fill(t(u, "digest.due"), "date", date(u, task.getDueDate()));
            rows.append("<tr><td style=\"padding:11px 0;border-bottom:1px solid #eceef1;font-size:15px;color:#0b0c0f\">")
                    .append(esc(task.getTitle()))
                    .append("</td><td style=\"padding:11px 0 11px 12px;border-bottom:1px solid #eceef1;text-align:right;font-size:13px;white-space:nowrap;color:")
                    .append(overdue ? "#b23b3b" : "#6b717c").append("\">").append(esc(when)).append("</td></tr>");
        }
        rows.append("</table>");
        send(u, t(u, "digest.subject"), esc(t(u, "digest.title")), rows.toString(), t(u, "cta.open"), "/app/tasks");
    }

    public void reviewDigest(User mentor, long count) {
        send(mentor, fill(t(mentor, "review.subject"), "count", String.valueOf(count)), null,
                t(mentor, "review.body"), t(mentor, "cta.open"), "/app/tasks");
    }

    private void send(User to, String subject, String titleHtml, String bodyHtml, String cta, String path) {
        String title = titleHtml != null ? titleHtml : esc(subject);
        mail.send(to.getEmail(), subject, layout(title, bodyHtml, cta, appUrl + path, esc(t(to, "footer"))));
    }

    private String due(User u, LocalDate d) {
        return d == null ? "" : fill(t(u, "due"), "date", date(u, d));
    }

    private static String date(User u, LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag(lang(u))));
    }

    private static String quote(String text) {
        if (text == null || text.isBlank()) return "";
        String t = text.length() > 600 ? text.substring(0, 600) + "…" : text;
        return "<div style=\"margin-top:16px;padding:12px 14px;background:#f4f5f7;border-radius:12px;color:#3d424b;"
                + "font-size:14px;line-height:1.55;white-space:pre-wrap\">" + esc(t) + "</div>";
    }

    private String attachments(Submission s) {
        if (s.getLinks().isEmpty() && s.getFiles().isEmpty()) return "";
        StringBuilder sb = new StringBuilder("<ul style=\"margin:14px 0 0;padding-left:18px;font-size:14px;line-height:1.8\">");
        for (String link : s.getLinks()) {
            sb.append("<li><a href=\"").append(esc(link)).append("\" style=\"color:#0b0c0f\">").append(esc(link)).append("</a></li>");
        }
        for (Attachment f : s.getFiles()) {
            sb.append("<li><a href=\"").append(esc(apiUrl + f.getUrl())).append("\" style=\"color:#0b0c0f\">")
                    .append(esc(f.getName())).append("</a></li>");
        }
        return sb.append("</ul>").toString();
    }

    private static String layout(String title, String body, String cta, String url, String footer) {
        return """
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
                """.formatted(title, body, url, cta, footer);
    }

    private static String lang(User u) {
        return u.getLanguage() != null && LANGS.contains(u.getLanguage()) ? u.getLanguage() : "en";
    }

    private static String t(User u, String key) {
        String v = T.get(lang(u)).get(key);
        return v != null ? v : T.get("en").getOrDefault(key, key);
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s);
    }

    static String fill(String template, String... kv) {
        Map<String, String> vars = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) vars.put(kv[i], kv[i + 1] == null ? "" : kv[i + 1]);
        Matcher matcher = VAR.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(sb, Matcher.quoteReplacement(vars.getOrDefault(matcher.group(1), matcher.group(0))));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static Map<String, String> m(String... kv) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) map.put(kv[i], kv[i + 1]);
        return Map.copyOf(map);
    }
}
