package com.amber.splitsmart.auth;

public class EmailNotVerifiedException extends RuntimeException {
    public EmailNotVerifiedException() { super("Verify your email to finish signing in"); }
}
