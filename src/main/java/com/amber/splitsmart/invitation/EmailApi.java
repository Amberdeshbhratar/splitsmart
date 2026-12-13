package com.amber.splitsmart.invitation;

import java.time.Duration;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Posts an email to a provider's HTTP API. Render's free plan blocks SMTP, so email has to go over HTTPS. */
class EmailApi {
    private static final Logger log = LoggerFactory.getLogger(EmailApi.class);
    private final String provider; private final RestClient http;

    EmailApi(String provider, String url) {
        this.provider = provider;
        var requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(10));
        requests.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().baseUrl(url).requestFactory(requests).build();
    }

    void post(String path, Consumer<HttpHeaders> key, Object body) {
        try {
            http.post().uri(path).headers(key).contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity();
        } catch (RestClientException error) {
            // The provider's reason can name the account owner's address, so it goes to the log and not to the visitor.
            log.error("{} did not accept an email: {}", provider, error.getMessage());
            throw new IllegalStateException("We couldn't send the email. Please try again later.", error);
        }
    }
}
