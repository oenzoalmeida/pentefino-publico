package com.pentefino.processing;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProcessingMetricsTest {
    @Test
    void recordsQueueDepthAndBoundedOutcomes() {
        var jobs = mock(ProcessingJobRepository.class);
        when(jobs.countByStatus(ProcessingJob.Status.PENDING)).thenReturn(3L);
        var registry = new SimpleMeterRegistry();
        var metrics = new ProcessingMetrics(registry, jobs);

        metrics.recordCompleted(System.nanoTime());
        metrics.recordFailed("AI_TIMEOUT", System.nanoTime());
        metrics.recordAbandoned(2);

        assertThat(registry.get("pentefino.jobs.count").tag("status", "PENDING").gauge().value()).isEqualTo(3);
        assertThat(registry.get("pentefino.jobs.completed").counter().count()).isEqualTo(1);
        assertThat(registry.get("pentefino.jobs.failed").tag("code", "AI_TIMEOUT").counter().count()).isEqualTo(1);
        assertThat(registry.get("pentefino.jobs.abandoned").counter().count()).isEqualTo(2);
        assertThat(registry.get("pentefino.jobs.processing.duration").timer().count()).isEqualTo(2);
    }
}
