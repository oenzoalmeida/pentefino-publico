package com.pentefino.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Instant;

/**
 * Aplica a política de retenção (decisão de produto): o arquivo original é removido após
 * 30 dias, mas os metadados do documento e o resultado da auditoria permanecem, a menos que
 * o usuário exclua a auditoria explicitamente. Não há lixeira nem restauração no MVP.
 */
@Component
public class DocumentRetentionSweeper {
    private static final Logger log = LoggerFactory.getLogger(DocumentRetentionSweeper.class);

    private final DocumentRepository documents;
    private final DocumentStorage storage;

    public DocumentRetentionSweeper(DocumentRepository documents, DocumentStorage storage) {
        this.documents = documents; this.storage = storage;
    }

    @Scheduled(cron = "${app.retention.sweep-cron:0 0 3 * * *}")
    @Transactional
    public void purgeExpiredDocuments() {
        var expired = documents.findByStatusAndExpiresAtBefore(DocumentEntity.Status.AVAILABLE, Instant.now());
        for (var document : expired) {
            try {
                storage.delete(document.getStorageKey());
                document.purge();
                documents.save(document);
            } catch (IOException e) {
                log.warn("Falha ao expurgar documento {}", document.getId(), e);
            }
        }
    }
}
