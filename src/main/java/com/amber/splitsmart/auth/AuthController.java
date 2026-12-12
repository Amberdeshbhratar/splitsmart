package com.amber.splitsmart.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth; private final JwtService jwt;
    AuthController(AuthService auth, JwtService jwt) { this.auth = auth; this.jwt = jwt; }

    @PostMapping("/register") @ResponseStatus(HttpStatus.ACCEPTED)
    VerificationRequired register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request) {
        return new VerificationRequired(auth.register(body.name().trim(), body.email(), body.password(), request.getRemoteAddr()).getEmail(), true);
    }
    @PostMapping("/login")
    AuthResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        return jwt.signIn(auth.login(body.email(), body.password(), request.getRemoteAddr()));
    }
    @PostMapping("/verify-email")
    AuthResponse verifyEmail(@Valid @RequestBody VerifyRequest body, HttpServletRequest request) {
        return jwt.signIn(auth.verifyEmail(body.email(), body.password(), body.code(), request.getRemoteAddr()));
    }
    @PostMapping("/resend-code") @ResponseStatus(HttpStatus.NO_CONTENT)
    void resendCode(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        auth.resendCode(body.email(), body.password(), request.getRemoteAddr());
    }
    @PostMapping("/forgot-password") @ResponseStatus(HttpStatus.NO_CONTENT)
    void forgotPassword(@Valid @RequestBody ForgotRequest body, HttpServletRequest request) { auth.sendResetCode(body.email(), request.getRemoteAddr()); }
    @PostMapping("/reset-password")
    AuthResponse resetPassword(@Valid @RequestBody ResetRequest body) { return jwt.signIn(auth.resetPassword(body.email(), body.code(), body.password())); }

    record RegisterRequest(@NotBlank(message = "Enter your name") @Size(max = 120, message = "Name is too long") String name,
                           @Email(message = "Enter a valid email") @NotBlank(message = "Enter your email") String email,
                           @NotBlank(message = "Enter a password") @Size(min = 8, message = "Password must be at least 8 characters") String password) { }
    record LoginRequest(@Email(message = "Enter a valid email") @NotBlank(message = "Enter your email") String email, @NotBlank(message = "Enter your password") String password) { }
    record VerifyRequest(@Email @NotBlank String email, @NotBlank String password, @NotBlank(message = "Enter the code from your email") String code) { }
    record ForgotRequest(@Email(message = "Enter a valid email") @NotBlank(message = "Enter your email") String email) { }
    record ResetRequest(@Email @NotBlank String email, @NotBlank(message = "Enter the code from your email") String code,
                        @NotBlank(message = "Enter a password") @Size(min = 8, message = "Password must be at least 8 characters") String password) { }
    record VerificationRequired(String email, boolean verificationRequired) { }
}
