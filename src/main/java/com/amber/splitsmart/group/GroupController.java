package com.amber.splitsmart.group;

import com.amber.splitsmart.user.AppUser;
import com.amber.splitsmart.user.UserController.UserSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/groups")
public class GroupController {
    private final GroupService service; private final GroupRepository groups;
    GroupController(GroupService service, GroupRepository groups) { this.service = service; this.groups = groups; }

    @GetMapping
    List<GroupSummary> list(@RequestAttribute("currentUser") AppUser user) { return service.list(user).stream().map(GroupSummary::of).toList(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    GroupSummary create(@RequestAttribute("currentUser") AppUser creator, @Valid @RequestBody GroupRequest request) { return GroupSummary.of(service.create(request.name(), creator)); }
    @PutMapping("/{groupId}")
    GroupSummary rename(@PathVariable Long groupId, @Valid @RequestBody GroupRequest request) { return GroupSummary.of(service.rename(groupId, request.name())); }
    @PutMapping("/{groupId}/archive") @ResponseStatus(HttpStatus.NO_CONTENT)
    void archive(@PathVariable Long groupId, @RequestAttribute("currentUser") AppUser user, @Valid @RequestBody ArchiveRequest request) { service.setArchived(groupId, user, request.archived()); }
    @PutMapping("/{groupId}/admin") @ResponseStatus(HttpStatus.NO_CONTENT)
    void makeAdmin(@PathVariable Long groupId, @RequestAttribute("currentUser") AppUser user, @Valid @RequestBody AdminRequest request) { service.makeAdmin(groupId, user, request.userId()); }
    @PostMapping("/{groupId}/leave") @ResponseStatus(HttpStatus.NO_CONTENT)
    void leave(@PathVariable Long groupId, @RequestAttribute("currentUser") AppUser user) { service.leave(groupId, user); }

    @GetMapping("/{groupId}/members")
    List<UserSummary> members(@PathVariable Long groupId) {
        return groups.findWithMembersById(groupId).orElseThrow(() -> new IllegalArgumentException("Group not found")).getMembers().stream()
            .sorted(Comparator.comparing(AppUser::getId)).map(user -> new UserSummary(user.getId(), user.getName(), user.getEmail())).toList();
    }
    @PostMapping("/{groupId}/members")
    AddMemberResponse addMember(@PathVariable Long groupId, @RequestAttribute("currentUser") AppUser inviter, @Valid @RequestBody AddMemberRequest request) {
        return new AddMemberResponse(service.addMember(groupId, inviter, request.email()) ? "ADDED" : "INVITED");
    }
    @DeleteMapping("/{groupId}/members/{userId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@PathVariable Long groupId, @PathVariable Long userId, @RequestAttribute("currentUser") AppUser user) { service.removeMember(groupId, user, userId); }

    record GroupRequest(@NotBlank(message = "Enter a group name") @Size(max = 255, message = "Group name is too long") String name) { }
    record ArchiveRequest(@NotNull Boolean archived) { }
    record AdminRequest(@NotNull(message = "Choose a member") Long userId) { }
    record AddMemberRequest(@Email(message = "Enter a valid email") @NotBlank(message = "Enter an email") String email) { }
    record AddMemberResponse(String status) { }
    record GroupSummary(Long id, String name, int memberCount, Long adminUserId, boolean archived) {
        static GroupSummary of(ExpenseGroup group) { return new GroupSummary(group.getId(), group.getName(), group.getMembers().size(), group.getAdmin().getId(), group.isArchived()); }
    }
}
