package com.smartsplit.service;

import com.smartsplit.domain.ExpenseGroup;
import com.smartsplit.domain.GroupMember;
import com.smartsplit.domain.User;
import com.smartsplit.dto.group.AddMemberRequest;
import com.smartsplit.dto.group.CreateGroupRequest;
import com.smartsplit.dto.group.GroupResponse;
import com.smartsplit.dto.group.MemberResponse;
import com.smartsplit.exception.ConflictException;
import com.smartsplit.exception.NotFoundException;
import com.smartsplit.repo.ExpenseGroupRepository;
import com.smartsplit.repo.GroupMemberRepository;
import com.smartsplit.repo.UserRepository;
import com.smartsplit.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class GroupService {

    private final ExpenseGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final GroupAccessService groupAccessService;
    private final CurrentUserService currentUserService;

    public GroupService(
            ExpenseGroupRepository groupRepository,
            GroupMemberRepository memberRepository,
            UserRepository userRepository,
            GroupAccessService groupAccessService,
            CurrentUserService currentUserService
    ) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.groupAccessService = groupAccessService;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public GroupResponse create(CreateGroupRequest request) {
        Long userId = currentUserService.requireUserId();
        ExpenseGroup group = new ExpenseGroup();
        group.setName(request.name().trim());
        group.setDescription(request.description() == null ? null : request.description().trim());
        group.setCurrency(request.currency() == null || request.currency().isBlank() ? "EUR" : request.currency());
        group.setCreatedBy(userId);
        group.setCreatedAt(Instant.now());
        groupRepository.save(group);

        GroupMember creator = new GroupMember();
        creator.setGroupId(group.getId());
        creator.setUserId(userId);
        creator.setJoinedAt(Instant.now());
        memberRepository.save(creator);

        return toResponse(group);
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> listMine() {
        Long userId = currentUserService.requireUserId();
        return groupRepository.findAllForMember(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public GroupResponse get(Long groupId) {
        ExpenseGroup group = groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        return toResponse(group);
    }

    @Transactional
    public GroupResponse addMember(Long groupId, AddMemberRequest request) {
        groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new NotFoundException("No user exists with email " + request.email()));
        if (memberRepository.existsByGroupIdAndUserId(groupId, user.getId())) {
            throw new ConflictException("User is already a member of this group");
        }
        GroupMember member = new GroupMember();
        member.setGroupId(groupId);
        member.setUserId(user.getId());
        member.setJoinedAt(Instant.now());
        memberRepository.save(member);
        return toResponse(groupAccessService.requireGroup(groupId));
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers(Long groupId) {
        groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        return loadMembers(groupId);
    }

    public GroupResponse toResponse(ExpenseGroup group) {
        return new GroupResponse(
                group.getId(),
                group.getName(),
                group.getDescription(),
                group.getCurrency(),
                group.getCreatedBy(),
                group.getCreatedAt(),
                loadMembers(group.getId())
        );
    }

    private List<MemberResponse> loadMembers(Long groupId) {
        List<GroupMember> memberships = memberRepository.findByGroupIdOrderByJoinedAtAsc(groupId);
        List<Long> userIds = memberships.stream().map(GroupMember::getUserId).toList();
        Map<Long, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        List<MemberResponse> members = new ArrayList<>();
        for (GroupMember membership : memberships) {
            User user = users.get(membership.getUserId());
            members.add(new MemberResponse(
                    user.getId(),
                    user.getEmail(),
                    user.getDisplayName(),
                    membership.getJoinedAt()
            ));
        }
        return members;
    }
}
