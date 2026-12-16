package com.pentefino.document;

import com.pentefino.audit.AuditEntity;
import com.pentefino.audit.AuditRepository;
import com.pentefino.audit.AuditService;
import com.pentefino.auth.AuthService;
import com.pentefino.auth.FakeMailDelivery;
import com.pentefino.auth.UserAccount;
import com.pentefino.auth.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regressao do caminho de falha apontado na auditoria: a exclusao de uma auditoria apagava as
 * linhas do banco e, se a remocao do arquivo falhasse apos o commit, apenas um log de erro
 * restava -- sem registro duravel, o arquivo orfao nunca seria reencontrado. Estes testes
 * exigem o tombstone com retry e reconciliacao.
 */
@SpringBootTest
@ActiveProfiles("test")
// Poller desligado neste contexto: o storage aqui e um mock de exclusao, e o worker nao pode
// reivindicar jobs de outros testes (o banco H2 de teste e compartilhado entre contextos).
@TestPropertySource(properties = {"app.worker.poll-interval-ms=600000", "app.deletion.retry-interval-ms=600000"})
class DeletionTaskFlowTest {

    @Autowired AuditService auditService;
    @Autowired AuditRepository auditRepository;
    @Autowired DocumentRepository documentRepository;
    @Autowired DeletionTaskRepository deletionTaskRepository;
    @Autowired DeletionService deletionService;
    @Autowired AuthService authService;
    @Autowired FakeMailDelivery mailDelivery;
    @Autowired UserRepository userRepository;

    // Storage que falha sob demanda, para simular I/O indisponivel apos o commit.
    @MockitoBean DocumentStorage storage;

    private UUID aRealUserId() {
        var email = "user-" + UUID.randomUUID() + "@example.com";
        authService.register(email, "Sup3rSecreta!!");
        authService.verify(mailDelivery.lastVerificationToken(email));
        return userRepository.findByEmailNormalized(UserAccount.normalize(email)).orElseThrow().getId();
    }

    private AuditEntity anAudit(UUID userId, String key) {
        var document = documentRepository.save(new DocumentEntity(userId, "doc.pdf", key, 100, "a".repeat(64), 1, 30));
        return auditRepository.save(new AuditEntity(userId, document.getId()));
    }

    @Test
    void failedPhysicalDeleteLeavesDurablePendingTask() throws IOException {
        var userId = aRealUserId();
        var key = userId + "/" + UUID.randomUUID() + ".pdf";
        var audit = anAudit(userId, key);
        org.mockito.Mockito.doThrow(new IOException("disco indisponivel (simulado)")).when(storage).delete(key);

        auditService.delete(userId, audit.getId());

        // As linhas do banco sumiram, mas a pendencia de remocao NAO pode sumir junto.
        assertThat(auditRepository.findById(audit.getId())).isEmpty();
        var pending = deletionTaskRepository.findByCompletedAtIsNull();
        assertThat(pending).anyMatch(t -> t.getStorageKey().equals(key));
        var task = pending.stream().filter(t -> t.getStorageKey().equals(key)).findFirst().orElseThrow();
        assertThat(task.getAttempts()).isGreaterThanOrEqualTo(1);
        assertThat(task.getNextAttemptAt()).isAfter(Instant.now());
    }

    @Test
    void attemptCompletesTaskWhenStorageRecovers() throws IOException {
        var userId = aRealUserId();
        var key = userId + "/" + UUID.randomUUID() + ".pdf";
        var audit = anAudit(userId, key);
        var failures = new AtomicInteger(1);
        org.mockito.Mockito.doAnswer(invocation -> {
            if (failures.getAndDecrement() > 0) throw new IOException("falha transitoria (simulada)");
            return null;
        }).when(storage).delete(key);

        auditService.delete(userId, audit.getId());
        var task = deletionTaskRepository.findByCompletedAtIsNull().stream()
                .filter(t -> t.getStorageKey().equals(key)).findFirst().orElseThrow();

        deletionService.attempt(task.getId());

        var after = deletionTaskRepository.findById(task.getId()).orElseThrow();
        assertThat(after.getCompletedAt()).isNotNull();
        assertThat(deletionTaskRepository.findByCompletedAtIsNull())
                .noneMatch(t -> t.getStorageKey().equals(key));
    }

    @Test
    void reconcilerRetriesOnlyDueTasks() throws IOException {
        var dueKey = "due-" + UUID.randomUUID() + ".pdf";
        var futureKey = "future-" + UUID.randomUUID() + ".pdf";
        var due = deletionTaskRepository.save(new DeletionTask(dueKey, "FILESYSTEM"));
        var future = deletionTaskRepository.save(new DeletionTask(futureKey, "FILESYSTEM"));
        future.recordFailure("IOException"); // empurra nextAttemptAt para o futuro
        deletionTaskRepository.save(future);

        deletionService.retryPending();

        assertThat(deletionTaskRepository.findById(due.getId()).orElseThrow().getCompletedAt()).isNotNull();
        assertThat(deletionTaskRepository.findById(future.getId()).orElseThrow().getCompletedAt()).isNull();
    }

    @Test
    void reconcilerKeepsPendingTaskWhenDeletionKeepsFailing() throws IOException {
        var key = "stuck-" + UUID.randomUUID() + ".pdf";
        var task = deletionTaskRepository.save(new DeletionTask(key, "FILESYSTEM"));
        org.mockito.Mockito.doThrow(new IOException("ainda indisponivel (simulado)")).when(storage).delete(key);

        deletionService.retryPending();

        var after = deletionTaskRepository.findById(task.getId()).orElseThrow();
        assertThat(after.getCompletedAt()).isNull();
        assertThat(after.getAttempts()).isEqualTo(1);
        assertThat(after.getLastError()).contains("IOException");
        assertThat(after.getNextAttemptAt()).isAfter(Instant.now());
    }
}
