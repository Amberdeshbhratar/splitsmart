package com.amber.splitsmart.balance;

import java.math.BigDecimal;

/** One row of a "sum per group" query for a single person. */
public interface AmountByGroup {
    Long getGroupId();
    BigDecimal getAmount();
}
