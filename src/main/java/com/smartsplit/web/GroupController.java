package com.smartsplit.web;

import com.smartsplit.dto.group.AddMemberRequest;
import com.smartsplit.dto.group.CreateGroupRequest;
import com.smartsplit.dto.group.GroupResponse;
import com.smartsplit.dto.group.MemberResponse;
import com.smartsplit.service.GroupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
@Tag(name = "Groups")
public class GroupController {

    private final GroupService groupService;

    public GroupController(GroupService groupService) {
        this.groupService = groupService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a group; the caller becomes the first member")
    public GroupResponse create(@Valid @RequestBody CreateGroupRequest request) {
        return groupService.create(request);
    }

    @GetMapping
    @Operation(summary = "List groups the caller belongs to")
    public List<GroupResponse> list() {
        return groupService.listMine();
    }

    @GetMapping("/{groupId}")
    @Operation(summary = "Get a group if the caller is a member")
    public GroupResponse get(@PathVariable Long groupId) {
        return groupService.get(groupId);
    }

    @PostMapping("/{groupId}/members")
    @Operation(summary = "Add an existing user to the group by email")
    public GroupResponse addMember(@PathVariable Long groupId, @Valid @RequestBody AddMemberRequest request) {
        return groupService.addMember(groupId, request);
    }

    @GetMapping("/{groupId}/members")
    @Operation(summary = "List group members")
    public List<MemberResponse> members(@PathVariable Long groupId) {
        return groupService.listMembers(groupId);
    }
}
