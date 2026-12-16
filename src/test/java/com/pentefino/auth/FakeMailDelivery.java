package com.pentefino.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Substitui o envio real de e-mail nos testes: guarda o último token emitido por endereço,
 * para que os testes possam completar o fluxo de verificação/reset sem SMTP real.
 */
@Component
@Profile("test")
public class FakeMailDelivery implements MailDelivery {
    private final ConcurrentHashMap<String, String> verificationTokens = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> resetTokens = new ConcurrentHashMap<>();

    @Override public void sendVerification(String email, String token) { verificationTokens.put(email, token); }
    @Override public void sendPasswordReset(String email, String token) { resetTokens.put(email, token); }

    public String lastVerificationToken(String email) { return verificationTokens.get(email); }
    public String lastPasswordResetToken(String email) { return resetTokens.get(email); }
}
