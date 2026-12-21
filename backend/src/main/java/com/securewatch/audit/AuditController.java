package com.securewatch.audit;

import com.securewatch.common.PageResponse;
import com.securewatch.common.Requests;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only by design: the API offers no way to change or delete audit entries. Admin only. */
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditLogRepository logs;
    private final AuditService audit;

    public record AuditView(Long id, Instant createdAt, AuditAction action, String actor, boolean success,
                            String targetType, String targetId, String details, String ipAddress, String hash) {
        public static AuditView of(AuditLog a) {
            return new AuditView(a.getId(), a.getCreatedAt(), a.getAction(), a.getActor(), a.isSuccess(),
                    a.getTargetType(), a.getTargetId(), a.getDetails(), a.getIpAddress(), a.getHash());
        }
    }

    @GetMapping
    PageResponse<AuditView> list(@RequestParam(required = false) String q,
                                 @RequestParam(required = false) AuditAction action,
                                 @RequestParam(required = false) Boolean success,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "25") int size) {
        Specification<AuditLog> filter = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String pattern = Requests.likePattern(q);
                where.add(cb.or(
                        cb.like(cb.lower(root.get("actor")), pattern, '\\'),
                        cb.like(cb.lower(root.get("details")), pattern, '\\'),
                        cb.like(cb.lower(root.get("ipAddress")), pattern, '\\')));
            }
            if (action != null) {
                where.add(cb.equal(root.get("action"), action));
            }
            if (success != null) {
                where.add(cb.equal(root.get("success"), success));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        return PageResponse.of(
                logs.findAll(filter, Requests.page(page, size, Sort.by(Sort.Direction.DESC, "id"))), AuditView::of);
    }

    @GetMapping("/integrity")
    AuditService.Integrity integrity() {
        return audit.verify();
    }
}
