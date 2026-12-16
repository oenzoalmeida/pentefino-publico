package com.pentefino.processing;

import com.pentefino.audit.AuditEntity;
import com.pentefino.audit.AuditRepository;
import com.pentefino.auth.AuthService;
import com.pentefino.auth.FakeMailDelivery;
import com.pentefino.auth.UserAccount;
import com.pentefino.auth.UserRepository;
import com.pentefino.document.DocumentEntity;
import com.pentefino.document.DocumentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Concorrência do worker: dois "workers" disputando o mesmo job pendente, e recuperação de um
 * job abandonado por um worker que morreu no meio do processamento (ex.: crash/restart da app).
 * Não usa MockMvc — vai direto na camada de serviço para poder disparar chamadas concorrentes
 * de verdade contra o banco (H2, mesma query nativa FOR UPDATE SKIP LOCKED usada em produção).
 */
@SpringBootTest
@ActiveProfiles("test")
// Banco H2 isolado dos demais testes: como jdbc:h2:mem:pentefino (usado pelas outras classes)
// fica vivo entre contextos por causa de DB_CLOSE_DELAY=-1, e o Spring Test não fecha
// necessariamente o contexto de uma classe anterior antes de outra rodar (cache de contextos),
// o poller @Scheduled de verdade de outro contexto ainda ativo poderia reivindicar os jobs que
// este teste cria antes que o próprio teste consiga manipulá-los. Um nome de banco só deste
// contexto elimina essa interferência sem precisar desligar o scheduler para todo mundo — outros
// testes (ex.: AuditFlowTest) dependem do poller real rodando de verdade.
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:pentefino_concurrency;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class AuditProcessingConcurrencyTest {

    // Mesmo com o banco isolado, o poller @Scheduled *deste* contexto ainda correria em paralelo
    // ao teste manipulando os jobs manualmente. Substituí-lo por um mock dá ao teste controle
    // exclusivo sobre quando um job é reivindicado.
    @MockitoBean AuditProcessingWorker worker;

    @Autowired AuditProcessingService processingService;
    @Autowired ProcessingJobRepository jobRepository;
    @Autowired AuditRepository auditRepository;
    @Autowired DocumentRepository documentRepository;
    @Autowired AuthService authService;
    @Autowired FakeMailDelivery mailDelivery;
    @Autowired UserRepository userRepository;

    private UUID createQueuedAudit() {
        var email = "user-" + UUID.randomUUID() + "@example.com";
        authService.register(email, "Sup3rSecreta!!");
        authService.verify(mailDelivery.lastVerificationToken(email));
        // O usuário precisa existir de verdade (FK de documents.user_id); criamos documento e
        // auditoria diretamente no repositório para testar a camada de processamento isolada da
        // camada de upload HTTP.
        var userId = userRepository.findByEmailNormalized(UserAccount.normalize(email)).orElseThrow().getId();
        var document = documentRepository.save(new DocumentEntity(userId, "doc.pdf", "k/" + UUID.randomUUID() + ".pdf", 100, "a".repeat(64), 1, 30));
        var audit = new AuditEntity(userId, document.getId());
        audit.queue();
        audit = auditRepository.save(audit);
        jobRepository.save(new ProcessingJob(audit.getId(), ProcessingJob.Type.PROCESS_AUDIT));
        return audit.getId();
    }

    @Test
    void onlyOneWorkerClaimsTheSameJob() throws InterruptedException {
        createQueuedAudit();

        var pool = Executors.newFixedThreadPool(4);
        var startGate = new CountDownLatch(1);
        var claimed = new AtomicInteger(0);
        var attempts = 8;
        var done = new CountDownLatch(attempts);

        for (int i = 0; i < attempts; i++) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    var result = processingService.claimNextJob("worker-" + Thread.currentThread().getId());
                    if (result.isPresent()) claimed.incrementAndGet();
                } catch (InterruptedException ignored) {
                } finally {
                    done.countDown();
                }
            });
        }
        startGate.countDown();
        done.await(10, TimeUnit.SECONDS);
        pool.shutdownNow();

        // Só existe um job PENDING no banco: não importa quantos "workers" corram em paralelo,
        // no máximo um deles pode ter conseguido o SELECT ... FOR UPDATE SKIP LOCKED.
        assertThat(claimed.get()).isEqualTo(1);
    }

    @Test
    void abandonedRunningJobIsRecoveredAndMarkedFailed() {
        var auditId = createQueuedAudit();
        var job = jobRepository.claimable(Instant.now()).orElseThrow();
        assertThat(job.getAuditId()).isEqualTo(auditId);
        job.running("worker-that-crashed");
        jobRepository.save(job);

        var audit = auditRepository.findById(auditId).orElseThrow();
        audit.startProcessing();
        auditRepository.save(audit);

        // Simula a aplicação tendo sido reiniciada: o heartbeat do job parou de avançar há muito
        // tempo. staleAfter = 0 força a varredura a considerar este job abandonado imediatamente.
        processingService.reapAbandonedJobs(Duration.ZERO);

        var reapedJob = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(reapedJob.getStatus()).isEqualTo(ProcessingJob.Status.FAILED);

        var reapedAudit = auditRepository.findById(auditId).orElseThrow();
        assertThat(reapedAudit.getStatus()).isEqualTo(AuditEntity.Status.FAILED);
        assertThat(reapedAudit.getFailureCode()).isEqualTo("WORKER_ABANDONED");
    }

    @Test
    void reaperIgnoresJobsWithARecentHeartbeat() {
        createQueuedAudit();
        var job = jobRepository.claimable(Instant.now()).orElseThrow();
        job.running("worker-still-alive");
        jobRepository.save(job);

        // Heartbeat recente (agora mesmo): staleAfter de 1 hora não deve tocar neste job.
        processingService.reapAbandonedJobs(Duration.ofHours(1));

        var untouched = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(untouched.getStatus()).isEqualTo(ProcessingJob.Status.RUNNING);
    }
}
