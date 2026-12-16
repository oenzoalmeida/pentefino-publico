package com.pentefino.processing;
import jakarta.persistence.*; import java.time.Instant; import java.util.UUID;

/**
 * Fila simples dentro da propria aplicacao (sem broker externo). claimable() no repository usa
 * SELECT ... FOR UPDATE SKIP LOCKED, permitindo futura escala horizontal sem trocar de mecanismo.
 * Sem retry automatico no MVP: uma falha marca o job (e a auditoria) como FAILED definitivamente.
 */
@Entity @Table(name="processing_jobs")
public class ProcessingJob {
    public enum Type { PROCESS_AUDIT }
    public enum Status { PENDING, RUNNING, SUCCEEDED, FAILED }

    @Id private UUID id; @Column(name="audit_id",nullable=false) private UUID auditId;
    @Enumerated(EnumType.STRING) @Column(name="job_type",nullable=false) private Type jobType;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Status status;
    @Column(name="attempt_count",nullable=false) private int attemptCount;
    @Column(name="available_at",nullable=false) private Instant availableAt;
    @Column(name="locked_at") private Instant lockedAt; @Column(name="locked_by") private String lockedBy;
    @Column(name="heartbeat_at") private Instant heartbeatAt; @Column(name="last_error_code") private String lastErrorCode;
    @Column(name="created_at",nullable=false) private Instant createdAt; @Column(name="updated_at",nullable=false) private Instant updatedAt;

    protected ProcessingJob(){}
    public ProcessingJob(UUID auditId, Type type){
        id=UUID.randomUUID(); this.auditId=auditId; jobType=type; status=Status.PENDING; availableAt=Instant.now(); createdAt=availableAt; updatedAt=createdAt;
    }
    public void running(String worker){ status=Status.RUNNING; attemptCount++; lockedAt=Instant.now(); heartbeatAt=lockedAt; lockedBy=worker; updatedAt=lockedAt; }
    public void succeed(){ status=Status.SUCCEEDED; updatedAt=Instant.now(); }
    public void fail(String code){ status=Status.FAILED; lastErrorCode=code; updatedAt=Instant.now(); }

    public UUID getId(){return id;} public UUID getAuditId(){return auditId;} public Type getJobType(){return jobType;}
    public Status getStatus(){return status;} public int getAttemptCount(){return attemptCount;}
}
