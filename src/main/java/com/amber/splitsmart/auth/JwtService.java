package com.amber.splitsmart.auth;

import com.amber.splitsmart.user.AppUser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    /** Used to be the fallback and is public in the repository's history, so it must never sign tokens again. */
    private static final String LEAKED_DEFAULT = "change-this-local-development-secret-to-a-long-random-value-2026";
    private final JwtProperties properties; private final SecretKey key;

    JwtService(JwtProperties properties, Environment environment) {
        this.properties = properties;
        this.key = createKey(properties.secret(), environment.acceptsProfiles(Profiles.of("prod")));
    }
    public AuthResponse signIn(AppUser user) { return new AuthResponse(createToken(user), user.getId(), user.getName(), user.getEmail()); }
    public String createToken(AppUser user) {
        Instant now = Instant.now();
        return Jwts.builder().subject(user.getId().toString()).claim("version", user.getSessionVersion()).issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(properties.expirationHours() * 3600))).signWith(key).compact();
    }
    public Session parse(String token) {
        var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        Integer version = claims.get("version", Integer.class);
        return new Session(Long.valueOf(claims.getSubject()), version == null ? 0 : version);
    }
    /** Tokens issued before versions existed count as version 0. */
    public record Session(Long userId, int version) { }

    static SecretKey createKey(String secret, boolean production) {
        if (!StringUtils.hasText(secret)) {
            if (production) throw new IllegalStateException("JWT_SECRET is required in production");
            log.warn("JWT_SECRET is not set: using a random key, so everyone is logged out when the server restarts");
            return Jwts.SIG.HS256.key().build();
        }
        if (secret.equals(LEAKED_DEFAULT) || secret.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalStateException("JWT_SECRET must be a private random value of at least 32 characters");
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
