package ru.mipt.baseapp.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class LogMetricsFilter extends OncePerRequestFilter {

    private static final String LOG_PATH = "/log";

    private final Counter totalRequests;
    private final Counter successfulRequests;
    private final Counter failedRequests;
    private final MeterRegistry meterRegistry;

    public LogMetricsFilter(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.totalRequests = Counter.builder("baseapp.log.requests")
                .description("Total number of /log calls")
                .register(meterRegistry);
        this.successfulRequests = Counter.builder("baseapp.log.requests.success")
                .description("Successful /log calls")
                .register(meterRegistry);
        this.failedRequests = Counter.builder("baseapp.log.requests.failure")
                .description("Failed /log calls")
                .register(meterRegistry);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !(HttpMethod.POST.matches(request.getMethod()) && LOG_PATH.equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        totalRequests.increment();
        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            filterChain.doFilter(request, response);
        } finally {
            boolean successful = response.getStatus() < 400;
            if (successful) {
                successfulRequests.increment();
            } else {
                failedRequests.increment();
            }

            sample.stop(Timer.builder("baseapp.log.request.duration")
                    .description("Processing time for /log requests")
                    .tag("outcome", successful ? "success" : "failure")
                    .register(meterRegistry));
        }
    }
}
