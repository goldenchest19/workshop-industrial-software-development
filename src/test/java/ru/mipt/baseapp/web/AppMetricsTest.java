package ru.mipt.baseapp.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.Collection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "logging.file.name=${java.io.tmpdir}/baseapp-metrics-test.log"
})
@AutoConfigureMockMvc
class AppMetricsTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void shouldRegisterCustomPrometheusMetrics() {
        assertThat(meterRegistry.find("baseapp.log.requests").counter()).isNotNull();
        assertThat(meterRegistry.find("baseapp.log.requests.success").counter()).isNotNull();
        assertThat(meterRegistry.find("baseapp.log.requests.failure").counter()).isNotNull();
        assertThat(meterRegistry.find("baseapp.log.request.duration").timer()).isNotNull();
    }

    @Test
    void shouldPublishCustomLogMetricsAfterRequests() throws Exception {
        mockMvc.perform(post("/log")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"hello metrics"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/log")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":""}
                                """))
                .andExpect(status().isBadRequest());

        Counter totalCounter = meterRegistry.find("baseapp.log.requests").counter();
        Counter successCounter = meterRegistry.find("baseapp.log.requests.success").counter();
        Counter failureCounter = meterRegistry.find("baseapp.log.requests.failure").counter();
        Collection<Timer> requestTimers = meterRegistry.find("baseapp.log.request.duration").timers();

        assertThat(totalCounter).isNotNull();
        assertThat(successCounter).isNotNull();
        assertThat(failureCounter).isNotNull();
        assertThat(requestTimers).isNotEmpty();

        assertThat(totalCounter.count()).isEqualTo(2.0);
        assertThat(successCounter.count()).isEqualTo(1.0);
        assertThat(failureCounter.count()).isEqualTo(1.0);
        long totalTimedRequests = requestTimers.stream()
                .mapToLong(Timer::count)
                .sum();
        assertThat(totalTimedRequests).isEqualTo(2L);
    }
}
