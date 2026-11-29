package com.outliers.service;

import com.outliers.model.Connection;
import com.outliers.model.MenteeGroup;
import com.outliers.model.Post;
import com.outliers.model.User;
import com.outliers.repository.ConnectionRepository;
import com.outliers.repository.UserRepository;
import com.outliers.util.enums.ConnectionStatus;
import com.outliers.util.enums.Role;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Component
public class Access {
    public record ConnState(String state, Long id) {}

    private final ConnectionRepository connections;
    private final UserRepository users;

    public Access(ConnectionRepository connections, UserRepository users) {
        this.connections = connections;
        this.users = users;
    }

    public Optional<Connection> between(Long a, Long b) {
        return connections.findByUserA_IdAndUserB_Id(Math.min(a, b), Math.max(a, b));
    }

    public boolean connected(Long a, Long b) {
        return between(a, b).map(c -> c.getStatus() == ConnectionStatus.ACTIVE).orElse(false);
    }

    public boolean isMentorOf(Long mentorId, Long menteeId) {
        return connected(mentorId, menteeId)
                && users.findById(mentorId).map(u -> u.getRole() == Role.MENTOR).orElse(false)
                && users.findById(menteeId).map(u -> u.getRole() == Role.MENTEE).orElse(false);
    }

    public List<User> mentees(Long mentorId) {
        return connections.findInvolving(mentorId).stream()
                .filter(c -> c.getStatus() == ConnectionStatus.ACTIVE)
                .map(c -> c.other(mentorId))
                .filter(u -> u.getRole() == Role.MENTEE)
                .toList();
    }

    public void requireMentorOf(Long mentorId, Long menteeId) {
        if (!isMentorOf(mentorId, menteeId)) throw forbidden();
    }

    public void requireTrackAccess(User viewer, Long menteeId) {
        if (viewer.getId().equals(menteeId)) return;
        if (viewer.getRole() == Role.MENTOR && isMentorOf(viewer.getId(), menteeId)) return;
        throw forbidden();
    }

    public boolean canView(Post p, Long me) {
        if (p.getAuthor().getId().equals(me)) return true;
        return switch (p.getVisibility()) {
            case PUBLIC -> true;
            case PRIVATE -> false;
            case CUSTOM -> p.getViewers().stream().anyMatch(u -> u.getId().equals(me));
            case CONNECTIONS -> connected(p.getAuthor().getId(), me);
            case GROUP -> p.getGroup() != null && inGroup(p.getGroup(), me);
        };
    }

    public static boolean inGroup(MenteeGroup g, Long userId) {
        return g.getOwner().getId().equals(userId) || g.getMembers().stream().anyMatch(u -> u.getId().equals(userId));
    }

    public ConnState state(User me, User other, Connection c) {
        if (me.getId().equals(other.getId())) return new ConnState("SELF", null);
        if (c == null) return new ConnState("NONE", null);
        if (c.getStatus() == ConnectionStatus.ACTIVE) return new ConnState("ACTIVE", c.getId());
        return new ConnState(c.getRequestedBy().getId().equals(me.getId()) ? "PENDING_OUT" : "PENDING_IN", c.getId());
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
