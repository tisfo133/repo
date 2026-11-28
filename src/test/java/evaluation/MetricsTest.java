package evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;
import common.ElevatorEventDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetricsTest {

    private Metrics metrics;

    @BeforeEach
    void setUp() {
        metrics = new Metrics(8);
    }

    @Test
    void shouldCalculatePerformanceMetricAveragesAndMax() {
        metrics.recordPerformanceMetric("DOOR_OPERATION_TIME_MS", 1000.0);
        metrics.recordPerformanceMetric("DOOR_OPERATION_TIME_MS", 2000.0);

        assertEquals(1, metrics.getRecordedMetricTypes());
        assertEquals(1500.0, metrics.getMetricAverages().get("DOOR_OPERATION_TIME_MS"));
        assertEquals(2000.0, metrics.getMetricMaxValues().get("DOOR_OPERATION_TIME_MS"));
    }

    @Test
    void shouldTrackPassengersAndViolations() {
        assertFalse(metrics.recordPassengers(4));
        assertTrue(metrics.recordPassengers(10));

        assertEquals(1, metrics.getTotalViolations());
        assertEquals(10, metrics.getMaxPassengersObserved());
        assertEquals(7.0, metrics.getAveragePassengers());
    }

    @Test
    void shouldCalculateFloorsTraveledAndDoorOpensFromEvents() {
        metrics.recordEvent(new ElevatorEventDto('A', 1000L, "FLOOR_REACHED", 1));
        metrics.recordEvent(new ElevatorEventDto('A', 2000L, "FLOOR_REACHED", 5));
        metrics.recordEvent(new ElevatorEventDto('A', 3000L, "DOORS_OPENED", 5));

        assertEquals(3, metrics.getTotalEvents());
        assertEquals(4, metrics.getTotalFloorsTraveled());
        assertEquals(4, metrics.getFloorsTraveledByElevator().get('A'));
        assertEquals(1, metrics.getTotalDoorOpens());
        assertEquals(2, metrics.getEventsByType().get("FLOOR_REACHED"));
    }

    @Test
    void shouldSerializeToJsonWithJackson() throws Exception {
        metrics.incrementRequests();
        metrics.recordPassengers(6);

        ObjectMapper mapper = new ObjectMapper();
        String json = mapper.writeValueAsString(metrics);

        assertTrue(json.contains("\"totalRequests\":1"));
        assertTrue(json.contains("\"maxPassengersObserved\":6"));
    }
}