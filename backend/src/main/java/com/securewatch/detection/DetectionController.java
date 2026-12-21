package com.securewatch.detection;

import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditService;
import com.securewatch.common.ApiException;
import com.securewatch.common.Severity;
import com.securewatch.event.EventType;
import com.securewatch.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Everyone can read the rules. Changing them, scanning and simulating is admin only (see SecurityConfig). */
@RestController
@RequestMapping("/api/detection")
@RequiredArgsConstructor
public class DetectionController {

    private final DetectionRuleRepository rules;
    private final DetectionService detection;
    private final AttackSimulator simulator;
    private final AuditService audit;

    public record RuleView(RuleCode code, String title, String description, String mitreId, String mitreName,
                           List<EventType> eventTypes, int threshold, int windowMinutes, Severity severity,
                           boolean enabled, Instant updatedAt) {
        static RuleView of(DetectionRule r) {
            RuleCode c = r.getCode();
            return new RuleView(c, c.getTitle(), c.getDescription(), c.getMitreId(), c.getMitreName(),
                    c.getEventTypes().stream().sorted().toList(), r.getThreshold(), r.getWindowMinutes(),
                    r.getSeverity(), r.isEnabled(), r.getUpdatedAt());
        }
    }

    public record RuleUpdate(
            @NotNull(message = "is required") @Min(value = 2, message = "must be at least 2")
            @Max(value = 1000, message = "must be at most 1000") Integer threshold,
            @NotNull(message = "is required") @Min(value = 1, message = "must be at least 1")
            @Max(value = 1440, message = "must be at most 1440") Integer windowMinutes,
            @NotNull(message = "is required") Severity severity,
            @NotNull(message = "is required") Boolean enabled) {}

    public record ScanResult(List<Long> newAlertIds) {}

    public record SimulationRequest(@NotNull(message = "is required") AttackSimulator.Scenario scenario) {}

    @GetMapping("/rules")
    public List<RuleView> list() {
        return rules.findAll().stream().sorted(Comparator.comparing(DetectionRule::getCode)).map(RuleView::of).toList();
    }

    @PutMapping("/rules/{code}")
    @Transactional
    public RuleView update(@PathVariable RuleCode code, @Valid @RequestBody RuleUpdate change,
                           @AuthenticationPrincipal CurrentUser user) {
        DetectionRule rule = rules.findById(code).orElseThrow(() -> ApiException.notFound("Rule"));
        String before = summary(rule);
        rule.setThreshold(change.threshold());
        rule.setWindowMinutes(change.windowMinutes());
        rule.setSeverity(change.severity());
        rule.setEnabled(change.enabled());
        rule.setUpdatedAt(Instant.now());
        audit.record(AuditAction.RULE_UPDATED, user.username(), true, "RULE", code, before + " → " + summary(rule));
        return RuleView.of(rule);
    }

    @PostMapping("/scan")
    public ScanResult scan(@AuthenticationPrincipal CurrentUser user) {
        List<Long> created = detection.scanAll();
        audit.record(AuditAction.DETECTION_RUN, user.username(), created.size() + " new alerts");
        return new ScanResult(created);
    }

    @PostMapping("/simulate")
    public AttackSimulator.Result simulate(@Valid @RequestBody SimulationRequest request,
                                           @AuthenticationPrincipal CurrentUser user) {
        AttackSimulator.Result result = simulator.run(request.scenario());
        audit.record(AuditAction.ATTACK_SIMULATED, user.username(),
                request.scenario() + " from " + result.sourceIp() + ", " + result.events() + " events");
        return result;
    }

    private static String summary(DetectionRule r) {
        return r.getThreshold() + " in " + r.getWindowMinutes() + " min, " + r.getSeverity()
                + (r.isEnabled() ? ", on" : ", off");
    }
}
