package com.pentefino.document;

import com.pentefino.auth.AuthService;
import com.pentefino.auth.FakeMailDelivery;
import com.pentefino.auth.UserAccount;
import com.pentefino.auth.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A varredura de retenção só deve remover o arquivo físico de documentos expirados, mantendo os
 * metadados (e o resultado da auditoria, quando existir) intactos, e nunca marcar um documento
 * como PURGED se a remoção do arquivo falhar.
 */
@SpringBootTest
@ActiveProfiles("test")
class DocumentRetentionSweeperTest {

    @Autowired DocumentRepository documentRepository;
    @Autowired AuthService authService;
    @Autowired FakeMailDelivery mailDelivery;
    @Autowired UserRepository userRepository;

    private UUID aRealUserId() {
        var email = "user-" + UUID.randomUUID() + "@example.com";
        authService.register(email, "Sup3rSecreta!!");
        authService.verify(mailDelivery.lastVerificationToken(email));
        return userRepository.findByEmailNormalized(UserAccount.normalize(email)).orElseThrow().getId();
    }

    private DocumentEntity saveDocumentExpiringIn(int retentionDays, UUID userId, String key) {
        // retentionDays negativo -> expiresAt no passado (documento "vencido").
        return documentRepository.save(new DocumentEntity(userId, "doc.pdf", key, 100, "a".repeat(64), 1, retentionDays));
    }

    @Test
    void onlyExpiredDocumentsAreRemoved() throws IOException {
        var userId = aRealUserId();
        var root = Files.createTempDirectory("pentefino-retention-test-");
        var storage = new FilesystemDocumentStorage(root.toString());

        var expiredKey = "expired-" + UUID.randomUUID() + ".pdf";
        var freshKey = "fresh-" + UUID.randomUUID() + ".pdf";
        storage.store(writeTempFile(root), expiredKey);
        storage.store(writeTempFile(root), freshKey);

        var expired = saveDocumentExpiringIn(-1, userId, expiredKey);
        var fresh = saveDocumentExpiringIn(30, userId, freshKey);

        new DocumentRetentionSweeper(documentRepository, storage).purgeExpiredDocuments();

        var expiredAfter = documentRepository.findById(expired.getId()).orElseThrow();
        var freshAfter = documentRepository.findById(fresh.getId()).orElseThrow();

        assertThat(expiredAfter.getStatus()).isEqualTo(DocumentEntity.Status.PURGED);
        assertThat(freshAfter.getStatus()).isEqualTo(DocumentEntity.Status.AVAILABLE);

        // Metadados permanecem mesmo após o expurgo do arquivo.
        assertThat(expiredAfter.getOriginalFilename()).isEqualTo("doc.pdf");
        assertThat(expiredAfter.getId()).isEqualTo(expired.getId());

        // O arquivo do documento expirado sumiu; o do documento em dia continua no disco.
        org.junit.jupiter.api.Assertions.assertThrows(IOException.class, () -> storage.open(expiredKey));
        storage.open(freshKey).close();
    }

    @Test
    void aFileDeletionFailureDoesNotMarkTheDocumentAsPurged() {
        var userId = aRealUserId();
        var key = "unremovable-" + UUID.randomUUID() + ".pdf";
        var expired = saveDocumentExpiringIn(-1, userId, key);

        var attempted = new AtomicBoolean(false);
        DocumentStorage failingStorage = new DocumentStorage() {
            public void store(Path source, String k) { }
            public java.io.InputStream open(String k) { return java.io.InputStream.nullInputStream(); }
            public void delete(String k) throws IOException { attempted.set(true); throw new IOException("disco cheio (simulado)"); }
        };

        new DocumentRetentionSweeper(documentRepository, failingStorage).purgeExpiredDocuments();

        assertThat(attempted.get()).isTrue();
        var afterFailedSweep = documentRepository.findById(expired.getId()).orElseThrow();
        // Sem confirmação de remoção do arquivo, o banco não pode fingir que o documento sumiu.
        assertThat(afterFailedSweep.getStatus()).isEqualTo(DocumentEntity.Status.AVAILABLE);
        assertThat(afterFailedSweep.getExpiresAt()).isBefore(Instant.now());
    }

    private Path writeTempFile(Path dir) throws IOException {
        var file = Files.createTempFile(dir, "src-", ".pdf");
        Files.writeString(file, "conteudo de teste");
        return file;
    }
}
