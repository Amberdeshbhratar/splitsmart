package com.amber.splitsmart;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class PhaseThreeApiTest extends ApiTestSupport {
    @Test void group_list_shows_each_persons_own_balance_including_payments() throws Exception {
        Person a = person("Asha"), b = person("Bela");
        long first = group(a, b), second = group(b, a), settled = group(a);
        addExpense(a, first, "Dinner", 100, "EQUAL", Map.of(), a, b);
        addExpense(b, second, "Taxi", 30, "EQUAL", Map.of(), a);
        long deleted = addExpense(a, first, "Mistake", 999, "EQUAL", Map.of(), b);
        call(HttpMethod.DELETE, "/api/groups/" + first + "/expenses/" + deleted, a, null);
        call(HttpMethod.POST, "/api/groups/" + first + "/settlements", a, Map.of("payerUserId", b.id(), "payeeUserId", a.id(), "amount", 20));
        call(HttpMethod.POST, "/api/groups/" + second + "/settlements", a, Map.of("payerUserId", a.id(), "payeeUserId", b.id(), "amount", 5));
        assertEquals(Map.of(first, 30.0, second, -30.0, settled, 0.0), balances(a), "a pending payment must not count");
        assertEquals(Map.of(first, -30.0, second, 30.0), balances(b));
        assertEquals(30.0, call(HttpMethod.GET, "/api/groups/" + first, a, null).body().get("yourBalance").asDouble());
        assertEquals(404, call(HttpMethod.GET, "/api/groups/" + settled, b, null).status());
    }
    @Test void expenses_can_be_searched_and_filtered_together() throws Exception {
        Person a = person("Asha"), b = person("Bela"); long group = group(a, b);
        add(a, group, "Pizza night", "2026-01-10", "FOOD", null);
        add(b, group, "Taxi", "2026-01-11", "TRAVEL", "After PIZZA");
        add(a, group, "100% juice", "2026-02-01", "FOOD", null);
        assertEquals(List.of("100% juice", "Taxi", "Pizza night"), find(a, group, ""));
        assertEquals(List.of("Taxi", "Pizza night"), find(a, group, "q=pizza"));
        assertEquals(List.of("100% juice"), find(a, group, "q=%25"));
        assertEquals(List.of("Pizza night"), find(a, group, "q=pizza&category=FOOD"));
        assertEquals(List.of("Taxi"), find(a, group, "paidBy=" + b.id()));
        assertEquals(List.of("Taxi", "Pizza night"), find(a, group, "from=2026-01-10&to=2026-01-11"));
        assertEquals(List.of(), find(a, group, "q=nothing"));
        assertEquals(400, call(HttpMethod.GET, "/api/groups/" + group + "/expenses?category=NOPE", a, null).status());
    }
    @Test void pages_cover_every_expense_once() throws Exception {
        Person a = person("Asha"); long group = group(a);
        for (int i = 0; i < 5; i++) add(a, group, "Item " + i, "2026-01-01", "OTHER", null);
        List<String> seen = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            JsonNode body = call(HttpMethod.GET, "/api/groups/" + group + "/expenses?size=2&page=" + page, a, null).body();
            assertEquals(5, body.get("total").asInt());
            assertEquals(page < 2, body.get("hasMore").asBoolean());
            body.get("items").forEach(item -> { seen.add(item.get("description").asText()); assertEquals(1, item.get("splits").size()); });
        }
        assertEquals(List.of("Item 4", "Item 3", "Item 2", "Item 1", "Item 0"), seen);
    }
    @Test void one_expense_can_be_opened_by_its_link_but_only_in_its_own_group() throws Exception {
        Person a = person("Asha"); long group = group(a), other = group(a);
        long id = addExpense(a, group, "Dinner", 10, "EQUAL", Map.of(), a);
        assertEquals("Dinner", call(HttpMethod.GET, "/api/groups/" + group + "/expenses/" + id, a, null).body().get("description").asText());
        assertEquals(400, call(HttpMethod.GET, "/api/groups/" + other + "/expenses/" + id, a, null).status());
        assertEquals(404, call(HttpMethod.GET, "/api/groups/" + group + "/expenses/" + id, person("Outsider"), null).status());
    }
    @Test void expenses_without_a_stored_date_are_still_found() throws Exception {
        Person a = person("Asha"); long group = group(a);
        long id = addExpense(a, group, "Old", 10, "EQUAL", Map.of(), a);
        db.update("update expense set expense_date = null where id = ?", id);
        assertEquals(List.of("Old"), find(a, group, "from=2020-01-01"));
    }

    private Map<Long, Double> balances(Person who) throws Exception {
        Map<Long, Double> result = new HashMap<>();
        call(HttpMethod.GET, "/api/groups", who, null).body().forEach(group -> result.put(group.get("id").asLong(), group.get("yourBalance").asDouble()));
        return result;
    }
    private List<String> find(Person by, long group, String query) throws Exception {
        List<String> names = new ArrayList<>();
        call(HttpMethod.GET, "/api/groups/" + group + "/expenses?" + query, by, null).body().get("items").forEach(item -> names.add(item.get("description").asText()));
        return names;
    }
    private void add(Person by, long group, String description, String date, String category, String notes) throws Exception {
        var body = new HashMap<>(expenseBody(description, 10, by.id(), "EQUAL", Map.of(), by));
        body.put("expenseDate", date); body.put("category", category); body.put("notes", notes);
        assertEquals(201, call(HttpMethod.POST, "/api/groups/" + group + "/expenses", by, body).status());
    }
}
