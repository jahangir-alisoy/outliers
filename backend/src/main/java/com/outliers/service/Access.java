package com.outliers.service;

import com.outliers.model.Mentorship;
import com.outliers.model.Post;
import com.outliers.model.User;
import com.outliers.repo.MentorshipRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

/** Permission checks shared by controllers, plus small error helpers. */
@Component
public class Access {
    public record ConnState(String state, Long id) {}

    private final MentorshipRepository mentorships;

    public Access(MentorshipRepository mentorships) {
        this.mentorships = mentorships;
    }

    public boolean connected(Long a, Long b) {
        return mentorships.countBetween(a, b, Mentorship.Status.ACTIVE) > 0;
    }

    public boolean isMentorOf(Long mentorId, Long menteeId) {
        return mentorships.existsByMentor_IdAndMentee_IdAndStatus(mentorId, menteeId, Mentorship.Status.ACTIVE);
    }

    public void requireMentorOf(Long mentorId, Long menteeId) {
        if (!isMentorOf(mentorId, menteeId)) throw forbidden();
    }

    /** A mentee's track (goals, tasks, achievements) is visible to the mentee and their active mentors. */
    public void requireTrackAccess(User viewer, Long menteeId) {
        if (viewer.getId().equals(menteeId)) return;
        if (viewer.getRole() == User.Role.MENTOR && isMentorOf(viewer.getId(), menteeId)) return;
        throw forbidden();
    }

    public boolean canView(Post p, Long me) {
        if (p.getAuthor().getId().equals(me)) return true;
        return switch (p.getVisibility()) {
            case PUBLIC -> true;
            case PRIVATE -> false;
            case CUSTOM -> p.getViewers().stream().anyMatch(u -> u.getId().equals(me));
            case CONNECTIONS -> connected(p.getAuthor().getId(), me);
        };
    }

    public Optional<Mentorship> between(User a, User b) {
        if (a.getRole() == b.getRole()) return Optional.empty();
        User mentor = a.getRole() == User.Role.MENTOR ? a : b;
        User mentee = mentor == a ? b : a;
        return mentorships.findByMentor_IdAndMentee_Id(mentor.getId(), mentee.getId());
    }

    /** SELF, NA (same role), NONE, PENDING_OUT, PENDING_IN or ACTIVE — from the point of view of {@code me}. */
    public ConnState state(User me, User other, Mentorship m) {
        if (me.getId().equals(other.getId())) return new ConnState("SELF", null);
        if (me.getRole() == other.getRole()) return new ConnState("NA", null);
        if (m == null) return new ConnState("NONE", null);
        if (m.getStatus() == Mentorship.Status.ACTIVE) return new ConnState("ACTIVE", m.getId());
        return new ConnState(m.getRequestedBy().getId().equals(me.getId()) ? "PENDING_OUT" : "PENDING_IN", m.getId());
    }

    public static Long otherId(Mentorship m, Long me) {
        return m.getMentor().getId().equals(me) ? m.getMentee().getId() : m.getMentor().getId();
    }

    public static String clean(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    public static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "forbidden");
    }

    public static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "not_found");
    }

    public static ResponseStatusException bad(String code) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, code);
    }

    public static ResponseStatusException conflict(String code) {
        return new ResponseStatusException(HttpStatus.CONFLICT, code);
    }
}
