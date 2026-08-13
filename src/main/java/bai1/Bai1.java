package bai1;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class Bai1 {
    private static final Logger logger = LoggerFactory.getLogger(Bai1.class);
    private static final double THRESHOLD_PERCENT = 2.0;
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(2);
    private static final Duration FORCE_FLUSH_AFTER = Duration.ofSeconds(12);
    private static final Duration API_TIMEOUT = Duration.ofMillis(10);

    public static void main(String[] args) {
        TimeSeriesCompressionDemo demo = new TimeSeriesCompressionDemo();
        demo.run(Duration.ofMinutes(1));
    }

    static final class TimeSeriesCompressionDemo {
        private final ScheduledExecutorService scheduler;
        private final MockStatisticsWebService apiServer;
        private final JsonApiClient apiClient;
        private final AtomicReference<Reading> lastLoggedReading = new AtomicReference<>();
        private final AtomicReference<Reading> pendingReading = new AtomicReference<>();
        private final AtomicBoolean forcedFlushScheduled = new AtomicBoolean(false);
        private final AtomicInteger sampleIndex = new AtomicInteger();

        TimeSeriesCompressionDemo() {
            this.scheduler = Executors.newSingleThreadScheduledExecutor(new DaemonThreadFactory("bai1-poller"));
            this.apiServer = new MockStatisticsWebService();
            this.apiServer.start();
            this.apiClient = new JsonApiClient(
                    apiServer.endpoint(),
                    API_TIMEOUT,
                    new ObjectMapper());
            ensureLogDirectory();
        }

        void run(Duration duration) {
            scheduler.scheduleAtFixedRate(this::safePoll, 0, POLL_INTERVAL.toMillis(), TimeUnit.MILLISECONDS);

            long deadline = System.nanoTime() + duration.toNanos();
            try {
                while (System.nanoTime() < deadline) {
                    TimeUnit.MILLISECONDS.sleep(200);
                }
            } catch (InterruptedException interruptedException) {
                Thread.currentThread().interrupt();
            } finally {
                shutdown();
                emitPendingReadingIfAny(true);
                apiServer.close();
            }
        }

        private void safePoll() {
            try {
                pollOnce();
            } catch (Exception exception) {
                if (exception instanceof java.net.http.HttpTimeoutException ||
                    exception instanceof java.net.ConnectException ||
                    exception instanceof java.net.SocketTimeoutException ||
                    (exception.getMessage() != null && exception.getMessage().toLowerCase().contains("timed out"))) {
                    logger.error("timeout: API request timed out");
                } else {
                    logger.error("content error: " + exception.getMessage());
                }
            }
        }

        private void pollOnce() throws IOException, InterruptedException {
            int invocation = sampleIndex.incrementAndGet();
            Reading currentReading = apiClient.fetchReading(invocation);
            Reading lastLogged = lastLoggedReading.get();

            if (lastLogged == null) {
                logReading(currentReading, true, "first");
                return;
            }

            long elapsedMillis = Duration.between(lastLogged.timestamp(), currentReading.timestamp()).toMillis();
            if (elapsedMillis >= FORCE_FLUSH_AFTER.toMillis()) {
                logReading(currentReading, false, "flush");
                return;
            }

            double percentGrowth = lastLogged.percentGrowth(currentReading);
            if (percentGrowth > THRESHOLD_PERCENT) {
                logReading(currentReading, true, "threshold");
                return;
            }

            pendingReading.set(currentReading);
        }

        private void emitPendingReadingIfAny(boolean finalFlush) {
            Reading pending = pendingReading.getAndSet(null);
            if (pending == null) {
                return;
            }

            Reading lastLogged = lastLoggedReading.get();
            if (lastLogged == null) {
                logReading(pending, true, finalFlush ? "final" : "flush");
                return;
            }

            double percentGrowth = lastLogged.percentGrowth(pending);
            boolean infoLevel = percentGrowth > THRESHOLD_PERCENT;
            String reason = finalFlush ? "final" : "flush";
            logReading(pending, infoLevel, reason);
        }

        private void logReading(Reading reading, boolean infoLevel, String reason) {
            lastLoggedReading.set(reading);
            pendingReading.set(null);

            String line = String.format(
                    "%s | level=%s | reason=%s | user=%d | source=%s | seq=%d",
                    reading.timestamp(),
                    infoLevel ? "INFO" : "DEBUG",
                    reason,
                    reading.user(),
                    reading.source(),
                    reading.sequence());
            if (infoLevel) {
                logger.info(line);
            } else {
                logger.debug(line);
            }
        }

        private void shutdown() {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(3, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException interruptedException) {
                Thread.currentThread().interrupt();
                scheduler.shutdownNow();
            }
        }

        private void ensureLogDirectory() {
            try {
                Files.createDirectories(Path.of("logs"));
            } catch (Exception exception) {
                logger.warn("Unable to create log directory", exception);
            }
        }
    }
}
