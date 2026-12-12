package com.amber.splitsmart.user;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Limit;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/users")
public class UserController {
    private final UserRepository users;
    UserController(UserRepository users) { this.users = users; }

    /** Finds people you already share a group with; anyone else only by their full email address. */
    @GetMapping("/search")
    List<UserSummary> search(@RequestAttribute("currentUser") AppUser currentUser, @RequestParam String q) {
        String term = q.trim().toLowerCase(Locale.ROOT);
        if (term.length() < 2) return List.of();
        Map<Long, AppUser> found = new LinkedHashMap<>();
        users.findByEmail(term).filter(AppUser::isEmailVerified).ifPresent(user -> found.put(user.getId(), user));
        users.searchPeopleInSharedGroups(currentUser.getId(), term, Limit.of(8)).forEach(user -> found.put(user.getId(), user));
        return found.values().stream().map(user -> new UserSummary(user.getId(), user.getName(), user.getEmail())).toList();
    }
    public record UserSummary(Long id, String name, String email) { }
}
