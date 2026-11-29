package com.outliers.web;

import com.outliers.model.Mentorship;
import com.outliers.model.User;
import com.outliers.repo.MentorshipRepository;
import com.outliers.repo.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.service.Notifier;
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
    private final MentorshipRepository mentorships;
    private final Access access;
    private final Notifier notifier;

    public ConnectionController(CurrentUser current, UserRepository users, MentorshipRepository mentorships,
                                Access access, Notifier notifier) {
        this.current = current;
        this.users = users;
        this.mentorships = mentorships;
        this.access = access;
        this.notifier = notifier;
    }

    @GetMapping
    public Map<String, List<Dtos.Connection>> list() {
        Long me = current.id();
        List<Dtos.Connection> active = new ArrayList<>();
        List<Dtos.Connection> incoming = new ArrayList<>();
        List<Dtos.Connection> outgoing = new ArrayList<>();
        for (Mentorship m : mentorships.findInvolving(me)) {
            Dtos.Connection c = dto(m, me);
            if (m.getStatus() == Mentorship.Status.ACTIVE) active.add(c);
            else if (c.incoming()) incoming.add(c);
            else outgoing.add(c);
        }
        return Map.of("active", active, "incoming", incoming, "outgoing", outgoing);
    }

    @PostMapping
    public Dtos.Connection create(@Valid @RequestBody CreateRequest r) {
        User me = current.get();
        User other = users.findById(r.userId()).orElseThrow(Access::notFound);
        if (other.getId().equals(me.getId()) || other.getRole() == me.getRole()) throw Access.bad("same_role");

        Optional<Mentorship> existing = access.between(me, other);
        if (existing.isPresent()) {
            Mentorship m = existing.get();
            // They already asked me: connecting back simply accepts.
            if (m.getStatus() == Mentorship.Status.PENDING && !m.getRequestedBy().getId().equals(me.getId())) {
                m.setStatus(Mentorship.Status.ACTIVE);
                mentorships.save(m);
                notifier.connectionAccepted(other, me);
                return dto(m, me.getId());
            }
            throw Access.conflict("already_exists");
        }

        Mentorship m = new Mentorship();
        m.setMentor(me.getRole() == User.Role.MENTOR ? me : other);
        m.setMentee(me.getRole() == User.Role.MENTEE ? me : other);
        m.setRequestedBy(me);
        mentorships.save(m);
        notifier.connectionRequest(other, me);
        return dto(m, me.getId());
    }

    @PostMapping("/{id}/accept")
    public Dtos.Connection accept(@PathVariable Long id) {
        User me = current.get();
        Mentorship m = mentorships.findById(id).orElseThrow(Access::notFound);
        if (!involves(m, me.getId()) || m.getRequestedBy().getId().equals(me.getId())) throw Access.forbidden();
        if (m.getStatus() != Mentorship.Status.ACTIVE) {
            m.setStatus(Mentorship.Status.ACTIVE);
            mentorships.save(m);
            notifier.connectionAccepted(m.getRequestedBy(), me);
        }
        return dto(m, me.getId());
    }

    /** Decline, cancel or remove — either side may do it. */
    @DeleteMapping("/{id}")
    public void remove(@PathVariable Long id) {
        Long me = current.id();
        Mentorship m = mentorships.findById(id).orElseThrow(Access::notFound);
        if (!involves(m, me)) throw Access.forbidden();
        mentorships.delete(m);
    }

    private static boolean involves(Mentorship m, Long id) {
        return m.getMentor().getId().equals(id) || m.getMentee().getId().equals(id);
    }

    private static Dtos.Connection dto(Mentorship m, Long me) {
        User other = m.getMentor().getId().equals(me) ? m.getMentee() : m.getMentor();
        return new Dtos.Connection(m.getId(), Dtos.lite(other), m.getStatus().name(),
                !m.getRequestedBy().getId().equals(me), m.getCreatedAt());
    }
}
