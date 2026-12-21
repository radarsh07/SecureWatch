package com.securewatch.alert;

import com.securewatch.alert.AlertDtos.AlertDetail;
import com.securewatch.alert.AlertDtos.AlertView;
import com.securewatch.alert.AlertDtos.Assignment;
import com.securewatch.alert.AlertDtos.NewNote;
import com.securewatch.alert.AlertDtos.StatusChange;
import com.securewatch.common.PageResponse;
import com.securewatch.common.Requests;
import com.securewatch.common.Severity;
import com.securewatch.security.CurrentUser;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final AlertRepository alerts;
    private final AlertService service;

    @GetMapping
    PageResponse<AlertView> list(@RequestParam(required = false) String q,
                                 @RequestParam(required = false) List<AlertStatus> status,
                                 @RequestParam(required = false) List<Severity> severity,
                                 @RequestParam(defaultValue = "false") boolean mine,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "25") int size,
                                 @AuthenticationPrincipal CurrentUser user) {
        Specification<Alert> filter = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                where.add(cb.like(cb.lower(root.get("title")), Requests.likePattern(q), '\\'));
            }
            if (status != null && !status.isEmpty()) {
                where.add(root.get("status").in(status));
            }
            if (severity != null && !severity.isEmpty()) {
                where.add(root.get("severity").in(severity));
            }
            if (mine) {
                where.add(cb.equal(root.get("assignee").get("id"), user.id()));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        Sort sort = Sort.by(Sort.Direction.DESC, "severityRank", "lastSeen", "id");
        return PageResponse.of(alerts.findAll(filter, Requests.page(page, size, sort)), AlertView::of);
    }

    @GetMapping("/{id}")
    AlertDetail get(@PathVariable long id) {
        return service.detail(id);
    }

    @PutMapping("/{id}/status")
    AlertDetail changeStatus(@PathVariable long id, @Valid @RequestBody StatusChange change,
                             @AuthenticationPrincipal CurrentUser user) {
        return service.changeStatus(id, change, user.username());
    }

    @PutMapping("/{id}/assignee")
    AlertDetail assign(@PathVariable long id, @RequestBody Assignment assignment,
                       @AuthenticationPrincipal CurrentUser user) {
        return service.assign(id, assignment.userId(), user.username());
    }

    @PostMapping("/{id}/notes")
    AlertDetail addNote(@PathVariable long id, @Valid @RequestBody NewNote note,
                        @AuthenticationPrincipal CurrentUser user) {
        return service.addNote(id, note.body(), user.username());
    }
}
