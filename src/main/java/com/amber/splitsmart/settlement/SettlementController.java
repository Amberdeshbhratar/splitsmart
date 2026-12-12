package com.amber.splitsmart.settlement;

import com.amber.splitsmart.user.AppUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/groups/{groupId}/settlements")
public class SettlementController {
    private final SettlementService service;
    SettlementController(SettlementService service) { this.service = service; }

    @GetMapping
    List<SettlementSummary> list(@PathVariable Long groupId) { return service.list(groupId).stream().map(SettlementSummary::of).toList(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    SettlementSummary record(@PathVariable Long groupId, @RequestAttribute("currentUser") AppUser user, @Valid @RequestBody RecordRequest body) {
        return SettlementSummary.of(service.record(groupId, user, body.payerUserId(), body.payeeUserId(), body.amount()));
    }
    @PostMapping("/{settlementId}/confirm") @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirm(@PathVariable Long groupId, @PathVariable Long settlementId, @RequestAttribute("currentUser") AppUser user) { service.confirm(groupId, settlementId, user); }
    @PostMapping("/{settlementId}/decline") @ResponseStatus(HttpStatus.NO_CONTENT)
    void decline(@PathVariable Long groupId, @PathVariable Long settlementId, @RequestAttribute("currentUser") AppUser user) { service.decline(groupId, settlementId, user); }
    @DeleteMapping("/{settlementId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable Long groupId, @PathVariable Long settlementId, @RequestAttribute("currentUser") AppUser user) { service.cancel(groupId, settlementId, user); }

    record RecordRequest(@NotNull(message = "Choose who paid") Long payerUserId, @NotNull(message = "Choose who was paid") Long payeeUserId, @NotNull(message = "Enter an amount") BigDecimal amount) { }
    record SettlementSummary(Long id, Long payerUserId, String payerName, Long payeeUserId, String payeeName, BigDecimal amount, SettlementStatus status, Instant createdAt) {
        static SettlementSummary of(Settlement s) { return new SettlementSummary(s.getId(), s.getPayer().getId(), s.getPayer().getName(), s.getPayee().getId(), s.getPayee().getName(), s.getAmount(), s.getStatus(), s.getCreatedAt()); }
    }
}
