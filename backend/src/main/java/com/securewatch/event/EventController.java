package com.securewatch.event;

import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditService;
import com.securewatch.common.ApiException;
import com.securewatch.common.PageResponse;
import com.securewatch.common.Requests;
import com.securewatch.event.EventDtos.EventUpdate;
import com.securewatch.event.EventDtos.EventView;
import com.securewatch.event.EventDtos.NewEvent;
import com.securewatch.security.CurrentUser;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private static final int EXPORT_LIMIT = 5000;
    /** Only these names can be used for sorting; anything else falls back to the event time. */
    private static final Map<String, String> SORTABLE = Map.of(
            "eventTime", "eventTime", "sourceIp", "sourceIp", "eventType", "eventType",
            "severity", "severityRank", "status", "status");

    private final EventRepository events;
    private final EventService service;
    private final AuditService audit;

    public record ImportResult(int imported, List<Long> newAlertIds, List<String> errors) {}

    public record CreateResult(EventView event, List<Long> newAlertIds) {}

    @GetMapping
    PageResponse<EventView> list(EventFilter filter,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "25") int size,
                                 @RequestParam(defaultValue = "eventTime") String sort,
                                 @RequestParam(defaultValue = "desc") String dir) {
        return PageResponse.of(
                events.findAll(filter.toSpecification(), Requests.page(page, size, sorting(sort, dir))), EventView::of);
    }

    @GetMapping("/{id}")
    EventView get(@PathVariable long id) {
        return events.findById(id).map(EventView::of).orElseThrow(() -> ApiException.notFound("Event " + id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CreateResult create(@Valid @RequestBody NewEvent input, @AuthenticationPrincipal CurrentUser user) {
        EventService.IngestResult result = service.ingest(List.of(input));
        SecurityEvent event = result.events().get(0);
        audit.record(AuditAction.EVENT_CREATED, user.username(), true, "EVENT", event.getId(),
                event.getEventType() + " from " + event.getSourceIp());
        return new CreateResult(EventView.of(event), result.newAlertIds());
    }

    @PatchMapping("/{id}")
    EventView update(@PathVariable long id, @Valid @RequestBody EventUpdate change,
                     @AuthenticationPrincipal CurrentUser user) {
        return service.update(id, change, user.username());
    }

    @GetMapping("/export")
    ResponseEntity<String> export(EventFilter filter, @AuthenticationPrincipal CurrentUser user) throws IOException {
        List<SecurityEvent> rows = events.findAll(filter.toSpecification(),
                PageRequest.of(0, EXPORT_LIMIT, sorting("eventTime", "desc"))).getContent();
        StringWriter csv = new StringWriter();
        EventCsv.write(csv, rows);
        audit.record(AuditAction.EVENTS_EXPORTED, user.username(), rows.size() + " events exported");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"securewatch-events.csv\"")
                .body(csv.toString());
    }

    /** Admin only (see SecurityConfig). */
    @PostMapping("/import")
    ImportResult importCsv(@RequestParam MultipartFile file, @AuthenticationPrincipal CurrentUser user)
            throws IOException {
        EventCsv.Parsed parsed;
        try (var reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8)) {
            parsed = EventCsv.read(reader);
        }
        if (parsed.events().isEmpty()) {
            throw ApiException.badRequest(parsed.errors().isEmpty() ? "The file has no events."
                    : "Nothing was imported. " + parsed.errors().get(0));
        }
        List<Long> alertIds = service.ingest(parsed.events()).newAlertIds();
        audit.record(AuditAction.EVENTS_IMPORTED, user.username(),
                parsed.events().size() + " events imported, " + parsed.errors().size() + " problems reported");
        return new ImportResult(parsed.events().size(), alertIds, parsed.errors().stream().limit(20).toList());
    }

    private static Sort sorting(String sort, String dir) {
        Sort.Direction direction = "asc".equalsIgnoreCase(dir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, SORTABLE.getOrDefault(sort, "eventTime")).and(Sort.by(direction, "id"));
    }
}
