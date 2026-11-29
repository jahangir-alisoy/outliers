package com.outliers.service;

import com.outliers.dto.request.GroupRequest;
import com.outliers.dto.response.GroupResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.MenteeGroup;
import com.outliers.model.User;
import com.outliers.repository.MenteeGroupRepository;
import com.outliers.repository.PostRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.TextUtils;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class GroupService {
    private final CurrentUser currentUser;
    private final MenteeGroupRepository groupRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final AccessService accessService;

    @Transactional(readOnly = true)
    public List<GroupResponse> list() {
        User user = currentUser.get();
        List<MenteeGroup> groups = user.getRole() == Role.MENTOR
                ? groupRepository.findByOwner_Id(user.getId())
                : groupRepository.findWithMember(user.getId());
        return groups.stream()
                .sorted(Comparator.comparing(MenteeGroup::getName, String.CASE_INSENSITIVE_ORDER))
                .map(GroupResponse::from)
                .toList();
    }

    @Transactional
    public GroupResponse create(GroupRequest request) {
        User owner = currentUser.get();
        accessService.requireMentor(owner);
        MenteeGroup group = MenteeGroup.builder().owner(owner).build();
        apply(group, request, owner);
        return GroupResponse.from(groupRepository.save(group));
    }

    @Transactional
    public GroupResponse update(Long id, GroupRequest request) {
        User owner = currentUser.get();
        MenteeGroup group = ownedBy(id, owner);
        apply(group, request, owner);
        return GroupResponse.from(groupRepository.save(group));
    }

    @Transactional
    public void delete(Long id) {
        MenteeGroup group = ownedBy(id, currentUser.get());
        postRepository.detachGroup(group.getId());
        groupRepository.delete(group);
    }

    private MenteeGroup ownedBy(Long id, User owner) {
        MenteeGroup group = groupRepository.findById(id).orElseThrow(NotFoundException::new);
        if (!group.getOwner().getId().equals(owner.getId())) {
            throw new ForbiddenException();
        }
        return group;
    }

    private void apply(MenteeGroup group, GroupRequest request, User owner) {
        String name = TextUtils.clean(request.name());
        if (name == null) {
            throw new BadRequestException(ErrorCode.NAME_REQUIRED);
        }
        Set<User> members = new LinkedHashSet<>();
        for (Long memberId : request.memberIds() == null ? List.<Long>of() : request.memberIds()) {
            accessService.requireMentorOf(owner.getId(), memberId);
            members.add(userRepository.findById(memberId).orElseThrow(NotFoundException::new));
        }
        group.setName(name);
        group.getMembers().clear();
        group.getMembers().addAll(members);
    }
}
