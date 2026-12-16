package com.pentefino.processing;

import com.pentefino.ai.AiAuditProvider.FindingDraft;
import com.pentefino.ai.AiProviderException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * A resposta do provedor de IA nunca é persistida cegamente. Este componente valida e normaliza
 * cada finding antes de virar uma linha em audit_findings:
 * - severidade e categoria já são type-safe (enums) desde o adapter — um valor fora do conjunto
 *   permitido nunca chega até aqui;
 * - página é limitada ao intervalo real do documento;
 * - textos são truncados para caber nas colunas do banco, em vez de deixar o INSERT falhar;
 * - confiança é limitada a [0,1];
 * - achados sem título ou recomendação são descartados individualmente (não derrubam a auditoria);
 * - a quantidade de achados é limitada a {@link #MAX_FINDINGS} como proteção contra uma resposta
 *   patológica (loop de repetição, etc.).
 * Uma resposta estruturalmente inutilizável (lista nula) falha de forma controlada com
 * {@code AI_RESPONSE_INVALID}, em vez de deixar uma exceção de SQL genérica derrubar o worker.
 */
@Component
public class FindingValidator {
    static final int MAX_FINDINGS = 100;
    static final int MAX_TITLE_LENGTH = 200;
    static final int MAX_TEXT_LENGTH = 2000;

    public List<FindingDraft> validate(List<FindingDraft> drafts, int documentPageCount) {
        if (drafts == null) {
            throw new AiProviderException("AI_RESPONSE_INVALID", "Resposta do provedor de IA não contém uma lista de findings");
        }
        var result = new ArrayList<FindingDraft>();
        for (var draft : drafts) {
            if (result.size() >= MAX_FINDINGS) break;
            if (draft == null) continue;
            if (isBlank(draft.title()) || draft.recommendation() == null) continue;

            result.add(new FindingDraft(
                    draft.category(),
                    draft.severity(),
                    truncate(draft.title(), MAX_TITLE_LENGTH),
                    truncate(draft.description(), MAX_TEXT_LENGTH),
                    clampPage(draft.pageStart(), documentPageCount),
                    clampPage(draft.pageEnd(), documentPageCount),
                    truncate(draft.evidence(), MAX_TEXT_LENGTH),
                    truncate(draft.recommendation(), MAX_TEXT_LENGTH),
                    clampConfidence(draft.confidence())
            ));
        }
        return result;
    }

    private Integer clampPage(Integer page, int documentPageCount) {
        if (page == null) return null;
        var upperBound = Math.max(documentPageCount, 1);
        if (page < 1) return 1;
        return Math.min(page, upperBound);
    }

    private Double clampConfidence(Double confidence) {
        if (confidence == null || confidence.isNaN()) return null;
        return Math.max(0.0, Math.min(1.0, confidence));
    }

    private String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() > max ? text.substring(0, max) : text;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
