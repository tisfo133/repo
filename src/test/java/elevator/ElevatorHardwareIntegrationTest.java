package elevator;

import common.Direction;
import common.ElevatorConfigDto;
import common.ElevatorEventDto;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ElevatorHardwareIntegrationTest {

    private Javalin app;
    private RecordingHardwareBridgeClient hardwareClient;
    private int port;

    @BeforeEach
    void setUp() {
        ElevatorApiController.resetState();

        hardwareClient = new RecordingHardwareBridgeClient();

        app = ElevatorApiController.createApp(
                hardwareClient,
                new EvaluationMetricsClient() {

                    @Override
                    public void sendEvent(ElevatorEventDto event) {
                    }

                    @Override
                    public void sendMetric(
                            String metricName,
                            double value) {
                    }
                });

        app.start(0);
        port = app.port();
    }

    @AfterEach
    void tearDown() {
        app.stop();
    }

    @Test
    void stopCommandShouldMoveHardwareUp() throws Exception {
        String requestBody =
                "{\"elevatorId\":\"A\",\"targetFloor\":3}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:"
                                + port
                                + "/api/elevator/A/stop"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response =
                HttpClient.newHttpClient()
                        .send(
                                request,
                                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertEquals(1, hardwareClient.moveCalls);
        assertEquals(Direction.UP, hardwareClient.lastDirection);
    }

    private static class RecordingHardwareBridgeClient
            implements HardwareBridgeClient {

        private int moveCalls;
        private Direction lastDirection;

        @Override
        public void move(Direction direction) {
            moveCalls++;
            lastDirection = direction;
        }

        @Override
        public void stop() {
        }

        @Override
        public void openDoors() {
        }

        @Override
        public void closeDoors() {
        }

        @Override
        public void updateDisplay(
                int currentFloor,
                Direction direction) {
        }

        @Override
        public boolean sendElevatorEvent(ElevatorEventDto event) {
            return true;
        }

        @Override
        public boolean sendConfiguration(ElevatorConfigDto config) {
            return true;
        }
    }
}