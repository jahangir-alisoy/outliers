package com.outliers.service;

import com.outliers.dto.request.ConnectionRequest;
import com.outliers.dto.response.ConnectionListResponse;
import com.outliers.dto.response.ConnectionResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ConflictException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Connection;
import com.outliers.model.User;
import com.outliers.repository.ConnectionRepository;
import com.outliers.repository.MenteeGroupRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.enums.ConnectionStatus;
import com.outliers.util.enums.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ConnectionService {
    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final ConnectionRepository connectionRepository;
    private final MenteeGroupRepository groupRepository;
    private final AccessService accessService;
    private final Notifier notifier;

    @Transactional(readOnly = true)
    public ConnectionListResponse list() {
        Long viewerId = currentUser.id();
        List<ConnectionResponse> active = new ArrayList<>();
        List<ConnectionResponse> incoming = new ArrayList<>();
        List<ConnectionResponse> outgoing = new ArrayList<>();
        for (Connection connection : connectionRepository.findInvolving(viewerId)) {
            ConnectionResponse response = ConnectionResponse.from(connection, viewerId);
            if (connection.isActive()) {
                active.add(response);
            } else if (response.incoming()) {
                incoming.add(response);
            } else {
                outgoing.add(response);
            }
        }
        return new ConnectionListResponse(active, incoming, outgoing);
    }

    @Transactional
    public ConnectionResponse request(ConnectionRequest request) {
        User viewer = currentUser.get();
        User other = userRepository.findById(request.userId()).orElseThrow(NotFoundException::new);
        if (other.getId().equals(viewer.getId())) {
            throw new BadRequestException();
        }
        Optional<Connection> existing = accessService.between(viewer.getId(), other.getId());
        if (existing.isPresent()) {
            return acceptIncoming(existing.get(), viewer);
        }
        boolean viewerFirst = viewer.getId() < other.getId();
        Connection connection = connectionRepository.save(Connection.builder()
                .userA(viewerFirst ? viewer : other)
                .userB(viewerFirst ? other : viewer)
                .requestedBy(viewer)
                .build());
        notifier.connectionRequest(other, viewer);
        return ConnectionResponse.from(connection, viewer.getId());
    }

    @Transactional
    public ConnectionResponse accept(Long id) {
        User viewer = currentUser.get();
        Connection connection = connectionRepository.findById(id).orElseThrow(NotFoundException::new);
        if (!connection.involves(viewer.getId()) || connection.isRequestedBy(viewer.getId())) {
            throw new ForbiddenException();
        }
        if (!connection.isActive()) {
            activate(connection, viewer);
        }
        return ConnectionResponse.from(connection, viewer.getId());
    }

    @Transactional
    public void remove(Long id) {
        Long viewerId = currentUser.id();
        Connection connection = connectionRepository.findById(id).orElseThrow(NotFoundException::new);
        if (!connection.involves(viewerId)) {
            throw new ForbiddenException();
        }
        groupRepository.removeMember(connection.getUserA().getId(), connection.getUserB().getId());
        groupRepository.removeMember(connection.getUserB().getId(), connection.getUserA().getId());
        connectionRepository.delete(connection);
    }

    private ConnectionResponse acceptIncoming(Connection connection, User viewer) {
        if (connection.isActive() || connection.isRequestedBy(viewer.getId())) {
            throw new ConflictException(ErrorCode.ALREADY_EXISTS);
        }
        activate(connection, viewer);
        return ConnectionResponse.from(connection, viewer.getId());
    }

    private void activate(Connection connection, User acceptedBy) {
        connection.setStatus(ConnectionStatus.ACTIVE);
        connectionRepository.save(connection);
        notifier.connectionAccepted(connection.getRequestedBy(), acceptedBy);
    }
}
