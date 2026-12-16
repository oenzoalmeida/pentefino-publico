package com.pentefino.audit;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuditEntityTest {

    private AuditEntity newAudit() {
        return new AuditEntity(UUID.randomUUID(), UUID.randomUUID());
    }

    @Test
    void startsInCreatedState() {
        assertThat(newAudit().getStatus()).isEqualTo(AuditEntity.Status.CREATED);
    }

    @Test
    void happyPathGoesThroughQueuedProcessingCompleted() {
        var audit = newAudit();
        audit.queue();
        assertThat(audit.getStatus()).isEqualTo(AuditEntity.Status.QUEUED);
        audit.startProcessing();
        assertThat(audit.getStatus()).isEqualTo(AuditEntity.Status.PROCESSING);
        audit.complete(2, "fake", "fake-model", "req-1", 10, 5);
        assertThat(audit.getStatus()).isEqualTo(AuditEntity.Status.COMPLETED);
        assertThat(audit.getFindingCount()).isEqualTo(2);
    }

    @Test
    void processingCanFail() {
        var audit = newAudit();
        audit.queue();
        audit.startProcessing();
        audit.fail("AI_REQUEST_FAILED", "boom");
        assertThat(audit.getStatus()).isEqualTo(AuditEntity.Status.FAILED);
        assertThat(audit.getFailureCode()).isEqualTo("AI_REQUEST_FAILED");
    }

    @Test
    void cancelAllowedOnlyWhileCreatedOrQueued() {
        var created = newAudit();
        created.cancel();
        assertThat(created.getStatus()).isEqualTo(AuditEntity.Status.CANCELLED);

        var queued = newAudit();
        queued.queue();
        queued.cancel();
        assertThat(queued.getStatus()).isEqualTo(AuditEntity.Status.CANCELLED);
    }

    @Test
    void coverageIsRecordedDuringProcessing() {
        var audit = newAudit();
        assertThatThrownBy(() -> audit.recordCoverage(2500, 1000)).isInstanceOf(IllegalStateException.class);

        audit.queue();
        audit.startProcessing();
        audit.recordCoverage(2500, 1000);
        audit.complete(0, "p", "m", "r", 0, 0);

        assertThat(audit.getInputCharsTotal()).isEqualTo(2500);
        assertThat(audit.getInputCharsAnalyzed()).isEqualTo(1000);
    }

    @Test
    void invalidTransitionsAreRejected() {
        var audit = newAudit();
        assertThatThrownBy(audit::startProcessing).isInstanceOf(IllegalStateException.class);

        audit.queue();
        audit.startProcessing();
        assertThatThrownBy(audit::cancel).isInstanceOf(IllegalStateException.class);

        audit.complete(0, "p", "m", "r", 0, 0);
        assertThatThrownBy(() -> audit.complete(0, "p", "m", "r", 0, 0)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> audit.fail("x", "y")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(audit::cancel).isInstanceOf(IllegalStateException.class);
    }
}
