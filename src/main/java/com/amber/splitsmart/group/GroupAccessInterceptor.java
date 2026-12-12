package com.amber.splitsmart.group;

import com.amber.splitsmart.common.ApiErrors;
import com.amber.splitsmart.user.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Only members may use /api/groups/{groupId}/**, and archived groups are read-only.
 * Applied to the whole path so new group endpoints are protected by default.
 * Outsiders get the same 404 as a missing group, so group IDs cannot be probed.
 */
@Component
public class GroupAccessInterceptor implements HandlerInterceptor {
    private static final Set<String> ALLOWED_WHEN_ARCHIVED = Set.of("/api/groups/{groupId}/archive", "/api/groups/{groupId}/admin", "/api/groups/{groupId}/leave");
    private final GroupRepository groups;
    GroupAccessInterceptor(GroupRepository groups) { this.groups = groups; }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // Browsers send CORS preflight checks without a token; they never reach a controller.
        if (CorsUtils.isPreFlightRequest(request)) return true;
        if (!(request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables)
            || !(variables.get("groupId") instanceof String rawId)) return true;
        AppUser user = (AppUser) request.getAttribute("currentUser");
        Long groupId = parse(rawId);
        if (user == null || groupId == null || !groups.existsByIdAndMembers_Id(groupId, user.getId()))
            return ApiErrors.reject(response, HttpServletResponse.SC_NOT_FOUND, "Group not found");
        boolean reading = "GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod());
        String pattern = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        if (!reading && !ALLOWED_WHEN_ARCHIVED.contains(pattern) && groups.existsByIdAndArchivedTrue(groupId))
            return ApiErrors.reject(response, HttpServletResponse.SC_CONFLICT, "This group is archived. The admin can restore it to make changes.");
        return true;
    }
    private static Long parse(String id) {
        try { return Long.valueOf(id); } catch (NumberFormatException notAnId) { return null; }
    }
}
