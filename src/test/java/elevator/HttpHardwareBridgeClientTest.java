package elevator;

import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpHardwareBridgeClientTest {

    private Javalin app;
    private HttpHardwareBridgeClient client;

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

        app.post("/api/hardware/motor/move", ctx -> ctx.result("ok"));
        app.post("/api/hardware/motor/stop", ctx -> ctx.result("ok"));
        app.post("/api/hardware/doors/open", ctx -> ctx.result("ok"));
        app.post("/api/hardware/doors/close", ctx -> ctx.result("ok"));
        app.put("/api/hardware/display", ctx -> ctx.result("ok"));

        app.start(0);

        int port = app.jettyServer().server().getURI().getPort();

        client = new HttpHardwareBridgeClient(
                'B',
                "http://localhost:" + port + "/"
        );
    }

    @AfterEach
    void tearDown() {
        app.stop();
    }

    @Test
    void moveShouldSendPostRequest() {

        client.move(Direction.UP);

        assertEquals("POST", requestMethod);
        assertEquals(
                "/api/hardware/motor/move",
                requestPath
        );
        assertTrue(requestBody.contains("\"elevatorId\":\"B\""));
        assertTrue(requestBody.contains("\"direction\":\"UP\""));
    }

    @Test
    void stopShouldSendPostRequest() {

        client.stop();

        assertEquals("POST", requestMethod);
        assertEquals(
                "/api/hardware/motor/stop",
                requestPath
        );
        assertTrue(requestBody.contains("\"elevatorId\":\"B\""));
    }

    @Test
    void openDoorsShouldSendPostRequest() {

        client.openDoors();

        assertEquals("POST", requestMethod);
        assertEquals(
                "/api/hardware/doors/open",
                requestPath
        );
        assertTrue(requestBody.contains("\"elevatorId\":\"B\""));
        assertTrue(requestBody.contains("\"doorState\":\"OPEN\""));
    }

    @Test
    void closeDoorsShouldSendPostRequest() {

        client.closeDoors();

        assertEquals("POST", requestMethod);
        assertEquals(
                "/api/hardware/doors/close",
                requestPath
        );
        assertTrue(requestBody.contains("\"elevatorId\":\"B\""));
        assertTrue(requestBody.contains("\"doorState\":\"CLOSED\""));
    }

    @Test
    void updateDisplayShouldSendPutRequest() {

        client.updateDisplay(3, Direction.DOWN);

        assertEquals("PUT", requestMethod);
        assertEquals(
                "/api/hardware/display",
                requestPath
        );
        assertTrue(requestBody.contains("\"elevatorId\":\"B\""));
        assertTrue(requestBody.contains("\"currentFloor\":3"));
        assertTrue(requestBody.contains("\"direction\":\"DOWN\""));
    }

    @Test
    void shouldNormalizeTrailingSlashAndKeepElevatorId() {

        assertEquals(
                "http://localhost:"
                        + app.jettyServer().server().getURI().getPort(),
                client.getBaseUrl()
        );

        assertEquals('B', client.getElevatorId());
    }
}