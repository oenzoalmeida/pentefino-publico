package com.pentefino.audit;

import com.pentefino.auth.CurrentUser;
import com.pentefino.auth.AccountRateLimitService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/audits")
public class AuditController {
    private final AuditService service;
    private final CurrentUser currentUser;
    private final AccountRateLimitService accountRateLimit;

    public AuditController(AuditService service, CurrentUser currentUser) {
        this(service, currentUser, null);
    }

    @Autowired
    public AuditController(AuditService service, CurrentUser currentUser, AccountRateLimitService accountRateLimit) {
        this.service = service; this.currentUser = currentUser; this.accountRateLimit = accountRateLimit;
    }

    record AuditView(String id, String status, String failureCode, String failureMessage, int findingCount,
                      Integer inputCharsTotal, Integer inputCharsAnalyzed,
                      Instant createdAt, Instant startedAt, Instant completedAt) {
        static AuditView of(AuditEntity a) {
            return new AuditView(a.getId().toString(), a.getStatus().name(), a.getFailureCode(), a.getFailureMessage(),
                    a.getFindingCount(), a.getInputCharsTotal(), a.getInputCharsAnalyzed(),
                    a.getCreatedAt(), a.getStartedAt(), a.getCompletedAt());
        }
    }
    record StatusView(String status, String failureCode, String failureMessage) {
        static StatusView of(AuditEntity a) { return new StatusView(a.getStatus().name(), a.getFailureCode(), a.getFailureMessage()); }
    }
    record FindingView(String id, String category, String severity, String title, String description,
                        Integer pageStart, Integer pageEnd, String evidence, String recommendation, double confidence) {
        static FindingView of(AuditFinding f) {
            return new FindingView(f.getId().toString(), f.getCategory().name(), f.getSeverity().name(), f.getTitle(),
                    f.getDescription(), f.getPageStart(), f.getPageEnd(), f.getEvidence(), f.getRecommendation(),
                    f.getConfidence().doubleValue());
        }
    }
    record AuditPageView(List<AuditView> content, int page, int size, long totalElements, int totalPages) {
        static AuditPageView of(Page<AuditView> result) {
            return new AuditPageView(result.getContent(), result.getNumber(), result.getSize(),
                    result.getTotalElements(), result.getTotalPages());
        }
    }

    @PostMapping(consumes = "multipart/form-data")
    ResponseEntity<AuditView> create(@RequestParam("file") MultipartFile file,
                                      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
                                      Authentication authentication) {
        var user = currentUser.require(authentication);
        if (accountRateLimit != null) {
            accountRateLimit.check("audit|" + user.getId());
        }
        UUID idempotencyKey = null;
        if (idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank()) {
            try {
                idempotencyKey = UUID.fromString(idempotencyKeyHeader.trim());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Idempotency-Key deve ser um UUID válido");
            }
        }
        var audit = service.create(user, file, idempotencyKey);
        return ResponseEntity.created(URI.create("/api/v1/audits/" + audit.getId())).body(AuditView.of(audit));
    }

    @GetMapping
    AuditPageView list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, Authentication authentication) {
        if (page < 0) throw new IllegalArgumentException("Pagina deve ser maior ou igual a zero");
        if (size < 1) throw new IllegalArgumentException("Tamanho da pagina deve ser maior que zero");
        var userId = currentUser.id(authentication);
        return AuditPageView.of(service.list(userId, PageRequest.of(page, Math.min(size, 100))).map(AuditView::of));
    }

    @GetMapping("/{id}")
    AuditView get(@PathVariable UUID id, Authentication authentication) {
        return AuditView.of(service.get(currentUser.id(authentication), id));
    }

    @GetMapping("/{id}/status")
    StatusView status(@PathVariable UUID id, Authentication authentication) {
        return StatusView.of(service.get(currentUser.id(authentication), id));
    }

    @GetMapping("/{id}/findings")
    List<FindingView> findings(@PathVariable UUID id, Authentication authentication) {
        return service.findings(currentUser.id(authentication), id).stream().map(FindingView::of).toList();
    }

    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id, Authentication authentication) {
        service.cancel(currentUser.id(authentication), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, Authentication authentication) {
        service.delete(currentUser.id(authentication), id);
    }
}
