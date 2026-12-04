package ua.cdu.edu.fotius.fspm.valorant.rank.infrastructure.rest;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

@Controller("/api/v1")
public class HealthController {

    @Serdeable
    public record HealthResponse(String status, String service, String timestamp) {}

    @Get("/health")
    public HttpResponse<HealthResponse> health() {
        return HttpResponse.ok(new HealthResponse(
                "UP",
                "rank-calculator-service",
                Instant.now().toString()
        ));
    }
}