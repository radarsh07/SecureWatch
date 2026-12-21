package com.securewatch.event;

import com.securewatch.common.Severity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface EventRepository extends JpaRepository<SecurityEvent, Long>, JpaSpecificationExecutor<SecurityEvent> {

    List<SecurityEvent> findByEventTypeInAndEventTimeBetweenOrderByEventTimeAscIdAsc(
            Collection<EventType> types, Instant from, Instant to);

    List<SecurityEvent> findBySourceIpInAndEventTypeInAndEventTimeBetweenOrderByEventTimeAscIdAsc(
            Collection<String> ips, Collection<EventType> types, Instant from, Instant to);

    long countByEventTimeAfter(Instant from);

    long countByEventTimeBetween(Instant from, Instant to);

    long countByStatus(EventStatus status);

    List<SecurityEvent> findTop8ByOrderByEventTimeDescIdDesc();

    interface TimePoint {
        Instant getEventTime();
        Severity getSeverity();
    }

    @Query("select e.eventTime as eventTime, e.severity as severity from SecurityEvent e where e.eventTime >= :from")
    List<TimePoint> timePointsSince(Instant from);

    interface SourceCount {
        String getName();
        long getTotal();
    }

    interface TypeCount {
        EventType getName();
        long getTotal();
    }

    @Query("""
            select e.sourceIp as name, count(e) as total from SecurityEvent e
            where e.eventTime >= :from and e.eventType <> com.securewatch.event.EventType.LOGIN_SUCCESS
            group by e.sourceIp order by count(e) desc, e.sourceIp""")
    List<SourceCount> topSources(Instant from, Pageable page);

    @Query("""
            select e.eventType as name, count(e) as total from SecurityEvent e
            where e.eventTime >= :from group by e.eventType order by count(e) desc""")
    List<TypeCount> countByType(Instant from);

    @Query("""
            select e.eventType as name, count(e) as total from SecurityEvent e
            where e.sourceIp = :ip group by e.eventType order by count(e) desc""")
    List<TypeCount> countByTypeForIp(String ip);

    interface IpSpan {
        long getTotal();
        Instant getFirstSeen();
        Instant getLastSeen();
    }

    @Query("""
            select count(e) as total, min(e.eventTime) as firstSeen, max(e.eventTime) as lastSeen
            from SecurityEvent e where e.sourceIp = :ip""")
    IpSpan spanForIp(String ip);

    @Query("""
            select distinct e.username from SecurityEvent e
            where e.sourceIp = :ip and e.username is not null order by e.username""")
    List<String> usernamesForIp(String ip, Pageable page);
}
