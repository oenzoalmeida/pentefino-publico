package com.pentefino.auth;

import jakarta.mail.internet.InternetAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
public class SmtpMailDelivery implements MailDelivery {
    private static final Logger log = LoggerFactory.getLogger(SmtpMailDelivery.class);
    /** Remetente usado quando MAIL_FROM está ausente OU vazio (env presente mas sem valor
     *  resolve para "" e derrubaria o envio com AddressException no setFrom). */
    static final String DEFAULT_FROM = "no-reply@localhost";

    private final JavaMailSender sender;
    private final String publicUrl;
    private final String from;

    public SmtpMailDelivery(JavaMailSender sender, @Value("${app.public-url}") String publicUrl,
                            @Value("${app.mail-from:}") String from,
                            @Value("${spring.mail.host:}") String smtpHost) {
        this.sender = sender;
        this.publicUrl = publicUrl;
        this.from = (from == null || from.isBlank()) ? DEFAULT_FROM : from.trim();
        try {
            new InternetAddress(this.from, true);
        } catch (Exception e) {
            // Configuração definitivamente errada: falhar no boot (visível na validação do deploy)
            // em vez de derrubar cadastro/recuperação em runtime. Nunca logar o valor.
            throw new IllegalStateException("app.mail-from (MAIL_FROM) não é um endereço válido", e);
        }
        if (this.from.equals(DEFAULT_FROM) && (from == null || from.isBlank())) {
            log.warn("MAIL_FROM não definido ou vazio: usando remetente padrão. Configure MAIL_FROM com o remetente verificado do provedor SMTP.");
        }
        if (smtpHost == null || smtpHost.isBlank()) {
            log.warn("SMTP_HOST não configurado: envios de e-mail (verificação de conta e recuperação de senha) falharão até a configuração.");
        }
    }

    public void sendVerification(String email, String token) { send(email, "Confirme seu e-mail", publicUrl + "/confirmar-email?token=" + token); }
    public void sendPasswordReset(String email, String token) { send(email, "Redefina sua senha", publicUrl + "/redefinir-senha?token=" + token); }
    private void send(String email, String subject, String body) {
        var message = new SimpleMailMessage(); message.setFrom(from); message.setTo(email); message.setSubject(subject); message.setText(body); sender.send(message);
    }
}
