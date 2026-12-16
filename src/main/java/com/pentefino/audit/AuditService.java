package com.pentefino.audit;

import com.pentefino.auth.UserAccount;
import com.pentefino.document.DeletionService;
import com.pentefino.document.DocumentEntity;
import com.pentefino.document.DocumentRepository;
import com.pentefino.document.DocumentStorage;
import com.pentefino.document.PdfInspector;
import com.pentefino.processing.ProcessingJob;
import com.pentefino.processing.ProcessingJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Orquestra o ciclo de vida de uma auditoria: recebe o upload, valida o PDF, persiste
 * documento + auditoria + job, e responde. O processamento em si (chamada a IA) acontece
 * de forma assincrona em AuditProcessingService, entao esta classe nunca mantem a requisicao
 * HTTP aberta alem da validacao e persistencia.
 */
@Service
public class AuditService {
    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditRepository audits;
    private final FindingRepository findings;
    private final DocumentRepository documents;
    private final ProcessingJobRepository jobs;
    private final DocumentStorage storage;
    private final PdfInspector inspector;
    private final int retentionDays;
    private final TransactionTemplate transactions;
    private final DeletionService deletions;

    public AuditService(AuditRepository audits, FindingRepository findings, DocumentRepository documents,
                         ProcessingJobRepository jobs, DocumentStorage storage, PdfInspector inspector,
                         @Value("${app.audit.retention-days}") int retentionDays,
                         PlatformTransactionManager transactionManager, DeletionService deletions) {
        this.audits = audits; this.findings = findings; this.documents = documents; this.jobs = jobs;
        this.storage = storage; this.inspector = inspector; this.retentionDays = retentionDays;
        this.transactions = new TransactionTemplate(transactionManager);
        this.deletions = deletions;
    }

    /**
     * Idempotencia opcional via header Idempotency-Key: se o cliente reenviar a mesma chave
     * (associada ao mesmo usuario), a auditoria ja criada e devolvida e o upload nao e processado
     * de novo -- sem verificar o conteudo do arquivo reenviado, propositalmente simples, pensado
     * para cobrir retries de rede do mesmo request. A chave vale enquanto a auditoria existir: se
     * o usuario excluir a auditoria, a mesma chave pode ser reutilizada para criar uma nova (nao
     * ha coluna de expiracao -- o ciclo de vida da chave e o ciclo de vida da auditoria).
     */
    public AuditEntity create(UserAccount user, MultipartFile file, UUID idempotencyKey) {
        if (user.getStatus() != UserAccount.Status.ACTIVE) throw new EmailNotVerifiedException();
        if (idempotencyKey != null) {
            var existing = audits.findByUserIdAndIdempotencyKey(user.getId(), idempotencyKey);
            if (existing.isPresent()) return existing.get();
        }
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Arquivo obrigatorio");
        var filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) {
            throw new IllegalArgumentException("Selecione um arquivo com extensao .pdf");
        }

