package com.pentefino.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;

/**
 * Executa e reconcilia as exclusoes duraveis ({@link DeletionTask}): a tentativa imediata
 * acontece logo apos o commit da operacao de origem; se o storage falhar, a pendencia fica
 * registrada e o reconciliador agendado tenta de novo com backoff ate confirmar a remocao.
 */
@Service
public class DeletionService {
    private static final Logger log = LoggerFactory.getLogger(DeletionService.class);

    private final DeletionTaskRepository tasks;
    private final DocumentStorage storage;

    public DeletionService(DeletionTaskRepository tasks, DocumentStorage storage) {
        this.tasks = tasks; this.storage = storage;
    }

    /** Registra a pendencia na transacao da operacao de origem (REQUIRED por padrao). */
    @Transactional
    public DeletionTask enqueue(String storageKey, String storageBackend) {
        return tasks.save(new DeletionTask(storageKey, storageBackend));
    }

    /**
     * Tentativa em transacao propria: sucesso marca a tarefa como concluida; falha registra
     * o erro e agenda a proxima tentativa, sem nunca perder a pendencia.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void attempt(UUID taskId) {
        var task = tasks.findById(taskId).orElse(null);
        if (task == null || task.getCompletedAt() != null) return;
        try {
            storage.delete(task.getStorageKey());
            task.markCompleted();
            tasks.save(task);
        } catch (IOException e) {
            task.recordFailure(e.getClass().getSimpleName());
            tasks.save(task);
            log.warn("Falha ao remover arquivo {} (tarefa {}, tentativa {}); nova tentativa agendada",
                    task.getStorageKey(), task.getId(), task.getAttempts());
        }
    }

    /** Reconciliador: reprocessa as pendencias vencidas ate o storage confirmar a remocao. */
    @Scheduled(fixedDelayString = "${app.deletion.retry-interval-ms:60000}")
    @Transactional
    public void retryPending() {
        var due = tasks.findByCompletedAtIsNullAndNextAttemptAtLessThanEqual(Instant.now());
        for (var task : due) {
            try {
                storage.delete(task.getStorageKey());
                task.markCompleted();
            } catch (IOException e) {
                task.recordFailure(e.getClass().getSimpleName());
                log.warn("Reconciliacao: arquivo {} ainda nao removido (tentativa {})", task.getStorageKey(), task.getAttempts());
            }
            tasks.save(task);
        }
    }
}
