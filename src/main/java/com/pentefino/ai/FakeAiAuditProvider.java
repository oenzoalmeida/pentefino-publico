package com.pentefino.ai;

import com.pentefino.audit.AuditFinding;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Provedor determinístico usado apenas no profile "test", para não depender de uma
 * chamada real (e paga) à IA nos testes automatizados.
 * Se o texto do documento contiver o marcador {@link #FAILURE_MARKER}, simula uma falha
 * do provedor — usado pelos testes do cenário "falha do provider".
 */
@Component
@Profile("test")
public class FakeAiAuditProvider implements AiAuditProvider {

    public static final String FAILURE_MARKER = "TRIGGER_AI_FAILURE";

    @Override
    public AiAuditResult analyze(AiAuditRequest request) {
        if (request.documentText() != null && request.documentText().contains(FAILURE_MARKER)) {
            throw new AiProviderException("AI_REQUEST_FAILED", "Falha simulada do provedor de IA");
        }
        var finding = new FindingDraft(
                AuditFinding.Category.INCONSISTENCY,
                AuditFinding.Severity.MEDIUM,
                "Achado de teste",
                "Descrição gerada pelo provedor fake para fins de teste.",
                1, 1,
                "trecho de evidência",
                "Revisar manualmente.",
                0.9
        );
        int total = request.documentText() == null ? 0 : request.documentText().length();
        return new AiAuditResult("fake", "fake-model-1", "fake-request-id", 10, 5, List.of(finding), total, total);
    }
}
