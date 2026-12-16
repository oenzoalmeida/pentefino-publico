package com.pentefino.ai;

import com.pentefino.audit.AuditFinding;

import java.util.List;

/**
 * Abstração de provedor de IA. O domínio não depende de um provedor específico:
 * {@link com.pentefino.processing.AuditProcessingService} conhece apenas esta interface.
 * Novos provedores (ex.: outro modelo, ou um pipeline local) implementam esta interface
 * sem exigir mudanças no restante da aplicação.
 */
public interface AiAuditProvider {

    AiAuditResult analyze(AiAuditRequest request);

    record AiAuditRequest(String documentText, int pageCount) {}

    record AiAuditResult(
            String provider,
            String model,
            String providerRequestId,
            int inputTokens,
            int outputTokens,
            List<FindingDraft> findings,
            int inputCharsTotal,
            int inputCharsAnalyzed
    ) {}

    record FindingDraft(
            AuditFinding.Category category,
            AuditFinding.Severity severity,
            String title,
            String description,
            Integer pageStart,
            Integer pageEnd,
            String evidence,
            String recommendation,
            Double confidence
    ) {}
}
