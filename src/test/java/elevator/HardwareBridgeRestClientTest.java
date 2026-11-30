package elevator;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import common.Direction;
import common.ElevatorConfigDto;
import common.ElevatorEventDto;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HardwareBridgeRestClientTest {

  private HttpServer mockServer;
  private String baseUrl;
  private final ObjectMapper mapper = new ObjectMapper();
  private final AtomicReference<String> lastPath = new AtomicReference<>();
  private final AtomicReference<String> lastMethod = new AtomicReference<>();
  private final AtomicReference<String> lastContentType = new AtomicReference<>();
  private final AtomicReference<String> lastBody = new AtomicReference<>();
  private final AtomicInteger nextStatusCode = new AtomicInteger(200);

  @BeforeEach
  void setUp() throws IOException {
    lastPath.set(null);
    lastMethod.set(null);
    lastContentType.set(null);
    lastBody.set(null);
    nextStatusCode.set(200);

    mockServer = HttpServer.create(new InetSocketAddress(0), 0);
    mockServer.createContext("/api/hardware/", exchange -> {
      lastPath.set(exchange.getRequestURI().getPath());
      lastMethod.set(exchange.getRequestMethod());
      lastContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
      String body = new String(
          exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      lastBody.set(body);

      byte[] resp = "{\"status\":\"OK\"}".getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(nextStatusCode.get(), resp.length);
      try (OutputStream os = exchange.getResponseBody()) {
        os.write(resp);
      }
    });

    mockServer.start();
    baseUrl = "http://localhost:" + mockServer.getAddress().getPort();
  }

  @AfterEach
  void tearDown() {
    if (mockServer != null) {
      mockServer.stop(0);
    }
  }

  @Test
  void testMoveSendsPostWithValidJson() throws Exception {
    HardwareBridgeClient client = new HardwareBridgeRestClient(baseUrl);

    client.move(Direction.UP);

    assertEquals("/api/hardware/motor/move", lastPath.get());
    assertEquals("POST", lastMethod.get());
    assertEquals("application/json", lastContentType.get());
    JsonNode root = mapper.readTree(lastBody.get());
    assertEquals("A", root.get("elevatorId").asText());
    assertEquals("UP", root.get("direction").asText());
  }

  @Test
  void testStopSendsPostWithElevatorIdOnly() throws Exception {
    HardwareBridgeClient client = new HardwareBridgeRestClient(baseUrl, "C");

    client.stop();

    assertEquals("/api/hardware/motor/stop", lastPath.get());
    assertEquals("POST", lastMethod.get());
    JsonNode root = mapper.readTree(lastBody.get());
    assertEquals("C", root.get("elevatorId").asText());
    assertEquals(1, root.size());
  }

  @Test
  void testOpenAndCloseDoorsSendValidDoorStateJson() throws Exception {
    HardwareBridgeClient client = new HardwareBridgeRestClient(baseUrl, "A");

    client.openDoors();
    assertEquals("/api/hardware/doors/open", lastPath.get());
    assertEquals("POST", lastMethod.get());
    JsonNode openNode = mapper.readTree(lastBody.get());
    assertEquals("OPEN", openNode.get("doorState").asText());

    client.closeDoors();
    assertEquals("/api/hardware/doors/close", lastPath.get());
    assertEquals("POST", lastMethod.get());
    JsonNode closeNode = mapper.readTree(lastBody.get());
    assertEquals("CLOSED", closeNode.get("doorState").asText());
  }

  @Test
  void testUpdateDisplaySendsPutWithFloorAndDirection() throws Exception {
    HardwareBridgeClient client = new HardwareBridgeRestClient(baseUrl + "/", "B");

    client.updateDisplay(5, Direction.DOWN);

    assertEquals("/api/hardware/display", lastPath.get());
    assertEquals("PUT", lastMethod.get());
    JsonNode root = mapper.readTree(lastBody.get());
    assertEquals("B", root.get("elevatorId").asText());
    assertEquals(5, root.get("currentFloor").asInt());
    assertEquals("DOWN", root.get("direction").asText());
  }

  @Test
  void testSendElevatorEventReturnsTrueAndValidJson() throws Exception {
    HardwareBridgeClient client = new HardwareBridgeRestClient(baseUrl, "A");
    ElevatorEventDto event = new ElevatorEventDto('A', 1730712000000L, "FLOOR_REACHED", 4);

    boolean result = client.sendElevatorEvent(event);

    assertTrue(result);
    assertEquals("/api/hardware/event", lastPath.get());
    assertEquals("POST", lastMethod.get());
    ElevatorEventDto parsed = mapper.readValue(lastBody.get(), ElevatorEventDto.class);
    assertEquals('A', parsed.elevatorId());
    assertEquals(1730712000000L, parsed.timestamp());
    assertEquals("FLOOR_REACHED", parsed.eventType());
    assertEquals(4, parsed.floor());
  }

  @Test
  void testSendConfigurationReturnsTrueAndValidJson() throws Exception {
    nextStatusCode.set(201);
    HardwareBridgeClient client = new HardwareBridgeRestClient(baseUrl, "A");
    ElevatorConfigDto config = new ElevatorConfigDto(0, 10, 2500, 1500);

    boolean result = client.sendConfiguration(config);

    assertTrue(result);
    assertEquals("/api/hardware/config", lastPath.get());
    assertEquals("POST", lastMethod.get());
    ElevatorConfigDto parsed = mapper.readValue(lastBody.get(), ElevatorConfigDto.class);
    assertEquals(0, parsed.minFloor());
    assertEquals(10, parsed.maxFloor());
    assertEquals(2500, parsed.floorTravelTimeMs());
    assertEquals(1500, parsed.doorOperationTimeMs());
  }

  @Test
  void testNonSuccessHttpStatusReturnsFalseWithoutCrashing() {
    nextStatusCode.set(500);
    HardwareBridgeClient client = new HardwareBridgeRestClient(baseUrl, "A");
    ElevatorEventDto event = new ElevatorEventDto('A', 1730712000000L, "DOORS_OPENED", 2);
    ElevatorConfigDto config = new ElevatorConfigDto(0, 10, 2500, 1500);

    assertDoesNotThrow(() -> client.openDoors());
    assertFalse(client.sendElevatorEvent(event));
    assertFalse(client.sendConfiguration(config));
  }

  @Test
  void testNullInputsAreIgnoredWithoutSendingRequests() {
    HardwareBridgeClient client = new HardwareBridgeRestClient(baseUrl, "A");

    assertDoesNotThrow(() -> client.move(null));
    assertDoesNotThrow(() -> client.updateDisplay(2, null));
    assertFalse(client.sendElevatorEvent(null));
    assertFalse(client.sendConfiguration(null));
    assertNull(lastPath.get());
  }

  @Test
  void testDefaultAndFallbackConstructorsCreateValidClient() {
    HardwareBridgeRestClient defaultClient = new HardwareBridgeRestClient();
    HardwareBridgeRestClient fallbackClient = new HardwareBridgeRestClient("  ", " ");
    assertNotNull(defaultClient);
    assertNotNull(fallbackClient);
  }

  @Test
  void testSendElevatorEventAndConfigHandleNetworkError() {
    HardwareBridgeClient offlineClient =
        new HardwareBridgeRestClient("http://localhost:9999/fake", "A");
    ElevatorEventDto event =
        new ElevatorEventDto('A', System.currentTimeMillis(), "FLOOR_REACHED", 1);
    ElevatorConfigDto config = new ElevatorConfigDto(0, 10, 2500, 1500);

    assertFalse(offlineClient.sendElevatorEvent(event));
    assertFalse(offlineClient.sendConfiguration(config));
  }

  @Test
  void testHardwareCommandsDoNotCrashOnNetworkError() {
    HardwareBridgeClient offlineClient =
        new HardwareBridgeRestClient("http://localhost:9999/fake", "A");

    assertDoesNotThrow(offlineClient::openDoors);
    assertDoesNotThrow(offlineClient::closeDoors);
    assertDoesNotThrow(offlineClient::stop);
    assertDoesNotThrow(() -> offlineClient.move(Direction.DOWN));
    assertDoesNotThrow(() -> offlineClient.updateDisplay(3, Direction.UP));
  }
}