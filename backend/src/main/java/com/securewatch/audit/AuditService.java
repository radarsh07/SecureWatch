package com.securewatch.audit;

import com.securewatch.common.Requests;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Appends to the audit trail. An entry joins the caller's transaction, so an
 * action and its audit entry are saved together or not at all.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    public static final String SYSTEM = "system";

    private final AuditLogRepository logs;
    private final AuditChainRepository chain;

    @Transactional
    public void record(AuditAction action, String actor, boolean success,
                       String targetType, Object targetId, String details) {
        AuditChain head = chain.lockHead();
        AuditLog entry = AuditLog.builder()
                .createdAt(Instant.now().truncatedTo(ChronoUnit.MICROS)) // same precision as the column
                .action(action)
                .actor(Requests.clip(actor, 100))
                .success(success)
                .targetType(targetType)
                .targetId(targetId == null ? null : targetId.toString())
                .details(Requests.clip(details, 500))
                .ipAddress(Requests.clientIp())
                .prevHash(head.getLastHash())
                .build();
        entry.seal();
        logs.saveAndFlush(entry);
        head.setLastId(entry.getId());
        head.setLastHash(entry.getHash());
    }

    /** Success entry without a specific target. */
    @Transactional
    public void record(AuditAction action, String actor, String details) {
        record(action, actor, true, null, null, details);
    }

    public record Integrity(boolean intact, long checked, Long brokenAtId) {}

    /** Recomputes the whole chain. Reports the first entry that was altered, or that follows a removed one. */
    @Transactional(readOnly = true)
    public Integrity verify() {
        String previous = AuditChain.GENESIS_HASH;
        long lastId = 0;
        long checked = 0;
        List<AuditLog> batch;
        while (!(batch = logs.findByIdGreaterThanOrderByIdAsc(lastId, PageRequest.of(0, 500))).isEmpty()) {
            for (AuditLog entry : batch) {
                if (!entry.getPrevHash().equals(previous) || !entry.computeHash().equals(entry.getHash())) {
                    return new Integrity(false, checked, entry.getId());
                }
                previous = entry.getHash();
                lastId = entry.getId();
                checked++;
            }
        }
        // Catches entries removed from the end of the log.
        AuditChain head = chain.findById(AuditChain.ROW_ID).orElseThrow();
        boolean complete = head.getLastHash().equals(previous);
        return new Integrity(complete, checked, complete ? null : head.getLastId());
    }
}
