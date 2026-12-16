package com.pentefino.processing;

import com.pentefino.ai.AiAuditProvider;
import com.pentefino.audit.AuditEntity;
import com.pentefino.audit.AuditFinding;
import com.pentefino.audit.AuditRepository;
import com.pentefino.audit.FindingRepository;
import com.pentefino.document.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

/**
 * Passos transacionais do processamento em background. O {@link AuditProcessingWorker} chama
 * estes métodos em transações curtas, deixando a chamada (potencialmente lenta) ao provedor de
 * IA fora de qualquer transação de banco.
 */
@Service
public class AuditProcessingService {
    private static final Logger log = LoggerFactory.getLogger(AuditProcessingService.class);

    private final ProcessingJobRepository jobs;
    private final AuditRepository audits;
    private final FindingRepository findings;
    private final DocumentRepository documents;
    private final FindingValidator validator;

    public AuditProcessingService(ProcessingJobRepository jobs, AuditRepository audits, FindingRepository findings,
                                   DocumentRepository documents, FindingValidator validator) {
        this.jobs = jobs; this.audits = audits; this.findings = findings; this.documents = documents; this.validator = validator;
    }

    @Transactional
    public Optional<ProcessingJob> claimNextJob(String workerId) {
        return jobs.claimable(Instant.now()).map(job -> {
            job.running(workerId);
            return jobs.save(job);
        });
    }

    public record AuditContext(String documentStorageKey, int pageCount) {}

    @Transactional
    public AuditContext startProcessing(UUID auditId) {
        // A auditoria é marcada PROCESSING antes de qualquer outra leitura: se o documento tiver
        // sido removido (ex.: usuário excluiu a auditoria entre o enfileiramento e este ponto —
        // caso raro, já que a exclusão apaga o job em cascata, mas outras corridas são possíveis),
        // a falha abaixo ainda encontra a auditoria em um estado do qual fail() é uma transição
        // válida, em vez de lançar uma segunda exceção (transição inválida) dentro do tratamento de erro.
        var audit = audits.findById(auditId).orElseThrow(NoSuchElementException::new);
        audit.startProcessing();
        audits.save(audit);
        var document = documents.findById(audit.getDocumentId()).orElseThrow(NoSuchElementException::new);
        return new AuditContext(document.getStorageKey(), document.getPageCount());
    }

    @Transactional
    public void completeJob(UUID jobId, UUID auditId, AiAuditProvider.AiAuditResult result) {
        var job = jobs.findById(jobId).orElseThrow(NoSuchElementException::new);
        var audit = audits.findById(auditId).orElseThrow(NoSuchElementException::new);
        var document = documents.findById(audit.getDocumentId()).orElseThrow(NoSuchElementException::new);
        var drafts = validator.validate(result.findings(), document.getPageCount());
        for (int i = 0; i < drafts.size(); i++) {
            var draft = drafts.get(i);
            findings.save(new AuditFinding(
                    auditId, draft.category(), draft.severity(), draft.title(), draft.description(),
                    draft.pageStart(), draft.pageEnd(), draft.evidence(), draft.recommendation(),
                    draft.confidence() != null ? draft.confidence() : 0.5,
                    fingerprint(auditId, i, draft.title()), i));
        }
        audit.recordCoverage(result.inputCharsTotal(), result.inputCharsAnalyzed());
        audit.complete(drafts.size(), result.provider(), result.model(), result.providerRequestId(), result.inputTokens(), result.outputTokens());
        audits.save(audit);
        job.succeed();
        jobs.save(job);
    }

    @Transactional
    public void failJob(UUID jobId, UUID auditId, String code, String message) {
        var job = jobs.findById(jobId).orElseThrow(NoSuchElementException::new);
        var audit = audits.findById(auditId).orElseThrow(NoSuchElementException::new);
        audit.fail(code, message);
        audits.save(audit);
        job.fail(code);
        jobs.save(job);
    }

    /**
     * Se a aplicação for reiniciada (deploy, crash) enquanto um job está RUNNING, ele nunca mais
     * seria reclamado por claimable() (que só olha PENDING) e ficaria travado para sempre com a
     * auditoria presa em PROCESSING. Este método roda periodicamente e falha, de forma controlada,
     * qualquer job cujo heartbeat parou de ser atualizado — sem retry automático, coerente com a
     * decisão de não implementar um fluxo de retry agora: o usuário reenvia o documento manualmente.
     */
    @Transactional
    public int reapAbandonedJobs(Duration staleAfter) {
        var threshold = Instant.now().minus(staleAfter);
        List<ProcessingJob> abandoned = jobs.findByStatusAndHeartbeatAtBefore(ProcessingJob.Status.RUNNING, threshold);
        for (var job : abandoned) {
            log.warn("Job {} (auditoria {}) abandonado por worker interrompido; marcando como falho", job.getId(), job.getAuditId());
            job.fail("WORKER_ABANDONED");
            jobs.save(job);
            audits.findById(job.getAuditId()).ifPresent(audit -> {
                if (audit.getStatus() == AuditEntity.Status.PROCESSING) {
                    audit.fail("WORKER_ABANDONED", "Processamento interrompido inesperadamente. Envie o documento novamente.");
                    audits.save(audit);
                }
            });
        }
        return abandoned.size();
    }

    private static String fingerprint(UUID auditId, int index, String title) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            digest.update(auditId.toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) index);
            digest.update(title.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
