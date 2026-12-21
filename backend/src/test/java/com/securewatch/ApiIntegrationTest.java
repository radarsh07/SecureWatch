package com.securewatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.securewatch.audit.AuditService;
import com.securewatch.security.SessionService;
import com.securewatch.user.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Runs the whole application against an in-memory database, through the real security filters. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    private static final String ADMIN = "{\"username\":\"admin\",\"password\":\"Admin@12345\"}";
    private static final String ANALYST = "{\"username\":\"analyst\",\"password\":\"Analyst@12345\"}";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AuditService audit;
    @Autowired JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.header("X-Requested-With", "SecureWatch").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockHttpServletRequestBuilder from(MockHttpServletRequestBuilder request, String ip) {
        return request.with(r -> {
            r.setRemoteAddr(ip);
            return r;
        });
    }

    private Cookie login(String body) throws Exception {
        return mvc.perform(json(post("/api/auth/login"), body)).andExpect(status().isOk())
                .andReturn().getResponse().getCookie(SessionService.COOKIE);
    }

    private static <T> T read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    // ---- authentication ----

    @Test
    void passwordsAreStoredAsBcryptHashes() {
        assertThat(users.findByUsername("admin").orElseThrow().getPasswordHash()).startsWith("$2a$12$");
    }

    @Test
    void loginSetsAProtectedCookieAndNeverReturnsTheHash() throws Exception {
        mvc.perform(json(post("/api/auth/login"), ADMIN))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly(SessionService.COOKIE, true))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andExpect(jsonPath("$.role", is("ADMIN")))
                .andExpect(content().string(not(containsString("$2a$"))));
    }

    @Test
    void anonymousAndTamperedSessionsAreRejected() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        Cookie session = login(ANALYST);
        session.setValue(session.getValue() + "x");
        mvc.perform(get("/api/dashboard").cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsTheSessionOnTheServer() throws Exception {
        Cookie session = login(ANALYST);
        mvc.perform(json(post("/api/auth/logout"), "").cookie(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedFailedLoginsAreBlockedAndRaiseAnAlert() throws Exception {
        String ip = "198.51.100.250";
        String wrong = "{\"username\":\"admin\",\"password\":\"wrong\"}";
        for (int i = 0; i < 5; i++) {
            mvc.perform(from(json(post("/api/auth/login"), wrong), ip)).andExpect(status().isUnauthorized());
        }
        mvc.perform(from(json(post("/api/auth/login"), ADMIN), ip)).andExpect(status().isTooManyRequests());

        Cookie admin = login(ADMIN); // another address is not affected
        mvc.perform(get("/api/alerts").param("q", ip).cookie(admin))
                .andExpect(jsonPath("$.items[*].ruleCode", hasItem("BRUTE_FORCE_LOGIN")));
        mvc.perform(get("/api/audit").param("q", ip).param("action", "LOGIN_FAILED").cookie(admin))
                .andExpect(jsonPath("$.total", is(5)));
    }

    // ---- access control ----

    @Test
    void analystCannotReachAdminFeatures() throws Exception {
        Cookie analyst = login(ANALYST);
        String ip = "198.51.100.251";
        mvc.perform(from(get("/api/audit").cookie(analyst), ip)).andExpect(status().isForbidden());
        mvc.perform(from(get("/api/users").cookie(analyst), ip)).andExpect(status().isForbidden());
        mvc.perform(from(json(post("/api/detection/scan"), "{}").cookie(analyst), ip)).andExpect(status().isForbidden());
        mvc.perform(from(json(put("/api/detection/rules/INJECTION_ATTACK"), "{}").cookie(analyst), ip))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/users/assignees").cookie(analyst)).andExpect(status().isOk());
        // The denied requests became security events themselves.
        mvc.perform(get("/api/events").param("ip", ip).cookie(analyst))
                .andExpect(jsonPath("$.total", is(4)))
                .andExpect(jsonPath("$.items[*].eventType", everyItem(is("UNAUTHORIZED_ACCESS"))));
    }

    @Test
    void changesWithoutTheCustomHeaderAreRefused() throws Exception {
        Cookie admin = login(ADMIN);
        mvc.perform(post("/api/detection/scan").cookie(admin)).andExpect(status().isForbidden());
    }

    @Test
    void changingARoleEndsThatUsersSessions() throws Exception {
        Cookie admin = login(ADMIN);
        long id = JsonPath.parse(mvc.perform(json(post("/api/users"),
                        "{\"username\":\"temp.user\",\"fullName\":\"Temp User\",\"role\":\"ADMIN\",\"password\":\"Temporary123\"}")
                        .cookie(admin)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).read("$.id", Long.class);
        Cookie temp = login("{\"username\":\"temp.user\",\"password\":\"Temporary123\"}");
        mvc.perform(get("/api/audit").cookie(temp)).andExpect(status().isOk());
        mvc.perform(json(patch("/api/users/" + id), "{\"fullName\":\"Temp User\",\"role\":\"ANALYST\",\"enabled\":true}")
                .cookie(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/audit").cookie(temp)).andExpect(status().isUnauthorized());
    }

    @Test
    void weakPasswordsAreRefused() throws Exception {
        mvc.perform(json(post("/api/users"),
                        "{\"username\":\"weak\",\"fullName\":\"Weak\",\"role\":\"ANALYST\",\"password\":\"short\"}")
                        .cookie(login(ADMIN)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.password").exists());
    }

    // ---- events ----

    @Test
    void eventsCanBeFilteredAndInjectionTextIsJustText() throws Exception {
        Cookie analyst = login(ANALYST);
        mvc.perform(get("/api/events").param("severity", "CRITICAL").cookie(analyst))
                .andExpect(jsonPath("$.items", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.items[*].severity", everyItem(is("CRITICAL"))));
        mvc.perform(get("/api/events").param("q", "zzz' OR '1'='1").cookie(analyst))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total", is(0)));
        mvc.perform(get("/api/events").param("q", "%").cookie(analyst)).andExpect(jsonPath("$.total", is(0)));
        mvc.perform(get("/api/events").param("severity", "NOPE").cookie(analyst)).andExpect(status().isBadRequest());
    }

    @Test
    void eventUpdatesAreAuditedAndStaleOnesRefused() throws Exception {
        Cookie admin = login(ADMIN);
        ResultActions created = mvc.perform(json(post("/api/events"),
                "{\"sourceIp\":\"192.0.2.10\",\"eventType\":\"MALWARE_DETECTED\",\"severity\":\"LOW\",\"description\":\"Test\"}")
                .cookie(admin)).andExpect(status().isCreated());
        int id = read(created, "$.event.id");
        String change = "{\"severity\":\"HIGH\",\"status\":\"IN_REVIEW\",\"notes\":\"checking\",\"version\":0}";
        mvc.perform(json(patch("/api/events/" + id), change).cookie(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.severity", is("HIGH")))
                .andExpect(jsonPath("$.version", is(1)));
        mvc.perform(json(patch("/api/events/" + id), change).cookie(admin)).andExpect(status().isConflict());
        mvc.perform(get("/api/audit").param("action", "EVENT_UPDATED").cookie(admin))
                .andExpect(jsonPath("$.items[0].details", containsString("severity LOW → HIGH")));
    }

    @Test
    void invalidEventsAreRefused() throws Exception {
        Cookie admin = login(ADMIN);
        mvc.perform(json(post("/api/events"),
                "{\"sourceIp\":\"not-an-ip\",\"eventType\":\"PORT_SCAN\",\"severity\":\"LOW\",\"description\":\"x\"}")
                .cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/events"), "{\"sourceIp\":\"10.0.0.1\"}").cookie(admin))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.description").exists());
    }

    @Test
    void csvImportRunsDetection() throws Exception {
        StringBuilder csv = new StringBuilder("event_time,source_ip,event_type,severity,description\n");
        for (int i = 0; i < 6; i++) {
            csv.append("2026-01-05T10:0").append(i).append(":00Z,192.0.2.222,UNAUTHORIZED_ACCESS,LOW,Denied\n");
        }
        mvc.perform(multipart("/api/events/import")
                        .file(new MockMultipartFile("file", "e.csv", "text/csv", csv.toString().getBytes()))
                        .header("X-Requested-With", "SecureWatch").cookie(login(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported", is(6))).andExpect(jsonPath("$.newAlertIds", hasSize(1)));
    }

    // ---- detection and alerts ----

    @Test
    void sampleDataTriggersEveryRuleAndRescanningAddsNothing() throws Exception {
        Cookie admin = login(ADMIN);
        List<String> rules = read(mvc.perform(get("/api/alerts").param("size", "100").cookie(admin)),
                "$.items[*].ruleCode");
        assertThat(rules).contains("BRUTE_FORCE_LOGIN", "PASSWORD_SPRAYING", "LOGIN_AFTER_FAILURES",
                "PROTECTED_ENDPOINT_PROBE", "INJECTION_ATTACK", "PORT_SCAN_ACTIVITY", "BULK_DATA_EXPORT",
                "RATE_LIMIT_ABUSE");
        mvc.perform(json(post("/api/detection/scan"), "{}").cookie(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.newAlertIds", hasSize(0)));
    }

    @Test
    void closingAnAlertNeedsANoteAndIsAudited() throws Exception {
        Cookie admin = login(ADMIN);
        ResultActions attack = mvc.perform(json(post("/api/detection/simulate"), "{\"scenario\":\"INJECTION\"}")
                .cookie(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.newAlertIds", hasSize(1)));
        int id = read(attack, "$.newAlertIds[0]");

        Cookie analyst = login(ANALYST);
        mvc.perform(json(put("/api/alerts/" + id + "/status"), "{\"status\":\"RESOLVED\"}").cookie(analyst))
                .andExpect(status().isBadRequest());
        mvc.perform(json(put("/api/alerts/" + id + "/status"), "{\"status\":\"RESOLVED\",\"note\":\"Blocked\"}")
                        .cookie(analyst))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alert.status", is("RESOLVED")))
                .andExpect(jsonPath("$.notes[0].body", is("Blocked")))
                .andExpect(jsonPath("$.history[*].details", hasItem("OPEN → RESOLVED")));
        // Closed evidence does not raise the alarm again.
        mvc.perform(json(post("/api/detection/scan"), "{}").cookie(admin))
                .andExpect(jsonPath("$.newAlertIds", hasSize(0)));
    }

    @Test
    void dashboardAndIpProfileAddUp() throws Exception {
        Cookie analyst = login(ANALYST);
        ResultActions dashboard = mvc.perform(get("/api/dashboard").param("range", "WEEK").cookie(analyst))
                .andExpect(status().isOk()).andExpect(jsonPath("$.timeline", hasSize(28)));
        List<Integer> counts = read(dashboard, "$.timeline[*].counts.*");
        int inRange = read(dashboard, "$.eventsInRange");
        assertThat(counts.stream().mapToInt(Integer::intValue).sum()).isEqualTo(inRange).isPositive();
        mvc.perform(get("/api/ips/203.0.113.45").cookie(analyst))
                .andExpect(status().isOk()).andExpect(jsonPath("$.riskScore", greaterThan(0)));
        mvc.perform(get("/api/ips/nonsense").cookie(analyst)).andExpect(status().isBadRequest());
    }

    // ---- audit ----

    @Test
    void auditChainDetectsTampering() {
        audit.record(com.securewatch.audit.AuditAction.LOGOUT, "tester", "tamper test");
        assertThat(audit.verify().intact()).isTrue();
        Long id = jdbc.queryForObject("select max(id) from audit_logs where actor = 'tester'", Long.class);
        jdbc.update("update audit_logs set details = 'changed' where id = ?", id);
        assertThat(audit.verify()).satisfies(r -> {
            assertThat(r.intact()).isFalse();
            assertThat(r.brokenAtId()).isEqualTo(id);
        });
        jdbc.update("update audit_logs set details = 'tamper test' where id = ?", id);
        assertThat(audit.verify().intact()).isTrue();
    }
}
