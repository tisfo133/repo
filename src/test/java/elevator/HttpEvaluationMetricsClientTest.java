package elevator;

import common.ElevatorEventDto;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpEvaluationMetricsClientTest {

    private Javalin app;
    private HttpEvaluationMetricsClient client;

    private String requestMethod;
    private String requestPath;
    private String requestBody;

    @BeforeEach
    void setUp() {

        app = Javalin.create();

        app.before(ctx -> {
            requestMethod = ctx.method().toString();
            requestPath = ctx.path();
            requestBody = ctx.body();
        });

        app.post("/api/evaluation/events", ctx -> ctx.result("ok"));
        app.post("/api/evaluation/metrics", ctx -> ctx.result("ok"));

        app.start(0);

        int port = app.jettyServer().server().getURI().getPort();

        client = new HttpEvaluationMetricsClient(
                'B',
                "http://localhost:" + port + "/"
        );
    }

    @AfterEach
    void tearDown() {
        app.stop();
    }

    @Test
    void sendEventShouldSendPostRequest() {

        ElevatorEventDto event = new ElevatorEventDto(
                'B',
                System.currentTimeMillis(),
                "FLOOR_REACHED",
                4
        );

        client.sendEvent(event);

        assertEquals("POST", requestMethod);
        assertEquals(
                "/api/evaluation/events",
                requestPath
        );
        assertTrue(requestBody.contains("\"elevatorId\":\"B\""));
        assertTrue(requestBody.contains("\"eventType\":\"FLOOR_REACHED\""));
        assertTrue(requestBody.contains("\"floor\":4"));
    }

    @Test
    void sendMetricShouldSendPostRequest() {

        client.sendMetric(
                "DOOR_OPERATION_TIME_MS",
                1500.0
        );

        assertEquals("POST", requestMethod);
        assertEquals(
                "/api/evaluation/metrics",
                requestPath
        );
        assertTrue(requestBody.contains("\"elevatorId\":\"B\""));
        assertTrue(
                requestBody.contains(
                        "\"metricName\":\"DOOR_OPERATION_TIME_MS\""
                )
        );
        assertTrue(requestBody.contains("\"value\":1500.0"));
    }

    @Test
    void shouldNormalizeTrailingSlash() {

        assertEquals(
                "http://localhost:"
                        + app.jettyServer().server().getURI().getPort(),
                client.getEvaluationBaseUrl()
        );
    }
}
