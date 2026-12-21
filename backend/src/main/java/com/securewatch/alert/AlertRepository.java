package com.securewatch.alert;

import com.securewatch.common.Severity;
import com.securewatch.detection.RuleCode;
import com.securewatch.event.SecurityEvent;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface AlertRepository extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert> {

    @Override
    @EntityGraph(attributePaths = "assignee")
    Page<Alert> findAll(Specification<Alert> filter, Pageable page);

    @Query("""
            select distinct a from Alert a join a.events e
            where a.ruleCode = :rule and e in :events order by a.id desc""")
    List<Alert> findByRuleAndEvents(RuleCode rule, Collection<SecurityEvent> events);

    @EntityGraph(attributePaths = "assignee")
    List<Alert> findBySourceIpOrderByLastSeenDesc(String sourceIp);

    @Query("select a.id from Alert a join a.events e where e.id = :eventId order by a.id")
    List<Long> idsForEvent(long eventId);

    @EntityGraph(attributePaths = "assignee")
    @Query("""
            select a from Alert a
            where a.status in (com.securewatch.alert.AlertStatus.OPEN, com.securewatch.alert.AlertStatus.INVESTIGATING)
            order by a.severityRank desc, a.lastSeen desc""")
    List<Alert> mostUrgent(Pageable page);

    interface Tally {
        Severity getSeverity();
        AlertStatus getStatus();
        long getTotal();
    }

    @Query("select a.severity as severity, a.status as status, count(a) as total from Alert a group by a.severity, a.status")
    List<Tally> tally();
}
