package com.amber.splitsmart.invitation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface GroupInvitationRepository extends JpaRepository<GroupInvitation, Long> { List<GroupInvitation> findByInvitedEmailAndStatus(String invitedEmail, InvitationStatus status); List<GroupInvitation> findByGroup_IdAndStatus(Long groupId, InvitationStatus status); List<GroupInvitation> findByInvitedEmail(String invitedEmail); java.util.Optional<GroupInvitation> findFirstByGroup_IdAndInvitedEmailAndStatus(Long groupId, String invitedEmail, InvitationStatus status); }
