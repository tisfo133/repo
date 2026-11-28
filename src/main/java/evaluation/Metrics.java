package evaluation;

import common.ElevatorEventDto;
import java.util.HashMap;
import java.util.Map;

/**
 * Κεντρική κλάση συλλογής και υπολογισμού μετρικών απόδοσης για το Evaluation.
 * Σχεδιασμένη για thread-safe χρήση και αυτόματο Jackson JSON serialization.
 */
public class Metrics {

    private final int maxPassengers;

    private int totalRequests;
    private int totalViolations;
    private int totalEvents;
    private int totalFloorsTraveled;
    private int totalDoorOpens;

    private int passengerReadings;
    private long totalPassengersSum;
    private int maxPassengersObserved;

    private final Map<String, Double> metricSums = new HashMap<>();
    private final Map<String, Integer> metricCounts = new HashMap<>();
    private final Map<String, Double> metricMaxValues = new HashMap<>();

    private final Map<String, Integer> eventsByType = new HashMap<>();
    private final Map<Character, Integer> lastFloorByElevator = new HashMap<>();
    private final Map<Character, Integer> floorsTraveledByElevator = new HashMap<>();

    public Metrics(int maxPassengers) {
        this.maxPassengers = maxPassengers;
    }

    public synchronized int incrementRequests() {
        return ++totalRequests;
    }

    public synchronized void recordPerformanceMetric(String metricName, double value) {
        if (metricName == null || metricName.isBlank()) {
            return;
        }
        metricSums.merge(metricName, value, Double::sum);
        metricCounts.merge(metricName, 1, Integer::sum);
        metricMaxValues.merge(metricName, value, Math::max);
    }

    public synchronized boolean recordPassengers(int passengers) {
        passengerReadings++;
        totalPassengersSum += passengers;
        if (passengers > maxPassengersObserved) {
            maxPassengersObserved = passengers;
        }
        if (passengers > maxPassengers) {
            totalViolations++;
            return true;
        }
        return false;
    }

    public synchronized int recordEvent(ElevatorEventDto event) {
        if (event == null) {
            return totalEvents;
        }

        totalEvents++;
        String type = event.eventType() != null ? event.eventType() : "UNKNOWN";
        eventsByType.merge(type, 1, Integer::sum);

        char elevatorId = event.elevatorId();
        if ("FLOOR_REACHED".equals(type)) {
            Integer previousFloor = lastFloorByElevator.put(elevatorId, event.floor());
            if (previousFloor != null) {
                int moved = Math.abs(event.floor() - previousFloor);
                totalFloorsTraveled += moved;
                floorsTraveledByElevator.merge(elevatorId, moved, Integer::sum);
            } else {
                floorsTraveledByElevator.putIfAbsent(elevatorId, 0);
            }
        } else if ("DOORS_OPENED".equals(type)) {
            totalDoorOpens++;
        }

        return totalEvents;
    }

    public synchronized void reset() {
        totalRequests = 0;
        totalViolations = 0;
        totalEvents = 0;
        totalFloorsTraveled = 0;
        totalDoorOpens = 0;
        passengerReadings = 0;
        totalPassengersSum = 0;
        maxPassengersObserved = 0;
        metricSums.clear();
        metricCounts.clear();
        metricMaxValues.clear();
        eventsByType.clear();
        lastFloorByElevator.clear();
        floorsTraveledByElevator.clear();
    }

    public synchronized int getTotalRequests() {
        return totalRequests;
    }

    public synchronized int getTotalViolations() {
        return totalViolations;
    }

    public synchronized int getTotalEvents() {
        return totalEvents;
    }

    public synchronized int getRecordedMetricTypes() {
        return metricCounts.size();
    }

    public synchronized int getTotalFloorsTraveled() {
        return totalFloorsTraveled;
    }

    public synchronized int getTotalDoorOpens() {
        return totalDoorOpens;
    }

    public synchronized int getMaxPassengersObserved() {
        return maxPassengersObserved;
    }

    public synchronized double getAveragePassengers() {
        if (passengerReadings == 0) {
            return 0.0;
        }
        return Math.round(((double) totalPassengersSum / passengerReadings) * 100.0) / 100.0;
    }

    public synchronized Map<String, Double> getMetricAverages() {
        Map<String, Double> averages = new HashMap<>();
        for (Map.Entry<String, Double> entry : metricSums.entrySet()) {
            String key = entry.getKey();
            int count = metricCounts.getOrDefault(key, 1);
            double avg = Math.round((entry.getValue() / count) * 100.0) / 100.0;
            averages.put(key, avg);
        }
        return averages;
    }

    public synchronized Map<String, Double> getMetricMaxValues() {
        return new HashMap<>(metricMaxValues);
    }

    public synchronized Map<String, Integer> getEventsByType() {
        return new HashMap<>(eventsByType);
    }

    public synchronized Map<Character, Integer> getFloorsTraveledByElevator() {
        return new HashMap<>(floorsTraveledByElevator);
    }
}