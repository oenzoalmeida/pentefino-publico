package com.pentefino.document;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Tombstone duravel de exclusao de arquivo: quando a remocao do objeto no storage falha
 * (apos o commit da exclusao ou durante uma limpeza de rollback), a pendencia fica
 * registrada aqui e o reconciliador tenta de novo ate confirmar. Sem isso, uma falha de
 * I/O apos o commit virava arquivo orfao sem nenhum registro restante (a linha do documento
 * ja foi apagada), e nenhuma varredura conseguiria reencontra-lo.
 */
@Entity @Table(name="deletion_tasks")
public class DeletionTask {
    private static final long MAX_BACKOFF_MINUTES = 24 * 60;

    @Id private UUID id;
    @Column(name="storage_key",nullable=false,length=512) private String storageKey;
    @Column(name="storage_backend",nullable=false,length=32) private String storageBackend;
    @Column(nullable=false) private int attempts;
    @Column(name="last_error") private String lastError;
    @Column(name="next_attempt_at",nullable=false) private Instant nextAttemptAt;
    @Column(name="completed_at") private Instant completedAt;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(name="updated_at",nullable=false) private Instant updatedAt;

    protected DeletionTask() {}

    public DeletionTask(String storageKey, String storageBackend) {
        this.id = UUID.randomUUID();
        this.storageKey = storageKey; this.storageBackend = storageBackend;
        this.attempts = 0;
        this.nextAttemptAt = Instant.now();
        this.createdAt = Instant.now(); this.updatedAt = createdAt;
    }

    public void recordFailure(String error) {
        this.attempts++;
        this.lastError = error == null ? null : error.substring(0, Math.min(error.length(), 255));
        this.nextAttemptAt = Instant.now().plus(backoff());
        this.updatedAt = Instant.now();
    }

    public void markCompleted() {
        this.completedAt = Instant.now(); this.updatedAt = completedAt;
    }

    /** Backoff exponencial por tentativa (1min, 2min, 4min...), limitado a 24h. */
    private Duration backoff() {
        long minutes = 1L << Math.min(Math.max(attempts - 1, 0), 10);
        return Duration.ofMinutes(Math.min(minutes, MAX_BACKOFF_MINUTES));
    }

    public UUID getId(){return id;} public String getStorageKey(){return storageKey;} public String getStorageBackend(){return storageBackend;}
    public int getAttempts(){return attempts;} public String getLastError(){return lastError;}
    public Instant getNextAttemptAt(){return nextAttemptAt;} public Instant getCompletedAt(){return completedAt;}
    public Instant getCreatedAt(){return createdAt;}
}
