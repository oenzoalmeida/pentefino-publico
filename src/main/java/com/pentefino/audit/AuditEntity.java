package com.pentefino.audit;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Maquina de estados: CREATED -> QUEUED -> PROCESSING -> COMPLETED|FAILED.
 * CREATED|QUEUED -> CANCELLED. Nenhuma outra transicao e permitida.
 */
@Entity @Table(name="audits")
public class AuditEntity {
    public enum Status { CREATED, QUEUED, PROCESSING, COMPLETED, FAILED, CANCELLED }

    @Id private UUID id;
    @Column(name="user_id",nullable=false) private UUID userId;
    @Column(name="document_id",nullable=false,unique=true) private UUID documentId;
    @Column(name="idempotency_key",nullable=false) private UUID idempotencyKey;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Status status;
    @Column(name="failure_code") private String failureCode;
    @Column(name="failure_message") private String failureMessage;
    private String provider; private String model;
    @Column(name="provider_request_id") private String providerRequestId;
    @Column(name="prompt_version") private String promptVersion;
    @Column(name="input_tokens",nullable=false) private int inputTokens;
    @Column(name="output_tokens",nullable=false) private int outputTokens;
    @Column(name="finding_count",nullable=false) private int findingCount;
    @Column(name="input_chars_total") private Integer inputCharsTotal;
    @Column(name="input_chars_analyzed") private Integer inputCharsAnalyzed;
    @Column(name="started_at") private Instant startedAt;
    @Column(name="completed_at") private Instant completedAt;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(name="updated_at",nullable=false) private Instant updatedAt;
    @Version private long version;

    protected AuditEntity(){}

    public AuditEntity(UUID userId, UUID documentId){
        this(userId, documentId, UUID.randomUUID());
    }

    public AuditEntity(UUID userId, UUID documentId, UUID idempotencyKey){
        this.id=UUID.randomUUID(); this.userId=userId; this.documentId=documentId; this.idempotencyKey=idempotencyKey;
        this.status=Status.CREATED; this.createdAt=Instant.now(); this.updatedAt=createdAt;
    }

    public void queue(){ require(Status.CREATED); status=Status.QUEUED; touch(); }
    public void startProcessing(){ require(Status.QUEUED); status=Status.PROCESSING; startedAt=Instant.now(); touch(); }
    public void complete(int findingCount, String provider, String model, String providerRequestId, int inputTokens, int outputTokens){
        require(Status.PROCESSING);
        status=Status.COMPLETED; this.findingCount=findingCount; this.provider=provider; this.model=model;
        this.providerRequestId=providerRequestId; this.promptVersion="v1"; this.inputTokens=inputTokens; this.outputTokens=outputTokens;
        completedAt=Instant.now(); touch();
    }
    public void fail(String code, String message){ require(Status.PROCESSING); status=Status.FAILED; failureCode=code; failureMessage=message; touch(); }
    /**
     * Cobertura da analise: quantos caracteres o texto extraido tinha e quantos foram enviados
     * ao provedor. Registrada durante o processamento, antes de complete(); nula em auditorias
     * antigas. Uma cobertura parcial nunca deve ser apresentada como analise do documento inteiro.
     */
    public void recordCoverage(int total, int analyzed){ require(Status.PROCESSING); this.inputCharsTotal=total; this.inputCharsAnalyzed=analyzed; touch(); }
    public void cancel(){
        if (status != Status.CREATED && status != Status.QUEUED) throw new IllegalStateException("Somente auditorias pendentes podem ser canceladas");
        status=Status.CANCELLED; touch();
    }

    private void require(Status expected){ if (status != expected) throw new IllegalStateException("Transição inválida: " + status + " -> esperado " + expected); }
    private void touch(){ updatedAt=Instant.now(); }

    public UUID getId(){return id;} public UUID getUserId(){return userId;} public UUID getDocumentId(){return documentId;}
    public Status getStatus(){return status;} public String getFailureCode(){return failureCode;} public String getFailureMessage(){return failureMessage;}
    public String getProvider(){return provider;} public String getModel(){return model;}
    public int getInputTokens(){return inputTokens;} public int getOutputTokens(){return outputTokens;}
    public int getFindingCount(){return findingCount;} public Integer getInputCharsTotal(){return inputCharsTotal;} public Integer getInputCharsAnalyzed(){return inputCharsAnalyzed;} public Instant getStartedAt(){return startedAt;} public Instant getCompletedAt(){return completedAt;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
}