        Path temp;
        try {
            temp = Files.createTempFile("pentefino-upload-", ".pdf");
            file.transferTo(temp);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao receber o arquivo", e);
        }
        try {
            PdfInspector.Result inspected;
            try {
                inspected = inspector.inspect(temp);
            } catch (IOException e) {
                throw new IllegalArgumentException("PDF corrompido ou ilegivel. Envie um PDF valido.", e);
            }
            var key = user.getId() + "/" + UUID.randomUUID() + ".pdf";
            try {
                storage.store(temp, key);
            } catch (IOException e) {
                throw new IllegalStateException("Falha ao armazenar o documento", e);
            }
            try {
                return transactions.execute(status -> {
                    var document = documents.save(new DocumentEntity(user.getId(), sanitizeFilename(file.getOriginalFilename()), key, storage.backendName(),
                            inspected.size(), inspected.sha256(), inspected.pages(), retentionDays));
                    var audit = idempotencyKey != null
                            ? new AuditEntity(user.getId(), document.getId(), idempotencyKey)
                            : new AuditEntity(user.getId(), document.getId());
                    audit.queue();
                    audit = audits.saveAndFlush(audit);
                    jobs.save(new ProcessingJob(audit.getId(), ProcessingJob.Type.PROCESS_AUDIT));
                    return audit;
                });
            } catch (DataIntegrityViolationException raceLoser) {
                // Duas requisicoes com a mesma Idempotency-Key chegaram concorrentemente: a
                // constraint UNIQUE(user_id, idempotency_key) rejeitou esta, entao devolvemos a
                // auditoria que a outra requisicao ja criou, em vez de propagar um erro 500.
                deleteStoredFile(key);
                if (idempotencyKey == null) throw raceLoser;
                return audits.findByUserIdAndIdempotencyKey(user.getId(), idempotencyKey).orElseThrow(() -> raceLoser);
            } catch (RuntimeException persistenceFailure) {
                deleteStoredFile(key);
                throw persistenceFailure;
            }
        } finally {
            try { Files.deleteIfExists(temp); } catch (IOException e) { log.warn("Falha ao remover arquivo temporario {}", temp, e); }
        }
    }

    private void deleteStoredFile(String key) {
        try {
            storage.delete(key);
        } catch (IOException cleanupFailure) {
            // Registra a pendencia para o reconciliador em vez de apenas logar: sem tombstone,
            // este arquivo ficaria orfao sem nenhuma forma de reencontra-lo depois.
            log.error("Falha ao remover documento {} apos rollback da persistencia", key, cleanupFailure);
            try {
                deletions.enqueue(key, storage.backendName());
            } catch (RuntimeException enqueueFailure) {
                log.error("Falha ao registrar exclusao pendente do documento {}", key, enqueueFailure);
            }
        }
    }

    public AuditEntity get(UUID userId, UUID auditId) {
        return audits.findByIdAndUserId(auditId, userId).orElseThrow();
    }

    public Page<AuditEntity> list(UUID userId, Pageable pageable) {
        return audits.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }

    public List<AuditFinding> findings(UUID userId, UUID auditId) {
        get(userId, auditId);
        return findings.findByAuditIdOrderBySortOrder(auditId);
    }

    @Transactional
    public void cancel(UUID userId, UUID auditId) {
        var audit = get(userId, auditId);
        audit.cancel();
        audits.save(audit);
        jobs.deleteByAuditId(audit.getId());
    }

    /**
     * O nome original do arquivo e so metadado de exibicao -- a chave de armazenamento real e
     * sempre gerada pelo servidor (userId/UUID.pdf), entao este valor nunca vira um caminho de
     * arquivo de verdade. Mesmo assim e higienizado antes de persistir: qualquer componente de
     * diretorio e removido (defesa em profundidade contra path traversal caso o valor volte a
     * ser usado em outro lugar no futuro), e o tamanho e limitado ao da coluna do banco.
     *
     * A remocao de componentes de diretorio e feita manualmente, sem usar java.nio.file.Path:
     * Path e dependente de plataforma -- no Linux (onde esta aplicacao roda em producao) barra
     * invertida NAO e separador de caminho, entao um ataque estilo "..\..\evil.pdf" passaria
     * batido se dependessemos de Path.getFileName() aqui.
     */
    static String sanitizeFilename(String rawName) {
        var name = rawName == null ? "" : rawName.trim();
        int lastSeparator = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (lastSeparator >= 0) {
            name = name.substring(lastSeparator + 1);
        }
        if (name.isBlank() || name.equals(".") || name.equals("..")) {
            name = "documento.pdf";
        }
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    @Transactional
    public void delete(UUID userId, UUID auditId) {
        var audit = audits.findByIdAndUserId(auditId, userId).orElseThrow();
        var document = documents.findById(audit.getDocumentId()).orElseThrow(NoSuchElementException::new);
        audits.delete(audit);
        documents.delete(document);
        // Tombstone duravel na MESMA transacao: se a remocao fisica falhar apos o commit,
        // a pendencia sobrevive e o reconciliador tenta de novo ate confirmar.
        var pending = deletions.enqueue(document.getStorageKey(), document.getStorageBackend());
        Runnable cleanup = () -> deletions.attempt(pending.getId());
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cleanup.run();
                }
            });
        } else {
            cleanup.run();
        }
    }
}
