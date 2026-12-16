package com.pentefino.audit;

import com.pentefino.auth.AuthService;
import com.pentefino.auth.FakeMailDelivery;
import com.pentefino.auth.UserAccount;
import com.pentefino.document.TestPdfs;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Cobre o fluxo completo do MVP de auditoria: upload -> validação -> persistência -> job em
 * background -> provider de IA (fake, sem chamada real) -> findings -> consulta -> exclusão,
 * além dos casos de autenticação, verificação de e-mail e ownership.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditFlowTest {

    @Autowired MockMvc mockMvc;
    @Autowired AuthService authService;
    @Autowired FakeMailDelivery mailDelivery;
    @Autowired AuditRepository auditRepository;

    private static final String PASSWORD = "Sup3rSecreta!!";

    private String uniqueEmail() { return "user-" + UUID.randomUUID() + "@example.com"; }

    private String registerVerifiedUser() {
        var email = uniqueEmail();
        authService.register(email, PASSWORD);
        authService.verify(mailDelivery.lastVerificationToken(email));
        return UserAccount.normalize(email);
    }

    private String registerUnverifiedUser() {
        var email = uniqueEmail();
        authService.register(email, PASSWORD);
        return UserAccount.normalize(email);
    }

    private MockMultipartFile pdfPart(byte[] bytes) {
        return new MockMultipartFile("file", "documento.pdf", "application/pdf", bytes);
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/audits")).andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unverifiedUserCannotUpload() throws Exception {
        var email = registerUnverifiedUser();
        mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(user(email)).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
    }

    @Test
    void invalidPdfIsRejected() throws Exception {
        var email = registerVerifiedUser();
        var notAPdf = new MockMultipartFile("file", "fake.pdf", "application/pdf", "isto não é um pdf".getBytes());
        mockMvc.perform(multipart("/api/v1/audits").file(notAPdf).with(user(email)).with(csrf()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void pdfWithInvalidExtensionIsRejected() throws Exception {
        var email = registerVerifiedUser();
        var file = new MockMultipartFile("file", "documento.txt", "application/pdf", TestPdfs.valid());
        mockMvc.perform(multipart("/api/v1/audits").file(file).with(user(email)).with(csrf()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString(".pdf")));
    }

    @Test
    void corruptPdfHasActionableValidationError() throws Exception {
        var email = registerVerifiedUser();
        var file = pdfPart("%PDF-1.7\ncorrupted data".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        mockMvc.perform(multipart("/api/v1/audits").file(file).with(user(email)).with(csrf()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("corrompido")));
    }

    @Test
    void fileAboveSizeLimitIsRejectedBeforeProcessing() throws Exception {
        // O limite de tamanho do multipart do servlet container (spring.servlet.multipart.max-file-size)
        // não é exercitado pelo MockMvc (que não passa pelo parser real do container), mas o
        // PdfInspector aplica a mesma regra de negócio (20 MB) antes de qualquer persistência,
        // então o efeito observável é o mesmo: rejeição antes de criar documento/auditoria/job.
        var email = registerVerifiedUser();
        var oversized = new MockMultipartFile("file", "grande.pdf", "application/pdf", new byte[21 * 1024 * 1024]);
        mockMvc.perform(multipart("/api/v1/audits").file(oversized).with(user(email)).with(csrf()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("20 MB")));
    }

    @Test
    void creatingAuditQueuesItForBackgroundProcessing() throws Exception {
        var email = registerVerifiedUser();
        mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(user(email)).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.id").isNotEmpty());
    }

    @Test
    void successfulProcessingProducesFindingsFromFakeProvider() throws Exception {
        var email = registerVerifiedUser();
        var response = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(user(email)).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var auditId = extractId(response);

        awaitStatus(auditId, "COMPLETED");

        mockMvc.perform(get("/api/v1/audits/{id}/findings", auditId).with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Achado de teste"))
                .andExpect(jsonPath("$[0].severity").value("MEDIUM"));

        mockMvc.perform(get("/api/v1/audits/{id}", auditId).with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.findingCount").value(1));
    }

    @Test
    void providerFailureMarksAuditAsFailed() throws Exception {
        var email = registerVerifiedUser();
        var response = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.triggeringAiFailure())).with(user(email)).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var auditId = extractId(response);

        awaitStatus(auditId, "FAILED");

        mockMvc.perform(get("/api/v1/audits/{id}/status", auditId).with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureCode").value("AI_REQUEST_FAILED"));
    }

    @Test
    void userCannotAccessAnotherUsersAudit() throws Exception {
        var owner = registerVerifiedUser();
        var intruder = registerVerifiedUser();
        var response = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(user(owner)).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var auditId = extractId(response);

        mockMvc.perform(get("/api/v1/audits/{id}", auditId).with(user(intruder)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/audits/{id}/findings", auditId).with(user(intruder)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/audits/{id}", auditId).with(user(intruder)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void listReturnsOnlyOwnAudits() throws Exception {
        var email = registerVerifiedUser();
        mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(user(email)).with(csrf()))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/audits").with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", org.hamcrest.Matchers.not(org.hamcrest.Matchers.empty())))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.totalPages").isNumber());
    }

    @Test
    void listRejectsInvalidPagination() throws Exception {
        var email = registerVerifiedUser();

        mockMvc.perform(get("/api/v1/audits?page=-1").with(user(email)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(get("/api/v1/audits?size=0").with(user(email)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void deletingAuditRemovesItAndItsFindings() throws Exception {
        var email = registerVerifiedUser();
        var response = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(user(email)).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var auditId = extractId(response);

        awaitStatus(auditId, "COMPLETED");

        mockMvc.perform(delete("/api/v1/audits/{id}", auditId).with(user(email)).with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/audits/{id}", auditId).with(user(email)))
                .andExpect(status().isNotFound());
    }

    @Test
    void csrfIsRequiredForMutatingRequests() throws Exception {
        var email = registerVerifiedUser();
        // Sem .with(csrf()): o CsrfFilter do Spring Security deve barrar antes de chegar ao controller.
        mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid())).with(user(email)))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutInvalidatesTheSessionForSubsequentRequests() throws Exception {
        var email = uniqueEmail();
        authService.register(email, PASSWORD);
        authService.verify(mailDelivery.lastVerificationToken(email));

        var loginResult = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        // A aplicação usa spring-session-jdbc: a sessão é rastreada pelo cookie "SESSION" que a
        // resposta devolve, não pelo objeto HttpSession bruto da requisição — exatamente como um
        // navegador de verdade veria.
        var sessionCookie = loginResult.getResponse().getCookie("SESSION");
        assertThat(sessionCookie).isNotNull();

        mockMvc.perform(get("/api/v1/audits").cookie(sessionCookie)).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/logout").cookie(sessionCookie).with(csrf()))
                .andExpect(status().isNoContent());

        // Sessão expirada/invalidada: o mesmo cookie não deve mais autenticar o usuário.
        mockMvc.perform(get("/api/v1/audits").cookie(sessionCookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void pdfAbovePageLimitIsRejected() throws Exception {
        var email = registerVerifiedUser();
        var tooManyPages = pdfPart(TestPdfs.withPageCount(201));
        mockMvc.perform(multipart("/api/v1/audits").file(tooManyPages).with(user(email)).with(csrf()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("páginas")));
    }

    @Test
    void maliciousFilenameDoesNotBreakUpload() throws Exception {
        var email = registerVerifiedUser();
        var malicious = new MockMultipartFile("file", "../../../etc/passwd.pdf", "application/pdf", TestPdfs.valid());
        // O nome nunca vira caminho de arquivo (chave de armazenamento é sempre gerada pelo
        // servidor); aqui confirmamos apenas que um nome hostil não derruba o upload.
        // A normalização em si é coberta por unidade em AuditServiceFilenameTest.
        mockMvc.perform(multipart("/api/v1/audits").file(malicious).with(user(email)).with(csrf()))
                .andExpect(status().isCreated());
    }

    @Test
    void repeatingTheSameIdempotencyKeyDoesNotDuplicateTheAudit() throws Exception {
        var email = registerVerifiedUser();
        var key = UUID.randomUUID().toString();

        var first = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid()))
                        .header("Idempotency-Key", key).with(user(email)).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var second = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid()))
                        .header("Idempotency-Key", key).with(user(email)).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertThat(extractId(first)).isEqualTo(extractId(second));
        mockMvc.perform(get("/api/v1/audits").with(user(email)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void sameIdempotencyKeyIsScopedPerUser() throws Exception {
        var key = UUID.randomUUID().toString();
        var userA = registerVerifiedUser();
        var userB = registerVerifiedUser();

        var a = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid()))
                        .header("Idempotency-Key", key).with(user(userA)).with(csrf()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var b = mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid()))
                        .header("Idempotency-Key", key).with(user(userB)).with(csrf()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        assertThat(extractId(a)).isNotEqualTo(extractId(b));
    }

    @Test
    void malformedIdempotencyKeyIsRejected() throws Exception {
        var email = registerVerifiedUser();
        mockMvc.perform(multipart("/api/v1/audits").file(pdfPart(TestPdfs.valid()))
                        .header("Idempotency-Key", "not-a-uuid").with(user(email)).with(csrf()))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void resendVerificationIssuesVerificationRatherThanPasswordResetToken() throws Exception {
        var email = uniqueEmail();
        authService.register(email, PASSWORD);
        var firstToken = mailDelivery.lastVerificationToken(email);
        mockMvc.perform(post("/api/v1/auth/email-verification/resend").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted());
        assertThat(mailDelivery.lastVerificationToken(email)).isNotEqualTo(firstToken);
        assertThat(mailDelivery.lastPasswordResetToken(email)).isNull();
    }

    @Test
    void passwordCanBeResetThroughThePublishedContract() throws Exception {
        var email = uniqueEmail();
        authService.register(email, PASSWORD);
        authService.verify(mailDelivery.lastVerificationToken(email));
        var loginResult = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        var oldSession = loginResult.getResponse().getCookie("SESSION");
        assertThat(oldSession).isNotNull();
        mockMvc.perform(post("/api/v1/auth/password/forgot").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted());
        var newPassword = "NovaSenhaSegura!!";
        mockMvc.perform(post("/api/v1/auth/password/reset").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + mailDelivery.lastPasswordResetToken(email)
                                + "\",\"newPassword\":\"" + newPassword + "\",\"passwordConfirmation\":\"" + newPassword + "\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/audits").cookie(oldSession))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + newPassword + "\"}"))
                .andExpect(status().isOk());
    }

    private String extractId(String jsonBody) {
        var matcher = java.util.regex.Pattern.compile("\"id\":\"([^\"]+)\"").matcher(jsonBody);
        if (!matcher.find()) throw new IllegalStateException("id não encontrado em: " + jsonBody);
        return matcher.group(1);
    }

    private void awaitStatus(String auditId, String expected) throws InterruptedException {
        var deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            var status = auditRepository.findById(UUID.fromString(auditId)).map(a -> a.getStatus().name()).orElse(null);
            if (expected.equals(status)) return;
            Thread.sleep(100);
        }
        throw new AssertionError("Auditoria " + auditId + " não atingiu o status " + expected + " a tempo");
    }
}
