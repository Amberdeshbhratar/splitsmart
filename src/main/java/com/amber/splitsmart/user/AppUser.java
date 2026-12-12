package com.amber.splitsmart.user;

import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import org.hibernate.annotations.ColumnDefault;

/** Controllers return their own records; the annotation is a safety net so hashes can never be sent by accident. */
@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(columnNames = "email"))
@JsonIncludeProperties({"id", "name", "email"})
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 120) private String name;
    @Column(nullable = false, length = 254) private String email;
    @Column(nullable = false) private String passwordHash;
    /** The default keeps accounts created before email verification existed working. */
    @Column(nullable = false) @ColumnDefault("true") private boolean emailVerified;
    private String verificationCodeHash;
    private Instant verificationExpiresAt;
    private String resetCodeHash;
    private Instant resetExpiresAt;
    /** Stored in each token; raising it signs the user out everywhere. */
    @Column(nullable = false) @ColumnDefault("0") private int sessionVersion;
    private Instant deletedAt;
    protected AppUser() { }
    private AppUser(String name, String email, String passwordHash) { this.name = name; this.email = email.trim().toLowerCase(Locale.ROOT); this.passwordHash = passwordHash; }
    public static AppUser unverified(String name, String email, String passwordHash) { return new AppUser(name, email, passwordHash); }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public int getSessionVersion() { return sessionVersion; }
    public boolean isDeleted() { return deletedAt != null; }
    public void rename(String name) { this.name = name; }

    public boolean isEmailVerified() { return emailVerified; }
    public String getVerificationCodeHash() { return verificationCodeHash; }
    public boolean hasActiveVerificationCode(Instant now) { return verificationCodeHash != null && verificationExpiresAt != null && now.isBefore(verificationExpiresAt); }
    public void setVerificationCode(String codeHash, Instant expiresAt) { verificationCodeHash = codeHash; verificationExpiresAt = expiresAt; }
    public void markEmailVerified() { emailVerified = true; verificationCodeHash = null; verificationExpiresAt = null; }
    public void restartRegistration(String name, String passwordHash) { this.name = name; this.passwordHash = passwordHash; }

    public String getResetCodeHash() { return resetCodeHash; }
    public boolean hasActiveResetCode(Instant now) { return resetCodeHash != null && resetExpiresAt != null && now.isBefore(resetExpiresAt); }
    public void setResetCode(String codeHash, Instant expiresAt) { resetCodeHash = codeHash; resetExpiresAt = expiresAt; }
    public void changePassword(String passwordHash) { this.passwordHash = passwordHash; resetCodeHash = null; resetExpiresAt = null; sessionVersion++; }

    /** Other people's expense history still needs this row, so personal details are erased instead of deleting it. */
    public void erase(String unusablePasswordHash) {
        changePassword(unusablePasswordHash);
        name = "Deleted user"; email = "deleted-" + id + "@deleted.invalid"; emailVerified = false; verificationCodeHash = null; verificationExpiresAt = null; deletedAt = Instant.now();
    }
}
