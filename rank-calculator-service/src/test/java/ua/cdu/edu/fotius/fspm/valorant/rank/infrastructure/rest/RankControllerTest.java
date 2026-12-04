package ua.cdu.edu.fotius.fspm.valorant.rank.infrastructure.rest;

import io.micronaut.context.annotation.Property;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@MicronautTest
@Property(name = "micronaut.server.port", value = "-1")
class RankControllerTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    @DisplayName("GIVEN rank-calculator-service is running WHEN GET /api/v1/health THEN 200 OK with UP status")
    void testHealthEndpointReturns200() {
        var req = HttpRequest.GET("/api/v1/health");
        var res = client.toBlocking().exchange(req, String.class);

        assertEquals(HttpStatus.OK, res.getStatus());
        String body = res.body();
        assertNotNull(body);
        assertTrue(body.contains("\"status\":\"UP\""));
    }
}