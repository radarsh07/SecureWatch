package com.securewatch.event;

import com.securewatch.common.Requests;
import com.securewatch.common.Severity;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Query-string filters for the event list and the CSV export. Values are always bound as parameters. */
public record EventFilter(String q, List<Severity> severity, EventType type, EventStatus status, String ip,
                          Instant from, Instant to) {

    Specification<SecurityEvent> toSpecification() {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String pattern = Requests.likePattern(q);
                where.add(cb.or(
                        cb.like(cb.lower(root.get("description")), pattern, '\\'),
                        cb.like(cb.lower(root.get("sourceIp")), pattern, '\\'),
                        cb.like(cb.lower(root.get("username")), pattern, '\\'),
                        cb.like(cb.lower(root.get("endpoint")), pattern, '\\')));
            }
            if (severity != null && !severity.isEmpty()) {
                where.add(root.get("severity").in(severity));
            }
            if (type != null) {
                where.add(cb.equal(root.get("eventType"), type));
            }
            if (status != null) {
                where.add(cb.equal(root.get("status"), status));
            }
            if (ip != null && !ip.isBlank()) {
                where.add(cb.equal(root.get("sourceIp"), ip.trim()));
            }
            if (from != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("eventTime"), from));
            }
            if (to != null) {
                where.add(cb.lessThan(root.get("eventTime"), to));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}
