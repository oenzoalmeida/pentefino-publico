package com.pentefino.processing;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;

/** Métricas operacionais da fila, sem IDs ou outros labels de alta cardinalidade. */
@Component
public class ProcessingMetrics {
    private final MeterRegistry registry;
    private final Counter completed;
    private final Counter abandoned;
    private final Timer duration;
    private final Map<ProcessingJob.Status, Gauge> queueGauges = new EnumMap<>(ProcessingJob.Status.class);

    public ProcessingMetrics(MeterRegistry registry, ProcessingJobRepository jobs) {
        this.registry = registry;
        completed = Counter.builder("pentefino.jobs.completed").description("Jobs concluídos com sucesso").register(registry);
        abandoned = Counter.builder("pentefino.jobs.abandoned").description("Jobs abandonados recuperados").register(registry);
        duration = Timer.builder("pentefino.jobs.processing.duration").description("Duração do processamento dos jobs").register(registry);
        for (var status : ProcessingJob.Status.values()) {
            queueGauges.put(status, Gauge.builder("pentefino.jobs.count", jobs,
                            repository -> repository.countByStatus(status))
                    .description("Quantidade atual de jobs por status")
                    .tag("status", status.name())
                    .register(registry));
        }
    }

    public void recordCompleted(long startedAtNanos) {
        completed.increment();
        recordDuration(startedAtNanos);
    }

    public void recordFailed(String code, long startedAtNanos) {
        Counter.builder("pentefino.jobs.failed")
                .description("Jobs que terminaram com falha")
                .tag("code", code == null || code.isBlank() ? "UNKNOWN" : code)
                .register(registry)
                .increment();
        recordDuration(startedAtNanos);
    }

    public void recordAbandoned(int count) {
        if (count > 0) abandoned.increment(count);
    }

    private void recordDuration(long startedAtNanos) {
        duration.record(Duration.ofNanos(Math.max(0, System.nanoTime() - startedAtNanos)));
    }
}
