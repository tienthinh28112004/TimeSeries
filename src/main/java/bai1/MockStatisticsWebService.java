package bai1;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ThreadLocalRandom;

final class MockStatisticsWebService implements AutoCloseable {
    private final AtomicInteger requestCount = new AtomicInteger();
    private final HttpServer server;
    private final ExecutorService executor =
            Executors.newVirtualThreadPerTaskExecutor();
    private final ObjectMapper objectMapper = new ObjectMapper();

    MockStatisticsWebService() {
        try {
            this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            this.server.createContext("/stats", new StatsHandler());
            this.server.setExecutor(executor);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to start mock webservice", exception);
        }
    }

    void start() {
        server.start();
    }

    URI endpoint() {
        return URI.create("http://127.0.0.1:" +
                server.getAddress().getPort());
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }

    private final class StatsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            int count = requestCount.incrementAndGet();

            if ((count % 9) == 0) {
                byte[] errorBytes =
                        "{\"error\":\"temporary upstream error\"}".
                                getBytes(StandardCharsets.UTF_8);

                exchange.getResponseHeaders().set(
                        "Content-Type",
                        "application/json; charset=utf-8");
                exchange.sendResponseHeaders(503, errorBytes.length);

                try (OutputStream outputStream =
                             exchange.getResponseBody()) {
                    outputStream.write(errorBytes);
                }
                return;
            }

            if ((count % 7) == 0) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                }
            }

            int user = ThreadLocalRandom.current().nextInt(4000, 4501);

            StatisticsPayload payload = new StatisticsPayload(
                    user,
                    "mock-webservice",
                    count,
                    LocalDateTime.now().format(
                            DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            byte[] bytes = objectMapper.writeValueAsBytes(payload);
            exchange.getResponseHeaders().set("Content-Type",
                    "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream outputStream =
                         exchange.getResponseBody()) {
                outputStream.write(bytes);
            }
        }
    }
}
