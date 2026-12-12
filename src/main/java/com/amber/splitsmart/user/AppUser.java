package com.amber.splitsmart.user;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(columnNames = "email"))
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 120) private String name;
    @Column(nullable = false, length = 254) private String email;
    @Column(nullable = false) private String passwordHash;
    /** The default keeps accounts created before email verification existed working. */
    @Column(nullable = false) @ColumnDefault("true") private boolean emailVerified;
    private String verificationCodeHash;
    private Instant verificationExpiresAt;
    protected AppUser() { }
    private AppUser(String name, String email, String passwordHash) { this.name = name; this.email = email.trim().toLowerCase(Locale.ROOT); this.passwordHash = passwordHash; }
    public static AppUser unverified(String name, String email, String passwordHash) { return new AppUser(name, email, passwordHash); }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    @JsonIgnore public String getPasswordHash() { return passwordHash; }
    @JsonIgnore public boolean isEmailVerified() { return emailVerified; }
    @JsonIgnore public String getVerificationCodeHash() { return verificationCodeHash; }
    public boolean hasActiveVerificationCode(Instant now) { return verificationCodeHash != null && verificationExpiresAt != null && now.isBefore(verificationExpiresAt); }
    public void setVerificationCode(String codeHash, Instant expiresAt) { verificationCodeHash = codeHash; verificationExpiresAt = expiresAt; }
    public void markEmailVerified() { emailVerified = true; verificationCodeHash = null; verificationExpiresAt = null; }
    public void restartRegistration(String name, String passwordHash) { this.name = name; this.passwordHash = passwordHash; }
}
