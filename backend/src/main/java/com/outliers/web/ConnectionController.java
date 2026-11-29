package com.outliers.web;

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
import com.outliers.service.Access;
import com.outliers.service.Notifier;
import com.outliers.util.enums.ConnectionStatus;
import com.outliers.util.enums.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/connections")
public class ConnectionController {
    public record CreateRequest(@NotNull Long userId) {}

    private final CurrentUser current;
    private final UserRepository users;
    private final ConnectionRepository connections;
    private final MenteeGroupRepository groups;
    private final Access access;
    private final Notifier notifier;

    public ConnectionController(CurrentUser current, UserRepository users, ConnectionRepository connections,
                                MenteeGroupRepository groups, Access access, Notifier notifier) {
        this.current = current;
        this.users = users;
        this.connections = connections;
        this.groups = groups;
        this.access = access;
        this.notifier = notifier;
    }

    @GetMapping
    public Map<String, List<Dtos.ConnectionDto>> list() {
        Long me = current.id();
        List<Dtos.ConnectionDto> active = new ArrayList<>();
        List<Dtos.ConnectionDto> incoming = new ArrayList<>();
        List<Dtos.ConnectionDto> outgoing = new ArrayList<>();
        for (Connection c : connections.findInvolving(me)) {
            Dtos.ConnectionDto dto = dto(c, me);
            if (c.getStatus() == ConnectionStatus.ACTIVE) active.add(dto);
            else if (dto.incoming()) incoming.add(dto);
            else outgoing.add(dto);
        }
        return Map.of("active", active, "incoming", incoming, "outgoing", outgoing);
    }

    @PostMapping
    public Dtos.ConnectionDto create(@Valid @RequestBody CreateRequest r) {
        User me = current.get();
        User other = users.findById(r.userId()).orElseThrow(NotFoundException::new);
        if (other.getId().equals(me.getId())) throw new BadRequestException();

        Optional<Connection> existing = access.between(me.getId(), other.getId());
        if (existing.isPresent()) {
            Connection c = existing.get();
            if (c.getStatus() == ConnectionStatus.PENDING && !c.getRequestedBy().getId().equals(me.getId())) {
                c.setStatus(ConnectionStatus.ACTIVE);
                connections.save(c);
                notifier.connectionAccepted(other, me);
                return dto(c, me.getId());
            }
            throw new ConflictException(ErrorCode.ALREADY_EXISTS);
        }

        Connection c = new Connection();
        boolean meFirst = me.getId() < other.getId();
        c.setUserA(meFirst ? me : other);
        c.setUserB(meFirst ? other : me);
        c.setRequestedBy(me);
        connections.save(c);
        notifier.connectionRequest(other, me);
        return dto(c, me.getId());
    }

    @PostMapping("/{id}/accept")
    public Dtos.ConnectionDto accept(@PathVariable Long id) {
        User me = current.get();
        Connection c = connections.findById(id).orElseThrow(NotFoundException::new);
        if (!c.involves(me.getId()) || c.getRequestedBy().getId().equals(me.getId())) throw new ForbiddenException();
        if (c.getStatus() != ConnectionStatus.ACTIVE) {
            c.setStatus(ConnectionStatus.ACTIVE);
            connections.save(c);
            notifier.connectionAccepted(c.getRequestedBy(), me);
        }
        return dto(c, me.getId());
    }

    @DeleteMapping("/{id}")
    public void remove(@PathVariable Long id) {
        Long me = current.id();
        Connection c = connections.findById(id).orElseThrow(NotFoundException::new);
        if (!c.involves(me)) throw new ForbiddenException();
        groups.removeMember(c.getUserA().getId(), c.getUserB().getId());
        groups.removeMember(c.getUserB().getId(), c.getUserA().getId());
        connections.delete(c);
    }

    private static Dtos.ConnectionDto dto(Connection c, Long me) {
        return new Dtos.ConnectionDto(c.getId(), Dtos.lite(c.other(me)), c.getStatus().name(),
                !c.getRequestedBy().getId().equals(me), c.getCreatedAt());
    }
}
