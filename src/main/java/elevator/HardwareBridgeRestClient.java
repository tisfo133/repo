package elevator;

import com.fasterxml.jackson.databind.ObjectMapper;
import common.Direction;
import common.ElevatorConfigDto;
import common.ElevatorEventDto;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REST client implementing outbound communication between an elevator
 * controller and the elevator hardware/simulator endpoints.
 */
public class HardwareBridgeRestClient implements HardwareBridgeClient {

  public static final String DEFAULT_HARDWARE_URL = "http://localhost:7003";
  private static final String DEFAULT_ELEVATOR_ID = "A";
  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

  private final HttpClient httpClient;
  private final ObjectMapper mapper;
  private final String baseUrl;
  private final String elevatorId;

  /**
   * Creates a hardware client targeting the default URL and elevator "A".
   */
  public HardwareBridgeRestClient() {
    this(DEFAULT_HARDWARE_URL, DEFAULT_ELEVATOR_ID);
  }

  /**
   * Creates a hardware client targeting the given base URL for elevator "A".
   *
   * @param baseUrl base URL of the hardware/simulator service
   */
  public HardwareBridgeRestClient(String baseUrl) {
    this(baseUrl, DEFAULT_ELEVATOR_ID);
  }

  /**
   * Creates a hardware client targeting the given base URL and elevator ID.
   *
   * @param baseUrl base URL of the hardware/simulator service
   * @param elevatorId elevator identifier letter (e.g. "A", "B")
   */
  public HardwareBridgeRestClient(String baseUrl, String elevatorId) {
    this.httpClient = HttpClient.newBuilder()
        .connectTimeout(REQUEST_TIMEOUT)
        .build();
    this.mapper = new ObjectMapper();
    String base = (baseUrl == null || baseUrl.isBlank())
        ? DEFAULT_HARDWARE_URL
        : baseUrl.trim();
    this.baseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    this.elevatorId = (elevatorId == null || elevatorId.isBlank())
        ? DEFAULT_ELEVATOR_ID
        : elevatorId.trim();
  }

  @Override
  public void openDoors() {
    sendHardwareCommand(
        "/api/hardware/doors/open", "POST", createBasePayload("doorState", "OPEN"));
  }

  @Override
  public void closeDoors() {
    sendHardwareCommand(
        "/api/hardware/doors/close", "POST", createBasePayload("doorState", "CLOSED"));
  }

  @Override
  public void stop() {
    sendHardwareCommand("/api/hardware/motor/stop", "POST", createBasePayload(null, null));
  }

  @Override
  public void move(Direction direction) {
    if (direction == null) {
      System.out.println("[HARDWARE CLIENT] Ignored move command with null direction.");
      return;
    }
    sendHardwareCommand(
        "/api/hardware/motor/move", "POST", createBasePayload("direction", direction.name()));
  }

  @Override
  public void updateDisplay(int currentFloor, Direction direction) {
    if (direction == null) {
      System.out.println("[HARDWARE CLIENT] Ignored display update with null direction.");
      return;
    }
    Map<String, Object> payload = createBasePayload("currentFloor", currentFloor);
    payload.put("direction", direction.name());
    sendHardwareCommand("/api/hardware/display", "PUT", payload);
  }

  @Override
  public boolean sendElevatorEvent(ElevatorEventDto event) {
    if (event == null) {
      System.out.println("[HARDWARE CLIENT] Ignored null ElevatorEventDto.");
      return false;
    }
    try {
      String json = mapper.writeValueAsString(event);
      return sendHttpRequest("/api/hardware/event", "POST", json);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      System.out.println("[HARDWARE CLIENT] Interrupted while sending event: " + e.getMessage());
      return false;
    } catch (IOException | IllegalArgumentException e) {
      System.out.println("[HARDWARE CLIENT] Failed to send event: " + e.getMessage());
      return false;
    }
  }

  @Override
  public boolean sendConfiguration(ElevatorConfigDto config) {
    if (config == null) {
      System.out.println("[HARDWARE CLIENT] Ignored null ElevatorConfigDto.");
      return false;
    }
    try {
      String json = mapper.writeValueAsString(config);
      return sendHttpRequest("/api/hardware/config", "POST", json);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      System.out.println("[HARDWARE CLIENT] Interrupted while sending config: " + e.getMessage());
      return false;
    } catch (IOException | IllegalArgumentException e) {
      System.out.println("[HARDWARE CLIENT] Failed to send config: " + e.getMessage());
      return false;
    }
  }

  private Map<String, Object> createBasePayload(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("elevatorId", elevatorId);
    if (key != null && value != null) {
      map.put(key, value);
    }
    return map;
  }

  private void sendHardwareCommand(String endpoint, String method, Map<String, Object> payload) {
    try {
      String json = mapper.writeValueAsString(payload);
      boolean ok = sendHttpRequest(endpoint, method, json);
      if (!ok) {
        System.out.println("[HARDWARE CLIENT] Hardware command rejected at " + endpoint);
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      System.out.println("[HARDWARE CLIENT] Interrupted at " + endpoint + ": " + e.getMessage());
    } catch (IOException | IllegalArgumentException e) {
      System.out.println("[HARDWARE CLIENT] Command failed at " + endpoint + ": "
          + e.getMessage());
    }
  }

  private boolean sendHttpRequest(String endpoint, String method, String jsonPayload)
      throws IOException, InterruptedException {
    HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + endpoint))
        .timeout(REQUEST_TIMEOUT)
        .header("Content-Type", "application/json");

    HttpRequest.BodyPublisher bodyPublisher =
        HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8);

    if ("PUT".equalsIgnoreCase(method)) {
      requestBuilder.PUT(bodyPublisher);
    } else {
      requestBuilder.POST(bodyPublisher);
    }

    HttpResponse<String> response = httpClient.send(
        requestBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    int status = response.statusCode();
    if (status < 200 || status >= 300) {
      System.out.println("[HARDWARE CLIENT] HTTP " + status + " at " + endpoint);
      return false;
    }
    return true;
  }
}