package com.amber.splitsmart.invitation;

import com.amber.splitsmart.group.ExpenseGroup;
import com.amber.splitsmart.user.AppUser;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationService {
    private final GroupInvitationRepository invitations; private final EmailService email;
    InvitationService(GroupInvitationRepository invitations, EmailService email) { this.invitations = invitations; this.email = email; }

    /** Inviting the same address again renews the pending invitation instead of creating a duplicate. */
    @Transactional public GroupInvitation create(ExpenseGroup group, AppUser inviter, String rawEmail) {
        String address = rawEmail.trim().toLowerCase(Locale.ROOT);
        GroupInvitation invitation = invitations.findFirstByGroup_IdAndInvitedEmailAndStatus(group.getId(), address, InvitationStatus.PENDING).orElseGet(() -> new GroupInvitation(group, inviter, address));
        invitation.renew();
        invitation = invitations.save(invitation);
        email.send(address, "SplitSmart group invitation", inviter.getName() + " invited you to join " + group.getName() + " on SplitSmart. Sign up with this email address within 7 days to join automatically.");
        return invitation;
    }

    @Transactional public void cancelPending(Long groupId) {
        invitations.findByGroup_IdAndStatus(groupId, InvitationStatus.PENDING).forEach(GroupInvitation::cancel);
    }
    @Transactional public void forgetEmail(String address, String replacement) {
        invitations.findByInvitedEmail(address).forEach(invitation -> invitation.replaceEmail(replacement));
    }

    /** Call only once the user has proved they own their email address. */
    @Transactional public void acceptPendingInvitations(AppUser user) {
        Instant now = Instant.now();
        for (GroupInvitation invitation : invitations.findByInvitedEmailAndStatus(user.getEmail(), InvitationStatus.PENDING)) {
            if (invitation.isExpired(now)) { invitation.expire(); continue; }
            if (!invitation.getGroup().hasMember(user.getId())) invitation.getGroup().addMember(user);
            invitation.accept();
        }
    }
}
