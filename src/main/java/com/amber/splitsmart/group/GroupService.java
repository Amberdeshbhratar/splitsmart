package com.amber.splitsmart.group;

import com.amber.splitsmart.balance.BalanceService;
import com.amber.splitsmart.invitation.InvitationService;
import com.amber.splitsmart.settlement.SettlementRepository;
import com.amber.splitsmart.settlement.SettlementStatus;
import com.amber.splitsmart.user.AppUser;
import com.amber.splitsmart.user.UserRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GroupService {
    private final GroupRepository groups; private final UserRepository users; private final InvitationService invitations; private final BalanceService balances; private final SettlementRepository settlements;
    GroupService(GroupRepository groups, UserRepository users, InvitationService invitations, BalanceService balances, SettlementRepository settlements) {
        this.groups = groups; this.users = users; this.invitations = invitations; this.balances = balances; this.settlements = settlements;
    }

    /** Changes to one group's money or members run one at a time, so a balance cannot move between checking it and acting on it. */
    public ExpenseGroup lock(Long groupId) { return groups.findLockedById(groupId).orElseThrow(() -> new IllegalArgumentException("Group not found")); }
    public AppUser member(ExpenseGroup group, Long userId) {
        return group.getMembers().stream().filter(member -> member.getId().equals(userId)).findFirst().orElseThrow(() -> new IllegalArgumentException("That person is not in this group"));
    }

    @Transactional(readOnly = true)
    public List<ExpenseGroup> list(AppUser user) { return groups.findAllForMember(user.getId()); }
    @Transactional
    public ExpenseGroup create(String name, AppUser creator) { return groups.save(new ExpenseGroup(name.trim(), creator)); }
    @Transactional
    public ExpenseGroup rename(Long groupId, String name) {
        ExpenseGroup group = groups.findWithMembersById(groupId).orElseThrow(() -> new IllegalArgumentException("Group not found"));
        group.rename(name.trim());
        return group;
    }

    /** Returns true if the person joined now, or false if they were invited by email. */
    @Transactional
    public boolean addMember(Long groupId, AppUser inviter, String rawEmail) {
        ExpenseGroup group = groups.findWithMembersById(groupId).orElseThrow(() -> new IllegalArgumentException("Group not found"));
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        // Someone who has not verified this address yet joins through the invitation, once they prove they own it.
        var existing = users.findByEmail(email).filter(AppUser::isEmailVerified);
        if (existing.isPresent()) { group.addMember(existing.get()); return true; }
        invitations.create(group, inviter, email);
        return false;
    }

    @Transactional
    public void setArchived(Long groupId, AppUser actor, boolean archived) {
        ExpenseGroup group = lock(groupId);
        requireAdmin(group, actor);
        if (archived && settlements.existsByGroup_IdAndStatus(groupId, SettlementStatus.PENDING)) throw new IllegalStateException("Payments are still waiting to be confirmed. Finish them before archiving the group.");
        group.setArchived(archived);
    }
    @Transactional
    public void makeAdmin(Long groupId, AppUser actor, Long userId) {
        ExpenseGroup group = lock(groupId);
        requireAdmin(group, actor);
        group.setAdmin(member(group, userId));
    }
    @Transactional
    public void removeMember(Long groupId, AppUser actor, Long userId) {
        ExpenseGroup group = lock(groupId);
        requireAdmin(group, actor);
        if (actor.getId().equals(userId)) throw new IllegalArgumentException("Use Leave group to remove yourself");
        AppUser target = member(group, userId);
        requireSettled(group, target, target.getName() + " still has");
        group.removeMember(userId);
    }
    @Transactional
    public void leave(Long groupId, AppUser user) {
        ExpenseGroup group = lock(groupId);
        requireSettled(group, user, "You still have");
        boolean last = group.getMembers().size() == 1;
        if (!last && group.getAdmin().getId().equals(user.getId())) throw new IllegalStateException("Make someone else the admin of " + group.getName() + " first");
        group.removeMember(user.getId());
        // Nobody is left to welcome new people, so nobody should join an abandoned group.
        if (last) invitations.cancelPending(groupId);
    }

    private static void requireAdmin(ExpenseGroup group, AppUser user) {
        if (!group.getAdmin().getId().equals(user.getId())) throw new IllegalArgumentException("Only the group admin can do this");
    }
    private void requireSettled(ExpenseGroup group, AppUser user, String who) {
        if (balances.netBalances(group.getId()).get(user.getId()).signum() != 0) throw new IllegalStateException(who + " an unsettled balance in " + group.getName());
        if (settlements.existsForUser(group.getId(), user.getId(), SettlementStatus.PENDING)) throw new IllegalStateException(who + " a payment waiting to be confirmed in " + group.getName());
    }
}
