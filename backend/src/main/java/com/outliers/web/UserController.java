package com.outliers.web;

import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Connection;
import com.outliers.model.User;
import com.outliers.repository.ConnectionRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.util.enums.Role;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final CurrentUser current;
    private final UserRepository users;
    private final ConnectionRepository connections;
    private final Access access;

    public UserController(CurrentUser current, UserRepository users, ConnectionRepository connections, Access access) {
        this.current = current;
        this.users = users;
        this.connections = connections;
        this.access = access;
    }

    @GetMapping
    public List<Dtos.Person> list(@RequestParam(required = false) Role role, @RequestParam(required = false) String q) {
        User me = current.get();
        Map<Long, Connection> links = new HashMap<>();
        for (Connection c : connections.findInvolving(me.getId())) links.put(c.other(me.getId()).getId(), c);
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<User> people = role != null
                ? users.findTop200ByRoleAndIdNotOrderByCreatedAtDesc(role, me.getId())
                : users.findTop200ByIdNotOrderByCreatedAtDesc(me.getId());
        return people.stream()
                .filter(u -> needle.isEmpty() || haystack(u).contains(needle))
                .map(u -> {
                    Access.ConnState st = access.state(me, u, links.get(u.getId()));
                    return Dtos.person(u, st.state(), st.id());
                })
                .toList();
    }

    @GetMapping("/{id}")
    public Dtos.Profile get(@PathVariable Long id) {
        User me = current.get();
        User u = users.findById(id).orElseThrow(NotFoundException::new);
        Access.ConnState st = access.state(me, u, access.between(me.getId(), u.getId()).orElse(null));
        return Dtos.profile(u, st.state(), st.id());
    }

    private static String haystack(User u) {
        return (u.fullName() + " " + (u.getHeadline() == null ? "" : u.getHeadline()) + " "
                + (u.getLocation() == null ? "" : u.getLocation())).toLowerCase(Locale.ROOT);
    }
}
