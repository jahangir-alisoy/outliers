package com.outliers.service;

import com.outliers.dto.response.PersonResponse;
import com.outliers.dto.response.ProfileResponse;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Connection;
import com.outliers.model.User;
import com.outliers.repository.ConnectionRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.enums.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {
    private static final String SEPARATOR = " ";

    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final ConnectionRepository connectionRepository;
    private final AccessService accessService;

    @Transactional(readOnly = true)
    public List<PersonResponse> search(Role role, String query) {
        User viewer = currentUser.get();
        Map<Long, Connection> connections = connectionRepository.findInvolving(viewer.getId()).stream()
                .collect(Collectors.toMap(connection -> connection.other(viewer.getId()).getId(), Function.identity()));
        String needle = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        List<User> people = role == null
                ? userRepository.findTop200ByIdNotOrderByCreatedAtDesc(viewer.getId())
                : userRepository.findTop200ByRoleAndIdNotOrderByCreatedAtDesc(role, viewer.getId());
        return people.stream()
                .filter(person -> needle.isEmpty() || searchText(person).contains(needle))
                .map(person -> {
                    Connection connection = connections.get(person.getId());
                    return PersonResponse.from(person, accessService.state(viewer, person, connection), idOf(connection));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ProfileResponse profile(Long id) {
        User viewer = currentUser.get();
        User user = userRepository.findById(id).orElseThrow(NotFoundException::new);
        Connection connection = accessService.between(viewer.getId(), user.getId()).orElse(null);
        return ProfileResponse.from(user, accessService.state(viewer, user, connection), idOf(connection));
    }

    private static Long idOf(Connection connection) {
        return connection == null ? null : connection.getId();
    }

    private static String searchText(User user) {
        return String.join(SEPARATOR, user.fullName(), Objects.toString(user.getHeadline(), ""),
                Objects.toString(user.getLocation(), "")).toLowerCase(Locale.ROOT);
    }
}
