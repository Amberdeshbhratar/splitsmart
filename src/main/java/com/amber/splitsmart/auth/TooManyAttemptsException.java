package com.amber.splitsmart.auth;

public class TooManyAttemptsException extends RuntimeException {
    public TooManyAttemptsException() { super("Too many attempts. Please wait a while and try again."); }
}
