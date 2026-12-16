package com.pentefino.audit;

import com.pentefino.auth.UserAccount;
import com.pentefino.document.DeletionService;
import com.pentefino.document.DocumentRepository;
import com.pentefino.document.DocumentStorage;
import com.pentefino.document.PdfInspector;
import com.pentefino.processing.ProcessingJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AuditServicePersistenceTest {

    @Test
    void removesStoredFileWhenDatabaseTransactionFails() throws Exception {
        var audits = mock(AuditRepository.class);
        var findings = mock(FindingRepository.class);
        var documents = mock(DocumentRepository.class);
        var jobs = mock(ProcessingJobRepository.class);
        var storage = mock(DocumentStorage.class);
        var inspector = mock(PdfInspector.class);
        var transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(inspector.inspect(any())).thenReturn(new PdfInspector.Result(100, "a".repeat(64), 1, "texto"));
        when(documents.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(audits.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("falha simulada"));

        var service = new AuditService(audits, findings, documents, jobs, storage, inspector, 30, transactionManager,
                mock(DeletionService.class));
        var user = UserAccount.pending("user@example.com", "hash");
        user.verifyEmail();
        var file = new MockMultipartFile("file", "documento.pdf", "application/pdf", "%PDF-conteudo".getBytes());

        assertThatThrownBy(() -> service.create(user, file, null))
                .isInstanceOf(DataIntegrityViolationException.class);

        verify(storage).store(any(), anyString());
        verify(storage).delete(anyString());
        verify(transactionManager).rollback(any());
        verifyNoInteractions(jobs);
    }
}
