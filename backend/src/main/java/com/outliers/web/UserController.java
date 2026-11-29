package com.outliers.web;

import com.outliers.model.Mentorship;
import com.outliers.model.User;
import com.outliers.repo.MentorshipRepository;
import com.outliers.repo.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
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
    private final MentorshipRepository mentorships;
    private final Access access;

    public UserController(CurrentUser current, UserRepository users, MentorshipRepository mentorships, Access access) {
        this.current = current;
        this.users = users;
        this.mentorships = mentorships;
        this.access = access;
    }

    /** Directory of the other role (mentees see mentors and vice versa), with my connection state to each person. */
    @GetMapping
    public List<Dtos.Person> list(@RequestParam(required = false) User.Role role, @RequestParam(required = false) String q) {
        User me = current.get();
        User.Role target = role != null ? role : (me.getRole() == User.Role.MENTEE ? User.Role.MENTOR : User.Role.MENTEE);
        Map<Long, Mentorship> links = new HashMap<>();
        for (Mentorship m : mentorships.findInvolving(me.getId())) links.put(Access.otherId(m, me.getId()), m);
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return users.findTop200ByRoleAndIdNotOrderByCreatedAtDesc(target, me.getId()).stream()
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
        User u = users.findById(id).orElseThrow(Access::notFound);
        Access.ConnState st = access.state(me, u, access.between(me, u).orElse(null));
        return Dtos.profile(u, st.state(), st.id());
    }

    private static String haystack(User u) {
        return (u.fullName() + " " + (u.getHeadline() == null ? "" : u.getHeadline()) + " "
                + (u.getLocation() == null ? "" : u.getLocation())).toLowerCase(Locale.ROOT);
    }
}
