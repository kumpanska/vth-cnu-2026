package ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.rest;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.inject.Inject;
import org.jdbi.v3.core.Jdbi;

import java.time.Instant;

@Controller("/api/v1")
public class HealthController {

    private final Jdbi jdbi;

    @Inject
    public HealthController(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Serdeable
    public record HealthResponse(String status, String service, String database, String timestamp) {}

    @Get("/health")
    public HttpResponse<HealthResponse> health() {
        try {
            jdbi.withHandle(handle -> handle.createQuery("SELECT 1").mapTo(Integer.class).one());
            return HttpResponse.ok(new HealthResponse(
                    "UP",
                    "match-analytics-service",
                    "UP",
                    Instant.now().toString()
            ));
        } catch (Exception e) {
            return HttpResponse.status(HttpStatus.SERVICE_UNAVAILABLE).body(new HealthResponse(
                    "DOWN",
                    "match-analytics-service",
                    "DOWN",
                    Instant.now().toString()
            ));
        }
    }
}