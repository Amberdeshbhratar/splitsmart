package com.amber.splitsmart.invitation;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Brevo can send to anyone from a single verified address, so it works without owning a domain. */
@Service
public class BrevoEmailService {
    private final String apiKey; private final EmailApi api;
    BrevoEmailService(@Value("${app.brevo.api-key:}") String apiKey, @Value("${app.brevo.url:https://api.brevo.com}") String url) { this.apiKey = apiKey; this.api = new EmailApi("Brevo", url); }

    public void send(String from, String to, String subject, String text) {
        if (!StringUtils.hasText(apiKey) || !StringUtils.hasText(from)) throw new IllegalStateException("Brevo requires BREVO_API_KEY and MAIL_FROM environment variables");
        api.post("/v3/smtp/email", headers -> headers.set("api-key", apiKey.trim()),
            Map.of("sender", Map.of("name", "SplitSmart", "email", from.trim()), "to", List.of(Map.of("email", to)), "subject", subject, "textContent", text));
    }
}
