package com.amber.splitsmart.invitation;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Calls Resend's HTTP API directly: their Java library pulls in an okhttp artifact that is empty when built with Maven. */
@Service
public class ResendEmailService {
    private static final Logger log = LoggerFactory.getLogger(ResendEmailService.class);
    private final ResendProperties properties; private final RestClient http;

    ResendEmailService(ResendProperties properties, @Value("${app.resend.url:https://api.resend.com}") String url) {
        this.properties = properties;
        var requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(10));
        requests.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().baseUrl(url).requestFactory(requests).build();
    }

    public void send(String to, String subject, String text) {
        if (!StringUtils.hasText(properties.apiKey()) || !StringUtils.hasText(properties.from()))
            throw new IllegalStateException("Resend requires RESEND_API_KEY and RESEND_FROM environment variables");
        try {
            http.post().uri("/emails").headers(headers -> headers.setBearerAuth(properties.apiKey().trim())).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("from", properties.from().trim(), "to", List.of(to), "subject", subject, "text", text)).retrieve().toBodilessEntity();
        } catch (RestClientException error) {
            // Resend's reason can name the account owner's address, so it goes to the log and not to the visitor.
            log.error("Resend did not accept an email: {}", error.getMessage());
            throw new IllegalStateException("We couldn't send the email. Please try again later.", error);
        }
    }
}
