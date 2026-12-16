package com.pentefino.audit;

import com.pentefino.auth.AuthService;
import com.pentefino.auth.FakeMailDelivery;
import com.pentefino.auth.UserAccount;
import com.pentefino.document.TestPdfs;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * O cancelamento de uma auditoria pendente é uma corrida contra o worker de processamento:
 * se o poll assíncrono reclamar o job antes do POST de cancelamento, o status já não é mais
 * QUEUED e a resposta correta é 409. Para o teste ser determinístico, o intervalo de poll é
 * alongado o suficiente para o worker nunca rodar durante o método — cobrindo a transição
 * QUEUED -> CANCELLED e a rejeição do cancelamento duplicado sem depender de timing.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.worker.poll-interval-ms=600000")
class AuditCancelTest {

    @Autowired MockMvc mockMvc;
    @Autowired AuthService authService;
    @Autowired FakeMailDelivery mailDelivery;

    private static final String PASSWORD = "Sup3rSecreta!!";

    private String registerVerifiedUser() {
        var email = "user-" + UUID.randomUUID() + "@example.com";
        authService.register(email, PASSWORD);
        authService.verify(mailDelivery.lastVerificationToken(email));
        return UserAccount.normalize(email);
    }

    private MockMultipartFile pdfPart(byte[] bytes) {
        return new MockMultipartFile("file", "documento.pdf", "application/pdf", bytes);
    }

    private String extractId(String jsonBody) {
        var matcher = java.util.regex.Pattern.compile("\"id\":\"([^\"]+)\"").matcher(jsonBody);
        if (!matcher.find()) throw new IllegalStateException("id não encontrado em: " + jsonBody);
        return matcher.group(1);
    }

    @Test
    void cancelStopsQueuedAuditFromBeingProcessed() throws Exception {
        var email = registerVerifiedUser();
        var response = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(user(email)).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var auditId = extractId(response);

        mockMvc.perform(post("/api/v1/audits/{id}/cancel", auditId).with(user(email)).with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/audits/{id}/status", auditId).with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(post("/api/v1/audits/{id}/cancel", auditId).with(user(email)).with(csrf()))
                .andExpect(status().isConflict());
    }
}
