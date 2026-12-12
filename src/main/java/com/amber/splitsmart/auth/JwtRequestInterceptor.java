package com.amber.splitsmart.auth;

import com.amber.splitsmart.common.ApiErrors;
import com.amber.splitsmart.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/** Small, explicit JWT guard without a Spring Security filter chain. */
@Component
public class JwtRequestInterceptor implements HandlerInterceptor {
    private final JwtService jwt;
    private final UserRepository users;

    JwtRequestInterceptor(JwtService jwt, UserRepository users) {
        this.jwt = jwt;
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // Browsers send CORS preflight checks without a token; they never reach a controller.
        if (CorsUtils.isPreFlightRequest(request)) return true;
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return ApiErrors.reject(response, HttpServletResponse.SC_UNAUTHORIZED, "A bearer token is required");
        }
        try {
            var session = jwt.parse(header.substring(7));
            var user = users.findById(session.userId()).orElse(null);
            if (user == null) {
                return ApiErrors.reject(response, HttpServletResponse.SC_UNAUTHORIZED, "User no longer exists");
            }
            if (user.getSessionVersion() != session.version()) {
                return ApiErrors.reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Please sign in again");
            }
            request.setAttribute("currentUser", user);
            return true;
        } catch (RuntimeException exception) {
            return ApiErrors.reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired token");
        }
    }
}
