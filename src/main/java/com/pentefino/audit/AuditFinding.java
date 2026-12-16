package com.pentefino.audit;
import jakarta.persistence.*; import java.time.Instant; import java.util.UUID;
@Entity @Table(name="audit_findings")
public class AuditFinding {
    public enum Severity { INFO,LOW,MEDIUM,HIGH,CRITICAL }
    public enum Category { INCONSISTENCY,DUPLICATION,CALCULATION,DATE,IDENTIFIER,MISSING_INFORMATION,FORMAT,OTHER }
    @Id private UUID id; @Column(name="audit_id",nullable=false) private UUID auditId; @Enumerated(EnumType.STRING) @Column(nullable=false) private Category category;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Severity severity; @Column(nullable=false,length=200) private String title;
    @Column(nullable=false,length=2000) private String description; @Column(name="page_start") private Integer pageStart; @Column(name="page_end") private Integer pageEnd;
    @Column(length=2000) private String evidence; @Column(nullable=false,length=2000) private String recommendation; @Column(nullable=false) private java.math.BigDecimal confidence;
    @Column(nullable=false,length=64) private String fingerprint; @Column(name="sort_order",nullable=false) private int sortOrder; @Column(name="created_at",nullable=false) private Instant createdAt;
    protected AuditFinding(){}
    public AuditFinding(UUID auditId,Category category,Severity severity,String title,String description,Integer pageStart,Integer pageEnd,String evidence,String recommendation,double confidence,String fingerprint,int sortOrder){
        this.id=UUID.randomUUID();this.auditId=auditId;this.category=category;this.severity=severity;this.title=title;this.description=description;this.pageStart=pageStart;this.pageEnd=pageEnd;this.evidence=evidence;this.recommendation=recommendation;this.confidence=java.math.BigDecimal.valueOf(Math.max(0,Math.min(1,confidence)));this.fingerprint=fingerprint;this.sortOrder=sortOrder;this.createdAt=Instant.now();}
    public UUID getId(){return id;} public UUID getAuditId(){return auditId;} public Category getCategory(){return category;} public Severity getSeverity(){return severity;} public String getTitle(){return title;} public String getDescription(){return description;} public Integer getPageStart(){return pageStart;} public Integer getPageEnd(){return pageEnd;} public String getEvidence(){return evidence;} public String getRecommendation(){return recommendation;} public java.math.BigDecimal getConfidence(){return confidence;}
}
