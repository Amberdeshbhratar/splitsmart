package com.amber.splitsmart.balance;

import java.math.BigDecimal;

/** One row of a "sum per person" query. */
public interface AmountByUser {
    Long getUserId();
    BigDecimal getAmount();
}
