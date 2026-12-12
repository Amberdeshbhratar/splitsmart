package com.amber.splitsmart.account;

import com.amber.splitsmart.auth.AuthResponse;
import com.amber.splitsmart.auth.JwtService;
import com.amber.splitsmart.user.AppUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/account")
public class AccountController {
    private final AccountService service; private final JwtService jwt;
    AccountController(AccountService service, JwtService jwt) { this.service = service; this.jwt = jwt; }

    @PutMapping
    Profile rename(@RequestAttribute("currentUser") AppUser user, @Valid @RequestBody ProfileRequest body) {
        AppUser saved = service.rename(user.getId(), body.name());
        return new Profile(saved.getId(), saved.getName(), saved.getEmail());
    }
    /** Signs out every other device and returns a new token for this one. */
    @PutMapping("/password")
    AuthResponse changePassword(@RequestAttribute("currentUser") AppUser user, @Valid @RequestBody PasswordRequest body) {
        return jwt.signIn(service.changePassword(user.getId(), body.currentPassword(), body.newPassword()));
    }
    /** A POST because some proxies drop the body of a DELETE, and the password must not go in the URL. */
    @PostMapping("/delete") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestAttribute("currentUser") AppUser user, @Valid @RequestBody DeleteRequest body) { service.delete(user.getId(), body.password()); }

    record Profile(Long userId, String name, String email) { }
    record ProfileRequest(@NotBlank(message = "Enter your name") @Size(max = 120, message = "Name is too long") String name) { }
    record PasswordRequest(@NotBlank(message = "Enter your current password") String currentPassword,
                           @NotBlank(message = "Enter a new password") @Size(min = 8, message = "Password must be at least 8 characters") String newPassword) { }
    record DeleteRequest(@NotBlank(message = "Enter your password") String password) { }
}
