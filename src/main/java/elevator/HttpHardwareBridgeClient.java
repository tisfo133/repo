package elevator;

import elevator.Direction;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class HttpHardwareBridgeClient implements HardwareBridgeClient {

    private final String baseUrl;
    private final char elevatorId;
    private final HttpClient httpClient;

    public HttpHardwareBridgeClient(char elevatorId) {
        this(elevatorId, "http://localhost:7003");
    }

    public HttpHardwareBridgeClient(char elevatorId, String baseUrl) {
        this.elevatorId = elevatorId;
        this.baseUrl = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        this.httpClient = HttpClient.newHttpClient();
    }

    @Override
    public void move(Direction direction) {
        sendPost(
                "/api/hardware/motor/move",
                "{\"elevatorId\":\"" + elevatorId
                        + "\",\"direction\":\"" + direction + "\"}"
        );
    }

    @Override
    public void stop() {
        sendPost(
                "/api/hardware/motor/stop",
                "{\"elevatorId\":\"" + elevatorId + "\"}"
        );
    }

    @Override
    public void openDoors() {
        sendPost(
                "/api/hardware/doors/open",
                "{\"elevatorId\":\"" + elevatorId
                        + "\",\"doorState\":\"OPEN\"}"
        );
    }

    @Override
    public void closeDoors() {
        sendPost(
                "/api/hardware/doors/close",
                "{\"elevatorId\":\"" + elevatorId
                        + "\",\"doorState\":\"CLOSED\"}"
        );
    }

    @Override
    public void updateDisplay(int currentFloor, Direction direction) {
        sendPut(
                "/api/hardware/display",
                "{\"elevatorId\":\"" + elevatorId
                        + "\",\"currentFloor\":" + currentFloor
                        + ",\"direction\":\"" + direction + "\"}"
        );
    }

    private void sendPost(String path, String json) {
        sendRequest("POST", path, json);
    }

    private void sendPut(String path, String json) {
        sendRequest("PUT", path, json);
    }

    private void sendRequest(String method, String path, String json) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .header("Content-Type", "application/json")
                    .method(
                            method,
                            HttpRequest.BodyPublishers.ofString(json)
                    )
                    .build();

            httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            System.err.println(
                    "ÃŽâ€˜Ãâ‚¬ÃŽÂ¿Ãâ€žÃâ€¦Ãâ€¡ÃŽÂ¯ÃŽÂ± ÃŽÂµÃâ‚¬ÃŽÂ¹ÃŽÂºÃŽÂ¿ÃŽÂ¹ÃŽÂ½Ãâ€°ÃŽÂ½ÃŽÂ¯ÃŽÂ±Ãâ€š ÃŽÂ¼ÃŽÂµ Ãâ€žÃŽÂ¿ Hardware: "
                            + e.getMessage()
            );
        }
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public char getElevatorId() {
        return elevatorId;
    }
}

