package com.outliers.web;

import com.outliers.model.*;
import com.outliers.util.enums.GoalStatus;
import com.outliers.util.enums.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public final class Dtos {
    private Dtos() {}

    public record UserLite(Long id, String firstName, String lastName, String role, String headline, String avatarUrl,
                           boolean verified) {}

    public record Socials(String linkedin, String github, String instagram, String website) {}

    public record Me(Long id, String email, String firstName, String lastName, String role, String headline, String bio,
                     String location, String avatarUrl, String coverUrl, Socials socials, String language,
                     boolean emailReminders, boolean verified, Instant createdAt) {}

    public record Profile(Long id, String firstName, String lastName, String role, String headline, String bio,
                          String location, String avatarUrl, String coverUrl, Socials socials, Instant createdAt,
                          String connection, Long connectionId, boolean verified) {}

    public record Person(Long id, String firstName, String lastName, String role, String headline, String avatarUrl,
                         String location, String connection, Long connectionId, boolean verified) {}

    public record ConnectionDto(Long id, UserLite user, String status, boolean incoming, Instant createdAt) {}

    public record GroupDto(Long id, String name, UserLite owner, List<UserLite> members, Instant createdAt) {}

    public record GroupRef(Long id, String name) {}

    public record Highlight(String title, String icon, UserLite by) {}

    public record PostDto(Long id, UserLite author, String content, List<FileDto> files, List<String> links,
                          String visibility, GroupRef group, List<UserLite> viewers, int likes, boolean liked,
                          long comments, Instant createdAt, Instant editedAt, boolean mine, String kind,
                          Highlight highlight) {}

    public record CommentDto(Long id, Long parentId, UserLite author, String content, Instant createdAt, Instant editedAt) {}

    public record TaskDto(Long id, UserLite mentor, UserLite mentee, Long goalId, String goalTitle, String title,
                          String description, LocalDate dueDate, String priority, String status, String feedback,
                          Instant createdAt, Instant completedAt, Instant lastReminderAt, String batchId, int groupSize,
                          List<SubmissionDto> submissions) {}

    public record FileDto(String url, String name, long size, String contentType) {}

    public record SubmissionDto(Long id, String note, List<String> links, List<FileDto> files, Instant createdAt,
                                String outcome, String feedback, Instant reviewedAt) {}

    public record GoalDto(Long id, Long menteeId, UserLite createdBy, String title, String description, LocalDate targetDate,
                          String status, int tasksTotal, int tasksDone, int progress, Instant createdAt, Instant achievedAt) {}

    public record AchievementDto(Long id, Long menteeId, UserLite mentor, String title, String description, String icon,
                                 Instant createdAt) {}

    public record MessageDto(Long id, Long senderId, Long recipientId, String content, Instant createdAt, Instant readAt) {}

    public record Conversation(UserLite user, MessageDto last, long unread) {}

    public static UserLite lite(User u) {
        if (u == null) return null;
        return new UserLite(u.getId(), u.getFirstName(), u.getLastName(), u.getRole().name(), u.getHeadline(),
                u.getAvatarUrl(), u.isEmailVerified());
    }

    public static GroupDto group(MenteeGroup g) {
        List<UserLite> members = g.getMembers().stream()
                .sorted(Comparator.comparing(User::fullName, String.CASE_INSENSITIVE_ORDER))
                .map(Dtos::lite).toList();
        return new GroupDto(g.getId(), g.getName(), lite(g.getOwner()), members, g.getCreatedAt());
    }

    public static Socials socials(User u) {
        return new Socials(u.getLinkedin(), u.getGithub(), u.getInstagram(), u.getWebsite());
    }

    public static Me me(User u) {
        return new Me(u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.getRole().name(), u.getHeadline(),
                u.getBio(), u.getLocation(), u.getAvatarUrl(), u.getCoverUrl(), socials(u), u.getLanguage(),
                u.isEmailReminders(), u.isEmailVerified(), u.getCreatedAt());
    }

    public static Profile profile(User u, String connection, Long connectionId) {
        return new Profile(u.getId(), u.getFirstName(), u.getLastName(), u.getRole().name(), u.getHeadline(), u.getBio(),
                u.getLocation(), u.getAvatarUrl(), u.getCoverUrl(), socials(u), u.getCreatedAt(), connection, connectionId,
                u.isEmailVerified());
    }

    public static Person person(User u, String connection, Long connectionId) {
        return new Person(u.getId(), u.getFirstName(), u.getLastName(), u.getRole().name(), u.getHeadline(),
                u.getAvatarUrl(), u.getLocation(), connection, connectionId, u.isEmailVerified());
    }

    public static CommentDto comment(Comment c) {
        return new CommentDto(c.getId(), c.getParent() == null ? null : c.getParent().getId(), lite(c.getAuthor()),
                c.getContent(), c.getCreatedAt(), c.getEditedAt());
    }

    public static TaskDto task(Task t) {
        return task(t, 1);
    }

    public static TaskDto task(Task t, int groupSize) {
        Goal g = t.getGoal();
        return new TaskDto(t.getId(), lite(t.getMentor()), lite(t.getMentee()), g != null ? g.getId() : null,
                g != null ? g.getTitle() : null, t.getTitle(), t.getDescription(), t.getDueDate(), t.getPriority().name(),
                t.getStatus().name(), t.getFeedback(), t.getCreatedAt(), t.getCompletedAt(), t.getLastReminderAt(),
                t.getBatchId(), groupSize, t.getSubmissions().stream().map(Dtos::submission).toList());
    }

    public static FileDto file(Attachment a) {
        return new FileDto(a.getUrl(), a.getName(), a.getSizeBytes(), a.getContentType());
    }

    public static SubmissionDto submission(Submission s) {
        return new SubmissionDto(s.getId(), s.getNote(), List.copyOf(s.getLinks()),
                s.getFiles().stream().map(Dtos::file).toList(), s.getCreatedAt(),
                s.getOutcome() != null ? s.getOutcome().name() : null, s.getFeedback(), s.getReviewedAt());
    }

    public static GoalDto goal(Goal g, List<Task> goalTasks) {
        int total = goalTasks.size();
        int done = (int) goalTasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count();
        int progress = g.getStatus() == GoalStatus.ACHIEVED ? 100 : total == 0 ? 0 : Math.round(done * 100f / total);
        return new GoalDto(g.getId(), g.getMentee().getId(), lite(g.getCreatedBy()), g.getTitle(), g.getDescription(),
                g.getTargetDate(), g.getStatus().name(), total, done, progress, g.getCreatedAt(), g.getAchievedAt());
    }

    public static AchievementDto achievement(Achievement a) {
        return new AchievementDto(a.getId(), a.getMentee().getId(), lite(a.getMentor()), a.getTitle(), a.getDescription(),
                a.getIcon(), a.getCreatedAt());
    }

    public static MessageDto message(Message m) {
        return new MessageDto(m.getId(), m.getSender().getId(), m.getRecipient().getId(), m.getContent(), m.getCreatedAt(),
                m.getReadAt());
    }
}
