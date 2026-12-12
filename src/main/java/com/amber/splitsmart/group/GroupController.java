package com.amber.splitsmart.group;

import com.amber.splitsmart.balance.BalanceService;
import com.amber.splitsmart.user.AppUser;
import com.amber.splitsmart.user.UserController.UserSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/groups")
public class GroupController {
    private final GroupService service; private final GroupRepository groups; private final BalanceService balances;
    GroupController(GroupService service, GroupRepository groups, BalanceService balances) { this.service = service; this.groups = groups; this.balances = balances; }

    @GetMapping
    List<GroupSummary> list(@RequestAttribute("currentUser") AppUser user) {
        var mine = balances.balancesOf(user.getId());
        return service.list(user).stream().map(group -> GroupSummary.of(group, mine)).toList();
    }
    @GetMapping("/{groupId}")
    GroupSummary get(@PathVariable Long groupId, @RequestAttribute("currentUser") AppUser user) {
        return GroupSummary.of(groups.findWithMembersById(groupId).orElseThrow(() -> new IllegalArgumentException("Group not found")), balances.balancesOf(user.getId()));
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    GroupSummary create(@RequestAttribute("currentUser") AppUser creator, @Valid @RequestBody GroupRequest request) { return GroupSummary.of(service.create(request.name(), creator), Map.of()); }
    @PutMapping("/{groupId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rename(@PathVariable Long groupId, @Valid @RequestBody GroupRequest request) { service.rename(groupId, request.name()); }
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
    record GroupSummary(Long id, String name, int memberCount, Long adminUserId, boolean archived, BigDecimal yourBalance) {
        static GroupSummary of(ExpenseGroup group, Map<Long, BigDecimal> balances) { return new GroupSummary(group.getId(), group.getName(), group.getMembers().size(), group.getAdmin().getId(), group.isArchived(), balances.getOrDefault(group.getId(), BigDecimal.ZERO)); }
    }
}
