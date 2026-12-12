package com.amber.splitsmart.balance;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/groups/{groupId}")
public class BalanceController {
    private final BalanceService balances; private final DebtSimplificationEngine engine;
    BalanceController(BalanceService balances, DebtSimplificationEngine engine) { this.balances = balances; this.engine = engine; }
    @GetMapping("/balances") Map<Long, BigDecimal> balances(@PathVariable Long groupId) { return balances.netBalances(groupId); }
    @GetMapping("/settlement-suggestions") List<DebtSimplificationEngine.SettlementSuggestion> suggestions(@PathVariable Long groupId) { return engine.simplify(balances.netBalances(groupId)); }
}
