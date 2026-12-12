package com.amber.splitsmart.auth;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class JwtServiceTest {
    @Test void production_needs_a_secret() { assertThrows(IllegalStateException.class, () -> JwtService.createKey("", true)); }
    @Test void short_and_previously_public_secrets_are_refused() {
        assertThrows(IllegalStateException.class, () -> JwtService.createKey("too-short", false));
        assertThrows(IllegalStateException.class, () -> JwtService.createKey("change-this-local-development-secret-to-a-long-random-value-2026", true));
    }
    @Test void development_without_a_secret_gets_a_new_random_key_each_time() { assertNotEquals(JwtService.createKey("", false), JwtService.createKey("", false)); }
}
