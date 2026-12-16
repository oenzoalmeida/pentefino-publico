package com.pentefino.auth;

public interface MailDelivery {
    void sendVerification(String email, String token);
    void sendPasswordReset(String email, String token);
}
