package com.outliers.service;

import com.outliers.handler.exception.ForbiddenException;
import com.outliers.model.Connection;
import com.outliers.model.Event;
import com.outliers.model.Post;
import com.outliers.model.User;
import com.outliers.repository.ConnectionRepository;
import com.outliers.repository.UserRepository;
import com.outliers.util.enums.ConnectionState;
import com.outliers.util.enums.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccessService {
    private final ConnectionRepository connectionRepository;
    private final UserRepository userRepository;

    public Optional<Connection> between(Long firstUserId, Long secondUserId) {
        return connectionRepository.findByUserA_IdAndUserB_Id(Math.min(firstUserId, secondUserId),
                Math.max(firstUserId, secondUserId));
    }

    public boolean connected(Long firstUserId, Long secondUserId) {
        return between(firstUserId, secondUserId).map(Connection::isActive).orElse(false);
    }

    public boolean isMentorOf(Long mentorId, Long menteeId) {
        return connected(mentorId, menteeId) && hasRole(mentorId, Role.MENTOR) && hasRole(menteeId, Role.MENTEE);
    }

    public List<User> connections(Long userId) {
        return connectionRepository.findInvolving(userId).stream()
                .filter(Connection::isActive)
                .map(connection -> connection.other(userId))
                .toList();
    }

    public List<User> mentees(Long mentorId) {
        return connections(mentorId).stream().filter(user -> user.getRole() == Role.MENTEE).toList();
    }

    public void requireMentor(User user) {
        if (user.getRole() != Role.MENTOR) {
            throw new ForbiddenException();
        }
    }

    public void requireMentorOf(Long mentorId, Long menteeId) {
        if (!isMentorOf(mentorId, menteeId)) {
            throw new ForbiddenException();
        }
    }

    public void requireTrackAccess(User viewer, Long menteeId) {
        if (viewer.getId().equals(menteeId)) {
            return;
        }
        if (viewer.getRole() != Role.MENTOR || !isMentorOf(viewer.getId(), menteeId)) {
            throw new ForbiddenException();
        }
    }

    public boolean canView(Post post, Long userId) {
        if (post.isAuthor(userId)) {
            return true;
        }
        return switch (post.getVisibility()) {
            case PUBLIC -> true;
            case PRIVATE -> false;
            case CUSTOM -> post.getViewers().stream().anyMatch(viewer -> viewer.getId().equals(userId));
            case CONNECTIONS -> connected(post.getAuthor().getId(), userId);
            case GROUP -> post.getGroup() != null && post.getGroup().includes(userId);
        };
    }

    public boolean canManage(Event event, User user) {
        if (event.isOwner(user.getId())) {
            return true;
        }
        return user.getRole() == Role.MENTOR && event.getOwner().getRole() == Role.MENTEE
                && isMentorOf(user.getId(), event.getOwner().getId());
    }

    public boolean mayJoin(Event event, User user) {
        if (!event.isOpenToJoin() || user.getRole() != Role.MENTEE || event.hasParticipant(user.getId())) {
            return false;
        }
        User owner = event.getOwner();
        return owner.getRole() == Role.MENTOR
                ? isMentorOf(owner.getId(), user.getId())
                : connected(owner.getId(), user.getId());
    }

    public boolean canView(Event event, User user) {
        if (event.hasParticipant(user.getId()) || canManage(event, user) || mayJoin(event, user)) {
            return true;
        }
        if (user.getRole() != Role.MENTOR) {
            return false;
        }
        Set<Long> menteeIds = mentees(user.getId()).stream().map(User::getId).collect(Collectors.toSet());
        return event.getParticipants().stream()
                .anyMatch(participant -> menteeIds.contains(participant.getUser().getId()));
    }

    public ConnectionState state(User viewer, User other, Connection connection) {
        if (viewer.getId().equals(other.getId())) {
            return ConnectionState.SELF;
        }
        if (connection == null) {
            return ConnectionState.NONE;
        }
        if (connection.isActive()) {
            return ConnectionState.ACTIVE;
        }
        return connection.isRequestedBy(viewer.getId()) ? ConnectionState.PENDING_OUT : ConnectionState.PENDING_IN;
    }

    private boolean hasRole(Long userId, Role role) {
        return userRepository.findById(userId).map(user -> user.getRole() == role).orElse(false);
    }
}
