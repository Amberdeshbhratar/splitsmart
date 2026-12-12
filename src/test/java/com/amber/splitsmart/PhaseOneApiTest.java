package com.amber.splitsmart;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import com.amber.splitsmart.invitation.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Runs against the real Flyway migrations, with Hibernate checking that the entities match them. */
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:phase1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=true", "spring.jpa.hibernate.ddl-auto=validate",
    "app.jwt.secret=test-only-secret-that-is-longer-than-32-chars"})
@AutoConfigureMockMvc
class PhaseOneApiTest {
    private static final String PASSWORD = "correct-horse";
    private static final AtomicInteger NEXT = new AtomicInteger();
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
    @MockitoBean EmailService email;
    /** A different client address per test keeps the per-IP limits of one test from affecting another. */
    private final String ip = "10.0.0." + NEXT.incrementAndGet();

    record Reply(int status, JsonNode body) { }
    record Person(long id, String name, String email, String token) { }

    // ---- group access
    @Test void outsiders_cannot_use_any_group_route() throws Exception {
        Person owner = person("Owner"), outsider = person("Outsider");
        long group = group(owner);
        long expense = addExpense(owner, group, "Dinner", 100, "EQUAL", Map.of(), owner);
        String base = "/api/groups/" + group;
        var body = expenseBody("Hacked", 1, outsider.id, "EQUAL", Map.of(), outsider);
        for (String path : List.of("/members", "/balances", "/settlement-suggestions", "/expenses"))
            assertEquals(404, call(HttpMethod.GET, base + path, outsider, null).status, path);
        assertEquals(404, call(HttpMethod.PUT, base, outsider, Map.of("name", "Hacked")).status);
        assertEquals(404, call(HttpMethod.POST, base + "/members", outsider, Map.of("email", outsider.email)).status);
        assertEquals(404, call(HttpMethod.POST, base + "/expenses", outsider, body).status);
        assertEquals(404, call(HttpMethod.PUT, base + "/expenses/" + expense, outsider, body).status);
        assertEquals(404, call(HttpMethod.POST, base + "/settle-up", outsider, Map.of("payerUserId", owner.id, "payeeUserId", owner.id, "amount", 1)).status);
        assertEquals("Dinner", history(owner, group).get(0).get("description").asText());
        assertEquals(1, call(HttpMethod.GET, base + "/members", owner, null).body.size());
    }
    @Test void missing_group_and_missing_token_are_rejected() throws Exception {
        Person user = person("User");
        assertEquals(404, call(HttpMethod.GET, "/api/groups/999999/members", user, null).status);
        assertEquals(404, call(HttpMethod.GET, "/api/groups/abc/members", user, null).status);
        assertEquals(401, call(HttpMethod.GET, "/api/groups", null, null).status);
    }
    @Test void an_expense_cannot_be_edited_through_another_group() throws Exception {
        Person victim = person("Victim"), attacker = person("Attacker");
        long expense = addExpense(victim, group(victim), "Private", 50, "EQUAL", Map.of(), victim);
        var reply = call(HttpMethod.PUT, "/api/groups/" + group(attacker) + "/expenses/" + expense, attacker, expenseBody("Hacked", 1, attacker.id, "EQUAL", Map.of(), attacker));
        assertEquals(400, reply.status);
    }
    @Test void browser_preflight_works_without_a_token() throws Exception {
        var response = mvc.perform(options("/api/groups/1/expenses").header("Origin", "http://localhost:5173").header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "authorization,content-type")).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        assertEquals("http://localhost:5173", response.getHeader("Access-Control-Allow-Origin"));
    }

    // ---- expense editing
    @Test void resaving_what_the_form_loads_never_changes_who_owes_what() throws Exception {
        Person a = person("Asha"), b = person("Bela"), c = person("Chen");
        long group = group(a, b, c);
        Map<String, Map<String, Object>> cases = new LinkedHashMap<>();
        cases.put("EQUAL", Map.of());
        cases.put("SHARES", Map.of(a.email, 1, b.email, 2, c.email, 0.5));
        cases.put("EXACT", Map.of(a.email, 10, b.email, 20.5, c.email, 69.5));
        cases.put("ADJUSTMENT", Map.of(a.email, 0, b.email, 12.25, c.email, -5));
        for (var entry : cases.entrySet()) {
            long id = addExpense(a, group, "Diner", 100, entry.getKey(), entry.getValue(), b, a, c);
            JsonNode before = find(history(a, group), id);
            assertEquals(entry.getKey(), before.get("splitType").asText());
            Map<String, Object> allocations = new HashMap<>(); List<String> people = new ArrayList<>();
            for (JsonNode split : before.get("splits")) {
                people.add(split.get("email").asText());
                if (!split.get("allocation").isNull()) allocations.put(split.get("email").asText(), split.get("allocation").decimalValue());
            }
            var body = new HashMap<String, Object>(Map.of("description", "Dinner", "totalAmount", 100, "paidByUserId", a.id, "participantEmails", people, "splitType", entry.getKey(), "allocations", allocations));
            assertEquals(200, call(HttpMethod.PUT, "/api/groups/" + group + "/expenses/" + id, a, body).status);
            JsonNode after = find(history(a, group), id);
            assertEquals("Dinner", after.get("description").asText());
            assertEquals(before.get("splits"), after.get("splits"), entry.getKey());
        }
    }
    @Test void expenses_saved_before_split_types_reopen_with_their_exact_amounts() throws Exception {
        Person a = person("Asha"), b = person("Bela");
        long group = group(a, b), id = addExpense(a, group, "Old", 99.99, "EQUAL", Map.of(), a, b);
        db.update("update expense set split_type = null where id = ?", id);
        JsonNode old = find(history(a, group), id);
        assertEquals("EXACT", old.get("splitType").asText());
        for (JsonNode split : old.get("splits")) assertEquals(split.get("owedAmount"), split.get("allocation"));
    }
    @Test void fractions_of_a_paisa_are_rejected() throws Exception {
        Person a = person("Asha");
        assertEquals(400, call(HttpMethod.POST, "/api/groups/" + group(a) + "/expenses", a, expenseBody("Odd", 10.005, a.id, "EQUAL", Map.of(), a)).status);
    }

    // ---- sign-up and login
    @Test void weak_passwords_are_rejected_with_a_clear_message() throws Exception {
        var reply = call(HttpMethod.POST, "/api/auth/register", null, Map.of("name", "A", "email", address(), "password", "1234567"));
        assertEquals(400, reply.status);
        assertEquals("Password must be at least 8 characters", reply.body.get("message").asText());
    }
    @Test void an_account_works_only_after_its_email_is_verified() throws Exception {
        String address = address(); String code = register("New", address, PASSWORD);
        var login = call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", address, "password", PASSWORD));
        assertEquals(403, login.status);
        assertEquals("EMAIL_NOT_VERIFIED", login.body.get("code").asText());
        assertEquals(400, verify(address, PASSWORD, code.equals("000000") ? "000001" : "000000").status);
        assertEquals(400, verify(address, "wrong-password", code).status);
        assertEquals(200, verify(address, PASSWORD, code).status);
        assertEquals(200, call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", address, "password", PASSWORD)).status);
    }
    @Test void expired_codes_fail_and_a_new_one_can_be_requested() throws Exception {
        String address = address(); String code = register("New", address, PASSWORD);
        db.update("update users set verification_expires_at = timestamp with time zone '2020-01-01 00:00:00+00' where email = ?", address);
        assertEquals(400, verify(address, PASSWORD, code).status);
        assertEquals(204, call(HttpMethod.POST, "/api/auth/resend-code", null, Map.of("email", address, "password", PASSWORD)).status);
        assertEquals(200, verify(address, PASSWORD, lastCode(address)).status);
    }
    @Test void code_guessing_is_limited() throws Exception {
        String address = address(); String code = register("New", address, PASSWORD);
        String wrong = code.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) assertEquals(400, verify(address, PASSWORD, wrong).status);
        assertEquals(429, verify(address, PASSWORD, code).status);
    }
    @Test void password_guessing_is_limited() throws Exception {
        Person user = person("User");
        for (int i = 0; i < 5; i++) assertEquals(400, call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", user.email, "password", "nope-nope")).status);
        assertEquals(429, call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", user.email, "password", PASSWORD)).status);
    }
    @Test void an_unverified_squatter_does_not_block_the_real_owner() throws Exception {
        String address = address(); register("Squatter", address, "squatter-password");
        String code = register("Owner", address, PASSWORD);
        assertEquals(400, verify(address, "squatter-password", code).status);
        assertEquals("Owner", verify(address, PASSWORD, code).body.get("name").asText());
        assertEquals(409, call(HttpMethod.POST, "/api/auth/register", null, Map.of("name", "X", "email", address, "password", PASSWORD)).status);
    }

    // ---- invitations and search
    @Test void invited_people_join_only_after_verifying_even_if_they_signed_up_first() throws Exception {
        Person owner = person("Owner"); long group = group(owner); String address = address();
        String code = register("Friend", address, PASSWORD);
        assertEquals("INVITED", invite(owner, group, address));
        assertEquals("INVITED", invite(owner, group, address));
        assertEquals(1, db.queryForObject("select count(*) from group_invitation where invited_email = ?", Integer.class, address));
        assertEquals(1, call(HttpMethod.GET, "/api/groups/" + group + "/members", owner, null).body.size());
        assertEquals(200, verify(address, PASSWORD, code).status);
        assertEquals(2, call(HttpMethod.GET, "/api/groups/" + group + "/members", owner, null).body.size());
    }
    @Test void expired_invitations_do_not_add_anyone() throws Exception {
        Person owner = person("Owner"); long group = group(owner); String address = address();
        invite(owner, group, address);
        db.update("update group_invitation set expires_at = timestamp with time zone '2020-01-01 00:00:00+00' where invited_email = ?", address);
        assertEquals(200, verify(address, PASSWORD, register("Late", address, PASSWORD)).status);
        assertEquals(1, call(HttpMethod.GET, "/api/groups/" + group + "/members", owner, null).body.size());
        assertEquals("EXPIRED", db.queryForObject("select status from group_invitation where invited_email = ?", String.class, address));
    }
    @Test void search_hides_strangers_unless_the_full_email_is_typed() throws Exception {
        Person me = person("Searcher"), friend = person("Zubin Friend"), stranger = person("Zubin Stranger");
        group(me, friend);
        assertEquals(List.of(friend.email), search(me, "zubin"));
        assertEquals(List.of(), search(me, "%%"));
        assertEquals(List.of(stranger.email), search(me, stranger.email.toUpperCase(Locale.ROOT)));
    }

    @Test void accounts_cannot_be_created_without_verification_through_the_users_route() throws Exception {
        assertEquals(404, call(HttpMethod.POST, "/api/users", person("User"), Map.of("name", "A", "email", address(), "password", PASSWORD)).status);
    }

    // ---- helpers
    private String address() { return "user" + NEXT.incrementAndGet() + "@example.com"; }
    private Person person(String name) throws Exception {
        String address = address(); var body = verify(address, PASSWORD, register(name, address, PASSWORD)).body;
        return new Person(body.get("userId").asLong(), name, address, body.get("accessToken").asText());
    }
    private String register(String name, String address, String password) throws Exception {
        assertEquals(202, call(HttpMethod.POST, "/api/auth/register", null, Map.of("name", name, "email", address, "password", password)).status);
        return lastCode(address);
    }
    private String lastCode(String address) {
        var text = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(email, atLeastOnce()).send(eq(address), contains("verification code"), text.capture());
        var matcher = java.util.regex.Pattern.compile("\\b\\d{6}\\b").matcher(text.getValue());
        assertTrue(matcher.find()); return matcher.group();
    }
    private Reply verify(String address, String password, String code) throws Exception { return call(HttpMethod.POST, "/api/auth/verify-email", null, Map.of("email", address, "password", password, "code", code)); }
    private long group(Person owner, Person... others) throws Exception {
        long id = call(HttpMethod.POST, "/api/groups", owner, Map.of("name", "Trip")).body.get("id").asLong();
        for (Person other : others) assertEquals("ADDED", invite(owner, id, other.email));
        return id;
    }
    private String invite(Person by, long group, String address) throws Exception { return call(HttpMethod.POST, "/api/groups/" + group + "/members", by, Map.of("email", address)).body.get("status").asText(); }
    private Map<String, Object> expenseBody(String description, double amount, long payer, String type, Map<String, Object> allocations, Person... people) {
        return Map.of("description", description, "totalAmount", amount, "paidByUserId", payer, "participantEmails", Arrays.stream(people).map(Person::email).toList(), "splitType", type, "allocations", allocations);
    }
    private long addExpense(Person by, long group, String description, double amount, String type, Map<String, Object> allocations, Person... people) throws Exception {
        var reply = call(HttpMethod.POST, "/api/groups/" + group + "/expenses", by, expenseBody(description, amount, by.id, type, allocations, people));
        assertEquals(201, reply.status, String.valueOf(reply.body)); return reply.body.get("id").asLong();
    }
    private JsonNode history(Person by, long group) throws Exception { return call(HttpMethod.GET, "/api/groups/" + group + "/expenses", by, null).body; }
    private JsonNode find(JsonNode list, long id) { for (JsonNode item : list) if (item.get("id").asLong() == id) return item; return fail("Expense missing"); }
    private List<String> search(Person by, String q) throws Exception { return mapEmails(call(HttpMethod.GET, "/api/users/search?q=" + q.replace("%", "%25"), by, null).body); }
    private List<String> mapEmails(JsonNode list) { List<String> emails = new ArrayList<>(); list.forEach(item -> emails.add(item.get("email").asText())); return emails; }
    private Reply call(HttpMethod method, String path, Person by, Object body) throws Exception {
        var request = request(method, java.net.URI.create(path)).with(r -> { r.setRemoteAddr(ip); return r; });
        if (by != null) request.header("Authorization", "Bearer " + by.token);
        if (body != null) request.contentType("application/json").content(json.writeValueAsString(body));
        var response = mvc.perform(request).andReturn().getResponse(); String text = response.getContentAsString();
        return new Reply(response.getStatus(), text.isBlank() ? null : json.readTree(text));
    }
}
