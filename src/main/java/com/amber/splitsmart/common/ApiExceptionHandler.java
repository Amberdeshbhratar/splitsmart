package com.amber.splitsmart.common;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> badRequest(IllegalArgumentException error) { return Map.of("message", error.getMessage()); }

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalid(org.springframework.web.bind.MethodArgumentNotValidException error) {
        var field = error.getBindingResult().getFieldError();
        return Map.of("message", field == null || field.getDefaultMessage() == null ? "Check the form and try again" : field.getDefaultMessage());
    }
    @ExceptionHandler(com.amber.splitsmart.auth.EmailNotVerifiedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    Map<String, String> unverified(com.amber.splitsmart.auth.EmailNotVerifiedException error) { return Map.of("message", error.getMessage(), "code", "EMAIL_NOT_VERIFIED"); }
    @ExceptionHandler(com.amber.splitsmart.auth.TooManyAttemptsException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    Map<String, String> tooMany(com.amber.splitsmart.auth.TooManyAttemptsException error) { return Map.of("message", error.getMessage()); }
    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> conflict(IllegalStateException error) { return Map.of("message", error.getMessage()); }
}
