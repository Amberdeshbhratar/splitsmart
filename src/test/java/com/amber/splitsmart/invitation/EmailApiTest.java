package com.amber.splitsmart.invitation;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Sends over real HTTP to a local stand-in, so a broken client can't go unnoticed. */
class EmailApiTest {
    private final AtomicReference<String> request = new AtomicReference<>(), key = new AtomicReference<>(), body = new AtomicReference<>();
    private HttpServer server; private int status = 200;

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            request.set(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            key.set(exchange.getRequestHeaders().getFirst(exchange.getRequestURI().getPath().equals("/emails") ? "Authorization" : "api-key"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), "UTF-8"));
            byte[] answer = "{\"message\":\"only owner@splitsmart.test\"}".getBytes();
            exchange.sendResponseHeaders(status, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        server.start();
    }
    @AfterEach void stop() { server.stop(0); }
    private ResendEmailService service() { return new ResendEmailService(new ResendProperties("re_test\n", "app@splitsmart.test"), url()); }
    private String url() { return "http://localhost:" + server.getAddress().getPort(); }

    @Test void sends_the_email_resend_expects() throws Exception {
        service().send("asha@splitsmart.test", "Your code", "It’s 123456");
        assertEquals("POST /emails", request.get());
        assertEquals("Bearer re_test", key.get());
        JsonNode sent = new ObjectMapper().readTree(body.get());
        assertEquals("app@splitsmart.test", sent.get("from").asText());
        assertEquals("asha@splitsmart.test", sent.get("to").get(0).asText());
        assertEquals("Your code", sent.get("subject").asText());
        assertEquals("It’s 123456", sent.get("text").asText());
    }
    @Test void sends_the_email_brevo_expects() throws Exception {
        new BrevoEmailService("xkeysib-test\n", url()).send("app@splitsmart.test", "asha@splitsmart.test", "Your code", "It’s 123456");
        assertEquals("POST /v3/smtp/email", request.get());
        assertEquals("xkeysib-test", key.get());
        JsonNode sent = new ObjectMapper().readTree(body.get());
        assertEquals("app@splitsmart.test", sent.get("sender").get("email").asText());
        assertEquals("asha@splitsmart.test", sent.get("to").get(0).get("email").asText());
        assertEquals("Your code", sent.get("subject").asText());
        assertEquals("It’s 123456", sent.get("textContent").asText());
    }
    @Test void a_refusal_is_reported_without_resends_details() {
        status = 403;
        var error = assertThrows(IllegalStateException.class, () -> service().send("asha@splitsmart.test", "Your code", "1"));
        assertFalse(error.getMessage().contains("owner@"));
    }
}
