package com.outliers.web;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.MenteeGroup;
import com.outliers.model.User;
import com.outliers.repository.MenteeGroupRepository;
import com.outliers.repository.PostRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/groups")
public class GroupController {
    public record GroupRequest(@Size(max = 60) String name, List<Long> memberIds) {}

    private final CurrentUser current;
    private final MenteeGroupRepository groups;
    private final UserRepository users;
    private final PostRepository posts;
    private final Access access;

    public GroupController(CurrentUser current, MenteeGroupRepository groups, UserRepository users,
                           PostRepository posts, Access access) {
        this.current = current;
        this.groups = groups;
        this.users = users;
        this.posts = posts;
        this.access = access;
    }

    @GetMapping
    public List<Dtos.GroupDto> list() {
        User me = current.get();
        List<MenteeGroup> list = me.getRole() == Role.MENTOR
                ? groups.findByOwner_IdOrderByNameAsc(me.getId())
                : groups.findWithMember(me.getId());
        return list.stream().map(Dtos::group).toList();
    }

    @PostMapping
    @Transactional
    public Dtos.GroupDto create(@Valid @RequestBody GroupRequest r) {
        User me = current.get();
        if (me.getRole() != Role.MENTOR) throw new ForbiddenException();
        MenteeGroup g = new MenteeGroup();
        g.setOwner(me);
        apply(g, r, me);
        return Dtos.group(groups.save(g));
    }

    @PutMapping("/{id}")
    @Transactional
    public Dtos.GroupDto update(@PathVariable Long id, @Valid @RequestBody GroupRequest r) {
        User me = current.get();
        MenteeGroup g = owned(id, me);
        apply(g, r, me);
        return Dtos.group(groups.save(g));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable Long id) {
        MenteeGroup g = owned(id, current.get());
        posts.detachGroup(g.getId());
        groups.delete(g);
    }

    private MenteeGroup owned(Long id, User me) {
        MenteeGroup g = groups.findById(id).orElseThrow(NotFoundException::new);
        if (!g.getOwner().getId().equals(me.getId())) throw new ForbiddenException();
        return g;
    }

    private void apply(MenteeGroup g, GroupRequest r, User me) {
        String name = Access.clean(r.name());
        if (name == null) throw new BadRequestException(ErrorCode.NAME_REQUIRED);
        Set<User> members = new LinkedHashSet<>();
        for (Long id : r.memberIds() == null ? List.<Long>of() : r.memberIds()) {
            if (!access.isMentorOf(me.getId(), id)) throw new ForbiddenException();
            members.add(users.findById(id).orElseThrow(NotFoundException::new));
        }
        g.setName(name);
        g.getMembers().clear();
        g.getMembers().addAll(members);
    }
}
