package com.amber.splitsmart.account;

import com.amber.splitsmart.auth.AuthService;
import com.amber.splitsmart.group.ExpenseGroup;
import com.amber.splitsmart.group.GroupRepository;
import com.amber.splitsmart.group.GroupService;
import com.amber.splitsmart.invitation.InvitationService;
import com.amber.splitsmart.user.AppUser;
import com.amber.splitsmart.user.UserRepository;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final UserRepository users; private final AuthService auth; private final PasswordEncoder passwords; private final GroupRepository groups; private final GroupService groupService; private final InvitationService invitations;
    AccountService(UserRepository users, AuthService auth, PasswordEncoder passwords, GroupRepository groups, GroupService groupService, InvitationService invitations) {
        this.users = users; this.auth = auth; this.passwords = passwords; this.groups = groups; this.groupService = groupService; this.invitations = invitations;
    }

    @Transactional
    public AppUser rename(Long userId, String name) {
        AppUser user = users.findById(userId).orElseThrow();
        user.rename(name.trim());
        return user;
    }
    @Transactional
    public AppUser changePassword(Long userId, String current, String next) {
        AppUser user = users.findById(userId).orElseThrow();
        auth.requirePassword(user, current);
        auth.setPassword(user, next);
        return user;
    }
    /** All or nothing: if any group still blocks leaving, the account and every membership stay as they were. */
    @Transactional
    public void delete(Long userId, String password) {
        AppUser user = users.findById(userId).orElseThrow();
        auth.requirePassword(user, password);
        for (ExpenseGroup group : groups.findAllForMember(userId)) groupService.leave(group.getId(), user);
        String email = user.getEmail();
        user.erase(passwords.encode(UUID.randomUUID().toString()));
        invitations.forgetEmail(email, user.getEmail());
    }
}
