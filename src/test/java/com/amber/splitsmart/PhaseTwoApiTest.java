package com.amber.splitsmart;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class PhaseTwoApiTest extends ApiTestSupport {
    // ---- payments
    @Test void a_payment_counts_only_after_the_payee_confirms_it() throws Exception {
        Person a = person("Asha"), b = person("Bela"); long group = groupWhereSecondOwes100(a, b);
        long payment = pay(b, group, b, a, "40.50");
        assertBalance(group, b, "-100.00");
        assertEquals(400, act(group, payment, "confirm", b), "the payer cannot confirm their own payment");
        assertEquals(204, act(group, payment, "confirm", a));
        assertBalance(group, b, "-59.50"); assertBalance(group, a, "59.50");
        assertEquals(409, act(group, payment, "confirm", a));
        assertEquals(204, act(group, payment, "decline", a), "the payee can undo a mistake");
        assertBalance(group, b, "-100.00");
    }
    @Test void a_payment_recorded_by_the_payee_counts_at_once() throws Exception {
        Person a = person("Asha"), b = person("Bela"); long group = groupWhereSecondOwes100(a, b);
        pay(a, group, b, a, "100");
        assertBalance(group, a, "0.00"); assertBalance(group, b, "0.00");
        assertEquals(0, call(HttpMethod.GET, "/api/groups/" + group + "/settlement-suggestions", a, null).body().size());
    }
    @Test void payments_cannot_exceed_the_debt_even_while_one_is_pending() throws Exception {
        Person a = person("Asha"), b = person("Bela"); long group = groupWhereSecondOwes100(a, b);
        assertEquals(409, tryPay(b, group, b, a, "100.01").status());
        long first = pay(b, group, b, a, "70");
        assertEquals(409, tryPay(b, group, b, a, "70").status());
        assertEquals(409, tryPay(a, group, a, b, "10").status(), "nothing is owed in the other direction");
        assertEquals(204, call(HttpMethod.DELETE, "/api/groups/" + group + "/settlements/" + first, b, null).status());
        pay(b, group, b, a, "100");
    }
    @Test void payments_between_other_people_and_bad_amounts_are_rejected() throws Exception {
        Person a = person("Asha"), b = person("Bela"), c = person("Chen"); long group = groupWhereSecondOwes100(a, b);
        invite(a, group, c.email());
        assertEquals(400, tryPay(c, group, b, a, "10").status());
        for (String amount : List.of("0", "-5", "1.005")) assertEquals(400, tryPay(b, group, b, a, amount).status(), amount);
        assertEquals(400, tryPay(b, group, b, b, "1").status());
    }

    // ---- expenses
    @Test void expenses_keep_their_date_category_and_notes_and_sort_by_date() throws Exception {
        Person a = person("Asha"); long group = group(a);
        addDetailed(a, group, "Newer", "2026-03-02", "FOOD", "  Window table  ");
        addDetailed(a, group, "Older", "2026-03-01", null, " ");
        JsonNode list = history(a, group);
        assertEquals("Newer", list.get(0).get("description").asText());
        assertEquals("2026-03-02", list.get(0).get("expenseDate").asText());
        assertEquals("FOOD", list.get(0).get("category").asText());
        assertEquals("Window table", list.get(0).get("notes").asText());
        assertEquals("OTHER", list.get(1).get("category").asText());
        assertTrue(list.get(1).get("notes").isNull());
        var future = new HashMap<>(expenseBody("Future", 1, a.id(), "EQUAL", Map.of(), a));
        future.put("expenseDate", LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(2).toString());
        assertEquals(400, call(HttpMethod.POST, "/api/groups/" + group + "/expenses", a, future).status());
    }
    @Test void deleting_an_expense_removes_it_from_history_and_balances() throws Exception {
        Person a = person("Asha"), b = person("Bela"); long group = group(a, b);
        long id = addExpense(a, group, "Mistake", 100, "EQUAL", Map.of(), b);
        String path = "/api/groups/" + group + "/expenses/" + id;
        assertEquals(404, call(HttpMethod.DELETE, path, person("Outsider"), null).status());
        assertEquals(204, call(HttpMethod.DELETE, path, b, null).status());
        assertEquals(0, history(a, group).size());
        assertBalance(group, a, "0.00");
        assertEquals(400, call(HttpMethod.DELETE, path, b, null).status());
        assertEquals(b.id(), db.queryForObject("select deleted_by_id from expense where id = ?", Long.class, id));
    }

    // ---- groups
    @Test void people_can_leave_only_when_settled_and_their_old_expenses_then_lock() throws Exception {
        Person a = person("Asha"), b = person("Bela"); long group = group(a, b);
        long expense = addExpense(a, group, "Dinner", 100, "EQUAL", Map.of(), b);
        assertEquals(409, leave(group, b));
        long payment = pay(b, group, b, a, "100");
        assertEquals(409, leave(group, b));
        assertEquals(204, act(group, payment, "confirm", a));
        assertEquals(204, leave(group, b));
        assertEquals(404, call(HttpMethod.GET, "/api/groups/" + group + "/expenses", b, null).status());
        assertTrue(history(a, group).get(0).get("locked").asBoolean());
        String path = "/api/groups/" + group + "/expenses/" + expense;
        assertEquals(409, call(HttpMethod.DELETE, path, a, null).status());
        assertEquals(409, call(HttpMethod.PUT, path, a, expenseBody("Changed", 1, a.id(), "EQUAL", Map.of(), a)).status());
        assertEquals(409, act(group, payment, "decline", a));
        assertBalance(group, a, "0.00");
    }
    @Test void only_the_admin_can_remove_members_archive_or_hand_over() throws Exception {
        Person admin = person("Admin"), member = person("Member"), other = person("Other"); long group = group(admin, member, other);
        String base = "/api/groups/" + group;
        assertEquals(400, call(HttpMethod.DELETE, base + "/members/" + other.id(), member, null).status());
        assertEquals(400, call(HttpMethod.PUT, base + "/archive", member, Map.of("archived", true)).status());
        assertEquals(400, call(HttpMethod.PUT, base + "/admin", member, Map.of("userId", member.id())).status());
        assertEquals(204, call(HttpMethod.DELETE, base + "/members/" + other.id(), admin, null).status());
        assertEquals(409, leave(group, admin), "an admin must hand over first");
        assertEquals(204, call(HttpMethod.PUT, base + "/admin", admin, Map.of("userId", member.id())).status());
        assertEquals(204, leave(group, admin));
        assertEquals(member.id(), call(HttpMethod.GET, "/api/groups", member, null).body().get(0).get("adminUserId").asLong());
    }
    @Test void archived_groups_are_read_only_until_restored() throws Exception {
        Person a = person("Asha"), b = person("Bela"); long group = groupWhereSecondOwes100(a, b);
        String base = "/api/groups/" + group;
        long payment = pay(b, group, b, a, "10");
        assertEquals(409, call(HttpMethod.PUT, base + "/archive", a, Map.of("archived", true)).status());
        act(group, payment, "confirm", a);
        assertEquals(204, call(HttpMethod.PUT, base + "/archive", a, Map.of("archived", true)).status());
        assertEquals(1, history(a, group).size());
        assertEquals(409, call(HttpMethod.POST, base + "/expenses", a, expenseBody("Late", 1, a.id(), "EQUAL", Map.of(), a)).status());
        assertEquals(409, tryPay(b, group, b, a, "10").status());
        assertEquals(204, call(HttpMethod.PUT, base + "/archive", a, Map.of("archived", false)).status());
        addExpense(a, group, "Again", 1, "EQUAL", Map.of(), a);
    }
    @Test void group_lists_count_every_member() throws Exception {
        Person a = person("Asha"), b = person("Bela"); group(a, b);
        assertEquals(2, call(HttpMethod.GET, "/api/groups", b, null).body().get(0).get("memberCount").asInt());
    }

    // ---- accounts
    @Test void a_forgotten_password_can_be_reset_which_signs_out_everywhere() throws Exception {
        Person user = person("User");
        assertEquals(204, call(HttpMethod.POST, "/api/auth/forgot-password", null, Map.of("email", user.email())).status());
        String code = lastCode(user.email(), "reset code");
        assertEquals(400, reset(user.email(), "not-it", "new-password").status());
        var done = reset(user.email(), code, "new-password");
        assertEquals(200, done.status());
        assertEquals(401, call(HttpMethod.GET, "/api/groups", user, null).status());
        assertEquals(200, call(HttpMethod.GET, "/api/groups", new Person(user.id(), "", "", done.body().get("accessToken").asText()), null).status());
        assertEquals(400, reset(user.email(), code, "another-password").status(), "codes work once");
        assertEquals(200, login(user.email(), "new-password"));
        assertEquals(400, login(user.email(), PASSWORD));
    }
    @Test void reset_does_not_reveal_unknown_emails_and_limits_guesses() throws Exception {
        assertEquals(204, call(HttpMethod.POST, "/api/auth/forgot-password", null, Map.of("email", address())).status());
        Person user = person("User");
        call(HttpMethod.POST, "/api/auth/forgot-password", null, Map.of("email", user.email()));
        for (int i = 0; i < 5; i++) assertEquals(400, reset(user.email(), "wrong", "new-password").status());
        assertEquals(429, reset(user.email(), lastCode(user.email(), "reset code"), "new-password").status());
    }
    @Test void name_and_password_can_be_changed() throws Exception {
        Person user = person("Old Name");
        assertEquals("New Name", call(HttpMethod.PUT, "/api/account", user, Map.of("name", " New Name ")).body().get("name").asText());
        assertEquals(400, call(HttpMethod.PUT, "/api/account/password", user, Map.of("currentPassword", "wrong-one", "newPassword", "new-password")).status());
        var changed = call(HttpMethod.PUT, "/api/account/password", user, Map.of("currentPassword", PASSWORD, "newPassword", "new-password"));
        assertEquals("New Name", changed.body().get("name").asText());
        assertEquals(401, call(HttpMethod.GET, "/api/groups", user, null).status());
        assertEquals(200, login(user.email(), "new-password"));
    }
    @Test void deleting_an_account_needs_settled_groups_and_erases_personal_details() throws Exception {
        Person a = person("Asha"), b = person("Bela"); long shared = groupWhereSecondOwes100(a, b); group(b);
        assertEquals(400, deleteAccount(b, "wrong-password"));
        assertEquals(409, deleteAccount(b, PASSWORD));
        assertEquals(2, call(HttpMethod.GET, "/api/groups", b, null).body().size(), "a blocked deletion must change nothing");
        pay(a, shared, b, a, "100");
        assertEquals(204, deleteAccount(b, PASSWORD));
        assertEquals(401, call(HttpMethod.GET, "/api/groups", b, null).status());
        JsonNode split = history(a, shared).get(0).get("splits").get(0);
        assertEquals("Deleted user", split.get("name").asText());
        assertFalse(split.get("email").asText().contains(b.email()));
        assertEquals(0, db.queryForObject("select count(*) from users where email = ?", Integer.class, b.email()));
        assertEquals(400, call(HttpMethod.POST, "/api/auth/register", null, Map.of("name", "X", "email", split.get("email").asText(), "password", PASSWORD)).status());
        register("Bela again", b.email(), PASSWORD);
    }

    // ---- helpers
    private long groupWhereSecondOwes100(Person a, Person b) throws Exception { long group = group(a, b); addExpense(a, group, "Dinner", 100, "EQUAL", Map.of(), b); return group; }
    private Reply tryPay(Person by, long group, Person payer, Person payee, String amount) throws Exception {
        return call(HttpMethod.POST, "/api/groups/" + group + "/settlements", by, Map.of("payerUserId", payer.id(), "payeeUserId", payee.id(), "amount", new BigDecimal(amount)));
    }
    private long pay(Person by, long group, Person payer, Person payee, String amount) throws Exception {
        var reply = tryPay(by, group, payer, payee, amount); assertEquals(201, reply.status(), String.valueOf(reply.body())); return reply.body().get("id").asLong();
    }
    private int act(long group, long payment, String action, Person by) throws Exception { return call(HttpMethod.POST, "/api/groups/" + group + "/settlements/" + payment + "/" + action, by, null).status(); }
    private int leave(long group, Person who) throws Exception { return call(HttpMethod.POST, "/api/groups/" + group + "/leave", who, null).status(); }
    private int login(String email, String password) throws Exception { return call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", email, "password", password)).status(); }
    private int deleteAccount(Person who, String password) throws Exception { return call(HttpMethod.POST, "/api/account/delete", who, Map.of("password", password)).status(); }
    private Reply reset(String email, String code, String password) throws Exception { return call(HttpMethod.POST, "/api/auth/reset-password", null, Map.of("email", email, "code", code, "password", password)); }
    private void assertBalance(long group, Person who, String expected) throws Exception {
        assertEquals(0, new BigDecimal(expected).compareTo(call(HttpMethod.GET, "/api/groups/" + group + "/balances", who, null).body().get(String.valueOf(who.id())).decimalValue()));
    }
    private void addDetailed(Person by, long group, String description, String date, String category, String notes) throws Exception {
        var body = new HashMap<>(expenseBody(description, 10, by.id(), "EQUAL", Map.of(), by));
        body.put("expenseDate", date); body.put("category", category); body.put("notes", notes);
        assertEquals(201, call(HttpMethod.POST, "/api/groups/" + group + "/expenses", by, body).status());
    }
}
