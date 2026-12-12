package com.amber.splitsmart.auth;

public record AuthResponse(String accessToken, Long userId, String name, String email) { }
