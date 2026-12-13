package com.amber.splitsmart.invitation;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Calls Resend's HTTP API directly: their Java library pulls in an okhttp artifact that is empty when built with Maven. */
@Service
public class ResendEmailService {
    private final ResendProperties properties; private final EmailApi api;
    ResendEmailService(ResendProperties properties, @Value("${app.resend.url:https://api.resend.com}") String url) { this.properties = properties; this.api = new EmailApi("Resend", url); }

    public void send(String to, String subject, String text) {
        if (!StringUtils.hasText(properties.apiKey()) || !StringUtils.hasText(properties.from()))
            throw new IllegalStateException("Resend requires RESEND_API_KEY and RESEND_FROM environment variables");
        api.post("/emails", headers -> headers.setBearerAuth(properties.apiKey().trim()), Map.of("from", properties.from().trim(), "to", List.of(to), "subject", subject, "text", text));
    }
}
