package com.amber.splitsmart.settlement;

import com.amber.splitsmart.group.ExpenseGroup;
import com.amber.splitsmart.user.AppUser;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/** Money paid from one member to another. Only CONFIRMED payments change balances. */
@Entity
public class Settlement {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) private ExpenseGroup group;
    @ManyToOne(optional = false) private AppUser payer;
    @ManyToOne(optional = false) private AppUser payee;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal amount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private SettlementStatus status;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    private Instant resolvedAt;
    protected Settlement() { }
    public Settlement(ExpenseGroup group, AppUser payer, AppUser payee, BigDecimal amount, SettlementStatus status) {
        this.group = group; this.payer = payer; this.payee = payee; this.amount = amount; this.status = status;
        if (status != SettlementStatus.PENDING) resolvedAt = createdAt;
    }
    public void resolve(SettlementStatus status) { this.status = status; this.resolvedAt = Instant.now(); }
    public Long getId() { return id; }
    public ExpenseGroup getGroup() { return group; }
    public AppUser getPayer() { return payer; }
    public AppUser getPayee() { return payee; }
    public BigDecimal getAmount() { return amount; }
    public SettlementStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
