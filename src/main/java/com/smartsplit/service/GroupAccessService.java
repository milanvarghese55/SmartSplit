package com.smartsplit.service;

import com.smartsplit.domain.ExpenseGroup;
import com.smartsplit.exception.ForbiddenException;
import com.smartsplit.exception.NotFoundException;
import com.smartsplit.repo.ExpenseGroupRepository;
import com.smartsplit.repo.GroupMemberRepository;
import org.springframework.stereotype.Service;

@Service
public class GroupAccessService {

    private final ExpenseGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;

    public GroupAccessService(ExpenseGroupRepository groupRepository, GroupMemberRepository memberRepository) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
    }

    public ExpenseGroup requireGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new NotFoundException("Group " + groupId + " was not found"));
    }

    public ExpenseGroup requireMember(Long groupId, Long userId) {
        ExpenseGroup group = requireGroup(groupId);
        if (!memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new ForbiddenException("You are not a member of group " + groupId);
        }
        return group;
    }

    public void requireMemberUser(Long groupId, Long userId, String roleLabel) {
        if (!memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new ForbiddenException(roleLabel + " must be a member of the group");
        }
    }
}
