package com.amber.splitsmart.auth;

import com.amber.splitsmart.invitation.EmailService;
import com.amber.splitsmart.invitation.InvitationService;
import com.amber.splitsmart.user.AppUser;
import com.amber.splitsmart.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(15);
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final Duration EMAIL_WINDOW = Duration.ofHours(1);
    private final SecureRandom random = new SecureRandom();
    private final UserRepository users; private final PasswordEncoder passwords; private final InvitationService invitations; private final EmailService email; private final RateLimiter limiter;

    AuthService(UserRepository users, PasswordEncoder passwords, InvitationService invitations, EmailService email, RateLimiter limiter) {
        this.users = users; this.passwords = passwords; this.invitations = invitations; this.email = email; this.limiter = limiter;
    }

    @Transactional
    public AppUser register(String name, String rawEmail, String password, String ip) {
        String address = normalize(rawEmail);
        requireUsable(password);
        limiter.acquire("register-ip:" + ip, 20, EMAIL_WINDOW);
        AppUser user = users.findByEmail(address).orElse(null);
        if (user != null && user.isDeleted()) throw new IllegalArgumentException("This email can't be used");
        if (user != null && user.isEmailVerified()) throw new IllegalStateException("An account already exists for this email");
        // An unverified sign-up proves nothing, so it must not block the real owner of the address from registering.
        if (user == null) user = AppUser.unverified(name, address, passwords.encode(password));
        else user.restartRegistration(name, passwords.encode(password));
        sendCode(user);
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public AppUser login(String rawEmail, String password, String ip) {
        AppUser user = authenticate(normalize(rawEmail), password, ip);
        if (!user.isEmailVerified()) throw new EmailNotVerifiedException();
        return user;
    }

    /** Needs the password too: otherwise the owner could enter a code for an account whose password someone else chose. */
    @Transactional
    public AppUser verifyEmail(String rawEmail, String password, String code, String ip) {
        AppUser user = authenticate(normalize(rawEmail), password, ip);
        if (user.isEmailVerified()) return user;
        limiter.acquire(verifyKey(user), 5, CODE_LIFETIME);
        if (!user.hasActiveVerificationCode(Instant.now()) || !passwords.matches(code.trim(), user.getVerificationCodeHash()))
            throw new IllegalArgumentException("That code is wrong or has expired");
        limiter.reset(verifyKey(user));
        user.markEmailVerified();
        invitations.acceptPendingInvitations(user);
        return user;
    }

    @Transactional
    public void resendCode(String rawEmail, String password, String ip) {
        AppUser user = authenticate(normalize(rawEmail), password, ip);
        if (!user.isEmailVerified()) sendCode(user);
    }

    /** Says nothing about whether the account exists. */
    @Transactional
    public void sendResetCode(String rawEmail, String ip) {
        String address = normalize(rawEmail);
        limiter.acquire("forgot-ip:" + ip, 20, EMAIL_WINDOW);
        limiter.acquire("forgot:" + address, 5, EMAIL_WINDOW);
        users.findByEmail(address).filter(AppUser::isEmailVerified).ifPresent(user -> {
            // Longer than the sign-up code: this one can be guessed without knowing the password.
            String code = String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000));
            user.setResetCode(passwords.encode(code), Instant.now().plus(CODE_LIFETIME));
            email.send(address, "Reset your SplitSmart password", "Your SplitSmart password reset code is " + code + ". It expires in 15 minutes. If you did not ask for this, you can ignore this email.");
        });
    }

    @Transactional
    public AppUser resetPassword(String rawEmail, String code, String password) {
        String address = normalize(rawEmail);
        limiter.acquire("reset:" + address, 5, CODE_LIFETIME);
        AppUser user = users.findByEmail(address).orElse(null);
        if (user == null || !user.hasActiveResetCode(Instant.now()) || !passwords.matches(code.trim(), user.getResetCodeHash()))
            throw new IllegalArgumentException("That code is wrong or has expired");
        setPassword(user, password);
        limiter.reset("reset:" + address);
        return user;
    }

    /** For changes made while signed in, so a stolen session can't guess the password either. */
    public void requirePassword(AppUser user, String password) {
        String key = "confirm:" + user.getId();
        limiter.acquire(key, 5, LOGIN_WINDOW);
        if (!passwords.matches(password, user.getPasswordHash())) throw new IllegalArgumentException("Your current password is wrong");
        limiter.reset(key);
    }
    /** Signs the user out everywhere. */
    public void setPassword(AppUser user, String password) {
        requireUsable(password);
        user.changePassword(passwords.encode(password));
    }
    private static void requireUsable(String password) {
        // BCrypt only uses the first 72 bytes, so a longer password would be silently cut short.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) throw new IllegalArgumentException("Password is too long");
    }

    private AppUser authenticate(String address, String password, String ip) {
        String fromHere = "login:" + address + "|" + ip, fromAnywhere = "login:" + address;
        limiter.acquire(fromHere, 5, LOGIN_WINDOW);
        limiter.acquire(fromAnywhere, 30, LOGIN_WINDOW);
        AppUser user = users.findByEmail(address).orElse(null);
        if (user == null || !passwords.matches(password, user.getPasswordHash())) throw new IllegalArgumentException("Invalid email or password");
        limiter.reset(fromHere);
        limiter.reset(fromAnywhere);
        return user;
    }

    private void sendCode(AppUser user) {
        limiter.acquire("code:" + user.getEmail(), 5, EMAIL_WINDOW);
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        user.setVerificationCode(passwords.encode(code), Instant.now().plus(CODE_LIFETIME));
        email.send(user.getEmail(), "Your SplitSmart verification code", "Your SplitSmart verification code is " + code + ". It expires in 15 minutes. If you did not sign up, you can ignore this email.");
    }

    private static String verifyKey(AppUser user) { return "verify:" + user.getEmail(); }
    private static String normalize(String address) { return address.trim().toLowerCase(Locale.ROOT); }
}
