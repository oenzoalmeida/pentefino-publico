package com.pentefino.processing;

import com.pentefino.ai.AiAuditProvider;
import com.pentefino.ai.AiProviderException;
import com.pentefino.document.DocumentStorage;
import com.pentefino.document.PdfInspector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * Poller simples dentro da própria aplicação Spring Boot (sem Kafka/RabbitMQ). A cada tick,
 * reivindica no máximo um job pendente (via SELECT ... FOR UPDATE SKIP LOCKED) e processa
 * a auditoria correspondente. Estruturado para evoluir: trocar este poller por um consumidor
 * de fila externa não exigiria mudanças em {@link AuditProcessingService} nem no domínio.
 */
@Component
public class AuditProcessingWorker {
    private static final Logger log = LoggerFactory.getLogger(AuditProcessingWorker.class);
    private final String workerId = "worker-" + UUID.randomUUID();

    private final AuditProcessingService service;
    private final DocumentStorage storage;
    private final PdfInspector inspector;
    private final AiAuditProvider provider;
    private final ProcessingMetrics metrics;
    private final Duration staleAfter;
    private final int maxProviderAttempts;
    private final Duration retryBackoff;

    public AuditProcessingWorker(AuditProcessingService service, DocumentStorage storage, PdfInspector inspector, AiAuditProvider provider,
                                  ProcessingMetrics metrics,
                                  @Value("${app.worker.stale-after-seconds:900}") long staleAfterSeconds,
                                  @Value("${app.ai.retry.max-attempts:3}") int maxProviderAttempts,
                                  @Value("${app.ai.retry.backoff-ms:1000}") long retryBackoffMs) {
        this.service = service; this.storage = storage; this.inspector = inspector; this.provider = provider;
        this.metrics = metrics;
        this.staleAfter = Duration.ofSeconds(staleAfterSeconds);
        this.maxProviderAttempts = Math.max(1, maxProviderAttempts);
        this.retryBackoff = Duration.ofMillis(Math.max(0, retryBackoffMs));
    }

    @Scheduled(fixedDelayString = "${app.worker.poll-interval-ms:2000}")
    public void pollAndProcess() {
        service.claimNextJob(workerId).ifPresent(this::process);
    }

    @Scheduled(fixedDelayString = "${app.worker.stale-check-interval-ms:60000}")
    public void reapAbandonedJobs() {
        metrics.recordAbandoned(service.reapAbandonedJobs(staleAfter));
    }

    private void process(ProcessingJob job) {
        var auditId = job.getAuditId();
        var startedAt = System.nanoTime();
        try {
            var context = service.startProcessing(auditId);
            String text;
            try (var in = storage.open(context.documentStorageKey())) {
                text = inspector.extractText(in);
            }
            var result = analyzeWithRetry(new AiAuditProvider.AiAuditRequest(text, context.pageCount()));
            service.completeJob(job.getId(), auditId, result);
            metrics.recordCompleted(startedAt);
        } catch (Exception e) {
            log.warn("Falha ao processar auditoria {}", auditId, e);
            var code = e instanceof AiProviderException ape ? ape.getCode() : "PROCESSING_ERROR";
            try {
                service.failJob(job.getId(), auditId, code, e.getMessage());
                metrics.recordFailed(code, startedAt);
            } catch (Exception cleanupFailure) {
                // A auditoria (ou o job) pode ter sido excluída pelo próprio usuário enquanto o
                // processamento estava em andamento — a exclusão já removeu essas linhas em
                // cascata, então não há nada para marcar como FAILED. Não é uma falha real.
                log.info("Auditoria {} ou job {} não existem mais (provavelmente excluídos durante o processamento)", auditId, job.getId());
            }
        }
    }

    private AiAuditProvider.AiAuditResult analyzeWithRetry(AiAuditProvider.AiAuditRequest request) {
                for (int attempt = 1; attempt <= maxProviderAttempts; attempt++) {
                    try {
                        return provider.analyze(request);
                    } catch (AiProviderException e) {
                        boolean retryable = e.getCode().equals("AI_TIMEOUT")
                                || e.getCode().equals("AI_RATE_LIMITED")
                                || e.getCode().equals("AI_SERVER_ERROR");
                        if (!retryable || attempt == maxProviderAttempts) {
                            throw e;
                        }
                        try {
                            Thread.sleep(retryBackoff.toMillis() * attempt);
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                            throw new AiProviderException("AI_TIMEOUT", "Processamento interrompido durante a espera para nova tentativa");
                        }
                    }
                }
                throw new IllegalStateException("Nenhuma tentativa de IA foi executada");
        }
}
