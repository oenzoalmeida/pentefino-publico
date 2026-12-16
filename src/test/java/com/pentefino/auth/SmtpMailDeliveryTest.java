package com.pentefino.auth;

import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SmtpMailDeliveryTest {

    private final JavaMailSender sender = mock(JavaMailSender.class);

    private SimpleMailMessage sendWithFrom(String configuredFrom) {
        var delivery = new SmtpMailDelivery(sender, "http://localhost:8080", configuredFrom, "smtp.exemplo.com");
        delivery.sendVerification("destino@example.com", "tok");
        var captor = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(captor.capture());
        return captor.getValue();
    }

    @Test
    void blankFromFallsBackToDefault() {
        // Env presente mas vazia (o caso da produção) não pode chegar ao setFrom.
        assertThat(sendWithFrom("").getFrom()).isEqualTo(SmtpMailDelivery.DEFAULT_FROM);
    }

    @Test
    void whitespaceFromFallsBackToDefault() {
        assertThat(sendWithFrom("   ").getFrom()).isEqualTo(SmtpMailDelivery.DEFAULT_FROM);
    }

    @Test
    void validFromIsPreserved() {
        assertThat(sendWithFrom("no-reply@pentefino.app").getFrom()).isEqualTo("no-reply@pentefino.app");
    }

    @Test
    void invalidFromFailsFastAtBoot() {
        // Config definitivamente inválida deve derrubar o boot (visível no deploy), não o cadastro em runtime.
        assertThatThrownBy(() -> new SmtpMailDelivery(sender, "http://localhost:8080", "Pentefino no-reply@x", "smtp.exemplo.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MAIL_FROM");
        verify(sender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void passwordResetUsesSameSafePath() {
        var delivery = new SmtpMailDelivery(sender, "http://localhost:8080", null, "smtp.exemplo.com");
        delivery.sendPasswordReset("destino@example.com", "tok");
        var captor = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(captor.capture());
        assertThat(captor.getValue().getFrom()).isEqualTo(SmtpMailDelivery.DEFAULT_FROM);
        assertThat(captor.getValue().getTo()).containsExactly("destino@example.com");
    }

    @Test
    void blankSmtpHostOnlyWarns() {
        // Sem SMTP_HOST o app segue no ar (demais funcionalidades); o envio falha de forma explícita no log.
        var delivery = new SmtpMailDelivery(sender, "http://localhost:8080", "no-reply@pentefino.app", "");
        assertThat(delivery).isNotNull();
    }
}
