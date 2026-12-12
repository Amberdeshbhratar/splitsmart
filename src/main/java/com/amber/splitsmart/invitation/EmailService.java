package com.amber.splitsmart.invitation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Sends email through the configured provider; "console" prints it for local development. */
@Service
public class EmailService {
    private final ResendEmailService resend; private final GmailEmailService gmail; private final String provider; private final String from;
    EmailService(ResendEmailService resend, GmailEmailService gmail, @Value("${app.mail.provider:console}") String provider, @Value("${app.mail.from:}") String from) {
        this.resend = resend; this.gmail = gmail; this.provider = provider; this.from = from;
    }
    public void send(String to, String subject, String text) {
        if ("resend".equalsIgnoreCase(provider)) resend.send(to, subject, text);
        else if ("gmail".equalsIgnoreCase(provider)) gmail.send(from, to, subject, text);
        else System.out.println("[DEV EMAIL] To=" + to + " | " + subject + " | " + text);
    }
}
