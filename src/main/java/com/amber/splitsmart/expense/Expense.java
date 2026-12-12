package com.amber.splitsmart.expense;

import com.amber.splitsmart.group.ExpenseGroup;
import com.amber.splitsmart.user.AppUser;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.hibernate.annotations.ColumnDefault;

@Entity
public class Expense {
    /** SplitSmart is INR only, so days are counted in Indian time. */
    static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) private ExpenseGroup group;
    @ManyToOne(optional = false) private AppUser paidBy;
    @Column(nullable = false) private String description;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal totalAmount;
    /** Null for expenses saved before split types were stored. */
    @Enumerated(EnumType.STRING) @Column(length = 20) private SplitType splitType;
    private LocalDate expenseDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) @ColumnDefault("'OTHER'") private ExpenseCategory category = ExpenseCategory.OTHER;
    @Column(length = 1000) private String notes;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    private Instant deletedAt;
    private Long deletedById;
    protected Expense() { }
    public Expense(ExpenseGroup group) { this.group = group; }
    public void revise(AppUser paidBy, String description, BigDecimal totalAmount, SplitType splitType, LocalDate expenseDate, ExpenseCategory category, String notes) {
        this.paidBy = paidBy; this.description = description; this.totalAmount = totalAmount; this.splitType = splitType; this.expenseDate = expenseDate; this.category = category; this.notes = notes;
    }
    public void delete(AppUser by) { deletedAt = Instant.now(); deletedById = by.getId(); }
    public Long getId() { return id; }
    public ExpenseGroup getGroup() { return group; }
    public AppUser getPaidBy() { return paidBy; }
    public String getDescription() { return description; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public SplitType getSplitType() { return splitType; }
    public ExpenseCategory getCategory() { return category; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
    public LocalDate getExpenseDate() { return expenseDate != null ? expenseDate : createdAt.atZone(ZONE).toLocalDate(); }
}
