package com.securewatch.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.securewatch.common.IpAddresses;
import java.io.IOException;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class EventCsvTest {

    private static final String HEADER = "event_time,source_ip,event_type,severity,username,endpoint,description\n";

    @Test
    void keepsGoodRowsAndExplainsBadOnes() throws IOException {
        EventCsv.Parsed parsed = EventCsv.read(new StringReader(HEADER
                + "2026-01-01T10:00:00Z,10.0.0.1,login_failed,LOW,bob,/login,Failed login\n"
                + "2026-01-01T10:00:00Z,999.0.0.1,LOGIN_FAILED,LOW,bob,/login,Failed login\n"
                + "yesterday,10.0.0.1,LOGIN_FAILED,LOW,bob,/login,Failed login\n"
                + "2026-01-01T10:00:00Z,10.0.0.1,NOPE,LOW,bob,/login,Failed login\n"
                + "2026-01-01T10:00:00Z,10.0.0.1\n"));
        assertThat(parsed.events()).hasSize(1);
        assertThat(parsed.errors()).hasSize(4);
        assertThat(parsed.errors().get(0)).contains("source_ip");
    }

    @Test
    void reportsAMissingColumn() throws IOException {
        assertThat(EventCsv.read(new StringReader("a,b\n1,2\n")).errors()).containsExactly("Missing column: event_time");
    }

    @Test
    void neutralisesSpreadsheetFormulas() {
        assertThat(EventCsv.safe("=HYPERLINK(\"http://evil.example\")")).startsWith("'=");
        assertThat(EventCsv.safe("normal text")).isEqualTo("normal text");
    }

    @Test
    void acceptsOnlyRealIpAddresses() {
        assertThat(IpAddresses.normalize(" 192.168.1.1 ")).contains("192.168.1.1");
        assertThat(IpAddresses.normalize("::1")).isPresent();
        assertThat(IpAddresses.normalize("256.1.1.1")).isEmpty();
        assertThat(IpAddresses.normalize("example.com")).isEmpty();
        assertThat(IpAddresses.normalize("1.1.1.1' OR 1=1")).isEmpty();
    }
}
