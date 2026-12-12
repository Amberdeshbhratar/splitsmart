package com.amber.splitsmart.group;

import com.amber.splitsmart.common.ApiErrors;
import com.amber.splitsmart.user.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Only members may use /api/groups/{groupId}/**. Applied to the whole path so new group endpoints are protected by default.
 * Outsiders get the same 404 as a missing group, so group IDs cannot be probed.
 */
@Component
public class GroupAccessInterceptor implements HandlerInterceptor {
    private final GroupRepository groups;
    GroupAccessInterceptor(GroupRepository groups) { this.groups = groups; }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // Browsers send CORS preflight checks without a token; they never reach a controller.
        if (CorsUtils.isPreFlightRequest(request)) return true;
        if (!(request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables)
            || !(variables.get("groupId") instanceof String groupId)) return true;
        AppUser user = (AppUser) request.getAttribute("currentUser");
        try {
            if (user != null && groups.existsByIdAndMembers_Id(Long.valueOf(groupId), user.getId())) return true;
        } catch (NumberFormatException ignored) {
            // Not a valid ID, so there is no such group.
        }
        return ApiErrors.reject(response, HttpServletResponse.SC_NOT_FOUND, "Group not found");
    }
}
