package com.amber.splitsmart.common;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Writes the same {"message": ...} body as ApiExceptionHandler from interceptors, which run before controllers. */
public final class ApiErrors {
    private ApiErrors() { }

    /** The message must be a fixed string without characters that need JSON escaping. */
    public static boolean reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
        return false;
    }
}
