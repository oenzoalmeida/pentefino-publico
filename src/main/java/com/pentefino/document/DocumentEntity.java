package com.pentefino.document;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="documents")
public class DocumentEntity {
    public enum Status { AVAILABLE, PURGED }
    @Id private UUID id;
    @Column(name="user_id",nullable=false) private UUID userId;
    @Column(name="original_filename",nullable=false) private String originalFilename;
    @Column(name="storage_key",nullable=false,unique=true) private String storageKey;
    @Column(name="storage_backend",nullable=false) private String storageBackend;
    @Column(name="media_type",nullable=false) private String mediaType;
    @Column(name="size_bytes",nullable=false) private long sizeBytes;
    @Column(nullable=false,length=64) private String sha256;
    @Column(name="page_count",nullable=false) private int pageCount;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Status status;
    @Column(name="expires_at",nullable=false) private Instant expiresAt;
    @Column(name="purged_at") private Instant purgedAt;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(name="updated_at",nullable=false) private Instant updatedAt;
    protected DocumentEntity() {}
    public DocumentEntity(UUID userId,String originalFilename,String storageKey,long sizeBytes,String sha256,int pageCount,int retentionDays) {
        this(userId, originalFilename, storageKey, "FILESYSTEM", sizeBytes, sha256, pageCount, retentionDays);
    }
    public DocumentEntity(UUID userId,String originalFilename,String storageKey,String storageBackend,long sizeBytes,String sha256,int pageCount,int retentionDays) {
        this.id=UUID.randomUUID(); this.userId=userId; this.originalFilename=originalFilename; this.storageKey=storageKey; this.storageBackend=storageBackend;
        this.mediaType="application/pdf"; this.sizeBytes=sizeBytes; this.sha256=sha256; this.pageCount=pageCount; this.status=Status.AVAILABLE;
        this.createdAt=Instant.now(); this.updatedAt=createdAt; this.expiresAt=createdAt.plus(java.time.Duration.ofDays(retentionDays));
    }
    public void purge(){ status=Status.PURGED; purgedAt=Instant.now(); updatedAt=purgedAt; }
    public UUID getId(){return id;} public UUID getUserId(){return userId;} public String getOriginalFilename(){return originalFilename;}
    public String getStorageKey(){return storageKey;} public String getStorageBackend(){return storageBackend;} public long getSizeBytes(){return sizeBytes;} public int getPageCount(){return pageCount;} public Status getStatus(){return status;}
    public Instant getExpiresAt(){return expiresAt;}
}
