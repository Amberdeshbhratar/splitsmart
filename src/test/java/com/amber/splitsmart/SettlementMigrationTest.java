package com.amber.splitsmart;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Upgrades a database that already holds payments saved as expenses. */
class SettlementMigrationTest {
    @Test void old_settlement_expenses_become_confirmed_payments_and_real_expenses_stay() {
        var source = new DriverManagerDataSource("jdbc:h2:mem:upgrade;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(source).target("2").load().migrate();
        var db = new JdbcTemplate(source);
        db.update("insert into users (id, name, email, password_hash) values (1, 'A', 'a@x', 'h'), (2, 'B', 'b@x', 'h')");
        db.update("insert into expense_groups (id, name, created_by_id) values (1, 'Trip', 1)");
        // 20:00 UTC is already the next day in India.
        db.update("insert into expense (id, group_id, paid_by_id, description, total_amount, created_at) values (1, 1, 1, 'Dinner', 100, timestamp with time zone '2026-01-01 20:00:00+00'), (2, 1, 2, 'Settlement', 50, current_timestamp), (3, 1, 1, 'Settlement', 30, current_timestamp)");
        // Expense 3 is shared, so it only looks like a payment by name.
        db.update("insert into expense_split (expense_id, user_id, owed_amount) values (1, 1, 50), (1, 2, 50), (2, 1, 50), (3, 1, 15), (3, 2, 15)");

        Flyway.configure().dataSource(source).load().migrate();

        var payment = db.queryForMap("select * from settlement");
        assertEquals(2L, payment.get("payer_id")); assertEquals(1L, payment.get("payee_id"));
        assertEquals(new BigDecimal("50.00"), payment.get("amount")); assertEquals("CONFIRMED", payment.get("status"));
        assertEquals(java.util.List.of(1L, 3L), db.queryForList("select id from expense where deleted_at is null order by id", Long.class));
        assertEquals("2026-01-02", db.queryForObject("select expense_date from expense where id = 1", String.class));
        assertEquals(1L, db.queryForObject("select admin_id from expense_groups", Long.class));
    }
}
