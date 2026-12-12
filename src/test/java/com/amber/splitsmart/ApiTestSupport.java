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
abstract class ApiTestSupport {
    static final String PASSWORD = "correct-horse";
    private static final AtomicInteger NEXT = new AtomicInteger();
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
    @MockitoBean EmailService email;
    /** A different client address per test keeps the per-IP limits of one test from affecting another. */
    private final String ip = "10.0.0." + NEXT.incrementAndGet();

    record Reply(int status, JsonNode body) { }
    record Person(long id, String name, String email, String token) { }

    String address() { return "user" + NEXT.incrementAndGet() + "@example.com"; }
    Person person(String name) throws Exception {
        String address = address(); var body = verify(address, PASSWORD, register(name, address, PASSWORD)).body;
        return new Person(body.get("userId").asLong(), name, address, body.get("accessToken").asText());
    }
    String register(String name, String address, String password) throws Exception {
        assertEquals(202, call(HttpMethod.POST, "/api/auth/register", null, Map.of("name", name, "email", address, "password", password)).status);
        return lastCode(address);
    }
    String lastCode(String address) { return lastCode(address, "verification code"); }
    String lastCode(String address, String kind) {
        var text = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(email, atLeastOnce()).send(eq(address), anyString(), text.capture());
        var matcher = java.util.regex.Pattern.compile("\\b\\d{6,8}\\b").matcher(text.getAllValues().stream().filter(value -> value.contains(kind)).reduce((first, last) -> last).orElseThrow());
        assertTrue(matcher.find()); return matcher.group();
    }
    Reply verify(String address, String password, String code) throws Exception { return call(HttpMethod.POST, "/api/auth/verify-email", null, Map.of("email", address, "password", password, "code", code)); }
    long group(Person owner, Person... others) throws Exception {
        long id = call(HttpMethod.POST, "/api/groups", owner, Map.of("name", "Trip")).body.get("id").asLong();
        for (Person other : others) assertEquals("ADDED", invite(owner, id, other.email));
        return id;
    }
    String invite(Person by, long group, String address) throws Exception { return call(HttpMethod.POST, "/api/groups/" + group + "/members", by, Map.of("email", address)).body.get("status").asText(); }
    Map<String, Object> expenseBody(String description, double amount, long payer, String type, Map<String, Object> allocations, Person... people) {
        return Map.of("description", description, "totalAmount", amount, "paidByUserId", payer, "participantEmails", Arrays.stream(people).map(Person::email).toList(), "splitType", type, "allocations", allocations);
    }
    long addExpense(Person by, long group, String description, double amount, String type, Map<String, Object> allocations, Person... people) throws Exception {
        var reply = call(HttpMethod.POST, "/api/groups/" + group + "/expenses", by, expenseBody(description, amount, by.id, type, allocations, people));
        assertEquals(201, reply.status, String.valueOf(reply.body)); return reply.body.get("id").asLong();
    }
    JsonNode history(Person by, long group) throws Exception { return call(HttpMethod.GET, "/api/groups/" + group + "/expenses?size=100", by, null).body.get("items"); }
    JsonNode find(JsonNode list, long id) { for (JsonNode item : list) if (item.get("id").asLong() == id) return item; return fail("Expense missing"); }
    List<String> search(Person by, String q) throws Exception { return mapEmails(call(HttpMethod.GET, "/api/users/search?q=" + q.replace("%", "%25"), by, null).body); }
    List<String> mapEmails(JsonNode list) { List<String> emails = new ArrayList<>(); list.forEach(item -> emails.add(item.get("email").asText())); return emails; }
    Reply call(HttpMethod method, String path, Person by, Object body) throws Exception {
        var request = request(method, java.net.URI.create(path)).with(r -> { r.setRemoteAddr(ip); return r; });
        if (by != null) request.header("Authorization", "Bearer " + by.token);
        if (body != null) request.contentType("application/json").content(json.writeValueAsString(body));
        var response = mvc.perform(request).andReturn().getResponse(); String text = response.getContentAsString();
        return new Reply(response.getStatus(), text.isBlank() ? null : json.readTree(text));
    }
}
