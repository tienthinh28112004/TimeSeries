package bai1;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

final class JsonApiClient {
    private final URI endpoint;
    private final Duration timeout;
    private final ObjectMapper objectMapper;
    private final HttpClient client;

    JsonApiClient(URI endpoint, Duration timeout, ObjectMapper objectMapper) {
        this.endpoint = Objects.requireNonNull(endpoint, "endpoint");
        this.timeout = timeout;
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        this.client = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
    }

    Reading fetchReading(int sequence) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(endpoint.resolve("/stats?sequence=" + sequence))
                .timeout(timeout)
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("HTTP error " + response.statusCode() + ": " + response.body());
        }

        StatisticsPayload payload = objectMapper.readValue(response.body(), StatisticsPayload.class);
        if (payload == null) {
            throw new IOException("Empty JSON payload");
        }

        return new Reading(payload.user(), payload.source(), payload.seq(), Instant.now());
    }
}
